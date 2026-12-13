package me.valkeea.fishyaddons.vconfig.ui.screen;

import java.awt.Rectangle;
import java.util.concurrent.CopyOnWriteArraySet;

import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.hud.base.ReferenceElement;
import me.valkeea.fishyaddons.hud.base.SimpleTextElement;
import me.valkeea.fishyaddons.hud.core.ElementRegistry;
import me.valkeea.fishyaddons.hud.core.HudElement;
import me.valkeea.fishyaddons.hud.core.ScreenRenderContext;
import me.valkeea.fishyaddons.hud.elements.simple.PetDisplay;
import me.valkeea.fishyaddons.hud.elements.simple.TitleDisplay;
import me.valkeea.fishyaddons.hud.ui.UIFeedback;
import me.valkeea.fishyaddons.tool.FishyMode;
import me.valkeea.fishyaddons.ui.GuiUtil;
import me.valkeea.fishyaddons.ui.element.ChoicePopup;
import me.valkeea.fishyaddons.ui.list.ChatAlerts;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import me.valkeea.fishyaddons.vconfig.ui.widget.FaButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditScreen extends Screen {
    private static final String OUTLINE = "Outline";
    private final BooleanKey targetKey;
    private CopyOnWriteArraySet<ReferenceElement> husks = new CopyOnWriteArraySet<>();
     
    private Screen parent;
    private ChoicePopup popup = null;
    private HudElement dragging = null;
    private HudElement selectedElement = null;
    private FaButton outlineBtn;
    private FaButton colorBtn;
    private FaButton bgBtn;
    private int dragOffsetX;
    private int dragOffsetY;    

    public HudEditScreen() {
        super(Component.literal("Edit HUD Elements"));
        this.targetKey = null;
    }
    
    public HudEditScreen(BooleanKey target, Screen parent) {
        super(Component.literal("Edit HUD Elements"));
        this.targetKey = target;
        this.parent = parent;
    }

    @Override
    protected void init() {
        ScreenRenderContext.setEditMode(true);
        
        if (targetKey != null) {
            for (HudElement e : ElementRegistry.getConfigurable()) {
                if (targetKey.equals(e.getKey())) {
                    selectedElement = e;
                    break;
                }
            }
        }

        int y = this.height - 40;
        int w = 80;
        int h = 20;

        addResets(y, w, h);
        addButtons(y, w, h);

        if (popup != null) {
            this.addRenderableWidget(popup);
        }
    }

    private void initHusks() {
        var keys = BooleanKey.values();
        for (var key : keys) { // Not proud of this but hey its why we love naming conventions
            int y = 50;
            if (!Config.get(key) && key.toString().startsWith("HUD_") &&
                ElementRegistry.getConfigurable().stream().noneMatch(e -> e.getKey().equals(key))) {
                var re = new ReferenceElement(key);
                re.setHudPosition(this.width / 2, y);
                y += 20;
                husks.add(re);
            }
        }
    }

    private void addResets(int by, int bw, int bh) {
        int y1 = by - bh;
        int x = 10;

        var reset = new FaButton(
            x, y1, bw, bh,
            Component.literal("Reset Selected"),
            btn -> {
                int sx = x + bw + 5;
                int sy = y1;
                String msg = null;
                if (selectedElement != null) {
                    sx = selectedElement.getHudX();
                    sy = selectedElement.getHudY();
                    selectedElement.resetAll();
                    msg = "Reset " + selectedElement.getDisplayName() + " to default settings.";
                }

                UIFeedback.getInstance().set(
                    msg == null ? "No element selected to reset!" : msg,
                    300, sx, sy, null
                );
            }
        );
        reset.setTooltip(Tooltip.create(
            Component.literal("§8Reset selected element to default settings.")));
        addRenderableWidget(reset);

        int y2 = y1 + bh;
        int fbx = x + bw + 5;
        var resetAll = new FaButton(
            x, y2, bw, bh,
            Component.literal("Reset All"),
            btn -> {
                for (HudElement e : ElementRegistry.getConfigurable()) e.resetAll();
                UIFeedback.getInstance().set(
                    "Reset all elements to default settings.",
                    300, fbx, y2, null
                );
            }
        );
        resetAll.setTooltip(Tooltip.create(
            Component.literal("§cReset ALL elements to default settings."))
        );
        addRenderableWidget(resetAll);

        int y3 = y2 + bh;
        var hudkBtn =new FaButton(
            10, y3, bw, bh,
            Component.literal("Show Disabled"),
            btn -> {
                initHusks();
                if (husks.isEmpty()) {
                    UIFeedback.getInstance().set(
                        "No disabled elements to show.",
                        300, fbx, y3, null
                    );
                }
            }
        );
        hudkBtn.setTooltip(Tooltip.create(Component.literal(
            "§8Show disabled HUD elements." +
            "\n(Migration in progress, some may not be applicable)"))
        );
        addRenderableWidget(hudkBtn);
    }

    private void addButtons(int y, int w, int h) {
        addRenderableWidget(new FaButton(
            this.width / 2 - w / 2, y, w, h,
            Component.literal("Exit"),
            btn -> {
                for (HudElement e : ElementRegistry.getConfigurable()) {
                    e.setEditingMode(false);
                }
                McApi.setScreen(null);
            }
        ));
        y -= 20;
        
        colorBtn(y, w, h);
        y -= 20;

        outlineBtn = new FaButton(
            this.width / 2 - w / 2, y, w, h,
            GuiUtil.onOffLabel(OUTLINE, selectedElement != null && selectedElement.getHudOutline()),
            btn -> {
                HudElement e = selectedElement;
                if (e != null && e.hasCosmetics()) {
                    boolean outlined = e.getHudOutline();
                    e.setHudOutline(!outlined);
                    e.invalidateCache();
                    btn.setMessage(GuiUtil.onOffLabel(OUTLINE, !outlined));
                }
            }
        );
        addRenderableWidget(outlineBtn);
        y -= 20;

        bgBtn = new FaButton(
            this.width / 2 - w / 2, y, w, h,
            GuiUtil.onOffLabel("BG", selectedElement != null && selectedElement.getHudBg()),
            btn -> {
                HudElement e = selectedElement;
                if (e != null && e.hasCosmetics()) {
                    boolean bg = e.getHudBg();
                    e.setHudBg(!bg);
                    e.invalidateCache();
                    btn.setMessage(GuiUtil.onOffLabel("BG", !bg));
                }
            }
        );
        addRenderableWidget(bgBtn);
        y -= 40;
        
        addRenderableWidget(new FaButton(
            this.width / 2 - (w + 20) / 2, y, w + 20, h,
            GuiUtil.onOffLabel("Shadow", Config.get(BooleanKey.HUDTEXT_SHADOW)),
            btn -> {
                Config.toggle(BooleanKey.HUDTEXT_SHADOW);
                btn.setMessage(GuiUtil.onOffLabel("Shadow", Config.get(BooleanKey.HUDTEXT_SHADOW)));
                for (HudElement e : ElementRegistry.getConfigurable()) {
                    e.invalidateCache();
                }
            }
        ));
    }

    private void colorBtn(int y, int w, int h) {
        colorBtn = new FaButton(
            this.width / 2 - w / 2, y, w, h,
            Component.literal("Color"),
            btn -> {
                HudElement e = selectedElement;
                if (e == null) {
                    var elements = ElementRegistry.getConfigurable();
                    if (elements.isEmpty()) return;
                    e = elements.get(0);
                }
                if (!e.hasCosmetics()) return;
                if (e instanceof TitleDisplay) {
                    setColorPopup();
                    return;
                }

                final HudElement finalElement = e;
                int color = finalElement.getHudColor();
                McApi.setScreen(
                    new ColorWheel(this, color, newColor -> {
                        finalElement.setHudColor(newColor);
                        finalElement.invalidateCache();
                    })
                );
            });
        addRenderableWidget(colorBtn);
    }

    private void setColorPopup() {
        popup = new ChoicePopup(
            "This color is set for each alert" +
            "\n in their own editor!",
            Component.literal("GO"),
            Component.literal("Back"),            
            () -> McApi.setScreen(new ChatAlerts()),
            () -> this.removePopup(),            
            null, this
        );
        this.addRenderableWidget(popup);
        this.setFocused(popup);
    }

    public void configPopup(ReferenceElement re) {
        popup = new ChoicePopup(
            "Element '" + re.getDisplayName() + "' is currently disabled." +
            "\nWould you like to enable it?",
            Component.literal("Yes"),
            Component.literal("No"),            
            () -> {
                this.removePopup();
                Config.set(re.getKey(), true);
                selectedElement = null;
                husks.remove(re);
                UIFeedback.getInstance().set(
                    "Enabled " + re.getDisplayName(), 300,
                    this.width / 2, this.height / 2, null
                );
            },
            () -> {
                this.removePopup();
                selectedElement = null;
            },            
            null, this
        );
        this.addRenderableWidget(popup);
        this.setFocused(popup);
    }

    public void removePopup() {
        if (popup != null) {
            this.removeWidget(popup);
            popup = null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {

        var mc = Minecraft.getInstance();
        for (HudElement e : ElementRegistry.getConfigurable()) {
            Rectangle bounds = e.getBounds(mc);
            if (bounds.contains(click.x(), click.y())) {
                dragging = e;
                selectedElement = e;
                dragOffsetX = getDragOffsetX(e, bounds, click);
                dragOffsetY = (int)click.y() - bounds.y;
                return true;
            }
        }

        if (!husks.isEmpty()) {
            for (ReferenceElement re : husks) {
                Rectangle bounds = re.getBounds(Minecraft.getInstance());
                if (bounds.contains(click.x(), click.y())) {
                    configPopup(re);
                    return true;
                }
            }
        }
        
        return super.mouseClicked(click, doubled);
    }

    private int getDragOffsetX(HudElement e, Rectangle b, MouseButtonEvent c) {

        if (e instanceof SimpleTextElement ste && ste.getTextAlignment() != 0) {
            int a = ste.getTextAlignment();

            if (a == 1) {
                return b.width / 2 - (int)(c.x() - b.x);
            } else if (a == 2) {
                return b.width - (int)(c.x() - b.x);
            }
        }
        
        return (int)c.x() - b.x;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (dragging != null) {
            int newX = (int)click.x() - dragOffsetX;
            int newY = (int)click.y() - dragOffsetY;
            dragging.setHudPosition(newX, newY);
            dragging.invalidateCache();
            dragging = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double offsetX, double offsetY) {
        if (dragging != null) {
            int newX = (int)click.x() - dragOffsetX;
            int newY = (int)click.y() - dragOffsetY;
            dragging.setHudPosition(newX, newY);
            dragging.invalidateCache();
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (popup != null && popup.keyPressed(input)) return true;
        if (input.isEscape()) {
            if (this.minecraft != null) {
                McApi.setScreen(parent);
            }
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gge, int mX, int mY, float delta) {

        var mc = Minecraft.getInstance();
        for (HudElement e : ElementRegistry.getConfigurable()) {
            e.setEditingMode(true);
            e.render(gge, mc, mX, mY);
            GuiUtil.wireBox(gge, e.getBounds(mc), 0x80FFFFFF);
        }

        if (!husks.isEmpty()) {
            for (ReferenceElement r : husks) {
                r.render(gge, mc, mX, mY);
                GuiUtil.wireBox(gge, r.getBounds(mc), Colors.DISABLED_RED);
            }
        }

        UIFeedback.getInstance().render(gge, mc, mX, mY);

        if (selectedElement != null) {
            Rectangle bounds = selectedElement.getBounds(mc);
            gge.fill(
                bounds.x,
                bounds.y,
                bounds.x + bounds.width,
                bounds.y + bounds.height,
                0x30FFFFFF
            );
        }

        updateButtons();

        super.extractRenderState(gge, mX, mY, delta);

        String globalText = "All Elements";
        String helpText = "Select an element to edit";
        int helpWidth = this.font.width(helpText);
        int globalWidth = this.font.width(globalText);
        int helpX = (this.width - helpWidth) / 2;
        int helpY = this.height - 115;
        int globalX = (this.width - globalWidth) / 2;
        int globalY = helpY - 45;
        int textColor = FishyMode.getThemeColor();
        gge.text(this.font, globalText, globalX, globalY, textColor, false);
        gge.text(this.font, helpText, helpX, helpY, textColor, false);
    }

    private void updateButtons() {
        boolean active = selectedElement != null;
        boolean valid = active && selectedElement.hasCosmetics();

        if (outlineBtn != null) {
            outlineBtn.setMessage(GuiUtil.onOffLabel(valid ? OUTLINE : "-", active && selectedElement.getHudOutline()));
        }

        if (colorBtn != null && (selectedElement instanceof PetDisplay || !valid)) {
            colorBtn.setMessage(Component.literal("-").withStyle(s -> s.withColor(0x84848484)));
        } else if (colorBtn != null) {
            int color = active ? selectedElement.getHudColor() : 0xFFFFFFFF;
            colorBtn.setMessage(Component.literal("Color").withStyle(s -> s.withColor(color)));
        }

        if (bgBtn != null) {
            bgBtn.setMessage(GuiUtil.onOffLabel(valid ? "BG" : "-", active && selectedElement.getHudBg()));
        }
    }

    @Override
    public void removed() {
        ScreenRenderContext.setEditMode(false);
        for (HudElement e : ElementRegistry.getConfigurable()) {
            e.setEditingMode(false);
        }
    }

    @Override
    public boolean mouseScrolled(double mX, double mY, double h, double v) {
        double amount = v;
        if (selectedElement != null) {
            int currentSize = selectedElement.getHudSize();
            int newSize = currentSize + (int) amount;

            newSize = Math.clamp(newSize, 8, 140);
            selectedElement.setHudSize(newSize);
            selectedElement.invalidateCache();
            return true;
        }
        return super.mouseScrolled(mX, mY, h, v);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gge, int mX, int mY, float delta) {
        // force no blur
    }    
}
