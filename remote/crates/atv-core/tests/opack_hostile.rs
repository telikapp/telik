//! Spec 033 US1: a frame from an unpaired client must give an error, not a panic.

use atv_core::opack::{pack, unpack, Value};

#[test]
fn a_length_that_wraps_the_offset_is_an_error() {
    // 9 + 0xffff_ffff_ffff_ffff wraps to 8 on a 64-bit target.
    assert!(unpack(&[0x94, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff]).is_err());
    // The same for a 32-bit target (the TV).
    assert!(unpack(&[0x64, 0xff, 0xff, 0xff, 0xff]).is_err());
    assert!(unpack(&[0x93, 0xff, 0xff, 0xff, 0xff]).is_err());
}

#[test]
fn references_cannot_multiply_the_memory() {
    // One string of 64 KiB, then 1000 references to it: 64 MiB from a frame of 66 KB.
    let mut data = vec![0xdf, 0x92, 0x00, 0x00];
    data[2..4].copy_from_slice(&0xffffu16.to_le_bytes());
    data.extend(std::iter::repeat_n(7u8, 0xffff));
    data.extend(std::iter::repeat_n(0xa0, 1000));
    data.push(0x03);
    assert!(unpack(&data).is_err());
}

#[test]
fn a_few_references_still_work() {
    let (value, rest) = unpack(&[0xd3, 0x42, b'h', b'i', 0xa0, 0xa0]).unwrap();
    assert!(rest.is_empty());
    assert_eq!(value, Value::Array(vec![Value::str("hi"), Value::str("hi"), Value::str("hi")]));
}

#[test]
fn every_cut_frame_is_an_error() {
    let whole = pack(&Value::dict(vec![
        Value::kv("_i", Value::str("_systemInfo")),
        Value::kv("_x", Value::Int(70_000)),
        Value::kv("_c", Value::dict(vec![Value::kv("_pd", Value::Bytes(vec![9; 300]))])),
        Value::kv("list", Value::Array(vec![Value::Bool(true), Value::Null])),
    ]));
    assert!(unpack(&whole).is_ok());
    for end in 0..whole.len() {
        assert!(unpack(&whole[..end]).is_err(), "cut at {end}");
    }
}

#[test]
fn every_marker_with_any_short_tail_returns() {
    for marker in 0..=255u8 {
        for fill in [0x00, 0x03, 0x7f, 0xff] {
            for len in 0..12 {
                let mut data = vec![marker];
                data.extend(std::iter::repeat_n(fill, len));
                let _ = unpack(&data);
            }
        }
    }
}

#[test]
fn deep_nesting_is_an_error() {
    for marker in [0xd1u8, 0xdf, 0xe1, 0xef] {
        assert!(unpack(&vec![marker; 1 << 20]).is_err());
    }
}

#[test]
fn normal_nesting_works() {
    let mut value = Value::Int(1);
    for _ in 0..16 {
        value = Value::Array(vec![value]);
    }
    assert_eq!(unpack(&pack(&value)).unwrap().0, value);
}
