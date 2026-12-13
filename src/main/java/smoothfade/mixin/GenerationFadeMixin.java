package smoothfade.mixin;

import net.minecraft.src.Chunk;
import net.minecraft.src.ChunkProvider;
import net.minecraft.src.IChunkProvider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import smoothfade.light.LightFade;

@Mixin(ChunkProvider.class)
public class GenerationFadeMixin {

    @Redirect(method = "prepareChunk", at = @At(value = "INVOKE", remap = false,
            target = "Lcl;b(II)Llm;"), require = 1)
    private Chunk smoothfade$generation(IChunkProvider generator, int x, int z) {
        LightFade.beginGeneration();
        try {
            return generator.provideChunk(x, z);
        } finally {
            LightFade.endGeneration();
        }
    }

    @Redirect(method = "populate", at = @At(value = "INVOKE", remap = false,
            target = "Lcl;a(Lcl;II)V"), require = 1)
    private void smoothfade$population(IChunkProvider generator, IChunkProvider source, int x, int z) {
        LightFade.beginGeneration();
        try {
            generator.populate(source, x, z);
        } finally {
            LightFade.endGeneration();
        }
    }
}
