package me.valkeea.fishyaddons.hud.base;

import java.awt.Rectangle;

import me.valkeea.fishyaddons.hud.core.HudDrawer;
import me.valkeea.fishyaddons.hud.core.HudElement;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.hud.core.HudUtils;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class ReferenceElement implements HudElement {
    private final BooleanKey key;
    private HudElementState state;

    public ReferenceElement(BooleanKey key) {
        this.key = key;
    }

    @Override
    public BooleanKey getKey() {
        return key;
    }

    @Override
    public void render(GuiGraphicsExtractor gge, Minecraft mc, int mX, int mY) {
        var state = getCachedState();
        gge.pose().pushMatrix();
        gge.pose().translate(state.x(), state.y());
        float scale = getHudSize() / 12f;
        gge.pose().scale(scale, scale);

        var drawer = new HudDrawer(mc, gge, state);
        drawer.drawText(Component.literal(getDisplayName()), 0, 0, getHudColor());

        gge.pose().popMatrix();
    }

    @Override
    public Rectangle getBounds(Minecraft mc) {
        return new Rectangle(getHudX(), getHudY(), mc.font.width(getDisplayName()), mc.font.lineHeight);
    }

    @Override
    public final void setHudPosition(int x, int y) {
        state = new HudElementState(x, y, getHudSize(), getHudColor(), getHudOutline(), getHudBg());
    }    

    @Override
    public HudElementState getCachedState() {
        if (state == null) state = new HudElementState(5, 5, 12, 0xFF808080, false, false);
        return state;
    }

    @Override
    public boolean isConfigurable() {
        return true;
    }

    @Override
    public boolean hasCosmetics() {
        return false;
    }

    @Override public int getHudX() { return getCachedState().x(); }
    @Override public int getHudY() { return getCachedState().y(); }
    @Override public int getHudSize() { return getCachedState().size(); }
    @Override public void setHudSize(int size) { /* no-op */ }
    @Override public int getHudColor() { return 0xFF808080; }
    @Override public void setHudColor(int color) { /* no-op */ }
    @Override public boolean getHudOutline() { return false; }
    @Override public void setHudOutline(boolean outline) { /* no-op */ }
    @Override public boolean getHudBg() { return false; }
    @Override public void setHudBg(boolean bg) { /* no-op */ }
    @Override public void setEditingMode(boolean editing) {/* no-op */}
    @Override public void invalidateCache() { /* no-op */ }     
    @Override public String getDisplayName() { return HudUtils.toDisplayName(getKey()); }    
}
