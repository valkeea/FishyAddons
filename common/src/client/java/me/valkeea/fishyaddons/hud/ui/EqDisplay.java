package me.valkeea.fishyaddons.hud.ui;

import java.util.List;

import it.unimi.dsi.fastutil.Pair;
import me.valkeea.fishyaddons.api.skyblock.GameMode;
import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.event.EventGroup;
import me.valkeea.fishyaddons.event.EventPriority;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.feature.skyblock.EqTextures;
import me.valkeea.fishyaddons.hud.base.InteractiveHudElement;
import me.valkeea.fishyaddons.hud.core.ClickableRegionManager;
import me.valkeea.fishyaddons.hud.core.ElementRegistry;
import me.valkeea.fishyaddons.hud.core.HudDrawer;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.hud.core.HudUtils;
import me.valkeea.fishyaddons.mixin.AbstractContainerScreenAccessor;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.api.DoubleKey;
import me.valkeea.fishyaddons.vconfig.api.IntKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class EqDisplay extends InteractiveHudElement {
    private static final EventGroup events = new EventGroup();
    private static EqDisplay display = null;

    private final Identifier SLOT_TEXTURE = Identifier.fromNamespaceAndPath(
        "minecraft", "textures/gui/container/inventory.png"
    );
    
    private final int SLOT_SIZE = 18;
    private final int SLOTS = 4;

    private Pair<Integer, Integer> anchoredPos = null;  
    private boolean dirty = true;
    private boolean useAnchoredPos = false;
    private double anchoredPct = 0.0;

    private EqDisplay() {
        super(
            BooleanKey.HUD_EQ_DISPLAY,
            -1, 150,
            12,
            0xFFFFFFFF,
            false,
            false
        );
    }

    @VCListener(BooleanKey.EQ_DISPLAY_ANCHOR)
    private static void onEqDisplayAnchorChange(boolean newValue) {
        if (display != null) display.initPositions(newValue, display.anchoredPct);
    }

    @VCListener(doubles = DoubleKey.EQ_DISPLAY_ANCHOR_PCT)
    private static void onEqDisplayAnchorPctChange(double newValue) {
        if (display != null) display.initPositions(display.useAnchoredPos, newValue);
    }

    @VCListener(BooleanKey.HUD_EQ_DISPLAY)
    public static void register(boolean v) {
        if (v && display == null) {
            display = new EqDisplay();
            display.initPositions(
                Config.get(BooleanKey.EQ_DISPLAY_ANCHOR), Config.get(DoubleKey.EQ_DISPLAY_ANCHOR_PCT));
            ElementRegistry.register(display);
        } else if (!v && display != null) {
            ElementRegistry.unregister(display);
            display = null;
        }

        events.subscribe(v, () -> {
                events.add(FaEvents.HUD_CLICK.register(e -> {
                if (display.handleMouseClick(e.click)) {
                    e.setConsumed(true);
                }
                }, EventPriority.HIGH));
            });
    }

    @Override
    protected boolean shouldRender() {
        return GameMode.skyblock() && (EqTextures.hasAnyData() || isEditingMode()) &&
        (HudUtils.isInventoryOpen() || Config.get(BooleanKey.EQ_DISPLAY_ALWAYS));
    }

    @Override
    protected boolean shouldHandleLineClicks(Minecraft mc) {
        return isInventoryOpen(mc);
    }

    @Override
    protected boolean isLineClickable(int lineIndex, Component line) {
        return true;
    }

    @Override
    protected IntKey getMaxLinesConfigKey() {
        return IntKey.NONE;
    }

    @Override
    protected List<Component> getDisplayLines(HudElementState state) {
        return List.of();
    }

    @Override
    protected void setupClickableRegions(ClickableRegionManager manager, HudElementState state) {
        float scale = state.size() / 12.0F;
        int size = (int) (SLOT_SIZE * scale);

        for (int i = 0; i < SLOTS; i++) {
            int y = state.y() + (int) (i * SLOT_SIZE * scale);
            var region = manager.addRegion(state.x(), y, size, size, i, idx -> openEquipment());

            var tooltip = EqTextures.getSlotTooltip(i);
            if (!tooltip.isEmpty()) {
                region.withTooltip(tooltip);
            }
        }
    }

    private boolean updateAnchored() {
        if (anchoredPos == null || dirty) {
            anchoredPos = findAnchoredPos();
            if (anchoredPos != null) {
                this.setHudPosition(anchoredPos.left(), anchoredPos.right());
                this.invalidateCache();
                dirty = false;
                return true;
            } else return false;
        } else return true;
    }

    @Override
    protected void drawCustomContent(HudDrawer drawer, Minecraft mc, HudElementState state) {
        if (useAnchoredPos && !updateAnchored()) return;

        for (int i = 0; i < SLOTS; i++) {
            int y = i * SLOT_SIZE;
            int texSize = 256;
            drawer.drawIcon(SLOT_TEXTURE, 0, y, 7, 83, SLOT_SIZE, SLOT_SIZE, texSize, texSize);

            if (EqTextures.hasSlotData(i) && !EqTextures.isEmptySlot(i)) {
                var stack = EqTextures.getSlotItemStack(i);
                if (stack != null && !stack.isEmpty()) {
                    drawer.drawItem(stack, 1, y + 1);
                }
            }
        }
    }

    @Override
    protected boolean renderContent(HudDrawer drawer, Minecraft mc, HudElementState state) {
        var manager = getRegionManager();

        manager.clear();
        setupClickableRegions(manager, state);

        drawCustomContent(drawer, mc, state);
        return true;
    }

    @Override
    public boolean isHovered(double mouseX, double mouseY) {
        return true; // Always render via inventory hook
    }

    @Override
    protected int calculateContentWidth(Minecraft mc) {
        return SLOT_SIZE;
    }

    @Override
    protected int calculateContentHeight(Minecraft mc) {
        return SLOT_SIZE * SLOTS;
    }

    @Override
    public boolean hasCosmetics() {
        return false;
    }

    @Override
    public void onCacheRefresh() {
        initPositions(useAnchoredPos, anchoredPct);
    }

    private void openEquipment() {
        if (!GameMode.skyblock()) return;

        var mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.connection.sendChat(getCmd());
        }
    }    

    private String getCmd() {
        int cmdIndex = Config.get(IntKey.EQ_DISPLAY_CMD);
        return switch (cmdIndex) {
            case 1 -> "/loadouts";
            case 2 -> "/stats";
            default -> "/equipment";
        };
    }

    private void initPositions(boolean anchored, double anchorPct) {
        useAnchoredPos = anchored;
        anchoredPct = anchorPct;
        anchoredPos = findAnchoredPos();
    }

    private Pair<Integer, Integer> findAnchoredPos() {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return null;

        Pair<Integer, Integer> newPos = null;
        if (McApi.screen() instanceof InventoryScreen inv) {

            var handler = inv.getMenu();
            var hsa = (AbstractContainerScreenAccessor) inv;
            int guiX = hsa.getX();
            int guiY = hsa.getY();

            int x = guiX - SLOT_SIZE + getAnchoredOffset();
            int y = guiY + handler.getSlot(5).y -1;
            
            newPos = Pair.of(x, y);
            if (!newPos.equals(anchoredPos)) dirty = true;
        }
        return newPos;
    }

    private int getAnchoredOffset() {
        return (int) (anchoredPct * SLOT_SIZE);
    }
}
