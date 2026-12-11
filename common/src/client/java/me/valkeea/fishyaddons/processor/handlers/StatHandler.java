package me.valkeea.fishyaddons.processor.handlers;

import me.valkeea.fishyaddons.processor.ChatHandler;
import me.valkeea.fishyaddons.processor.ChatHandlerResult;
import me.valkeea.fishyaddons.processor.ChatMessageContext;
import me.valkeea.fishyaddons.tracker.DianaStats;
import me.valkeea.fishyaddons.tracker.SafariStats;
import me.valkeea.fishyaddons.tracker.SlayerStats;
import me.valkeea.fishyaddons.tracker.fishing.ScStats;

public class StatHandler implements ChatHandler {
    
    @Override
    public int getPriority() {
        return 65;
    }
    
    @Override
    public String getHandlerName() {
        return "StatHandler";
    }
    
    @Override
    public boolean shouldHandle(ChatMessageContext context) {
        return context.isSkyblockMessage() && context.isSystemMessage();
    }
    
    @Override
    public ChatHandlerResult handle(ChatMessageContext context) {

        try {
            var cleanRaw = context.getLowerCleanString();
            SafariStats.handleChat(cleanRaw);
            if (DianaStats.getInstance().handleChat(cleanRaw)) return ChatHandlerResult.STOP;
            if (handleSlayer(context.getCleanString())) return ChatHandlerResult.STOP;            
            return ChatHandlerResult.CONTINUE;

        } catch (Exception e) {
            System.err.println("[FishyAddons] Error in UserStats handler: " + e.getMessage());
            return ChatHandlerResult.SKIP;
        }
    }

    private boolean handleSlayer(String message) {
        return SlayerStats.handleMsg(message);
    }
    
    @Override
    public boolean isEnabled() {
        return ScStats.isEnabled() || DianaStats.isEnabled() || SlayerStats.isEnabled() || SafariStats.isEnabled();
    }
}
