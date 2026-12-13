package smoothfade.fluid;

import java.util.Arrays;

import net.minecraft.src.Block;
import net.minecraft.src.IBlockAccess;
import net.minecraft.src.Material;

public final class FluidFace {

    public static final class Grid {

        public final float[] light = new float[SAMPLE_COLUMNS];

        public final boolean[] seeThrough = new boolean[SAMPLE_COLUMNS];
    }

    public static final class Sample {

        public final Grid block = new Grid();

        public final Grid below = new Grid();

        public final Grid above = new Grid();
    }

    public static final class Occluders {

        private static final int PLANES = 2;

        private final boolean[] value = new boolean[SAMPLE_COLUMNS * PLANES];

        private final int[] stamp = new int[SAMPLE_COLUMNS * PLANES];

        private int step;

        public void begin() {
            ++step;
        }

        public boolean at(IBlockAccess access, int blockX, int blockY, int blockZ,
                int x, int y, int z) {
            int slot = sampleColumn(x - blockX, z - blockZ) * PLANES + y - blockY;
            if (stamp[slot] != step) {
                stamp[slot] = step;
                value[slot] = access.isBlockOpaqueCube(x, y, z);
            }
            return value[slot];
        }
    }

    public static final int BOTTOM = 0;

    public static final int TOP = 1;

    public static final int NORTH = 2;

    public static final int SOUTH = 3;

    public static final int WEST = 4;

    public static final int EAST = 5;

    public static final int BLOCKED = 0;

    public static final int COVERED = 1;

    public static final int OPEN = 2;

    public static final int COVER_RADIUS = 2;

    public static final int COVER_WIDTH = COVER_RADIUS * 2 + 1;

    public static final int COVER_CELLS = COVER_WIDTH * COVER_WIDTH;

    public static final float BASE_CAP = 0.9F;

    private static final int[] STEP_X = {1, -1, 0, 0};

    private static final int[] STEP_Z = {0, 0, 1, -1};

    private static final int SAMPLE_WIDTH = 3;

    private static final int SAMPLE_COLUMNS = SAMPLE_WIDTH * SAMPLE_WIDTH;

    private static final int CENTRE = SAMPLE_COLUMNS / 2;

    private static final int SAMPLE_HEIGHTS = 4;

    private static final int HEIGHT = 128;

    private static final float OCCLUDED = 0.2F;

    private static final float FLOOR = 0.05F;

    private static final float WATER_SURFACE = 8.0F / 9.0F;

    private static final int WATER = Block.waterStill.blockID;

    private static final int LAVA_STILL = Block.lavaStill.blockID;

    private static final int LAVA_MOVING = Block.lavaMoving.blockID;

    static final float WATER_FADE = 1.0F - Block.lightOpacity[WATER] / 15.0F;

    private static final float[] cellLight = new float[SAMPLE_COLUMNS * SAMPLE_HEIGHTS];

    private static final int[] cellStamp = new int[SAMPLE_COLUMNS * SAMPLE_HEIGHTS];

    private static int cellStep = 1;

    private FluidFace() {
    }

    public static void sample(Block block, IBlockAccess access, int x, int y, int z, Sample out) {
        nextCellStep();
        int emission = Block.lightValue[block.blockID];
        float own = brightnessLevel(emission);
        fill(access, x, y, z, y, own, out.block);
        fill(access, x, y, z, y - 1, own, out.below);
        fill(access, x, y, z, y + 1, own, out.above);
    }

    private static void nextCellStep() {
        if (++cellStep == 0) {
            Arrays.fill(cellStamp, 0);
            cellStep = 1;
        }
    }

