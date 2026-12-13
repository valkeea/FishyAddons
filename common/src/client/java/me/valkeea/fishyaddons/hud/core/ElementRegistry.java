package me.valkeea.fishyaddons.hud.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.feature.qol.ItemSearchOverlay;
import me.valkeea.fishyaddons.hud.base.ContainerElement;
import me.valkeea.fishyaddons.hud.elements.custom.*;
import me.valkeea.fishyaddons.hud.elements.interactive.*;
import me.valkeea.fishyaddons.hud.elements.segmented.*;
import me.valkeea.fishyaddons.hud.elements.simple.CakeDisplay;
import me.valkeea.fishyaddons.hud.ui.SearchHudElement;
import me.valkeea.fishyaddons.hud.ui.UIFeedback;

public class ElementRegistry {
    private ElementRegistry() {}
    private static final List<HudElement> ELEMENTS = new CopyOnWriteArrayList<>();
    private static final List<ContainerElement> CONTAINER_ELEMENTS = new CopyOnWriteArrayList<>();

    public static void register(HudElement e) {
        if (e != null && !ELEMENTS.contains(e)) {
            ELEMENTS.add(e);
            if (e instanceof ContainerElement element) {
                CONTAINER_ELEMENTS.add(element);
            }
        }
    }

    public static void unregister(HudElement e) {
        if (e != null) {
            ELEMENTS.remove(e);
            if (e instanceof ContainerElement element) {
                CONTAINER_ELEMENTS.remove(element);
            }
        }
    }

    public static List<HudElement> getElements() {
        return ELEMENTS;
    }
    
    public static List<ContainerElement> getContainerElements() {
        return CONTAINER_ELEMENTS;
    }

    public static List<HudElement> getConfigurable() {
        return ELEMENTS.stream().filter(e -> e != null && e.isConfigurable()).toList();
    }

    public static void clearAllCaches() {
        for (HudElement e : ELEMENTS) if (e != null) e.invalidateCache();
    }

    public static void init() {

        var searchHudElement = SearchHudElement.getInstance();
        var searchOverlay = ItemSearchOverlay.getInstance();

        register(searchHudElement);
        searchOverlay.setSearchField(searchHudElement);

        register(new NetworkDisplay());
        register(new TimerDisplay());
        register(new CakeDisplay());
        register(new EffectDisplay());
        register(new SkillXpDisplay());
        register(new HealthDisplay());
        register(new CultDisplay());

        register(CollectionDisplay.getInstance());
        register(ScDisplay.getInstance());
        register(InfoDisplay.getInstance());
        register(UIFeedback.getInstance());
        register(CritterDisplay.getInstance());

        FaEvents.HUD_RENDER.register(event -> {
            if (ScreenRenderContext.isInEditMode()) return;
            
            for (HudElement e : ELEMENTS) {
                if (e != null) {
                    if (e instanceof ContainerElement element 
                        && ScreenRenderContext.shouldSkipInHudRender(element)) {
                        continue;
                    }
                    e.render(event.getContext(), event.getClient(), 0, 0);
                }
            }
        });
    }
}
