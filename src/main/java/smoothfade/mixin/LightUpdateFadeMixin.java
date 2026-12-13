package smoothfade.mixin;

import net.minecraft.src.EnumSkyBlock;
import net.minecraft.src.MetadataChunkBlock;
import net.minecraft.src.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import smoothfade.light.LightDedupeStore;
import smoothfade.light.LightFade;

@Mixin(MetadataChunkBlock.class)
public class LightUpdateFadeMixin {

    @Shadow
    public EnumSkyBlock field_1299_a;

    @Inject(method = "func_4127_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void smoothfade$skipCoveredBlockLight(World world, CallbackInfo ci) {
        if (this.field_1299_a == EnumSkyBlock.Block
                && LightFade.contains(world, (MetadataChunkBlock) (Object) this)) {
            LightDedupeStore.forget(world, (MetadataChunkBlock) (Object) this);
            ci.cancel();
        }
    }

    @Inject(method = "func_4127_a", at = @At("RETURN"), require = 1)
    private void smoothfade$reapplyFadedBlockLight(World world, CallbackInfo ci) {
        if (this.field_1299_a == EnumSkyBlock.Block) {
            LightFade.refreshTouched(world, (MetadataChunkBlock) (Object) this);
        }
        LightDedupeStore.forget(world, (MetadataChunkBlock) (Object) this);
    }
}
