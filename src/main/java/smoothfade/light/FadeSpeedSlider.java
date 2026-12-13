package smoothfade.light;

import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiButton;

import org.lwjgl.opengl.GL11;

public class FadeSpeedSlider extends GuiButton {

    private static final int HALVES_RANGE = FadeSetting.MAX_HALVES - FadeSetting.MIN_HALVES;

    private float sliderValue;

    private boolean dragging;

    public FadeSpeedSlider(int id, int x, int y, int width) {
        super(id, x, y, width, 20, label(FadeSetting.stepHalves()));
        this.sliderValue = (FadeSetting.stepHalves() - FadeSetting.MIN_HALVES) / (float) HALVES_RANGE;
    }

    @Override
    protected int getHoverState(boolean hovered) {
        return 0;
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, int mouseX, int mouseY) {
        if (!super.mousePressed(minecraft, mouseX, mouseY)) {
            return false;
        }
        dragging = true;
        slide(mouseX);
        return true;
    }

    @Override
    protected void mouseDragged(Minecraft minecraft, int mouseX, int mouseY) {
        if (dragging) {
            slide(mouseX);
        }
        if (enabled2) {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            int handle = xPosition + (int) (sliderValue * (width - 8));
            drawTexturedModalRect(handle, yPosition, 0, 66, 4, 20);
            drawTexturedModalRect(handle + 4, yPosition, 196, 66, 4, 20);
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        dragging = false;
        FadeSetting.saveSettings();
    }

    private void slide(int mouseX) {
        float value = (mouseX - (xPosition + 4)) / (float) (width - 8);
        sliderValue = Math.min(Math.max(value, 0.0F), 1.0F);
        int halves = FadeSetting.MIN_HALVES + Math.round(sliderValue * HALVES_RANGE);
        FadeSetting.setStepHalves(halves);
        displayString = label(halves);
    }

    private static String label(int halves) {
        return "Fade Step: " + FadeSetting.stepText(halves) + "/tick";
    }
}
