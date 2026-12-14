package me.valkeea.fishyaddons.hud.elements.interactive;

import java.util.ArrayList;
import java.util.List;

import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.event.EventGroup;
import me.valkeea.fishyaddons.event.EventPriority;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.hud.base.InteractiveHudElement;
import me.valkeea.fishyaddons.hud.core.ElementRegistry;
import me.valkeea.fishyaddons.hud.core.HudButtonManager;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.tracker.profit.DisplayData;
import me.valkeea.fishyaddons.tracker.profit.ProfitTracker;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil;
import me.valkeea.fishyaddons.tracker.profit.TrackedItemData;
import me.valkeea.fishyaddons.tracker.profit.TrackerProfiles;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.util.text.ChatButton;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.DoubleKey;
import me.valkeea.fishyaddons.vconfig.api.IntKey;
import me.valkeea.fishyaddons.vconfig.ui.widget.dropdown.VCToggleMenu;
import me.valkeea.fishyaddons.vconfig.ui.widget.dropdown.item.ToggleMenuItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class ProfitDisplay extends InteractiveHudElement {
    private static ProfitDisplay display = null;    
    private static final EventGroup events = new EventGroup();
    private final List<Component> visible = new ArrayList<>();
    private VCToggleMenu profileMenu; 
    private boolean changed;
    private int dropCount;

    // --- Setup ---

    private ProfitDisplay() {
        super(BooleanKey.HUD_PROFIT_TRACKER,
            20, 40, 12, 0xFF29E7FF,
            false, true
        );
        createMenu();
    }

    @VCListener(BooleanKey.HUD_PROFIT_TRACKER)
    public static void register(boolean v) {
        if (v && display == null) {
            display = new ProfitDisplay();
            ElementRegistry.register(display);
        } else if (!v && display != null) {
            ElementRegistry.unregister(display);
            display = null;
        }

        events.subscribe(v, () -> events.addAll(
            () -> FaEvents.HUD_CLICK.register(e -> {
                if (display.mouseClicked(e.click) || display.handleMouseClick(e.click)) {
                    e.setConsumed(true);
                }}),
            () -> FaEvents.MOUSE_SCROLL.register(e -> {
                if (display.handleMouseScroll(e.mouseX, e.mouseY, e.vertical)) {
                    e.setConsumed(true);
                }}, EventPriority.LOW)
            )
        );
    }

    @VCListener(doubles = DoubleKey.FILTER_MIN_VALUE)
    public static void refreshDisplay() {
        if (display != null) DisplayData.setDirty();
    }

    public void createMenu() {
        this.profileMenu = new VCToggleMenu(
            this::getProfileMenuItems,
            0, - 20 * getHudSize() / 12 , 120, 12,
            ProfitDisplay::refreshDisplay
        );
        this.profileMenu.setVisible(false);
        registerToggleMenu(profileMenu);
    }

    private List<ToggleMenuItem> getProfileMenuItems() {
        var items = new ArrayList<ToggleMenuItem>();
        
        var profiles = TrackerProfiles.getAvailable();
        var activeProfile = TrackerProfiles.getCurrentLoaded();
        
        for (String profileName : profiles) {
            items.add(new ToggleMenuItem() {
                @Override
                public String getId() {
                    return profileName;
                }

                @Override
                public String getDisplayName() {
                    return profileName;
                }

                @Override
                public boolean isEnabled() {
                    return profileName.equals(activeProfile);
                }

                @Override
                public void toggle() {
                    TrackerProfiles.setCurrentProfile(profileName);
                }
            });
        }
        
        return items;
    }
    
    @Override
    protected IntKey getMaxLinesConfigKey() {
        return IntKey.HUD_PROFIT_LINES;
    }
    
    @Override
    protected int getTotalLineCount() {
        return dropCount;
    }

    @Override
    protected void saveMaxVisibleLines() {
        super.saveMaxVisibleLines();
        changed = true;
    }

    // --- Display Data ---

    public int getMaxVisibleLines() {
        return maxVisibleLines;
    }

    public static void resetVisible() {
        if (display != null) display.resetVisibleLineIdx();
    }

    @Override
    protected List<Component> getDisplayLines(HudElementState state) {
        if (isEditingMode()) return DisplayData.getPlaceholder();

        if (changed || DisplayData.dirty()) {
            var newdata = DisplayData.get(state);
            visible.clear();
            if (newdata.size() > 0) {
                dropCount = newdata.size();
                var title = DisplayData.titleLine(state);
                var total = DisplayData.totalLine(state);
                visible.addAll(combined(newdata, title, total));
            }
        }

        changed = false;
        return visible;
    }

    private List<Component> combined(List<Component> newdata, Component title, Component total) {
        if (title == null || total == null || newdata.isEmpty()) return List.of();
        var result = new ArrayList<Component>();

        result.add(title);
        int startIdx = Math.max(0, Math.min(visibleLineIdx - 1, newdata.size() - 1));
        result.addAll(newdata.subList(startIdx, Math.min(startIdx + maxVisibleLines, newdata.size())));
        result.add(total);
        return result;
    }

    // --- Rendering ---

    @Override
    public boolean shouldRender() {
        return TrackedItemData.hasData() && ProfitTracker.hud() && !TrackedItemData.timePastAfk(60000);
    }

    @Override
    protected void postRenderCustom(GuiGraphicsExtractor context, Minecraft mc, HudElementState state, int mouseX, int mouseY) {
        var window = mc.getWindow();
        var screen = McApi.screen();
        if (!isEditingMode() && isInventoryOpen(mc)) {
        
            float scale = state.size() / 12.0F;
            int hudX = state.x();
            int hudY = state.y();
            
            if (profileMenu.isVisible() && screen != null) {
                int buttonWidth = (int)(45 * scale);
                int buttonSpacing = (int)(2 * scale);
                int profileButtonX = hudX + 3 * (buttonWidth + buttonSpacing);
                int menuX = profileButtonX;
                int menuY = hudY;
                profileMenu.setPosition(menuX, menuY, window.getGuiScaledHeight());
                profileMenu.render(context, screen, mouseX, mouseY, scale);
            }

        } else if (screen != null && profileMenu.isVisible()) {
            profileMenu.setVisible(false);
        }
    } 

    @Override
    public boolean isHovered(double mouseX, double mouseY) {
        if (profileMenu.isVisible()) return true;
        return super.isHovered(mouseX, mouseY);
    }

    // --- Interaction ---

    private boolean handleMouseScroll(double mouseX, double mouseY, double scrollAmount) {
        if (handleMenuScroll(mouseX, mouseY, scrollAmount)) return true;
        if (isInventoryOpen(Minecraft.getInstance()) && shouldRender()) {
            boolean scrolled = handleLineScroll(mouseX, mouseY, scrollAmount);
            if (scrolled) changed = true;
            return scrolled;
        }
        return false;
    }

    @Override
    protected void setupButtons(HudButtonManager manager, HudElementState state) {
        manager.addButton("Refresh", btn ->  handleButtonClick(0));
        manager.addButton("Save", btn -> handleButtonClick(1));
        manager.addButton("Delete", btn -> handleButtonClick(2));
        manager.addButton("Profile", btn -> handleButtonClick(3));
    }

    @Override
    protected boolean isLineClickable(int lineIndex, Component line) {
        return line.getString().startsWith("+");
    }
    
    @Override
    protected List<Component> getLineTooltip(int lineIndex, Component line) {
        if (isLineClickable(lineIndex, line) && line.getString().startsWith("+")) {
            return List.of(
                Component.literal("[Click to permanently ignore item]"),
                Component.literal("§7Use §3/fp ignored §7to view or restore ignored items.")
            );}
        return List.of();
    }

    @Override
    protected List<Component> getTooltipForLine(int lineIndex, Component line) {
        if (lineIndex >= maxVisibleLines) {
            int hiddenCount = getTotalLineCount() - maxVisibleLines;
            if (hiddenCount > 0) {
                return List.of(Component.literal("§bScroll§7 to view hidden items (" + hiddenCount + " hidden)"));
            }
        }
        return super.getTooltipForLine(lineIndex, line);
    }

    @Override
    protected void handleLineClick(Component line) {

        var name = line.getString().replaceAll("§.", "");
        int nameStart = name.indexOf(' ') + 1;
        int nameEnd = name.indexOf(" (");

        if (nameEnd == -1) nameEnd = name.length();

        var itemName = name.substring(nameStart, nameEnd);
        if (itemName.isEmpty()) return;

        ProfitUtil.ignoreItem(itemName);
        FishyNotis.send(Component.literal("§7Ignoring item permanently: §8" + itemName)
            .append(ChatButton.create("/fp ignored", "View / Restore")));
    }

    private boolean mouseClicked(MouseButtonEvent click) {
        var mc = Minecraft.getInstance();
        var state = getCachedState();
        if (!isInventoryOpen(mc) || !shouldRender() || visible.isEmpty()) return false;

        float scale = state.size() / 12.0F;
        if (profileMenu.isVisible() && profileMenu.mouseClicked(click, false, scale)) {
            return true;
        } else if (profileMenu.isVisible()) {
            profileMenu.setVisible(false);
        }
        
        return false;
    }
    
    private void handleButtonClick(int idx) {
        boolean needsRefresh = switch (idx) {
            case 0:
                FishyNotis.notice("§bRefreshing prices...");
                ProfitTracker.refreshPrices();
                yield true;
            case 1: TrackerProfiles.createOrRename(); yield false;
            case 2: yield handleProfile();
            case 3: profileMenu.setVisible(!profileMenu.isVisible()); yield false;
            default: yield false;
        };

        if (needsRefresh) refreshDisplay();
    }

    private boolean handleProfile() {
        String profile = TrackerProfiles.getCurrentLoaded();
        if ("default".equals(profile)) {
            TrackedItemData.clearAll();
        } else if (!TrackerProfiles.deleteProfile(profile)) {
            FishyNotis.notice("§7No file to delete");
        }
        return true;
    }
}
