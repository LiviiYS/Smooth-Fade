package smoothfade.light;

import java.util.List;

import net.minecraft.src.World;

final class Fade {

    static final class CellLight {

        public final int emission;

        public final int targetEmission;

        public final int opacity;

        public final int targetOpacity;

        public CellLight(int emission, int targetEmission, int opacity, int targetOpacity) {
            this.emission = emission;
            this.targetEmission = targetEmission;
            this.opacity = opacity;
            this.targetOpacity = targetOpacity;
        }
    }

    private static final int CELLS = 32;

    static final int MAX_RETRIES = 20;

    static final long[] SEEDS = new long[LightFade.MAX_FADES * CELLS + 1];

    final World world;

    final int[] cellX = new int[CELLS];

    final int[] cellY = new int[CELLS];

    final int[] cellZ = new int[CELLS];

    final int[] emission = new int[CELLS];

    final int[] targetEmission = new int[CELLS];

    final int[] opacity = new int[CELLS];

    final int[] targetOpacity = new int[CELLS];

    int cellCount;

    int cellCursor;

    int pendingCell = -1;

    final int[] lastWrites = new int[CELLS];

    final int[] retries = new int[CELLS];

    int reach;

    boolean stepped;

    boolean dropped;

    private final Fade[] nearFades = new Fade[LightFade.MAX_FADES];

    private int nearCount;

    private long nearPass = -1L;

    private int centreSumX;

    private int centreSumY;

    private int centreSumZ;

    private int carriedHalves;

    private final int sectionX;

    private final int sectionY;

    private final int sectionZ;

    Fade(World world, int x, int y, int z, CellLight light) {
        this.world = world;
        this.sectionX = x >> 4;
        this.sectionY = y >> 4;
        this.sectionZ = z >> 4;
        this.reach = LightFade.lightReach(light.emission, light.targetEmission,
                light.opacity, light.targetOpacity);
        add(x, y, z, light);
    }

    boolean add(int x, int y, int z, CellLight light) {
        if (cellCount == CELLS) {
            return false;
        }
        cellX[cellCount] = x;
        cellY[cellCount] = y;
        cellZ[cellCount] = z;
        emission[cellCount] = light.emission;
        targetEmission[cellCount] = light.targetEmission;
        opacity[cellCount] = light.opacity;
        targetOpacity[cellCount] = light.targetOpacity;
        ++cellCount;
        centreSumX += x;
        centreSumY += y;
        centreSumZ += z;
        return true;
    }

    boolean sameSection(int x, int y, int z) {
        return (x >> 4) == sectionX && (y >> 4) == sectionY && (z >> 4) == sectionZ;
    }

    boolean holds(int x, int y, int z) {
        return index(x, y, z) >= 0;
    }

    void retarget(int x, int y, int z, int wantedEmission, int wantedOpacity) {
        int cell = index(x, y, z);
        if (cell < 0) {
            return;
        }
        targetEmission[cell] = wantedEmission;
        targetOpacity[cell] = wantedOpacity;
        reach = Math.max(reach, LightFade.lightReach(emission[cell], wantedEmission,
                opacity[cell], wantedOpacity));
    }

    private int index(int x, int y, int z) {
        for (int cell = 0; cell < cellCount; ++cell) {
            if (cellX[cell] == x && cellY[cell] == y && cellZ[cell] == z) {
                return cell;
            }
        }
        return -1;
    }

    int advanceLevels() {
        carriedHalves += FadeSetting.stepHalves();
        int levels = carriedHalves / 2;
        carriedHalves -= levels * 2;
        return levels;
    }

