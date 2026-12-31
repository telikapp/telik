/* Host test: the size checks of the mirror packets. Build it with AddressSanitizer: a wrong check reads behind the packet. */
#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "telik_params.h"

/* A copy with the exact size, so that the sanitizer sees each read behind the end. */
static bool check(const uint8_t *data, int size) {
    uint8_t *copy = malloc(size > 0 ? (size_t) size : 1);
    bool ok;
    if (size > 0) memcpy(copy, data, (size_t) size);
    ok = telik_params_ok(copy, size);
    free(copy);
    return ok;
}

static int h265(uint8_t *out) {
    static const uint8_t sets[] = { 0xa0, 0, 1, 0, 2, 9, 9, 0xa1, 0, 1, 0, 1, 8, 0xa2, 0, 1, 0, 3, 7, 7, 7 };
    memset(out, 0, 0x75);
    memcpy(out + 4, "hvc1", 4);
    memcpy(out + 0x75, sets, sizeof(sets));
    return 0x75 + (int) sizeof(sets);
}

int main(void) {
    uint8_t h264[] = { 1, 0x64, 0, 0x28, 0xff, 0xe1, 0, 3, 1, 2, 3, 1, 0, 2, 4, 5 };
    uint8_t data[256];
    int size, i;

    assert(telik_packet_size_ok(0) && telik_packet_size_ok(TELIK_MAX_VIDEO_PACKET));
    assert(!telik_packet_size_ok(-1) && !telik_packet_size_ok(TELIK_MAX_VIDEO_PACKET + 1));

    assert(check(h264, sizeof(h264)));
    for (i = 0; i < (int) sizeof(h264); i++) assert(!check(h264, i));
    h264[6] = 0xff; /* a negative size of the SPS */
    assert(!check(h264, sizeof(h264)));
    h264[6] = 0;
    h264[13] = 200; /* the PPS goes behind the end */
    assert(!check(h264, sizeof(h264)));

    size = h265(data);
    assert(check(data, size));
    for (i = 0; i < size; i++) assert(!check(data, i));
    data[0x75 + 3] = 0x7f;
    assert(!check(data, size));

    /* Random packets: the sanitizer finds a read behind the end. */
    srand(1);
    for (i = 0; i < 200000; i++) {
        int n = rand() % (int) sizeof(data), k;
        for (k = 0; k < n; k++) data[k] = (uint8_t) (rand() % 4 ? rand() % 8 : rand());
        if (n > 8 && i % 2) memcpy(data + 4, "hvc1", 4);
        check(data, n);
    }
    puts("ok");
    return 0;
}
