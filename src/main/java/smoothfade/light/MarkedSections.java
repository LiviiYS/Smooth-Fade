package smoothfade.light;

import java.util.Arrays;

final class MarkedSections {

    private static final int SLOT_BITS = 13;

    private static final int SLOTS = 1 << SLOT_BITS;

    private static final int MASK = SLOTS - 1;

    private static final int SLOT_SHIFT = 64 - SLOT_BITS;

    private static final int CHUNK_BITS = 21;

    private static final int CHUNK_MASK = (1 << CHUNK_BITS) - 1;

    private static final int X_SHIFT = CHUNK_BITS * 2;

    private static final int Y_SHIFT = CHUNK_BITS;

    private static final long[] KEY = new long[SLOTS];

    private static final int[] STAMP = new int[SLOTS];

    private static int stamp = 1;

    private static int count;

    private MarkedSections() {
    }

    static void begin() {
        ++stamp;
        if (stamp == 0) {
            Arrays.fill(STAMP, 0);
            stamp = 1;
        }
        count = 0;
    }

    static boolean once(long key) {
        if (count >= SLOTS) {
            return true;
        }
        int slot = (int) ((key * 0x9E3779B97F4A7C15L) >>> SLOT_SHIFT);
        while (STAMP[slot] == stamp) {
            if (KEY[slot] == key) {
                return false;
            }
            slot = (slot + 1) & MASK;
        }
        STAMP[slot] = stamp;
        KEY[slot] = key;
        ++count;
        return true;
    }

    static long key(int x, int y, int z) {
        return ((long) ((x >> 4) & CHUNK_MASK) << X_SHIFT)
                | ((long) ((y >> 4) & CHUNK_MASK) << Y_SHIFT)
                | ((long) ((z >> 4) & CHUNK_MASK));
    }
}
