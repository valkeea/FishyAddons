package me.valkeea.fishyaddons.tracker.profit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import me.valkeea.fishyaddons.tracker.profit.ChatChannel.ParseResult;
import net.minecraft.network.chat.Component;

final class SackChannel {
    private SackChannel() {}

    // Recent craft recipe component -> inverted count (consumed by parsed sack hover)
    private static final Map<String, Craft> activeCrafts = new HashMap<>();
    private static final Map<List<Component>, Long> seen = new HashMap<>();
    private static final long DEDUP_TTL_MS = 1000L;

    private static final Pattern HOVER_DROP_PATTERN = Pattern.compile(
        "\\s*(\\d{1,3}(?:,\\d{3})*)\\s+(.+?)(?:\\s*\\([^)]*\\ssack\\))?$",
        Pattern.CASE_INSENSITIVE
    );

    public static List<ParseResult> parseSackHoverEvent(List<Component> tooltipContent) {
        if (StorageTraffic.eventUreliable()) return new ArrayList<>();
        
        var added = findLeaf(tooltipContent, "Added items:");
        var removed = findLeaf(tooltipContent, "Removed items:");
        var results = new ArrayList<ParseResult>();
        if (added == null && removed == null) return results;

        var tooltipKey = List.copyOf(tooltipContent);
        long now = System.currentTimeMillis();
        Long last = seen.get(tooltipKey);
        if (last != null && (now - last) < DEDUP_TTL_MS) return results;

        seen.put(tooltipKey, now);
        return parse(added, removed);
    }

    private static Component findLeaf(List<Component> component, String content) {
        for (var comp : component) {
            if (comp.getString().contains(content)) return comp;
            for (var s : comp.getSiblings()) {
                var found = findLeaf(List.of(s), content);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void cleanup() {
        long now = System.currentTimeMillis();
        seen.entrySet().removeIf(entry -> (now - entry.getValue()) > DEDUP_TTL_MS * 2);
        activeCrafts.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
    }

    private static List<ParseResult> parse(Component addedT, Component removedT) {
        String addedStr = "";
        String removedStr = "";

        if (addedT != null) addedStr = addedT.getString();
        if (removedT != null) removedStr = removedT.getString();
        var results = new HashMap<String, Integer>();

        String[] lines = removedStr.split("\\n");
        for (String line : lines) {
            if (line.isBlank()) continue;
            var decr = parseLine(line.trim(), true);
            if (decr.n != 0) results.merge(decr.id, decr.n, Integer::sum);
        }

        lines = addedStr.split("\\n");
        for (String line : lines) {
            if (line.isBlank()) continue;
            var incr = parseLine(line.trim(), false);
            if (incr.n != 0) results.merge(incr.id, incr.n, Integer::sum);
        }

        var drops = new ArrayList<ParseResult>();
        for (var e : results.entrySet()) {
            int n = StorageTraffic.mergeOffset(e.getKey(), e.getValue(), StorageTraffic.Destination.SACK);
            if (n > 0) drops.add(new ParseResult(e.getKey(), n));
        }

        cleanup();
        return drops;
    }

    private static ParseResult parseLine(String line, boolean decrement) {
        var matcher = HOVER_DROP_PATTERN.matcher(line);
        if (!matcher.find()) return new ParseResult("", 0);

        try {
            var nStr = matcher.group(1).replace(",", "");
            int sackN = Integer.parseInt(nStr);
            var nameStr = matcher.group(2).trim();
            nameStr = ProfitUtil.cleanName(nameStr);
            if (isTrackableSackItem(nameStr)) {
                return new ParseResult(nameStr, reconcileRecipes(nameStr, decrement ? -sackN : sackN));
            }
        } catch (NumberFormatException _) {
            // Skip invalid quantity
        }
        return new ParseResult("", 0);
    }

    private static boolean isTrackableSackItem(String itemName) {
        return itemName != null && !itemName.trim().isEmpty();
    }

    private record Craft(Integer n, long timestamp) {
        // Usually in the immediate message, but an event could in some cases be queued already
        public boolean isExpired(long currentTime) {
            return currentTime - timestamp > 60 * DEDUP_TTL_MS;
        }
    }

    private static int reconcileRecipes(String itemName, int quantity) {
        long now = System.currentTimeMillis();
        var craft = activeCrafts.get(itemName);
        if (craft != null && craft.isExpired(now)) {
            activeCrafts.remove(itemName);
            craft = null;
        }
        if (craft != null) {
            var newCraft = activeCrafts.merge(itemName, new Craft(quantity, now), (oldCraft, nc) -> new Craft(oldCraft.n + nc.n, now));
            return Math.max(0, newCraft.n);
        }
        return quantity;
    }

    static void setActiveCrafts(Map<String, Integer> crafts) {
        long now = System.currentTimeMillis();
        activeCrafts.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        for (var entry : crafts.entrySet()) {
            activeCrafts.merge(ProfitUtil.cleanName(entry.getKey()), new Craft(entry.getValue(), now), (oldCraft, newCraft) -> new Craft(oldCraft.n + newCraft.n, now));
        }
    }

    static void registerCraft(String nameStr, int n) {
        long now = System.currentTimeMillis();
        activeCrafts.entrySet().removeIf(e -> e.getValue().isExpired(now) || e.getValue().n == 0);
        activeCrafts.merge(nameStr, new Craft(n, now), (oldCraft, nc) -> new Craft(oldCraft.n + nc.n, now));
    }
}
