package smoothfade.light;

import net.minecraft.src.MetadataChunkBlock;
import net.minecraft.src.World;

public final class LightDedupeStore {

    private static World currentWorld;

    private static LightDedupe table;

    private LightDedupeStore() {
    }

    public static boolean tryRecord(World world, int kind, int x1, int y1, int z1, int x2, int y2, int z2) {
        if (!fits(x1, y1, z1, x2, y2, z2)) {
            return true;
        }
        LightDedupe current = forWorld(world);
        if (!current.record(kind, x1, y1, z1, x2, y2, z2)) {
            return false;
        }
        if (current.recordCells(kind, x1, y1, z1, x2, y2, z2)) {
            return true;
        }
        current.forget(kind, x1, y1, z1, x2, y2, z2);
        return false;
    }

    public static void forget(World world, MetadataChunkBlock block) {
        int kind = block.field_1299_a.ordinal();
        if (!fits(block.field_1298_b, block.field_1304_c, block.field_1303_d,
                block.field_1302_e, block.field_1301_f, block.field_1300_g)) {
            return;
        }
        LightDedupe current = forWorld(world);
        current.forget(kind, block.field_1298_b, block.field_1304_c,
                block.field_1303_d, block.field_1302_e, block.field_1301_f, block.field_1300_g);
        current.forgetCells(kind, block.field_1298_b, block.field_1304_c,
                block.field_1303_d, block.field_1302_e, block.field_1301_f, block.field_1300_g);
    }

    private static boolean fits(int x1, int y1, int z1, int x2, int y2, int z2) {
        return LightBudget.boxCells(x1, y1, z1, x2, y2, z2) <= LightDedupe.CAPACITY;
    }

    private static LightDedupe forWorld(World world) {
        if (table == null || world != currentWorld) {
            currentWorld = world;
            table = new LightDedupe();
        }
        return table;
    }
}
