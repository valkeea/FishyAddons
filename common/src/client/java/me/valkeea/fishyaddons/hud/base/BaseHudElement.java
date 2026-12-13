package me.valkeea.fishyaddons.hud.base;

import java.awt.Rectangle;

import me.valkeea.fishyaddons.hud.core.HudDrawer;
import me.valkeea.fishyaddons.hud.core.HudElement;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.hud.core.HudUtils;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.config.impl.HudConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@VCModule
public abstract class BaseHudElement implements HudElement {
    private final BooleanKey key;
    private final int defaultX;
    private final int defaultY;
    private final int defaultSize;
    private final int defaultColor;
    private final boolean defaultOutline;
    private final boolean defaultBg;
    
    private boolean editingMode = false;
    private HudElementState cachedState = null;

    @SuppressWarnings("java:S107")
    protected BaseHudElement(BooleanKey key, int defaultX, int defaultY, int defaultSize, int defaultColor,
                           boolean defaultOutline, boolean defaultBg) {
        this.key = key;
        this.defaultX = defaultX;
        this.defaultY = defaultY;
        this.defaultSize = defaultSize;
        this.defaultColor = defaultColor;
        this.defaultOutline = defaultOutline;
        this.defaultBg = defaultBg;
    }

    @Override
    public final void render(GuiGraphicsExtractor gge, Minecraft mc, int mX, int mY) {
        if (!editingMode && !shouldRender()) return;

        var state = getCachedState();
        float scale = state.size() / 12.0F;

        if (state.bg()) drawBackGround(gge, mc, state);

        gge.pose().pushMatrix();
        gge.pose().translate(state.x(), state.y());
        gge.pose().scale(scale, scale);

        var drawer = new HudDrawer(mc, gge, state);
        var rendered = renderContent(drawer, mc, state);

        gge.pose().popMatrix();
        if (!rendered) return;

        postRender(gge, mc, state, mX, mY);
        
        if (editingMode) {
            renderEditingMode(drawer, mc, state);
        }
    }

    protected final boolean isMouseOver(double mX, double mY) {
        var bounds = getBounds(Minecraft.getInstance());
        return bounds.contains(mX, mY);

    }

    protected abstract boolean shouldRender();

    /** Render the main content of the HUD element. Exits post-render if the method returns false */
    protected abstract boolean renderContent(HudDrawer drawer, Minecraft mc, HudElementState state);
    protected abstract int calculateContentWidth(Minecraft mc);
    protected abstract int calculateContentHeight(Minecraft mc);

    /**
     * Draw background based on content size.
     * Default implementation draws a simple rectangle, can be overridden for custom backgrounds.
     */
    protected void drawBackGround(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state) {
        float scale = state.size() / 12.0F;
        int bgWidth = (int)(calculateContentWidth(mc) * scale);
        int bgHeight = (int)(calculateContentHeight(mc) * scale);
        HudUtils.drawBackground(gge, state.x(), state.y(), bgWidth, bgHeight);
    }    
    
    /**
     * Special rendering in editing mode
     */
    protected void renderEditingMode(HudDrawer drawer, Minecraft mc, HudElementState state) {}

    /**
     * Rendering after matrix pop
     */
    protected void postRender(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state, int mX, int mY) {}

    /**
     * Perform actions after cache refresh
     */
    protected void onCacheRefresh() {}

    @Override
    public Rectangle getBounds(Minecraft mc) {
        var state = getCachedState();
        float scale = state.size() / 12.0F;
        
        int width = (int)(calculateContentWidth(mc) * scale);
        int height = (int)(calculateContentHeight(mc) * scale);
        
        return new Rectangle(state.x(), state.y(), width, height);
    }

    @Override
    public final HudElementState getCachedState() {
        if (cachedState == null) {
            cachedState = new HudElementState(
                getHudX(),
                getHudY(),
                getHudSize(),
                getHudColor(),
                getHudOutline(),
                getHudBg()
            );
            onCacheRefresh();
        }
        return cachedState;
    }

    @Override
    public final void invalidateCache() {
        cachedState = null;
    }

    /** The key used for state getters/setters */
    protected String getHudKey() {
        return key.getString();
    }

    @Override
    public void resetAll() {
        setHudPosition(defaultX, defaultY);
        setHudSize(defaultSize);
        setHudColor(defaultColor);
        setHudOutline(defaultOutline);
        setHudBg(defaultBg);
        invalidateCache();
    }

    @Override public final int getHudX() { return HudConfig.getHudX(getHudKey(), defaultX); }
    @Override public final int getHudY() { return HudConfig.getHudY(getHudKey(), defaultY); }
    @Override public final void setHudPosition(int x, int y) { HudConfig.setHudX(getHudKey(), x); HudConfig.setHudY(getHudKey(), y); }
    @Override public final int getHudSize() { return HudConfig.getHudSize(getHudKey(), defaultSize); }
    @Override public final void setHudSize(int size) { HudConfig.setHudSize(getHudKey(), size); }
    @Override public final int getHudColor() { return HudConfig.getHudColor(getHudKey(), defaultColor); }
    @Override public final void setHudColor(int color) { HudConfig.setHudColor(getHudKey(), color); }
    @Override public final boolean getHudOutline() { return HudConfig.getHudOutline(getHudKey(), defaultOutline); }
    @Override public final void setHudOutline(boolean outline) { HudConfig.setHudOutline(getHudKey(), outline); }
    @Override public final boolean getHudBg() { return HudConfig.getHudBg(getHudKey(), defaultBg); }
    @Override public final void setHudBg(boolean bg) { HudConfig.setHudBg(getHudKey(), bg); }
    @Override public final void setEditingMode(boolean editing) { this.editingMode = editing; }
    @Override public final String getDisplayName() { return HudUtils.toDisplayName(getKey()); }
    @Override public final BooleanKey getKey() { return key; }
    
    protected final boolean isEditingMode() { return editingMode; }
}
