package me.valkeea.fishyaddons.processor.handlers;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

import me.valkeea.fishyaddons.event.impl.EssenceGainEvent;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.event.impl.XpGainEvent;
import me.valkeea.fishyaddons.processor.ChatHandler;
import me.valkeea.fishyaddons.processor.ChatHandlerResult;
import me.valkeea.fishyaddons.processor.ChatMessageContext;

public class OverlayHandler implements ChatHandler {
    private final long msgVisibilityMs = 1050;
    private final Map<String, String> lastSeenProgress = new HashMap<>();
    private final AtomicLong lastSeenEssence = new AtomicLong();

    private static final Pattern XP_PATTERN = Pattern.compile(
        "\\+(\\d{1,3}(,\\d{3})*(\\.\\d{1,2})?) ([A-Z][a-z]+) \\(([^)]+)\\)"
    );

    private static final Pattern ESSENCE_PATTERN = Pattern.compile(
        "\\+(\\d{1,3}(,\\d{3})*(\\.\\d{1,2})?) ([A-Z][a-z]+) Essence"
    );

    @Override
    public int getPriority() {
        return 55;
    }
    
    @Override
    public String getHandlerName() {
        return "Overlay";
    }
    
    @Override
    public boolean shouldHandle(ChatMessageContext ctx) {
        return ctx.isOverlay();
    }
    
    @Override
    public ChatHandlerResult handle(ChatMessageContext ctx) {
        var clean = ctx.getCleanString();
        if (!clean.contains("+")) return ChatHandlerResult.CONTINUE;
        try {
            if (findXp(clean)) return ChatHandlerResult.STOP;
            if (findEssence(clean, ctx.getTimestamp())) return ChatHandlerResult.STOP;
            return ChatHandlerResult.CONTINUE;
            
        } catch (Exception e) {
            System.err.println("[FishyAddons] Error in Overlay handler: " + e.getMessage());
            return ChatHandlerResult.SKIP;
        }
    }
    
    private boolean findXp(String clean) {
        var m = XP_PATTERN.matcher(clean);
        if (m.find()) {
            
            var type = m.group(4);
            var progStr = m.group(5);
            if (type != null && progStr != null) {
                if (progStr.equals(lastSeenProgress.get(type))) return true;

                lastSeenProgress.put(type, progStr);
                FaEvents.XP_GAIN.fire(new XpGainEvent(type, progStr));
                return true;
            }
        }
        return false;
    }

    private boolean findEssence(String clean, long now) {
        var m = ESSENCE_PATTERN.matcher(clean);
        if (m.find()) {

            var nStr = m.group(1).replace(",", "");
            try {
                var n = Integer.parseInt(nStr);
                var type = m.group(4);
                if (now - lastSeenEssence.get() > msgVisibilityMs) {
                    lastSeenEssence.set(now);
                    FaEvents.ESSENCE_GAIN.broadcast(new EssenceGainEvent(type, n));
                    return true;
                }
            } catch (NumberFormatException _) {
                System.err.println("[FishyAddons] Error parsing essence amount: " + nStr);
            }
        }
        return false;
    }

    @Override
    public boolean isEnabled() {
        return FaEvents.XP_GAIN.hasListeners() || FaEvents.ESSENCE_GAIN.hasListeners();
    }
}
