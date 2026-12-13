package smoothfade.light;

final class LightWalk {

    private static final int[] STEP_X = {1, -1, 0, 0, 0, 0};

    private static final int[] STEP_Y = {0, 0, 1, -1, 0, 0};

    private static final int[] STEP_Z = {0, 0, 0, 0, 1, -1};

    private static final int[] OPPOSITE = {1, 0, 3, 2, 5, 4};

    private static final int ALL_DIRECTIONS = (1 << 6) - 1;

    private static final long RECHECK = 1L << 34;

    static final int OFFSET = 128;

    static final int COORD_MASK = 2 * OFFSET - 1;

    static final int Y_SHIFT = 8;

    static final int Z_SHIFT = 16;

    static final int LEVEL_SHIFT = 24;

    static final int MASK_SHIFT = 28;

    static final long NO_SEED = 0L;

    static final int POOL_CAPACITY = 65536;

    private static final Pool decrease = new Pool();

    private static final Pool increase = new Pool();

    private static int walkOriginX;

    private static int walkOriginY;

    private static int walkOriginZ;

    private static int written;

    private LightWalk() {
    }

    static long seed(int x, int y, int z, int level) {
        return packCell(x, y, z, level, ALL_DIRECTIONS);
    }

    static final class Pool {

        private long[] entries = new long[POOL_CAPACITY];

        private int count;

        void add(long entry) {
            if (count == entries.length) {
                return;
            }
            entries[count] = entry;
            ++count;
        }

        void clear() {
            count = 0;
        }
    }

    private static long packCell(int x, int y, int z, int level, int mask) {
        return ((long) (x + OFFSET)) | ((long) (y + OFFSET)) << Y_SHIFT | ((long) (z + OFFSET)) << Z_SHIFT
                | ((long) level) << LEVEL_SHIFT | ((long) mask) << MASK_SHIFT;
    }

    static int stepFade(WorldLight access, int from, int to, boolean lower, long[] seeds) {
        int x = access.originX;
        int y = access.originY;
        int z = access.originZ;
        walkOriginX = x;
        walkOriginY = y;
        walkOriginZ = z;
        WorldLight origin = access.moveTo(x, y, z);
        if (origin.level() < 0) {
            return 0;
        }
        written = 1;
        decrease.clear();
        increase.clear();
        origin.set(to);
        if (from > 0) {
            decrease.add(packCell(0, 0, 0, from, ALL_DIRECTIONS));
        }
        if (to > 1) {
            increase.add(packCell(0, 0, 0, to, ALL_DIRECTIONS));
        }
        walkDecrease(access, lower);
        seedFades(access, seeds);
        if (from == 0) {
            seedFromNeighbours(access);
        }
        walkIncrease(access);
        return written;
    }

    private static void walkDecrease(WorldLight access, boolean lower) {
        for (int read = 0; read < decrease.count; ++read) {
            long entry = decrease.entries[read];
            int x = walkOriginX + (int) (entry & COORD_MASK) - OFFSET;
            int y = walkOriginY + (int) (entry >>> Y_SHIFT & COORD_MASK) - OFFSET;
            int z = walkOriginZ + (int) (entry >>> Z_SHIFT & COORD_MASK) - OFFSET;
            int level = (int) (entry >>> LEVEL_SHIFT & WorldLight.MAX_LIGHT);
            int mask = (int) (entry >>> MASK_SHIFT & ALL_DIRECTIONS);
            int offsetX = x - walkOriginX;
            int offsetY = y - walkOriginY;
            int offsetZ = z - walkOriginZ;
            int pending = mask;
            while (pending != 0) {
                int direction = Integer.numberOfTrailingZeros(pending);
                pending &= pending - 1;
                int dx = STEP_X[direction];
                int dy = STEP_Y[direction];
                int dz = STEP_Z[direction];
                int nearX = x + dx;
                int nearY = y + dy;
                int nearZ = z + dz;
                WorldLight near = access.moveTo(nearX, nearY, nearZ);
                int nearLevel = near.level();
                if (nearLevel <= 0) {
                    continue;
                }
                int effect = near.decreaseEffect();
                int target = level - FadeOverrides.opacity(effect);
                int cellX = offsetX + dx;
                int cellY = offsetY + dy;
                int cellZ = offsetZ + dz;
                if (nearLevel > target) {
                    increase.add(packCell(cellX, cellY, cellZ, nearLevel, ALL_DIRECTIONS) | RECHECK);
                    continue;
                }
                if (lower && nearLevel != target) {
                    continue;
                }
                int write = lower ? Math.max(target - 1, 0) : 0;
                int emission = effect & WorldLight.MAX_LIGHT;
                int value = Math.max(write, emission);
                if (value == nearLevel) {
                    continue;
                }
                near.set(value);
                ++written;
                if (emission > write) {
                    increase.add(packCell(cellX, cellY, cellZ, emission, ALL_DIRECTIONS));
                }
                if (target > 0) {
                    decrease.add(packCell(cellX, cellY, cellZ, target,
                            mask & ~(1 << OPPOSITE[direction])));
                }
            }
        }
    }

