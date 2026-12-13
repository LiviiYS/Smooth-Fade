package smoothfade.light;

import java.util.ArrayList;

import net.minecraft.src.Block;
import net.minecraft.src.MetadataChunkBlock;
import net.minecraft.src.World;

public final class LightFade {

    static final int MAX_FADES = 64;

    private static final int WRITE_BUDGET = 7000;

    private static final int FRESH_CELLS_PER_TICK = 2;

    private static final int FADES_PER_CHUNK = 32;

    private static final double FAR_BLOCKS = 48.0;

    private static final ArrayList<Fade> activeFades = new ArrayList<Fade>();

    private static int fadeCursor;

    private static long pass;

    private static int generationDepth;

    private static boolean cameraSet;

    private static double cameraX;

    private static double cameraY;

    private static double cameraZ;

    private LightFade() {
    }

    static long pass() {
        return pass;
    }

    public static void camera(double x, double y, double z) {
        cameraX = x;
        cameraY = y;
        cameraZ = z;
        cameraSet = true;
    }

    public static void beginGeneration() {
        ++generationDepth;
    }

    public static void endGeneration() {
        if (generationDepth > 0) {
            --generationDepth;
        }
    }

    public static void onBlockChange(World world, int x, int y, int z, int oldId, int newId) {
        if (generationDepth > 0 || !FadeSetting.enabled()) {
            return;
        }
        int oldBlock = oldId & 255;
        int newBlock = newId & 255;
        int targetEmission = Block.lightValue[newBlock];
        int targetOpacity = WorldLight.lightOpacity(newBlock);
        int emission = Block.lightValue[oldBlock];
        int startOpacity = WorldLight.lightOpacity(oldBlock);
        if (emission == targetEmission && startOpacity == targetOpacity) {
            return;
        }
        Fade running = findFade(world, x, y, z);
        if (running != null) {
            running.retarget(x, y, z, targetEmission, targetOpacity);
            return;
        }
        if (emission == targetEmission) {
            beginPass(world);
            Fade cell = new Fade(world, x, y, z,
                    new Fade.CellLight(emission, targetEmission, targetOpacity, targetOpacity));
            cell.relight(activeFades);
            return;
        }
        int reach = lightReach(emission, targetEmission, startOpacity, targetOpacity);
        Fade.CellLight light = new Fade.CellLight(emission, targetEmission, startOpacity, targetOpacity);
        Fade cluster = findCluster(world, x, y, z);
        if (cluster != null && cluster.add(x, y, z, light)) {
            cluster.reach = Math.max(cluster.reach, reach);
            return;
        }
        if (activeFades.size() >= MAX_FADES) {
            MarkedSections.begin();
            drop(activeFades.get(0));
        }
        limitFadesNear(world, x, z);
        activeFades.add(new Fade(world, x, y, z, light));
        ++pass;
    }

    private static Fade findFade(World world, int x, int y, int z) {
        for (int index = 0; index < activeFades.size(); ++index) {
            Fade fade = activeFades.get(index);
            if (fade.world == world && fade.holds(x, y, z)) {
                return fade;
            }
        }
        return null;
    }

    private static Fade findCluster(World world, int x, int y, int z) {
        for (int index = 0; index < activeFades.size(); ++index) {
            Fade fade = activeFades.get(index);
            if (fade.world == world && !fade.stepped && fade.sameSection(x, y, z)) {
                return fade;
            }
        }
        return null;
    }

    static int lightReach(int emission, int targetEmission, int opacity, int targetOpacity) {
        if (opacity != targetOpacity) {
            return WorldLight.MAX_LIGHT;
        }
        return Math.max(1, Math.max(emission, targetEmission));
    }

    private static void limitFadesNear(World world, int x, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        for (int nearX = chunkX - 1; nearX <= chunkX + 1; ++nearX) {
            for (int nearZ = chunkZ - 1; nearZ <= chunkZ + 1; ++nearZ) {
                settleOldestInChunk(world, nearX, nearZ);
            }
        }
    }