    private static void fill(IBlockAccess access, int x, int originY, int z, int gridY, float own,
            Grid grid) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int worldX = x + dx;
                int worldZ = z + dz;
                int slot = sampleColumn(dx, dz);
                grid.light[slot] = levelLight(access, worldX, gridY, worldZ, slot, originY, own);
                grid.seeThrough[slot] = Block.canBlockGrass[access.getBlockId(worldX, gridY, worldZ)];
            }
        }
        fillDark(grid.light);
    }

    private static int sampleColumn(int dx, int dz) {
        return (dx + 1) * SAMPLE_WIDTH + dz + 1;
    }

    private static float levelLight(IBlockAccess access, int x, int y, int z, int slot,
            int originY, float own) {
        if (!loaded(y)) {
            return 0.0F;
        }
        float here = brightness(access, x, y, z, slot * SAMPLE_HEIGHTS + y - originY + 1);
        float above = loaded(y + 1)
                ? brightness(access, x, y + 1, z, slot * SAMPLE_HEIGHTS + y - originY + 2)
                : 0.0F;
        float value = here > above ? here : above;
        if (value < own) {
            return own;
        }
        return value;
    }

    private static float brightness(IBlockAccess access, int x, int y, int z, int slot) {
        if (cellStamp[slot] == cellStep) {
            return cellLight[slot];
        }
        float value = access.getLightBrightness(x, y, z);
        cellStamp[slot] = cellStep;
        cellLight[slot] = value;
        return value;
    }

    static float brightnessLevel(int level) {
        float darkness = 1.0F - (float) level / 15.0F;
        return (1.0F - darkness) / (darkness * 3.0F + 1.0F) * (1.0F - FLOOR) + FLOOR;
    }

    static boolean loaded(int y) {
        return y >= 0 && y < HEIGHT;
    }

    static void fillDark(float[] light) {
        for (int index = 0; index < SAMPLE_COLUMNS; index++) {
            if (light[index] == 0.0F) {
                light[index] = light[CENTRE];
            }
        }
    }

    public static int cornerX(double vertexX, int blockX) {
        return vertexX > blockX + 0.5 ? 1 : 0;
    }

    public static int cornerZ(double vertexZ, int blockZ) {
        return vertexZ > blockZ + 0.5 ? 1 : 0;
    }

    public static float corner(Grid grid, int cornerX, int cornerZ) {
        int x = cornerX * 2;
        int z = cornerZ * 2;
        float sideX = grid.light[x * SAMPLE_WIDTH + 1];
        float sideZ = grid.light[SAMPLE_WIDTH + z];
        boolean openX = grid.seeThrough[x * SAMPLE_WIDTH + 1];
        boolean openZ = grid.seeThrough[SAMPLE_WIDTH + z];
        float corner = !openX && !openZ ? sideX : grid.light[x * SAMPLE_WIDTH + z];
        return (grid.light[CENTRE] + sideX + sideZ + corner) * 0.25F;
    }

    public static float cornerY(double vertexY, int blockY) {
        float value = (float) (vertexY - blockY);
        if (value < 0.0F) {
            return 0.0F;
        }
        return value > 1.0F ? 1.0F : value;
    }

    public static float sideCorner(float below, float atLevel, float above, float cornerY) {
        if (cornerY <= 0.5F) {
            return below + (atLevel - below) * (cornerY * 2.0F);
        }
        return atLevel + (above - atLevel) * ((cornerY - 0.5F) * 2.0F);
    }

    public static float occluder(boolean direct, boolean sideH, boolean sideV, boolean diagonal) {
        return occluder(direct, sideH, sideV, diagonal, 1.0F);
    }

    public static float occluder(boolean direct, boolean sideH, boolean sideV, boolean diagonal,
            float heightFactor) {
        float directShade = direct ? OCCLUDED : 1.0F;
        float sideShade = sideH ? OCCLUDED : 1.0F;
        float verticalShade = sideV ? OCCLUDED : 1.0F;
        float cornerShade = sideH && sideV || diagonal ? OCCLUDED : 1.0F;
        float ao = (directShade + sideShade + verticalShade + cornerShade) * 0.25F;
        return BASE_CAP - (BASE_CAP - ao) * heightFactor;
    }

    public static float capFactor(float height) {
        float factor = height / WATER_SURFACE;
        return factor > 1.0F ? 1.0F : factor;
    }

    public static int face(double[] vertexX, double[] vertexY, double[] vertexZ,
            int blockX, int blockY, int blockZ) {
        boolean aboveBase = true;
        boolean atBase = true;
        for (int i = 0; i < 4; i++) {
            if (vertexY[i] > blockY) {
                atBase = false;
            } else {
                aboveBase = false;
            }
        }
        if (aboveBase) {
            return TOP;
        } else if (atBase) {
            return BOTTOM;
        }
        double x = vertexX[0];
        if (x == vertexX[1] && x == vertexX[2] && x == vertexX[3]) {
            return x > blockX ? EAST : WEST;
        }
        return vertexZ[0] > blockZ ? SOUTH : NORTH;
    }

    public static boolean isWater(int id) {
        Block block = Block.blocksList[id];
        return block != null && block.blockMaterial == Material.water;
    }

    public static void dimWater(float[] light) {
        for (int index = 0; index < SAMPLE_COLUMNS; index++) {
            light[index] *= WATER_FADE;
        }
    }

    public static boolean isFull(float brightness) {
        return brightness >= 1.0F;
    }

    public static int diagonalShift(float[] light) {
        return light[1] + light[3] > light[0] + light[2] ? 1 : 0;
    }

    public static float shade(int face) {
        if (face == BOTTOM) {
            return 0.5F;
        }
        if (face == TOP) {
            return 1.0F;
        }
        if (face == NORTH || face == SOUTH) {
            return 0.8F;
        }
        return 0.6F;
    }

    public static int coverCell(int dx, int dz) {
        return dx + COVER_RADIUS + (dz + COVER_RADIUS) * COVER_WIDTH;
    }

    public static boolean hasOpening(int[] cells) {
        int seen = 1 << coverCell(0, 0);
        int frontier = seen;
        while (frontier != 0) {
            int current = Integer.numberOfTrailingZeros(frontier);
            frontier &= frontier - 1;
            int dx = current % COVER_WIDTH - COVER_RADIUS;
            int dz = current / COVER_WIDTH - COVER_RADIUS;
            for (int step = 0; step < 4; step++) {
                int nextX = dx + STEP_X[step];
                int nextZ = dz + STEP_Z[step];
                if (nextX < -COVER_RADIUS || nextZ < -COVER_RADIUS
                        || nextX > COVER_RADIUS || nextZ > COVER_RADIUS) {
                    continue;
                }
                int bit = 1 << coverCell(nextX, nextZ);
                if ((seen & bit) != 0) {
                    continue;
                }
                int kind = cells[coverCell(nextX, nextZ)];
                if (kind == OPEN) {
                    return true;
                }
                if (kind == COVERED) {
                    seen |= bit;
                    frontier |= bit;
                }
            }
        }
        return false;
    }

    public static boolean isSourceWater(int id) {
        return id == WATER;
    }

    public static int cover(IBlockAccess access, int x, int y, int z) {
        if (access.isBlockOpaqueCube(x, y, z)) {
            return BLOCKED;
        }
        int id = access.getBlockId(x, y, z);
        if (!isWater(id)) {
            return OPEN;
        }
        if (isWater(access.getBlockId(x, y + 1, z))) {
            return BLOCKED;
        }
        if (access.isBlockOpaqueCube(x, y + 1, z) && access.getBlockMetadata(x, y, z) == 0) {
            return COVERED;
        }
        return OPEN;
    }

    public static boolean topHidden(IBlockAccess access, int x, int y, int z, int[] cells) {
        if (access.getBlockMetadata(x, y, z) != 0) {
            return false;
        }
        if (!access.isBlockOpaqueCube(x, y + 1, z)) {
            return false;
        }
        for (int dz = -COVER_RADIUS; dz <= COVER_RADIUS; ++dz) {
            for (int dx = -COVER_RADIUS; dx <= COVER_RADIUS; ++dx) {
                cells[coverCell(dx, dz)] = cover(access, x + dx, y, z + dz);
            }
        }
        return !hasOpening(cells);
    }

    public static boolean hides(int id, int metadata) {
        if (id == WATER) {
            return metadata == 0;
        }
        if (id == LAVA_STILL || id == LAVA_MOVING) {
            return true;
        }
        Block block = Block.blocksList[id];
        return block != null && block.isOpaqueCube();
    }
}
