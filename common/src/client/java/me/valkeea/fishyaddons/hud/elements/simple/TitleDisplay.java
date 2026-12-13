package me.valkeea.fishyaddons.hud.elements.simple;

import me.valkeea.fishyaddons.hud.base.SimpleTextElement;
import me.valkeea.fishyaddons.hud.core.ElementRegistry;
import me.valkeea.fishyaddons.tool.FishyMode;
import me.valkeea.fishyaddons.util.text.Enhancer;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import net.minecraft.network.chat.Component;

public class TitleDisplay extends SimpleTextElement {
    private static TitleDisplay display;
    private final long DURATION = 2500L;    
    private String title;
    private int titlecolor;
    private long alertStartMs = 0L;

    public TitleDisplay() {
        int theme = FishyMode.getThemeColor();
        super(
            BooleanKey.HUD_CHAT_ALERTS,
            "Alert Title",
            300, 120,
            40,
            theme,
            false,
            false
        );
        this.titlecolor = theme;
    }

    @VCListener(BooleanKey.HUD_CHAT_ALERTS)
    public static void register(boolean v) {
        if (v && display == null) {
            display = new TitleDisplay();
            ElementRegistry.register(display);
        } else if (!v && display != null) {
            ElementRegistry.unregister(display);
            display = null;
        }
    }    

    public static void setTitle(String t, int color) {
        if (display != null) {
            display.title = t;
            display.titlecolor = color;
            display.alertStartMs = System.currentTimeMillis();
        }
    }

    @Override
    public int getTextAlignment() {
        return 1;
    }    

    @Override
    protected boolean shouldRender() {
        return title != null && !title.isEmpty()
            && (System.currentTimeMillis() - alertStartMs < DURATION);
    }

    @Override
    protected int getTextColor() {
        return title != null && !title.isBlank() ? titlecolor : super.getTextColor();
    }

    @Override
    protected Component getText() {
        return title == null || title.isBlank()
            ? Component.empty() : Enhancer.parseFormattedText(title);
    }
}
