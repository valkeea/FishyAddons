package me.valkeea.fishyaddons.processor.handlers;

import me.valkeea.fishyaddons.processor.ChatHandler;
import me.valkeea.fishyaddons.processor.ChatHandlerResult;
import me.valkeea.fishyaddons.processor.ChatMessageContext;
import me.valkeea.fishyaddons.tracker.profit.ProfitTracker;

public class TrackerHandler implements ChatHandler {
    
    @Override
    public int getPriority() {
        return 60;
    }
    
    @Override
    public String getHandlerName() {
        return "Tracker";
    }
    
    @Override
    public boolean shouldHandle(ChatMessageContext ctx) {
        return ctx.isSystemMessage();
    }
    
    @Override
    public ChatHandlerResult handle(ChatMessageContext ctx) {
        try {
            if (ProfitTracker.handleChat(ctx.getLowerCleanString())) return ChatHandlerResult.STOP;
            return ChatHandlerResult.CONTINUE;

        } catch (Exception e) {
            System.err.println("[FishyAddons] Error in Tracker handler: " + e.getMessage());
            return ChatHandlerResult.SKIP;
        }
    }
    
    @Override
    public boolean isEnabled() {
        return ProfitTracker.trackingChat();
    }
}
