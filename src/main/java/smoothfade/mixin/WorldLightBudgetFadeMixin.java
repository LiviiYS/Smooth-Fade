package smoothfade.mixin;

import java.util.List;

import net.minecraft.src.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import smoothfade.light.LightBudget;
import smoothfade.light.QueueDrain;

@Mixin(World.class)
public class WorldLightBudgetFadeMixin {

    @Shadow
    private List lightingToUpdate;

    @Shadow
    private int lightingUpdatesCounter;

    @Inject(method = "updatingLighting", at = @At("HEAD"), cancellable = true, require = 1)
    private void smoothfade$budgetLight(CallbackInfoReturnable<Boolean> info) {
        if (this.lightingUpdatesCounter >= 50) {
            info.setReturnValue(false);
            return;
        }
        this.lightingUpdatesCounter++;
        try {
            QueueDrain.drain((World) (Object) this, this.lightingToUpdate);
        } finally {
            this.lightingUpdatesCounter--;
            LightBudget.startFrame();
        }
        info.setReturnValue(!this.lightingToUpdate.isEmpty());
    }
}
