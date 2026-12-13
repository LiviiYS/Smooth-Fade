package smoothfade.mixin;

import net.minecraft.src.Chunk;
import net.minecraft.src.IChunkProvider;
import net.minecraft.src.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import smoothfade.light.ChunkMemo;

@Mixin(World.class)
public class WorldChunkMemoFadeMixin {

    @Shadow
    protected IChunkProvider chunkProvider;

    @Unique
    private final ChunkMemo smoothfade$memo = new ChunkMemo();

    @Inject(method = "getChunkFromChunkCoords", at = @At("HEAD"), cancellable = true, require = 1)
    private void smoothfade$chunk(int cx, int cz, CallbackInfoReturnable<Chunk> info) {
        ChunkMemo memo = this.smoothfade$memo;
        if (memo.cached(cx, cz)) {
            info.setReturnValue(memo.chunk());
            return;
        }
        info.setReturnValue(memo.store(cx, cz, this.chunkProvider.provideChunk(cx, cz)));
    }

    @Inject(method = "chunkExists", at = @At("HEAD"), cancellable = true, require = 1)
    private void smoothfade$chunkExists(int cx, int cz, CallbackInfoReturnable<Boolean> info) {
        info.setReturnValue(this.smoothfade$memo.exists(this.chunkProvider, cx, cz));
    }
}
