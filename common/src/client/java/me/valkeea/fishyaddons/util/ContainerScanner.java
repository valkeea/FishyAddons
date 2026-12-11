package me.valkeea.fishyaddons.util;

import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.event.impl.ContainerChangeEvent;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.event.impl.ScreenOpenEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public class ContainerScanner {
    private ContainerScanner() {}
    private static boolean inGui = false;
    private static String current = "";

    public static void init() {
        FaEvents.GUI_CHANGE.register(ContainerScanner::onInventory);
        FaEvents.SCREEN_OPEN.register(ContainerScanner::onScreen);        
        FaEvents.SCREEN_CLOSE.register(e -> onScreenClose());
    }

    public static void onScreen(ScreenOpenEvent e) {
        updateGui(e.titleString);
    }

    public static void onInventory(ContainerChangeEvent e) {
        updateGui(e.titleString);
    }

    public static void onScreenClose() {
        reset();
    }

    /** Verify up-to date gui status */
    public static void updateGui(String gui) {
        if (!current.equals(gui)) {
            current = gui;
        }

        inGui = true;
    }

    /** Get the current gui title */
    public static String current() {
        return current;
    }

    /** Check if the player is currently in any gui */
    public static boolean inGui() {
        return inGui;
    }

    private static void reset() {
        current = "";
        inGui = false;
    }

    /** Check if the current screen is a player inventory or server gui */
    public static boolean isGuiOrInv() {
        return McApi.screen() instanceof AbstractContainerScreen; 
    }    
}
