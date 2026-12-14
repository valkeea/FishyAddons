package me.valkeea.fishyaddons.hud.base;

import java.util.ArrayList;
import java.util.List;

import me.valkeea.fishyaddons.hud.core.ClickableRegionManager;
import me.valkeea.fishyaddons.hud.core.HudButtonManager;
import me.valkeea.fishyaddons.hud.core.HudDrawer;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.hud.core.HudUtils;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.api.IntKey;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import me.valkeea.fishyaddons.vconfig.ui.render.RenderUtils;
import me.valkeea.fishyaddons.vconfig.ui.widget.dropdown.VCToggleMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Elements with interactive features:
 * <ul>
 * <li> Inventory buttons
 * <li> Clickable regions (lines)
 * <li> Tooltips
 * <li> Scrolling
 * <li> Toggle menus
 * <li> Line count control
 * </ul>
 */
public abstract class InteractiveHudElement extends BaseHudElement implements ContainerElement {
    
    protected static final int MENU_PADDING = 50;
    
    private HudButtonManager buttonManager;
    private ClickableRegionManager regionManager;
    
    protected int visibleLineIdx = 1;
    protected int maxVisibleLines = 10;
    
    private final List<VCToggleMenu> toggleMenus = new ArrayList<>();
    
    private ClickableRegionManager lineCountRegionManager;

    @SuppressWarnings("java:S107")    
    protected InteractiveHudElement(BooleanKey hudKey, int defaultX, int defaultY, int defaultSize,
                                    int defaultColor, boolean defaultOutline, boolean defaultBg) {
        super(hudKey, defaultX, defaultY, defaultSize, defaultColor, defaultOutline, defaultBg);
        this.regionManager = new ClickableRegionManager();
        this.lineCountRegionManager = new ClickableRegionManager();
        loadMaxVisibleLines();
    }
    
    /** 
     * Set up buttons when inventory is open
     */
    protected void setupButtons(HudButtonManager manager, HudElementState state) {}
    
    /**
     * Set up clickable regions during render
     */
    protected void setupClickableRegions(ClickableRegionManager manager, HudElementState state) {}
    
    /**
     * Get config key for max visible lines setting.
     * By default, returns IntKey.NONE (no line count control).
     */
    protected IntKey getMaxLinesConfigKey() {
        return IntKey.NONE;
    }

    /**
     * Get total number of lines available for display.
     * Default implementation returns the display lines count.
     */
    protected int getTotalLineCount() {
        var state = getCachedState();
        List<Component> lines = getDisplayLines(state);
        return lines != null ? lines.size() : 0;
    }
    
    /**
     * Load max visible lines from config
     */
    protected void loadMaxVisibleLines() {
        IntKey key = getMaxLinesConfigKey();
        if (!key.equals(IntKey.NONE)) {
            maxVisibleLines = Config.get(key);
        } else maxVisibleLines = -1;
    }
    
    /**
     * Save max visible lines to config
     */
    protected void saveMaxVisibleLines() {
        IntKey key = getMaxLinesConfigKey();
        if (!key.equals(IntKey.NONE)) {
            Config.set(key, maxVisibleLines);
        }
    }
    
    /**
     * Register a toggle menu to be managed by this element
     */
    protected void registerToggleMenu(VCToggleMenu menu) {
        toggleMenus.add(menu);
    }
    
    /**
     * Clear all toggle menus
     */
    protected void clearToggleMenus() {
        toggleMenus.clear();
    }
    
    /**
     * Update menu positions on cache refresh
     */
    protected void updateMenuPositions() {
        var window = Minecraft.getInstance().getWindow();
        int height = window.getGuiScaledHeight();
        float scale = getHudSize() / 12.0F;
        int verticalSpace = height - getHudY() - MENU_PADDING;
        
        for (VCToggleMenu menu : toggleMenus) {
            menu.setMaxVisibleEntries(scale, verticalSpace);
        }
    }
    
    /**
     * Check if any toggle menu is visible
     */
    protected boolean isAnyMenuVisible() {
        return toggleMenus.stream().anyMatch(VCToggleMenu::isVisible);
    }
    
    /**
     * Check if mouse is over any menu
     */
    protected boolean isMouseOverAnyMenu(double mX, double mY) {
        return toggleMenus.stream().anyMatch(menu -> menu.isMouseOver(mX, mY));
    }
    
