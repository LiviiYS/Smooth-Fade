package smoothfade.light;

import java.util.Arrays;

import net.minecraft.src.Block;
import net.minecraft.src.Chunk;
import net.minecraft.src.World;

final class WorldLight {

    static final int MAX_LIGHT = 15;

    private static final int WORLD_HEIGHT = 128;

    private static final int[] OPACITY = new int[256];

    static {
        for (int id = 0; id < OPACITY.length; ++id) {
            int value = Block.lightOpacity[id];
            OPACITY[id] = value < 1 ? 1 : (value > MAX_LIGHT ? MAX_LIGHT : value);
        }
    }

    private static final int CACHE_SLOTS = 32;

    private static final int LAST_SECTION = 3;

    private static final int ALL_SECTIONS = (LAST_SECTION + 2) * (LAST_SECTION + 2) * (LAST_SECTION + 2);

    private static final int DIRTY_WORDS = 2;

    static final WorldLight SHARED = new WorldLight();

    private final Chunk[] chunks = new Chunk[CACHE_SLOTS];

    private final int[] chunkX = new int[CACHE_SLOTS];

    private final int[] chunkZ = new int[CACHE_SLOTS];

    private final boolean[] cached = new boolean[CACHE_SLOTS];

    private final int[] sectionMinX = new int[ALL_SECTIONS];

    private final int[] sectionMinY = new int[ALL_SECTIONS];

    private final int[] sectionMinZ = new int[ALL_SECTIONS];

    private final int[] sectionMaxX = new int[ALL_SECTIONS];

    private final int[] sectionMaxY = new int[ALL_SECTIONS];

    private final int[] sectionMaxZ = new int[ALL_SECTIONS];

    private final long[] dirtySections = new long[DIRTY_WORDS];

    private int baseSectionX;

    private int baseSectionY;

    private int baseSectionZ;

    private World world;

    int originX;

    int originY;

    int originZ;

    private boolean lastSet;

    private int lastChunkX;

    private int lastChunkZ;

    private Chunk lastChunk;

    private int cellX;

    private int cellY;

    private int cellZ;

    private Chunk cellChunk;

    private byte[] cellBytes;

    private int cellSlot;

    private int cellIndex;

    void reset(World world, int x, int y, int z) {
        this.world = world;
        this.originX = x;
        this.originY = y;
        this.originZ = z;
        Arrays.fill(cached, false);
        lastSet = false;
        baseSectionX = (x >> 4) - 1;
        baseSectionY = (y >> 4) - 1;
        baseSectionZ = (z >> 4) - 1;
        Arrays.fill(dirtySections, 0L);
    }

    void flush() {
        for (int word = 0; word < DIRTY_WORDS; ++word) {
            long pending = dirtySections[word];
            while (pending != 0L) {
                int index = (word << 6) | Long.numberOfTrailingZeros(pending);
                pending &= pending - 1L;
                markSection(sectionMinX[index], sectionMinY[index], sectionMinZ[index],
                        sectionMaxX[index], sectionMaxY[index], sectionMaxZ[index]);
            }
        }
    }

    WorldLight moveTo(int x, int y, int z) {
        this.cellX = x;
        this.cellY = y;
        this.cellZ = z;
        this.cellChunk = chunkAt(x, z);
        this.cellBytes = null;
        if (this.cellChunk != null && y >= 0 && y < WORLD_HEIGHT && this.cellChunk.blocklightMap != null) {
            this.cellBytes = this.cellChunk.blocklightMap.data;
        }
        this.cellIndex = cellIndexOf(x, y, z);
        this.cellSlot = this.cellIndex >> 1;
        return this;
    }

    int level() {
        if (this.cellBytes == null) {
            return -1;
        }
        byte value = this.cellBytes[this.cellSlot];
        return (this.cellIndex & 1) == 0 ? value & 15 : (value >>> 4) & 15;
    }

    void set(int value) {
        if (this.cellBytes == null) {
            return;
        }
        int slot = this.cellSlot;
        byte before = this.cellBytes[slot];
        byte after = (byte) ((this.cellIndex & 1) == 0 ? before & 240 | value & 15
                : before & 15 | (value & 15) << 4);
        if (after != before) {
            this.cellBytes[slot] = after;
            this.cellChunk.setChunkModified();
            markDirty(this.cellX, this.cellY, this.cellZ);
        }
    }

