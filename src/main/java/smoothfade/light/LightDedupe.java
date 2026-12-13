package smoothfade.light;

import java.util.Arrays;

final class LightDedupe {

    static final int CAPACITY = 16384;

    static final int CELL_CAPACITY = 16384;

    private static final byte EMPTY = 0;

    private static final byte TOMBSTONE = -1;

    private static final int PROBES = 16;

    private static final int Y_BITS = 8;

    private static final int AXIS_BITS = 26;

    private static final int Y_MASK = (1 << Y_BITS) - 1;

    private static final int AXIS_MASK = (1 << AXIS_BITS) - 1;

    private static final int Z_SHIFT = Y_BITS;

    private static final int X_SHIFT = Z_SHIFT + AXIS_BITS;

    private static final int KIND_SHIFT = X_SHIFT + AXIS_BITS;

    private static final long PRESENT = 1L << 62;

    private final long[] cells = new long[CELL_CAPACITY];

    private int cellCount;

    private final int[] minX = new int[CAPACITY];

    private final int[] minY = new int[CAPACITY];

    private final int[] minZ = new int[CAPACITY];

    private final int[] maxX = new int[CAPACITY];

    private final int[] maxY = new int[CAPACITY];

    private final int[] maxZ = new int[CAPACITY];

    private final byte[] type = new byte[CAPACITY];

    boolean record(int kind, int x1, int y1, int z1, int x2, int y2, int z2) {
        int lowX = Math.min(x1, x2);
        int lowY = Math.min(y1, y2);
        int lowZ = Math.min(z1, z2);
        int highX = Math.max(x1, x2);
        int highY = Math.max(y1, y2);
        int highZ = Math.max(z1, z2);
        int slot = rangeSlot(kind, lowX, lowY, lowZ, highX, highY, highZ);
        int tombstone = -1;
        for (int probe = 0; probe < PROBES; ++probe) {
            int at = (slot + probe) & (CAPACITY - 1);
            if (this.type[at] == EMPTY) {
                int reuse = tombstone >= 0 ? tombstone : at;
                store(reuse, kind, lowX, lowY, lowZ, highX, highY, highZ);
                return true;
            }
            if (this.type[at] == TOMBSTONE && tombstone < 0) {
                tombstone = at;
                continue;
            }
            if (holds(at, kind, lowX, lowY, lowZ, highX, highY, highZ)) {
                return false;
            }
        }
        if (tombstone >= 0) {
            store(tombstone, kind, lowX, lowY, lowZ, highX, highY, highZ);
        }
        return true;
    }

    boolean forget(int kind, int x1, int y1, int z1, int x2, int y2, int z2) {
        int lowX = Math.min(x1, x2);
        int lowY = Math.min(y1, y2);
        int lowZ = Math.min(z1, z2);
        int highX = Math.max(x1, x2);
        int highY = Math.max(y1, y2);
        int highZ = Math.max(z1, z2);
        int slot = rangeSlot(kind, lowX, lowY, lowZ, highX, highY, highZ);
        for (int probe = 0; probe < PROBES; ++probe) {
            int at = (slot + probe) & (CAPACITY - 1);
            if (this.type[at] == EMPTY) {
                return false;
            }
            if (holds(at, kind, lowX, lowY, lowZ, highX, highY, highZ)) {
                this.type[at] = TOMBSTONE;
                return true;
            }
        }
        return false;
    }

    boolean recordCells(int kind, int x1, int y1, int z1, int x2, int y2, int z2) {
        int lowX = Math.min(x1, x2);
        int lowY = Math.min(y1, y2);
        int lowZ = Math.min(z1, z2);
        int highX = Math.max(x1, x2);
        int highY = Math.max(y1, y2);
        int highZ = Math.max(z1, z2);
        if (this.cellCount * 4 >= CELL_CAPACITY * 3) {
            clearCells();
        }
        boolean added = false;
        for (int y = lowY; y <= highY; ++y) {
            for (int z = lowZ; z <= highZ; ++z) {
                for (int x = lowX; x <= highX; ++x) {
                    if (insertCell(cellKey(kind, x, y, z))) {
                        added = true;
                    }
                }
            }
        }
        return added;
    }

