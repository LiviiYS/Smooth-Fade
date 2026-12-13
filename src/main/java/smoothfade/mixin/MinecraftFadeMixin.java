package smoothfade.mixin;

import java.io.File;

import net.minecraft.client.Minecraft;
import net.minecraft.src.EntityPlayerSP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import smoothfade.light.FadeSetting;
import smoothfade.light.LightFade;

@Mixin(Minecraft.class)
public class MinecraftFadeMixin {

    @Shadow
    private File mcDataDir;

    @Shadow
    public EntityPlayerSP thePlayer;

    @Inject(method = "runTick", at = @At("HEAD"), require = 1)
    private void smoothfade$camera(CallbackInfo ci) {
        if (thePlayer != null) {
            LightFade.camera(thePlayer.posX, thePlayer.posY, thePlayer.posZ);
        }
    }

    @Inject(method = "startGame", at = @At("RETURN"), require = 1)
    private void smoothfade$loadSetting(CallbackInfo ci) {
        if (mcDataDir != null) {
            FadeSetting.loadSettings(mcDataDir);
        }
    }
}
