package smoothfade.mixin;

import java.util.List;

import net.minecraft.src.GuiButton;
import net.minecraft.src.GuiScreen;
import net.minecraft.src.GuiSmallButton;
import net.minecraft.src.GuiVideoSettings;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import smoothfade.light.FadeSetting;
import smoothfade.light.FadeSpeedSlider;
import smoothfade.light.LightFade;

@Mixin(GuiVideoSettings.class)
public class GuiVideoSettingsFadeMixin {

    @Unique
    private GuiButton toggleButton;

    @Inject(method = "initGui", at = @At("RETURN"), require = 1)
    private void smoothfade$addControls(CallbackInfo ci) {
        GuiScreen screen = (GuiScreen) (Object) this;
        toggleButton = new GuiSmallButton(201, screen.width / 2 - 155, screen.height / 6 + 96,
                150, 20, smoothfade$toggleLabel());
        FadeSpeedSlider speedSlider = new FadeSpeedSlider(202, screen.width / 2 + 5,
                screen.height / 6 + 96, 150);
        List controlList = ((GuiScreenAccessFadeMixin) (Object) this).smoothfade$controlList();
        controlList.add(toggleButton);
        controlList.add(speedSlider);
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true, require = 1)
    private void smoothfade$press(GuiButton button, CallbackInfo ci) {
        if (button != toggleButton && !(button instanceof FadeSpeedSlider)) {
            return;
        }
        if (button == toggleButton) {
            if (!FadeSetting.toggle()) {
                LightFade.disable();
            }
            button.displayString = smoothfade$toggleLabel();
        }
        ci.cancel();
    }

    private static String smoothfade$toggleLabel() {
        return "Smooth Fade: " + (FadeSetting.enabled() ? "ON" : "OFF");
    }
}
