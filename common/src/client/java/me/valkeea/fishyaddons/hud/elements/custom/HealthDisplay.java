package me.valkeea.fishyaddons.hud.elements.custom;

import java.awt.Rectangle;
import java.util.List;

import me.valkeea.fishyaddons.hud.core.HudDrawer;
import me.valkeea.fishyaddons.hud.core.HudElement;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.hud.core.HudUtils;
import me.valkeea.fishyaddons.tracker.profit.ValuableMobs;
import me.valkeea.fishyaddons.tracker.profit.ValuableMobs.ValuableMobInfo;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.config.impl.HudConfig;
import me.valkeea.fishyaddons.vconfig.ui.render.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public class HealthDisplay implements HudElement {
    private boolean editingMode = false;
    private static final BooleanKey key = BooleanKey.HUD_MOB_HEALTH;
    private HudElementState cachedState = null;

    @Override
    public void render(GuiGraphicsExtractor context, Minecraft mc, int mouseX, int mouseY) {
        if (!editingMode && !ValuableMobs.displayOn()) return;

        var state = getCachedState();
        int hudX = state.x();
        int hudY = state.y();
        int size = state.size();
        boolean showBg = state.bg();
        float scale = size / 12.0F;

        List<ValuableMobInfo> valuableMobs = ValuableMobs.getValuableMobs();
        if (!editingMode && valuableMobs.isEmpty()) return;

        int mobCount = editingMode ? 2 : valuableMobs.size();
        if (mobCount == 0) return;

        int lineHeight = (int)(size * 1.2f);
        int healthBarHeight = (int)(3 * scale);
        int mobSpacing = (int)(2 * scale);
        int entryHeight = lineHeight + healthBarHeight + mobSpacing;
        
        int maxWidth = getMaxDisplayWidth(mc, valuableMobs, editingMode, scale);
        int totalHeight = mobCount * entryHeight - mobSpacing;

        if (showBg) {
            drawBackground(context, hudX, hudY, maxWidth, totalHeight);
        }

        context.pose().pushMatrix();
        context.pose().translate(hudX, hudY);
        context.pose().scale(scale, scale);

        int currentY = 0;

        if (editingMode) {
            renderMobEntry(context, mc, Component.literal("§dLord Jawbus"), "1.25M", "2M", 62, currentY, state);
            currentY += entryHeight / scale;
            renderMobEntry(context, mc, Component.literal("§dThunder"), "800K", "1.5M", 53, currentY, state);
        } else {

            for (var mobInfo : valuableMobs) {

                renderMobEntry(
                    context, mc,
                    mobInfo.getDisplayName(),
                    mobInfo.getHealth(),
                    mobInfo.getMaxHealth(),
                    mobInfo.getHealthPercent(),
                    currentY, state
                );

                currentY += entryHeight / scale;
            }
        }

        context.pose().popMatrix();
    }

    @SuppressWarnings("squid:S107")    
    private void renderMobEntry(GuiGraphicsExtractor context, Minecraft mc, Component mobName, 
                               String currentHealth, String maxHealth, int healthPercent, int yOffset, HudElementState state) {

        if (maxHealth == null || maxHealth.isEmpty() || currentHealth == null || currentHealth.isEmpty()) return;

        int size = state.size();
        int color = state.color();

        String healthFormat = getHealthFormatCode(healthPercent);
        String health = healthFormat + String.format("%s/%s§c❤", currentHealth, maxHealth);

        var healthDisplay = Component.literal(health);
        int healthWidth = mc.font.width(healthDisplay);
        int nameWidth = mc.font.width(mobName);
        int textX = nameWidth + 10;
        var drawer = new HudDrawer(mc, context, state);

        drawer.drawText(mobName, 0, yOffset, color);
        drawer.drawText(healthDisplay, textX, yOffset, color);

        int barY = yOffset + size + 2;
        int barWidth = Math.max(nameWidth + healthWidth + 10, 120);
        int height = 3;

        drawHealthBar(context, 0, barY, barWidth, height, healthPercent);
    }

    private void drawHealthBar(GuiGraphicsExtractor context, int x, int y, int width, int height, int healthPercent) {

        context.fill(x, y, x + width, y + height, 0x80000000);
        RenderUtils.border(context, x, y, width, height + 1, 0xFF000000);

        if (healthPercent > 0) {
            int healthWidth = width * healthPercent / 100;
            int healthColor;

            if (healthPercent > 60) {
                healthColor = getHudColor();
            } else if (healthPercent > 15) {
                healthColor = 0xFFFFFF00;
            } else {
                healthColor = 0xFFFF0000;
            }

            context.fill(x, y, x + healthWidth, y + height, healthColor);
        }
    }

    private void drawBackground(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        context.fill(x - 2, y - 2, x + width + 2, y + height + 2, 0x80000000);
    }

    private int getMaxDisplayWidth(Minecraft mc, List<ValuableMobInfo> mobs, 
                                  boolean editingMode, float scale) {
        int maxWidth = (int)(120 * scale);
        
        if (editingMode) {
            int exampleWidth1 = mc.font.width("Lord Jawbus 1.25M/2M❤");
            int exampleWidth2 = mc.font.width("Thunder 800K/1.5M❤");
            maxWidth = Math.max(maxWidth, (int)(Math.max(exampleWidth1, exampleWidth2) * scale));

        } else {

            for (var mob : mobs) {
                String health = !mob.getHealth().isEmpty() && !mob.getMaxHealth().isEmpty() ? 
                    String.format("%s/%s❤", mob.getHealth(), mob.getMaxHealth()) : "Unknown";
                String fullText = mob.getName() + " " + health;
                int textWidth = mc.font.width(fullText);
                maxWidth = Math.max(maxWidth, (int)(textWidth * scale));
            }
        }
        
        return maxWidth + (int)(4 * scale);
    }

    private String getHealthFormatCode(int healthPercent) {
        if (healthPercent > 60) {
            return "§a";
        } else if (healthPercent > 15) {
            return "§e";
        } else {
            return "§c";
        }
    }

    @Override
    public Rectangle getBounds(Minecraft mc) {
        int hudX = getHudX();
        int hudY = getHudY();
        int size = getHudSize();
        float scale = size / 12.0F;
        
        List<ValuableMobInfo> valuableMobs = ValuableMobs.getValuableMobs() == null ? 
            List.of() : ValuableMobs.getValuableMobs();
        int mobCount = editingMode ? 2 : valuableMobs.size();
        if (mobCount == 0) mobCount = 1;
        
        int lineHeight = (int)(size * 1.2f);
        int healthBarHeight = (int)(3 * scale);
        int mobSpacing = (int)(2 * scale);
        int entryHeight = lineHeight + healthBarHeight + mobSpacing;
        
        int width = getMaxDisplayWidth(mc, valuableMobs, editingMode, scale);
        int height = mobCount * entryHeight - mobSpacing;
        
        return new Rectangle(hudX, hudY, width, height);
    }   
    
    @Override
    public HudElementState getCachedState() {
        if (cachedState == null) {
            cachedState = new HudElementState(
                getHudX(),
                getHudY(),
                getHudSize(),
                getHudColor(),
                getHudOutline(),
                getHudBg()
            );
        }
        return cachedState;
    }

    @Override
    public void invalidateCache() {
        cachedState = null;
    }

    @Override
    public void resetAll() {
        setHudPosition(5, 5);
        setHudSize(12);
        setHudColor(0xFF6FFF98);
        setHudOutline(false);
        setHudBg(true);
        invalidateCache();
    }

    @Override public int getHudX() { return HudConfig.getHudX(key.getString(), 5); }
    @Override public int getHudY() { return HudConfig.getHudY(key.getString(), 5); }
    @Override public void setHudPosition(int x, int y) { HudConfig.setHudX(key.getString(), x); HudConfig.setHudY(key.getString(), y); }
    @Override public int getHudSize() { return HudConfig.getHudSize(key.getString(), 12); }
    @Override public void setHudSize(int size) { HudConfig.setHudSize(key.getString(), size); }
    @Override public int getHudColor() { return HudConfig.getHudColor(key.getString(), 0xFF6FFF98); }
    @Override public void setHudColor(int color) { HudConfig.setHudColor(key.getString(), color); }
    @Override public boolean getHudOutline() { return HudConfig.getHudOutline(key.getString(), false); }
    @Override public void setHudOutline(boolean outline) { HudConfig.setHudOutline(key.getString(), outline); }   
    @Override public boolean getHudBg() { return HudConfig.getHudBg(key.getString(), true); }
    @Override public void setHudBg(boolean bg) { HudConfig.setHudBg(key.getString(), bg); }
    @Override public void setEditingMode(boolean editing) { this.editingMode = editing; }
    @Override public BooleanKey getKey() { return key; }
    @Override public String getDisplayName() { return HudUtils.toDisplayName(key); }
}
