package smoothfade.light;

import java.util.List;

import net.minecraft.src.EnumSkyBlock;
import net.minecraft.src.MetadataChunkBlock;
import net.minecraft.src.World;

public final class QueueDrain {

    private static final int INSPECT_LIMIT = 256;

    private QueueDrain() {
    }

    public static int drain(World world, List queue) {
        int depth = queue.size();
        int maxVisits = LightBudget.visitsFor(depth);
        int visited = 0;
        int blockVisited = 0;
        long start = System.nanoTime();
        ChunkMemo.begin();
        liftBlockUpdates(queue);
        while (!queue.isEmpty()) {
            if (stop(queue, visited, maxVisits, start, blockVisited)) {
                break;
            }
            MetadataChunkBlock update = (MetadataChunkBlock) queue.remove(queue.size() - 1);
            ++visited;
            if (update.field_1299_a == EnumSkyBlock.Block) {
                ++blockVisited;
            }
            update.func_4127_a(world);
        }
        ChunkMemo.end();
        long elapsed = System.nanoTime() - start;
        LightBudget.spend(elapsed);
        return visited;
    }

    private static void liftBlockUpdates(List queue) {
        int size = queue.size();
        if (size < 2) {
            return;
        }
        int lifted = 0;
        int inspected = 0;
        for (int index = size - 1; index >= 0 && lifted < LightBudget.SINGLE_VISITS
                && inspected < INSPECT_LIMIT; --index) {
            ++inspected;
            MetadataChunkBlock update = (MetadataChunkBlock) queue.get(index);
            if (update.field_1299_a != EnumSkyBlock.Block) {
                continue;
            }
            queue.remove(index);
            queue.add(update);
            ++lifted;
        }
    }

    private static boolean stop(List queue, int visited, int maxVisits, long start, int blockVisited) {
        if (!LightBudget.shouldStop(visited, maxVisits,
                System.nanoTime() - start + LightBudget.spent(), LightBudget.allowance())) {
            return false;
        }
        if (blockVisited >= LightBudget.BLOCK_VISITS) {
            return true;
        }
        int index = queue.size() - 1;
        if (index < 0) {
            return true;
        }
        MetadataChunkBlock next = (MetadataChunkBlock) queue.get(index);
        return next.field_1299_a != EnumSkyBlock.Block;
    }
}
