package me.valkeea.fishyaddons.event.impl;

import me.valkeea.fishyaddons.event.BaseEvent;

public class EssenceGainEvent extends BaseEvent {
    public final String type;
    public final int amount;

    public EssenceGainEvent(String type, int amount) {
        this.amount = amount;
        this.type = type;
    }
}
