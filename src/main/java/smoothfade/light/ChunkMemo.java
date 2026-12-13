package smoothfade.light;

import net.minecraft.src.Chunk;
import net.minecraft.src.IChunkProvider;

public final class ChunkMemo {

    private static int generation;

    private static boolean active;

    private int chunkStamp = -1;

    private int chunkX;

    private int chunkZ;

    private Chunk chunk;

    private int existsStamp = -1;

    private int existsX;

    private int existsZ;

    private boolean exists;

    public static void begin() {
        ++generation;
        active = true;
    }

    public static void end() {
        active = false;
    }

    public boolean cached(int cx, int cz) {
        return active && this.chunkStamp == generation && cx == this.chunkX && cz == this.chunkZ;
    }

    public Chunk chunk() {
        return this.chunk;
    }

    public Chunk store(int cx, int cz, Chunk found) {
        if (!active) {
            return found;
        }
        this.chunkStamp = generation;
        this.chunkX = cx;
        this.chunkZ = cz;
        this.chunk = found;
        return found;
    }

    public boolean exists(IChunkProvider provider, int cx, int cz) {
        if (!active) {
            return provider.chunkExists(cx, cz);
        }
        if (this.existsStamp == generation && cx == this.existsX && cz == this.existsZ) {
            return this.exists;
        }
        boolean found = provider.chunkExists(cx, cz);
        this.existsStamp = generation;
        this.existsX = cx;
        this.existsZ = cz;
        this.exists = found;
        return found;
    }
}