    private static void settleOldestInChunk(World world, int chunkX, int chunkZ) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        while (true) {
            Fade oldest = null;
            int count = 0;
            for (int index = 0; index < activeFades.size(); ++index) {
                Fade fade = activeFades.get(index);
                if (fade.world == world && fade.near(minX, minZ, minX + 15, minZ + 15, WorldLight.MAX_LIGHT)) {
                    if (oldest == null) {
                        oldest = fade;
                    }
                    ++count;
                }
            }
            if (count < FADES_PER_CHUNK) {
                return;
            }
            MarkedSections.begin();
            drop(oldest);
        }
    }

    public static void tick(World world) {
        int size = activeFades.size();
        if (size == 0) {
            fadeCursor = 0;
            return;
        }
        beginPass(world);
        int start = fadeCursor % size;
        int served = stepFades(world, start);
        dropFinished();
        int afterServed = (start + served) % size;
        int remaining = activeFades.size();
        fadeCursor = remaining == 0 ? 0 : afterServed % remaining;
    }

    private static int stepFades(World world, int start) {
        int size = activeFades.size();
        int tickWrites = 0;
        int freshCells = 0;
        int served = 0;
        long started = System.nanoTime();
        long budget = LightBudget.remaining();
        int steps = 0;
        int at = start;
        for (int index = 0; index < size; ++index) {
            Fade fade = activeFades.get(at);
            at = at + 1 < size ? at + 1 : 0;
            if (fade.world != world || (cameraSet && fade.far(cameraX, cameraY, cameraZ, FAR_BLOCKS))) {
                fade.dropped = true;
                continue;
            }
            int levels = fade.advanceLevels();
            int cellCount = fade.cellCount;
            int first = fade.pendingCell;
            if (first < 0 || first >= cellCount) {
                first = fade.cellCursor;
            }
            if (first >= cellCount) {
                first = 0;
            }
            fade.pendingCell = -1;
            int stepped = 0;
            int cell = first;
            for (int offset = 0; offset < cellCount; ++offset) {
                if (cell >= cellCount) {
                    cell = 0;
                }
                int cost = fade.lastWrites[cell];
                if (cost == 0) {
                    if (freshCells >= FRESH_CELLS_PER_TICK) {
                        ++cell;
                        continue;
                    }
                    ++freshCells;
                } else if (tickWrites > 0 && tickWrites + cost > WRITE_BUDGET) {
                    if (fade.pendingCell < 0) {
                        fade.pendingCell = cell;
                    }
                    ++cell;
                    continue;
                }
                if (steps > 0 && System.nanoTime() - started > budget) {
                    break;
                }
                ++steps;
                tickWrites += fade.stepCell(cell, levels, activeFades);
                ++stepped;
                ++cell;
            }
            fade.cellCursor = cell >= cellCount ? 0 : cell;
            if (stepped > 0) {
                fade.stepped = true;
                ++served;
            }
            if (fade.done()) {
                fade.dropped = true;
            }
        }
        LightBudget.spend(System.nanoTime() - started);
        return served;
    }

    private static void dropFinished() {
        for (int index = activeFades.size() - 1; index >= 0; --index) {
            Fade fade = activeFades.get(index);
            if (fade.dropped) {
                drop(fade);
            }
        }
    }

    public static void disable() {
        MarkedSections.begin();
        World target = null;
        for (int index = 0; index < activeFades.size(); ++index) {
            Fade fade = activeFades.get(index);
            if (fade.world != target) {
                target = fade.world;
                FadeOverrides.collect(target, activeFades);
            }
            fade.settle(activeFades);
        }
        activeFades.clear();
        fadeCursor = 0;
        generationDepth = 0;
    }

    public static boolean contains(World world, MetadataChunkBlock range) {
        for (int index = 0; index < activeFades.size(); ++index) {
            Fade fade = activeFades.get(index);
            if (fade.world == world && fade.contains(range.field_1298_b, range.field_1304_c,
                    range.field_1303_d, range.field_1302_e, range.field_1301_f, range.field_1300_g)) {
                return true;
            }
        }
        return false;
    }

    public static void refreshTouched(World world, MetadataChunkBlock range) {
        boolean open = false;
        for (int index = 0; index < activeFades.size(); ++index) {
            Fade fade = activeFades.get(index);
            if (fade.world == world && fade.overlaps(range.field_1298_b, range.field_1304_c,
                    range.field_1303_d, range.field_1302_e, range.field_1301_f, range.field_1300_g)) {
                if (!open) {
                    beginPass(world);
                    open = true;
                }
                fade.reapply(activeFades);
            }
        }
    }

    public static void settleChunk(World world, int chunkMinX, int chunkMinZ) {
        boolean open = false;
        for (int index = activeFades.size() - 1; index >= 0; --index) {
            Fade fade = activeFades.get(index);
            if (fade.world == world && fade.near(chunkMinX, chunkMinZ, chunkMinX + 15, chunkMinZ + 15, fade.reach)) {
                if (!open) {
                    beginPass(world);
                    open = true;
                }
                drop(fade);
            }
        }
    }

    private static void beginPass(World world) {
        ++pass;
        MarkedSections.begin();
        FadeOverrides.collect(world, activeFades);
    }

    private static void drop(Fade fade) {
        ++pass;
        activeFades.remove(fade);
        if (!fade.done()) {
            FadeOverrides.collect(fade.world, activeFades);
            fade.settle(activeFades);
        }
    }
}
