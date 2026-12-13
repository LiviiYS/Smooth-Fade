package smoothfade.light;

import java.util.List;

import net.minecraft.src.World;

final class FadeOverrides {

    private static final int SLOT_BITS = 12;

    private static final int SLOTS = 1 << SLOT_BITS;

    private static final int MASK = SLOTS - 1;

    private static final int SLOT_SHIFT = 64 - SLOT_BITS;

    private static final int OPACITY_SHIFT = 4;

    private static final int Y_BITS = 7;

    private static final int Y_MASK = (1 << Y_BITS) - 1;

    private static final int AXIS_BITS = 26;

    private static final int AXIS_MASK = (1 << AXIS_BITS) - 1;

    private static final int Z_SHIFT = Y_BITS;

    private static final int X_SHIFT = Z_SHIFT + AXIS_BITS;

    private static final long PRESENT = 1L << 63;

    private static final long[] KEY = new long[SLOTS];

    private static final int[] VALUE = new int[SLOTS];

    private static final int[] USED = new int[SLOTS];

    private static int used;

    private FadeOverrides() {
    }

    static void collect(World world, List<Fade> active) {
        for (int index = 0; index < used; ++index) {
            KEY[USED[index]] = 0L;
        }
        used = 0;
        for (int index = 0; index < active.size(); ++index) {
            Fade fade = active.get(index);
            if (fade.world == world) {
                for (int cell = 0; cell < fade.cellCount; ++cell) {
                    write(fade, cell);
                }
            }
        }
    }

    static void write(Fade fade, int cell) {
        long key = cellKey(fade.cellX[cell], fade.cellY[cell], fade.cellZ[cell]) | PRESENT;
        int slot = slot(key);
        for (int probe = 0; probe < SLOTS; ++probe) {
            if (KEY[slot] == key || KEY[slot] == 0L) {
                if (KEY[slot] == 0L) {
                    USED[used] = slot;
                    ++used;
                }
                KEY[slot] = key;
                VALUE[slot] = pack(fade.emission[cell], fade.opacity[cell]);
                return;
            }
            slot = (slot + 1) & MASK;
        }
    }

    static int effect(int x, int y, int z, int actualEmission, int actualOpacity) {
        int entry = at(x, y, z);
        if (entry < 0) {
            return pack(actualEmission, actualOpacity);
        }
        return entry;
    }

    private static int pack(int emission, int opacity) {
        return emission | opacity << OPACITY_SHIFT;
    }

    static int opacity(int effect) {
        return effect >>> OPACITY_SHIFT;
    }

    private static int at(int x, int y, int z) {
        long key = cellKey(x, y, z) | PRESENT;
        int slot = slot(key);
        for (int probe = 0; probe < SLOTS; ++probe) {
            long stored = KEY[slot];
            if (stored == 0L) {
                return -1;
            }
            if (stored == key) {
                return VALUE[slot];
            }
            slot = (slot + 1) & MASK;
        }
        return -1;
    }

    private static int slot(long key) {
        return (int) ((key * 0x9E3779B97F4A7C15L) >>> SLOT_SHIFT);
    }

    private static long cellKey(int x, int y, int z) {
        return ((long) (x & AXIS_MASK) << X_SHIFT)
                | ((long) (z & AXIS_MASK) << Z_SHIFT)
                | (y & Y_MASK);
    }
}
