package smoothfade.mixin;

import java.util.List;

import net.minecraft.src.MetadataChunkBlock;
import net.minecraft.src.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import smoothfade.light.FadeSetting;
import smoothfade.light.LightDedupeStore;

@Mixin(World.class)
public class WorldLightDedupeFadeMixin {

    @Unique
    private boolean smoothfade$dedupeAdd;

    @Inject(method = "scheduleLightingUpdate_do", at = @At("HEAD"), require = 1)
    private void smoothfade$flagMode(net.minecraft.src.EnumSkyBlock type, int x1, int y1,
            int z1, int x2, int y2, int z2, boolean dedupe, CallbackInfo info) {
        this.smoothfade$dedupeAdd = dedupe;
    }

    @Redirect(method = "scheduleLightingUpdate_do",
            at = @At(value = "INVOKE",
                    target = "Ljava/util/List;add(Ljava/lang/Object;)Z",
                    remap = false),
            require = 1)
    private boolean smoothfade$addPending(List list, Object value) {
        if (!FadeSetting.enabled() || !this.smoothfade$dedupeAdd) {
            return list.add(value);
        }
        MetadataChunkBlock block = (MetadataChunkBlock) value;
        int kind = block.field_1299_a.ordinal();
        boolean accepted = LightDedupeStore.tryRecord((World) (Object) this, kind,
                block.field_1298_b, block.field_1304_c, block.field_1303_d,
                block.field_1302_e, block.field_1301_f, block.field_1300_g);
        return accepted && list.add(value);
    }
}