    void forgetCells(int kind, int x1, int y1, int z1, int x2, int y2, int z2) {
        int lowX = Math.min(x1, x2);
        int lowY = Math.min(y1, y2);
        int lowZ = Math.min(z1, z2);
        int highX = Math.max(x1, x2);
        int highY = Math.max(y1, y2);
        int highZ = Math.max(z1, z2);
        for (int y = lowY; y <= highY; ++y) {
            for (int z = lowZ; z <= highZ; ++z) {
                for (int x = lowX; x <= highX; ++x) {
                    removeCell(cellKey(kind, x, y, z));
                }
            }
        }
    }

    private void clearCells() {
        Arrays.fill(this.cells, 0L);
        this.cellCount = 0;
    }

    private boolean insertCell(long key) {
        int slot = cellSlot(key);
        int tombstone = -1;
        for (int probe = 0; probe < PROBES; ++probe) {
            int at = (slot + probe) & (CELL_CAPACITY - 1);
            long held = this.cells[at];
            if (held == key) {
                return false;
            }
            if (held == 0L) {
                int reuse = tombstone >= 0 ? tombstone : at;
                this.cells[reuse] = key;
                ++this.cellCount;
                return true;
            }
            if (held == -1L && tombstone < 0) {
                tombstone = at;
            }
        }
        if (tombstone < 0) {
            clearCells();
            this.cells[slot] = key;
        } else {
            this.cells[tombstone] = key;
        }
        ++this.cellCount;
        return true;
    }

    private void removeCell(long key) {
        int slot = cellSlot(key);
        for (int probe = 0; probe < PROBES; ++probe) {
            int at = (slot + probe) & (CELL_CAPACITY - 1);
            long held = this.cells[at];
            if (held == 0L) {
                return;
            }
            if (held == key) {
                this.cells[at] = -1L;
                if (this.cellCount > 0) {
                    --this.cellCount;
                }
                return;
            }
        }
    }

    static long cellKey(int kind, int x, int y, int z) {
        return ((long) (kind & 3) << KIND_SHIFT)
                | ((long) (x & AXIS_MASK) << X_SHIFT)
                | ((long) (z & AXIS_MASK) << Z_SHIFT)
                | (y & Y_MASK)
                | PRESENT;
    }

    static int cellSlot(long key) {
        return (int) ((key * 0x9E3779B97F4A7C15L) >>> 49) & (CELL_CAPACITY - 1);
    }

    private boolean holds(int at, int kind, int lowX, int lowY, int lowZ,
            int highX, int highY, int highZ) {
        return this.type[at] == kind + 1 && this.minX[at] == lowX && this.minY[at] == lowY
                && this.minZ[at] == lowZ && this.maxX[at] == highX
                && this.maxY[at] == highY && this.maxZ[at] == highZ;
    }

    private void store(int at, int kind, int lowX, int lowY, int lowZ,
            int highX, int highY, int highZ) {
        this.type[at] = (byte) (kind + 1);
        this.minX[at] = lowX;
        this.minY[at] = lowY;
        this.minZ[at] = lowZ;
        this.maxX[at] = highX;
        this.maxY[at] = highY;
        this.maxZ[at] = highZ;
    }

    private static int rangeSlot(int kind, int lowX, int lowY, int lowZ,
            int highX, int highY, int highZ) {
        long hash = kind * 0x9e3779b97f4a7c15L;
        hash = (hash ^ lowX) * 0x100000001b3L;
        hash = (hash ^ lowY) * 0x100000001b3L;
        hash = (hash ^ lowZ) * 0x100000001b3L;
        hash = (hash ^ highX) * 0x100000001b3L;
        hash = (hash ^ highY) * 0x100000001b3L;
        hash = (hash ^ highZ) * 0x100000001b3L;
        hash ^= hash >>> 29;
        return (int) hash & (CAPACITY - 1);
    }
}
