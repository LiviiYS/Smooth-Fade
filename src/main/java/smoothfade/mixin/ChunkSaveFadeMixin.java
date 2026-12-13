package smoothfade.mixin;

import net.minecraft.src.Chunk;
import net.minecraft.src.ChunkLoader;
import net.minecraft.src.NBTTagCompound;
import net.minecraft.src.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import smoothfade.light.LightFade;

@Mixin(ChunkLoader.class)
public class ChunkSaveFadeMixin {

    @Inject(method = "storeChunkInCompound", at = @At("HEAD"), require = 1)
    private static void smoothfade$settleBeforeWrite(Chunk chunk, World world,
            NBTTagCompound tag, CallbackInfo ci) {
        LightFade.settleChunk(world, chunk.xPosition << 4, chunk.zPosition << 4);
    }
}