    int stepCell(int cell, int levels, List<Fade> active) {
        int oldLevel = emission[cell];
        int oldOpacity = opacity[cell];
        emission[cell] = approach(emission[cell], targetEmission[cell], levels);
        opacity[cell] = approach(opacity[cell], targetOpacity[cell], levels);
        if (emission[cell] == oldLevel && opacity[cell] == oldOpacity) {
            lastWrites[cell] = 0;
            return 0;
        }
        boolean lower = emission[cell] == oldLevel - 1 && opacity[cell] == oldOpacity;
        int written = apply(cell, oldLevel, lower, active);
        retryStep(cell, written, oldLevel, oldOpacity);
        lastWrites[cell] = written;
        return written;
    }

    void retryStep(int cell, int written, int oldLevel, int oldOpacity) {
        if (written != 0) {
            retries[cell] = 0;
            return;
        }
        if (++retries[cell] > MAX_RETRIES) {
            emission[cell] = targetEmission[cell];
            opacity[cell] = targetOpacity[cell];
        } else {
            emission[cell] = oldLevel;
            opacity[cell] = oldOpacity;
        }
        FadeOverrides.write(this, cell);
    }

    void reapply(List<Fade> active) {
        for (int cell = 0; cell < cellCount; ++cell) {
            apply(cell, emission[cell], false, active);
        }
    }

    void settle(List<Fade> active) {
        for (int cell = 0; cell < cellCount; ++cell) {
            int oldLevel = emission[cell];
            emission[cell] = targetEmission[cell];
            opacity[cell] = targetOpacity[cell];
            apply(cell, oldLevel, false, active);
        }
    }

    void relight(List<Fade> active) {
        WorldLight access = WorldLight.SHARED;
        access.reset(this.world, cellX[0], cellY[0], cellZ[0]);
        int oldLevel = access.moveTo(cellX[0], cellY[0], cellZ[0]).level();
        int newLevel = cellLevel(access);
        emission[0] = newLevel;
        apply(0, newLevel > oldLevel ? 0 : oldLevel, false, active);
    }

    private int cellLevel(WorldLight access) {
        int x = cellX[0];
        int y = cellY[0];
        int z = cellZ[0];
        int level = Math.max(access.moveTo(x - 1, y, z).level(), access.moveTo(x + 1, y, z).level());
        level = Math.max(level, Math.max(access.moveTo(x, y - 1, z).level(), access.moveTo(x, y + 1, z).level()));
        level = Math.max(level, Math.max(access.moveTo(x, y, z - 1).level(), access.moveTo(x, y, z + 1).level()));
        level -= targetOpacity[0];
        if (level < 0) {
            level = 0;
        }
        return Math.max(level, emission[0]);
    }

    private int apply(int cell, int startLevel, boolean lower, List<Fade> active) {
        FadeOverrides.write(this, cell);
        gatherSeeds(active, cell);
        WorldLight access = WorldLight.SHARED;
        access.reset(this.world, cellX[cell], cellY[cell], cellZ[cell]);
        int written = LightWalk.stepFade(access, startLevel, emission[cell], lower, SEEDS);
        access.flush();
        return written;
    }

    boolean done() {
        for (int cell = 0; cell < cellCount; ++cell) {
            if (emission[cell] != targetEmission[cell] || opacity[cell] != targetOpacity[cell]) {
                return false;
            }
        }
        return true;
    }

