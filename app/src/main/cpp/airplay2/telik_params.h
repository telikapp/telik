#ifndef TELIK_PARAMS_H
#define TELIK_PARAMS_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

/*
 * Checks for the unencrypted video packets of the mirror stream. A sender on the network gives all sizes, and UxPlay
 * copies by these sizes. Each check must pass before UxPlay reads the packet.
 */

/* The largest video packet. A 4K key frame is a few megabytes. */
#define TELIK_MAX_VIDEO_PACKET (16 * 1024 * 1024)

static inline bool telik_packet_size_ok(int size) {
    return size >= 0 && size <= TELIK_MAX_VIDEO_PACKET;
}

/* Moves *at behind one set: a 16-bit big-endian size, then the bytes. An empty or a "negative" size is an error. */
static inline bool telik_take_set(const uint8_t *data, size_t size, size_t *at) {
    size_t length;
    if (*at + 2 > size) return false;
    length = ((size_t) data[*at] << 8) | data[*at + 1];
    if (length == 0 || length > INT16_MAX || length > size - *at - 2) return false;
    *at += 2 + length;
    return true;
}

/* H.264: 6 bytes, the SPS, one byte with the number of PPS, the PPS. */
static inline bool telik_h264_params_ok(const uint8_t *data, int size) {
    size_t at = 6;
    if (size < 0 || !telik_take_set(data, (size_t) size, &at)) return false;
    at += 1;
    return telik_take_set(data, (size_t) size, &at);
}

/* H.265: three sets from 0x75, each with 3 bytes before its size: the type and the number of units. */
static inline bool telik_h265_params_ok(const uint8_t *data, int size) {
    size_t at = 0x75;
    int set;
    if (size < 0) return false;
    for (set = 0; set < 3; set++) {
        /* UxPlay compares 4 bytes: the first size byte is 0. */
        if (at + 4 > (size_t) size) return false;
        at += 3;
        if (!telik_take_set(data, (size_t) size, &at)) return false;
    }
    return true;
}

/* The hvc1 mark tells the codec. */
static inline bool telik_params_ok(const uint8_t *data, int size) {
    if (size < 8) return false;
    if (data[4] == 'h' && data[5] == 'v' && data[6] == 'c' && data[7] == '1') return telik_h265_params_ok(data, size);
    return telik_h264_params_ok(data, size);
}

#endif
