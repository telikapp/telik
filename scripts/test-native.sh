#!/bin/sh
# Host tests of the native code, with the address and undefined behavior sanitizers. They need a C compiler and OpenSSL.
set -eu
cpp="$(cd "$(dirname "$0")/../app/src/main/cpp" && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
prefix="${OPENSSL_PREFIX:-}"
if [ -z "$prefix" ] && command -v brew >/dev/null 2>&1; then prefix="$(brew --prefix openssl@3)"; fi
flags="-std=gnu11 -g -O1 -fsanitize=address,undefined -fno-sanitize-recover=all -Wno-deprecated-declarations -I$cpp/airplay2 -I$cpp/third_party/pair_ap"
if [ -n "$prefix" ]; then flags="$flags -I$prefix/include -L$prefix/lib"; fi

run() {
  name="$1"
  shift
  # shellcheck disable=SC2086
  "${CC:-cc}" $flags -o "$out/$name" "$@" -lcrypto
  printf '%s: ' "$name"
  "$out/$name"
}

pair="$cpp/third_party/pair_ap"
# Gradle applies this patch too, and it accepts a tree that has it.
fix="$cpp/patches/pair_ap/0001-free-hash-context.patch"
git -C "$pair" apply --reverse --check "$fix" 2>/dev/null || git -C "$pair" apply "$fix"
# The pairing code with its library.
hk() {
  name="$1"
  shift
  run "$name" -DCONFIG_OPENSSL "$@" "$cpp/airplay2/telik_hk.c" "$cpp/airplay2/pair_fruit_stub.c" \
    "$cpp/airplay2/sodium_shim.c" "$pair/pair.c" "$pair/pair-tlv.c" "$pair/pair_homekit.c"
}

run test_telik_params "$cpp/airplay2/test_telik_params.c"
hk test_telik_buffered "$cpp/airplay2/test_telik_buffered.c" "$cpp/airplay2/telik_buffered.c"
hk test_telik_hk "$cpp/airplay2/test_telik_hk.c"
