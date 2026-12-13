package smoothfade.mixin;

import net.minecraft.src.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import smoothfade.light.LightFade;

@Mixin(Chunk.class)
public class ChunkFadeMixin {

    @Inject(method = "setBlockIDWithMetadata", at = @At("HEAD"), require = 1)
    private void smoothfade$captureWithMetadata(int x, int y, int z, int id,
            int metadata, CallbackInfoReturnable<Boolean> cir) {
        smoothfade$capture(x, y, z, id);
    }

    @Inject(method = "setBlockID", at = @At("HEAD"), require = 1)
    private void smoothfade$captureId(int x, int y, int z, int id,
            CallbackInfoReturnable<Boolean> cir) {
        smoothfade$capture(x, y, z, id);
    }

    private void smoothfade$capture(int x, int y, int z, int id) {
        Chunk chunk = (Chunk) (Object) this;
        if (chunk.worldObj == null) {
            return;
        }
        LightFade.onBlockChange(chunk.worldObj, chunk.xPosition * 16 + x, y,
                chunk.zPosition * 16 + z, chunk.getBlockID(x, y, z), id);
    }
}
