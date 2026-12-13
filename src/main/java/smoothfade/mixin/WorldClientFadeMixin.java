package smoothfade.mixin;

import net.minecraft.src.World;
import net.minecraft.src.WorldClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import smoothfade.light.LightFade;

@Mixin(WorldClient.class)
public class WorldClientFadeMixin {

    @Inject(method = "tick", at = @At("TAIL"), require = 1)
    private void smoothfade$tick(CallbackInfo ci) {
        LightFade.tick((World) (Object) this);
    }
}
