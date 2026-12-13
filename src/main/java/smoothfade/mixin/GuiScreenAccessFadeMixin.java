package smoothfade.mixin;

import java.util.List;

import net.minecraft.src.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiScreen.class)
public interface GuiScreenAccessFadeMixin {

    @Accessor("controlList")
    List smoothfade$controlList();
}