    boolean contains(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int cell = 0; cell < cellCount; ++cell) {
            if (minX >= cellX[cell] - reach && maxX <= cellX[cell] + reach
                    && minY >= cellY[cell] - reach && maxY <= cellY[cell] + reach
                    && minZ >= cellZ[cell] - reach && maxZ <= cellZ[cell] + reach) {
                return true;
            }
        }
        return false;
    }

    boolean overlaps(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int cell = 0; cell < cellCount; ++cell) {
            if (minX <= cellX[cell] + reach && maxX >= cellX[cell] - reach
                    && minY <= cellY[cell] + reach && maxY >= cellY[cell] - reach
                    && minZ <= cellZ[cell] + reach && maxZ >= cellZ[cell] - reach) {
                return true;
            }
        }
        return false;
    }

    boolean near(int minX, int minZ, int maxX, int maxZ, int margin) {
        for (int cell = 0; cell < cellCount; ++cell) {
            if (cellX[cell] + margin >= minX && cellX[cell] - margin <= maxX
                    && cellZ[cell] + margin >= minZ
                    && cellZ[cell] - margin <= maxZ) {
                return true;
            }
        }
        return false;
    }

    boolean far(double x, double y, double z, double blocks) {
        double centreX = (centreSumX + 0.5D * cellCount) / cellCount;
        double centreY = (centreSumY + 0.5D * cellCount) / cellCount;
        double centreZ = (centreSumZ + 0.5D * cellCount) / cellCount;
        double range = blocks * blocks;
        double centreDx = centreX - x;
        double centreDy = centreY - y;
        double centreDz = centreZ - z;
        if (centreDx * centreDx + centreDy * centreDy + centreDz * centreDz <= range) {
            return false;
        }
        for (int cell = 0; cell < cellCount; ++cell) {
            double dx = cellX[cell] + 0.5D - x;
            double dy = cellY[cell] + 0.5D - y;
            double dz = cellZ[cell] + 0.5D - z;
            if (dx * dx + dy * dy + dz * dz <= range) {
                return false;
            }
        }
        return true;
    }

    private void gatherSeeds(List<Fade> active, int cell) {
        refreshNear(active);
        int count = 0;
        for (int index = 0; index < nearCount; ++index) {
            Fade other = nearFades[index];
            if (!nearCentre(cell, other)) {
                continue;
            }
            for (int peer = 0; peer < other.cellCount && count < SEEDS.length - 1; ++peer) {
                if (other == this && peer == cell) {
                    continue;
                }
                if (other.emission[peer] <= 1 || !reaches(cell, other, peer)) {
                    continue;
                }
                SEEDS[count] = LightWalk.seed(other.cellX[peer] - cellX[cell],
                        other.cellY[peer] - cellY[cell], other.cellZ[peer] - cellZ[cell],
                        other.emission[peer]);
                ++count;
            }
        }
        SEEDS[count] = LightWalk.NO_SEED;
    }

    private void refreshNear(List<Fade> active) {
        long current = LightFade.pass();
        if (nearPass == current) {
            return;
        }
        nearPass = current;
        nearCount = 0;
        for (int index = 0; index < active.size() && nearCount < nearFades.length; ++index) {
            Fade other = active.get(index);
            if (other == this || (other.world == this.world && sectionNear(other))) {
                nearFades[nearCount] = other;
                ++nearCount;
            }
        }
    }

    private boolean sectionNear(Fade other) {
        return nearPoint(other, (long) (sectionX << 4) + 8, (long) (sectionY << 4) + 8,
                (long) (sectionZ << 4) + 8, 8);
    }

    boolean nearCentre(int cell, Fade other) {
        return nearPoint(other, cellX[cell], cellY[cell], cellZ[cell], 0);
    }

    private boolean nearPoint(Fade other, long x, long y, long z, int pad) {
        long limit = (long) (other.reach + WorldLight.MAX_LIGHT + 15 + pad) * other.cellCount;
        long dx = (long) other.centreSumX - x * other.cellCount;
        long dy = (long) other.centreSumY - y * other.cellCount;
        long dz = (long) other.centreSumZ - z * other.cellCount;
        return Math.abs(dx) <= limit && Math.abs(dy) <= limit && Math.abs(dz) <= limit;
    }

    private boolean reaches(int cell, Fade other, int peer) {
        int span = other.reach + WorldLight.MAX_LIGHT;
        return Math.abs(other.cellX[peer] - cellX[cell]) <= span
                && Math.abs(other.cellY[peer] - cellY[cell]) <= span
                && Math.abs(other.cellZ[peer] - cellZ[cell]) <= span;
    }

    private static int approach(int current, int target, int step) {
        if (current < target) {
            return Math.min(current + step, target);
        }
        if (current > target) {
            return Math.max(current - step, target);
        }
        return current;
    }
}