    private void markDirty(int x, int y, int z) {
        int sectionX = (x >> 4) - baseSectionX;
        int sectionY = (y >> 4) - baseSectionY;
        int sectionZ = (z >> 4) - baseSectionZ;
        if (sectionX < -1 || sectionX > LAST_SECTION || sectionY < -1 || sectionY > LAST_SECTION
                || sectionZ < -1 || sectionZ > LAST_SECTION) {
            markWholeSection(x, y, z);
            return;
        }
        int lowX = borderLow(x);
        int lowY = borderLow(y);
        int lowZ = borderLow(z);
        int highX = borderHigh(x);
        int highY = borderHigh(y);
        int highZ = borderHigh(z);
        int index = sectionIndex(sectionX, sectionY, sectionZ);
        int word = dirtyWord(index);
        long bit = dirtyBit(index);
        if ((dirtySections[word] & bit) == 0L) {
            dirtySections[word] |= bit;
            sectionMinX[index] = lowX;
            sectionMaxX[index] = highX;
            sectionMinY[index] = lowY;
            sectionMaxY[index] = highY;
            sectionMinZ[index] = lowZ;
            sectionMaxZ[index] = highZ;
            return;
        }
        sectionMinX[index] = Math.min(sectionMinX[index], lowX);
        sectionMaxX[index] = Math.max(sectionMaxX[index], highX);
        sectionMinY[index] = Math.min(sectionMinY[index], lowY);
        sectionMaxY[index] = Math.max(sectionMaxY[index], highY);
        sectionMinZ[index] = Math.min(sectionMinZ[index], lowZ);
        sectionMaxZ[index] = Math.max(sectionMaxZ[index], highZ);
    }

    private void markWholeSection(int x, int y, int z) {
        int minX = x & ~15;
        int minY = y & ~15;
        int minZ = z & ~15;
        markSection(minX, minY, minZ, minX + 15, minY + 15, minZ + 15);
    }

    private boolean markSection(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (!MarkedSections.once(MarkedSections.key(minX, minY, minZ))) {
            return false;
        }
        world.markBlocksDirty(minX, minY, minZ, maxX, maxY, maxZ);
        return true;
    }

    static int borderLow(int coordinate) {
        return (coordinate & 15) == 0 ? coordinate - 1 : coordinate;
    }

    static int borderHigh(int coordinate) {
        return (coordinate & 15) == 15 ? coordinate + 1 : coordinate;
    }

    static int sectionIndex(int sectionX, int sectionY, int sectionZ) {
        return (sectionX + 1) * (LAST_SECTION + 2) * (LAST_SECTION + 2)
                + (sectionY + 1) * (LAST_SECTION + 2) + (sectionZ + 1);
    }

    static int dirtyWord(int index) {
        return index >> 6;
    }

    static long dirtyBit(int index) {
        return 1L << (index & 63);
    }

    int decreaseEffect() {
        int id = blockId(this.cellChunk, this.cellX, this.cellY, this.cellZ);
        return FadeOverrides.effect(this.cellX, this.cellY, this.cellZ,
                Block.lightValue[id], lightOpacity(id));
    }

    private static int blockId(Chunk chunk, int x, int y, int z) {
        if (chunk == null || y < 0 || y >= WORLD_HEIGHT) {
            return 0;
        }
        return chunk.blocks[cellIndexOf(x, y, z)] & 255;
    }

    private static int cellIndexOf(int x, int y, int z) {
        return (x & 15) << 11 | (z & 15) << 7 | y;
    }

    static int lightOpacity(int id) {
        return OPACITY[id & 255];
    }

    private Chunk chunkAt(int x, int z) {
        int cx = x >> 4;
        int cz = z >> 4;
        if (lastSet && lastChunkX == cx && lastChunkZ == cz) {
            return lastChunk;
        }
        Chunk chunk = chunkAtSlot(cx, cz);
        lastSet = true;
        lastChunkX = cx;
        lastChunkZ = cz;
        lastChunk = chunk;
        return chunk;
    }

    static boolean isUsableChunk(Chunk chunk) {
        return chunk != null && !chunk.func_21167_h() && chunk.blocks != null && chunk.blocklightMap != null;
    }

    private Chunk chunkAtSlot(int cx, int cz) {
        int slot = chunkSlot(cx, cz);
        if (cached[slot] && chunkX[slot] == cx && chunkZ[slot] == cz) {
            return chunks[slot];
        }
        Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
        if (chunk != null && !isUsableChunk(chunk)) {
            chunk = null;
        }
        cached[slot] = true;
        chunkX[slot] = cx;
        chunkZ[slot] = cz;
        chunks[slot] = chunk;
        return chunk;
    }

    private static int chunkSlot(int chunkX, int chunkZ) {
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
        key *= 0x9E3779B97F4A7C15L;
        key ^= key >>> 29;
        return (int) key & (CACHE_SLOTS - 1);
    }
}
