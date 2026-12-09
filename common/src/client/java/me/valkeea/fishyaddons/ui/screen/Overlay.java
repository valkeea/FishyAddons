package me.valkeea.fishyaddons.ui.screen;

import me.valkeea.fishyaddons.compat.McApi;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class Overlay extends Screen {
    private final Screen parent;

    public Overlay(Screen parent) {
        super(Component.literal("Overlay"));
        this.parent = parent;
    }

    public void setWidget(AbstractWidget w) {
        super.addRenderableWidget(w);
        super.setFocused(w);
    }

    public void removeWidget(AbstractWidget w) {
        super.removeWidget(w);
    }

    @Override
    public void onClose() {
        if (this.parent != null) McApi.setScreen(this.parent);
    }
}
