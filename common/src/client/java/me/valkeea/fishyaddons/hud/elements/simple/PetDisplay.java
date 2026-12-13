package me.valkeea.fishyaddons.hud.elements.simple;

import me.valkeea.fishyaddons.feature.skyblock.PetInfo;
import me.valkeea.fishyaddons.hud.base.SimpleHudElement;
import me.valkeea.fishyaddons.hud.core.ElementRegistry;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import net.minecraft.network.chat.Component;

public class PetDisplay extends SimpleHudElement {
    private static PetDisplay display;
    
    public PetDisplay() {
        super(
            BooleanKey.HUD_PET_DISPLAY,
            25, 5,
            12,
            0xFFFFFFFF,
            true,
            false
        );
    }

    @VCListener(BooleanKey.HUD_PET_DISPLAY)
    public static void register(boolean v) {
        if (v && display == null) {
            display = new PetDisplay();
            ElementRegistry.register(display);
        } else if (!v && display != null) {
            ElementRegistry.unregister(display);
            display = null;
        }
    }     

    @Override
    protected boolean shouldRender() {
        return getText() != null && !getText().getString().isEmpty();
    }

    @Override
    protected Component getText() {
        return PetInfo.getPet();
    }
}