    /**
     * Handle mouse click on menus
     */
    protected boolean handleMenuClick(MouseButtonEvent click, float scale) {
        for (VCToggleMenu menu : toggleMenus) {
            if (menu.isVisible() && menu.mouseClicked(click, false, scale)) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * Handle mouse scroll on menus
     */
    protected boolean handleMenuScroll(double mX, double mY, double amount) {
        for (VCToggleMenu menu : toggleMenus) {
            if (menu.isMouseOver(mX, mY)) {
                return menu.mouseScrolled(amount);
            }
        }
        return false;
    }
    
    /**
     * Handle scrolling of display lines
     */
    protected boolean handleLineScroll(double mX, double mY, double scrollAmount) {
        if (!isMouseOver((int)mX, (int)mY)) return false;
        
        int totalLines = getTotalLineCount();
        int maxStartIdx = Math.max(1, totalLines - maxVisibleLines + 1);
        
        if (scrollAmount > 0) {
            visibleLineIdx = Math.max(1, visibleLineIdx - 1);
            return true;
        } else if (scrollAmount < 0) {
            visibleLineIdx = Math.min(maxStartIdx, visibleLineIdx + 1);
            return true;
        }
        return false;
    }
    
    /**
     * Override to provide tooltips for any line.
     * Default implementation returns line tooltip if line is clickable, otherwise empty.
     */
    protected List<Component> getTooltipForLine(int lineIndex, Component line) {
        if (isLineClickable(lineIndex, line)) {
            return getLineTooltip(lineIndex, line);
        }
        return List.of();
    }


    protected void renderButtons(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state) {
        float scale = state.size() / 12.0F;
        
        if (buttonManager == null || buttonManager.size() == 0) {
            buttonManager = new HudButtonManager(state.x(), state.y(), scale);
            setupButtons(buttonManager, state);
        } else {
            buttonManager.updatePositions(state.x(), state.y(), scale);
        }

        var window = mc.getWindow();
        double actualMouseX = mc.mouseHandler.xpos() * window.getWidth() / (window.getGuiScale() * window.getScreenWidth());
        double actualMouseY = mc.mouseHandler.ypos() * window.getHeight() / (window.getGuiScale() * window.getScreenHeight());
        
        var drawer = new HudDrawer(mc, gge, state);
        buttonManager.render(drawer, actualMouseX, actualMouseY);
    }
    
    protected boolean drawTextLines(HudDrawer drawer, Minecraft mc, HudElementState state) {
        List<Component> lines = getDisplayLines(state);
        if (lines == null || lines.isEmpty()) return false;
        
        int size = state.size();
        float scale = size / 12.0F;
        
        regionManager.clear();
        
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            if (line == null) continue;
            
            int y = i * (state.size());
            drawer.drawText(line, 0, y, state.color());
            
            boolean clickable = isLineClickable(i, line);
            List<Component> tooltip = getTooltipForLine(i, line);
            boolean hasTooltip = tooltip != null && !tooltip.isEmpty();
            
            if (clickable || hasTooltip) {
                int lineWidth = mc.font.width(line);
                int scaledY = (int)(state.y() + i * size * scale);
                
                var region = regionManager.addLine(
                    state.x(), scaledY, 
                    (int)(lineWidth * scale), 
                    (int)(state.size() * scale), 
                    line, 
                    clickable ? this::handleLineClick : null
                );
                
                if (hasTooltip) {
                    region.withTooltip(tooltip);
                }
            }
        }
        
        setupClickableRegions(regionManager, state);
        return true;
    }
    
    /**
     * Check if inventory screen is open
     */
    protected boolean isInventoryOpen(Minecraft mc) {
        return HudUtils.isInventoryOpen();
    }
    
    public boolean handleMouseClick(MouseButtonEvent click) {
        if (isEditingMode() || !shouldRender()) return false;

        var mc = Minecraft.getInstance();
        var state = getCachedState();
        float scale = state.size() / 12.0F;

        if (shouldHandleLineClicks(mc) &&
            lineCountRegionManager.handleClick(click.x(), click.y(), click.button())) {
            return true;
        }
        
        if (handleMenuClick(click, scale)) return true;
        
        if (shouldShowButtons(mc) && buttonManager != null
            && buttonManager.handleClick(click.x(), click.y(), click.button())) {
            return true;
        }
        
        return regionManager.handleClick(click.x(), click.y(), click.button());
    }
    
    /**
     * Render line count control
     */
    protected void renderLineCountControl(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state, int mX, int mY) {
        if (maxVisibleLines < 0 || getMaxLinesConfigKey() == IntKey.NONE || buttonManager == null) return;
        
        var drawer = new HudDrawer(mc, gge, state);
        var regions = buttonManager.renderLineCountControl(
            mc, drawer, calculateContentWidth(mc), state.color(), 
            maxVisibleLines, mX, mY
        );
        
        if (regions != null) {

            lineCountRegionManager.clear();
            lineCountRegionManager.addRegion(
                regions.minusX, regions.minusY, regions.minusWidth, regions.minusHeight,
                -1, this::handleLineCountChange
            );
            lineCountRegionManager.addRegion(
                regions.plusX, regions.plusY, regions.plusWidth, regions.plusHeight,
                1, this::handleLineCountChange
            );
        }
    }
    
    /**
     * Handle line count change
     */
    private void handleLineCountChange(Integer delta) {
        maxVisibleLines = Math.clamp(maxVisibleLines + (long)delta, 1, 20);
        saveMaxVisibleLines();
        resetVisibleLineIdx();
        invalidateCache();
    }

    public void resetVisibleLineIdx() {
        visibleLineIdx = 1;
    }
    
    /** Get lines to display in the HUD */
    protected abstract List<Component> getDisplayLines(HudElementState state);

    /** Draw custom content inside matrix */
    protected void drawCustomContent(HudDrawer drawer, Minecraft mc, HudElementState state) {}    
    
    /** Whether to show buttons (default: when inventory is open) */
    protected boolean shouldShowButtons(Minecraft mc) {
        return isInventoryOpen(mc);
    }

    /** Whether to handle line clicks */
    protected boolean shouldHandleLineClicks(Minecraft mc) {
        return isInventoryOpen(mc) && getMaxLinesConfigKey() != IntKey.NONE;
    }
    
    /** Whether a specific line should be clickable, default: false */
    @SuppressWarnings("squid:S1172")
    protected boolean isLineClickable(int lineIndex, Component line) {
        return false;
    }
    
    /** Get tooltip for a clickable line, default: empty */
    @SuppressWarnings("squid:S1172")
    protected List<Component> getLineTooltip(int lineIndex, Component line) {
        return List.of();
    }
    
    /** Handle click on a line */
    protected void handleLineClick(Component line) {}
    
    /** Get clickable region manager for custom region setup */
    protected ClickableRegionManager getRegionManager() {
        return regionManager;
    }
    
    /** Get button manager for custom button manipulation */
    protected HudButtonManager getButtonManager() {
        return buttonManager;
    }
    
    /**
     * Check if element or its interactive components are currently hovered.
     */
    @Override
    public boolean isHovered(double mX, double mY) {

        if (isAnyMenuVisible() && isMouseOverAnyMenu(mX, mY)) {
            return true;
        }
        
        var mc = Minecraft.getInstance();
        var state = getCachedState();
        
        int padding = 5;
        var bounds = getBounds(mc);
        
        int minX = bounds.x - padding;
        int maxX = bounds.x + bounds.width + padding;
        int minY = bounds.y;
        int maxY = bounds.y + bounds.height + padding;
        
        if (shouldShowButtons(mc) && buttonManager != null && buttonManager.size() > 0) {
            float scale = state.size() / 12.0F;
            int buttonAreaY = state.y() - (int)(21 * scale);
            int buttonAreaWidth = buttonManager.getTotalW();
            
            minY = Math.min(minY, buttonAreaY - padding);
            maxX = Math.max(maxX, state.x() + buttonAreaWidth + padding);
            
            if (getMaxLinesConfigKey() != IntKey.NONE) {
                int buttonSpacing = (int)(2 * scale);
                int extraWidth = (int)(80 * scale); // Extra width
                maxX = Math.max(maxX, state.x() + buttonAreaWidth + buttonSpacing * 2 + extraWidth);
            }
        }
        
        return mX > minX && mX < maxX && mY > minY && mY < maxY;
    }
    
    @Override
    public void onCacheRefresh() {
        super.onCacheRefresh();
        updateMenuPositions();
    }
    
    @Override
    protected final void postRender(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state, int mX, int mY) {

        if (!isEditingMode() && shouldShowButtons(mc)) {
            renderButtons(gge, mc, state);
            renderLineCountControl(gge, mc, state, mX, mY);
        }
        
        if (!isEditingMode() && isInventoryOpen(mc)) {
            var window = mc.getWindow();
            double actualMouseX = mc.mouseHandler.xpos() * window.getWidth() / (window.getGuiScale() * window.getScreenWidth());
            double actualMouseY = mc.mouseHandler.ypos() * window.getHeight() / (window.getGuiScale() * window.getScreenHeight());
            var drawer = new HudDrawer(mc, gge, state);
            regionManager.renderTooltips(gge, drawer, actualMouseX, actualMouseY);
        }

        postRenderCustom(gge, mc, state, mX, mY);
    }
    
    /**
     * Custom rendering after matrix pop
     */
    protected void postRenderCustom(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state, int mX, int mY) {}

    @Override
    protected boolean renderContent(HudDrawer drawer, Minecraft mc, HudElementState state) {
        if (!drawTextLines(drawer, mc, state)) return false;
        drawCustomContent(drawer, mc, state);
        return true;
    }

    @Override
    protected void drawBackGround(GuiGraphicsExtractor gge, Minecraft mc, HudElementState state) {
        float scale = state.size() / 12.0F;
        int g = Math.max(4, (int)(4 * scale));
        int bgWidth = (int)(calculateContentWidth(mc) * scale);
        int bgHeight = (int)(calculateContentHeight(mc) * scale);
        RenderUtils.frame(gge, state.x() - g, state.y() - g, bgWidth + g, bgHeight + g, 0x80000000, Colors.SCROLLBAR_TRACK);
    }

    @Override
    protected int calculateContentWidth(Minecraft mc) {
        var state = getCachedState();
        List<Component> lines = getDisplayLines(state);
        if (lines == null) return 12;
        return HudUtils.getMaxLineWidth(mc, lines, state.size() / 12.0F);
    }
    
    @Override
    protected int calculateContentHeight(Minecraft mc) {
        var state = getCachedState();
        List<Component> lines = getDisplayLines(state);
        if (lines == null) return 12;
        return (int)(lines.size() * 12 * (state.size() / 12.0F));
    }
}
