package me.valkeea.fishyaddons.hud.elements.segmented;

import me.valkeea.fishyaddons.feature.skyblock.timer.StarCult;
import me.valkeea.fishyaddons.hud.base.SegmentedTextElement;
import me.valkeea.fishyaddons.hud.core.HudUtils;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import net.minecraft.network.chat.Component;

public final class CultDisplay extends SegmentedTextElement {

    public CultDisplay() {
        super(
            BooleanKey.CULT_TIMER, "Star Cult Timer",
            5, 5, 12,
            0xFF8000AD, true, false
        );
    }

    @Override
    public boolean shouldRender() {
        return StarCult.getTimeIfActive() > 0L;
    }

    @Override
    public Pair[] getContent() {
        return new Pair[] {
            new Pair(
                Component.literal("Cult Timer: "), 
                Component.literal(HudUtils.formatTime(StarCult.getTimeIfActive())),
                getCachedState().color, 0xFFFFFFFF)
        };
    }
}
