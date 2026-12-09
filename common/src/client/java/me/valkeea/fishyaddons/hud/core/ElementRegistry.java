package me.valkeea.fishyaddons.hud.core;

import java.util.ArrayList;
import java.util.List;

import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.feature.qol.ItemSearchOverlay;
import me.valkeea.fishyaddons.hud.base.InteractiveHudElement;
import me.valkeea.fishyaddons.hud.elements.custom.*;
import me.valkeea.fishyaddons.hud.elements.interactive.*;
import me.valkeea.fishyaddons.hud.elements.segmented.*;
import me.valkeea.fishyaddons.hud.elements.simple.*;
import me.valkeea.fishyaddons.hud.ui.EqDisplay;
import me.valkeea.fishyaddons.hud.ui.SearchHudElement;
import me.valkeea.fishyaddons.hud.ui.UIFeedback;

public class ElementRegistry {
    private ElementRegistry() {}
    private static final List<HudElement> ELEMENTS = new ArrayList<>();
    private static final List<InteractiveHudElement> INTERACTIVE_ELEMENTS = new ArrayList<>();

    public static void register(HudElement e) {
        if (e != null) {
            ELEMENTS.add(e);
            if (e instanceof InteractiveHudElement interactive) {
                INTERACTIVE_ELEMENTS.add(interactive);
            }
        }
    }

    public static List<HudElement> getElements() {
        return ELEMENTS;
    }
    
    public static List<InteractiveHudElement> getInteractiveElements() {
        return INTERACTIVE_ELEMENTS;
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
        register(new TitleDisplay());
        register(new PetDisplay());
        register(new CakeDisplay());
        register(new EffectDisplay());
        register(new SkillXpDisplay());
        register(new HealthDisplay());
        register(new CultDisplay());

        register(CollectionDisplay.getInstance());
        register(ProfitDisplay.getInstance());
        register(ScDisplay.getInstance());
        register(InfoDisplay.getInstance());
        register(UIFeedback.getInstance());
        register(EqDisplay.getInstance());
        register(CritterDisplay.getInstance());

        FaEvents.HUD_RENDER.register(event -> {
            if (ScreenRenderContext.isInEditMode()) return;
            
            for (HudElement e : ELEMENTS) {
                if (e != null) {
                    if (e instanceof InteractiveHudElement interactive 
                        && ScreenRenderContext.shouldSkipInHudRender(interactive)) {
                        continue;
                    }
                    e.render(event.getContext(), event.getClient(), 0, 0);
                }
            }
        });
    }
}