    private static void seedFades(WorldLight access, long[] seeds) {
        for (int index = 0; seeds[index] != NO_SEED; ++index) {
            long entry = seeds[index];
            int dx = (int) (entry & COORD_MASK) - OFFSET;
            int dy = (int) (entry >>> Y_SHIFT & COORD_MASK) - OFFSET;
            int dz = (int) (entry >>> Z_SHIFT & COORD_MASK) - OFFSET;
            int cellX = walkOriginX + dx;
            int cellY = walkOriginY + dy;
            int cellZ = walkOriginZ + dz;
            WorldLight cell = access.moveTo(cellX, cellY, cellZ);
            int current = cell.level();
            if (current < 0) {
                continue;
            }
            int level = (int) (entry >>> LEVEL_SHIFT & WorldLight.MAX_LIGHT);
            if (current != level) {
                cell.set(level);
                ++written;
            }
            increase.add(entry);
        }
    }

    private static void seedFromNeighbours(WorldLight access) {
        for (int direction = 0; direction < 6; ++direction) {
            int dx = STEP_X[direction];
            int dy = STEP_Y[direction];
            int dz = STEP_Z[direction];
            int near = access.moveTo(walkOriginX + dx, walkOriginY + dy, walkOriginZ + dz).level();
            if (near > 1) {
                increase.add(packCell(dx, dy, dz, near, ALL_DIRECTIONS));
            }
        }
    }

    private static void walkIncrease(WorldLight access) {
        for (int read = 0; read < increase.count; ++read) {
            long entry = increase.entries[read];
            int x = walkOriginX + (int) (entry & COORD_MASK) - OFFSET;
            int y = walkOriginY + (int) (entry >>> Y_SHIFT & COORD_MASK) - OFFSET;
            int z = walkOriginZ + (int) (entry >>> Z_SHIFT & COORD_MASK) - OFFSET;
            int level = (int) (entry >>> LEVEL_SHIFT & WorldLight.MAX_LIGHT);
            int history = (int) (entry >>> MASK_SHIFT & ALL_DIRECTIONS);
            int parent = history & 7;
            int grand = history >>> 3 & 7;
            if ((entry & RECHECK) != 0L && access.moveTo(x, y, z).level() != level) {
                continue;
            }
            for (int direction = 0; direction < 6; ++direction) {
                if ((parent < 6 && direction == OPPOSITE[parent])
                        || (grand < 6 && direction == OPPOSITE[grand])) {
                    continue;
                }
                int nearX = x + STEP_X[direction];
                int nearY = y + STEP_Y[direction];
                int nearZ = z + STEP_Z[direction];
                WorldLight near = access.moveTo(nearX, nearY, nearZ);
                int current = near.level();
                if (current < 0 || current >= level - 1) {
                    continue;
                }
                int target = level - FadeOverrides.opacity(near.decreaseEffect());
                if (target <= current) {
                    continue;
                }
                near.set(target);
                ++written;
                if (target > 1) {
                    increase.add(packCell(nearX - walkOriginX, nearY - walkOriginY, nearZ - walkOriginZ, target,
                            direction | parent << 3));
                }
            }
        }
    }
}
