package me.valkeea.fishyaddons.hud.elements.custom;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import me.valkeea.fishyaddons.hud.base.BaseHudElement;
import me.valkeea.fishyaddons.hud.base.ContainerElement;
import me.valkeea.fishyaddons.hud.core.ElementRegistry;
import me.valkeea.fishyaddons.hud.core.HudDrawer;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.tracker.profit.ContainerData;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class SackDisplay extends BaseHudElement implements ContainerElement {
    private static SackDisplay display;
    private final int GAP = 2;
    private Map<Component, Component> data = new LinkedHashMap<>();
    private int lastHash;
    private Component totalLine;
    private int w;
    private int h;

    private SackDisplay() {
        super(
            BooleanKey.HUD_SACK_DISPLAY,
            100, 30, 12, 0xFF7DFFA6,
            false, false
        );  
    }

    @VCListener(BooleanKey.HUD_SACK_DISPLAY)
    public static void register(boolean v) {
        if (v && display == null) {
            display = new SackDisplay();
            ElementRegistry.register(display);
        } else if (!v && display != null) {
            ElementRegistry.unregister(display);
            display = null;
        }
    }

    @Override
    public boolean shouldRender() {
        return ContainerData.hasSackData();
    }

    @Override
    public boolean isHovered(double mX, double mY) {
        return ContainerData.hasSackData();
    }

    @Override
    public int calculateContentWidth(Minecraft mc) {
        return w == 0 ? mc.font.width(getDisplayName()) : w;
    }

    @Override
    public int calculateContentHeight(Minecraft mc) {
        return h == 0 ? mc.font.lineHeight : h;
    }

    @Override
    public boolean renderContent(HudDrawer drawer, Minecraft mc, HudElementState state) {
        if (!updateContent(mc)) return isEditingMode();

        int y = 0;
        for (var e : data.entrySet()) {
            drawer.drawText(e.getKey(), 0, y, 0xFFFFFFFF);
            drawer.drawText(e.getValue(), w + 4, y, 0xFF00FF00);
            y += mc.font.lineHeight + GAP;
        }

        drawer.drawText(totalLine,0, y, state.color());
        return false; // No post-render actions required
    }

    @Override
    public void renderEditingMode(HudDrawer drawer, Minecraft mc, HudElementState state) {
        drawer.drawText(Component.literal(this.getDisplayName()), state.x(), state.y(), state.color());
    }

    private boolean updateContent(Minecraft mc) {
        int newHash = ContainerData.getHash();
        if (newHash != lastHash) {

            data.clear();            
            if (newHash == 0) return false;

            var sack = ContainerData.getSackEntries().object2IntEntrySet();
            if (sack.isEmpty()) return false;
            Map<Double, Component> priceMap = new TreeMap<>(Collections.reverseOrder()); // Price descending

            for (var e : sack) {
                var key = e.getKey(); var n = e.getIntValue();
                var price = ProfitUtil.getPrice(key.id());
                if (price <= 2) continue;
                priceMap.put(price * n, Component.literal(" §8x" + n + " §r" + key.styled().getString())
                    .setStyle(key.styled().getStyle()));
            }

            var total = priceMap.keySet().stream().mapToDouble(Double::doubleValue).sum();
            totalLine = Component.literal("Total: §6" + ProfitUtil.formatShort(total));

            priceMap.forEach((price, line) -> 
                data.put(line, Component.literal("§6" + ProfitUtil.formatShort(price)))
            );
            
            w = data.entrySet().stream()
            .mapToInt(e -> mc.font.width(e.getKey().getString()))
            .max().orElse(0);
            h = data.size() * (mc.font.lineHeight + GAP);
            lastHash = newHash;
        }

        return newHash != 0;
    }
}
