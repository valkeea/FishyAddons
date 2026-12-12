package me.valkeea.fishyaddons.tracker.profit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.event.impl.ScreenCloseEvent;
import me.valkeea.fishyaddons.tracker.profit.InventoryChannel.PendingDelta;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil.Contents;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public final class ContainerData {
    public record StrongKey(String id, String uuid, Component styled) {}
    private static final Object2IntArrayMap<StrongKey> container = new Object2IntArrayMap<>(54);
    private static String stored = "";
    private static int hash;

    public static void init() {
        FaEvents.SCREEN_CLOSE.register(ContainerData::reset);
    }

    public static int getHash() {
        return hash;
    }

    public static boolean hasSackData() {
        return !container.isEmpty() && stored.endsWith("Sack") && hash != 0;
    }

    public static Object2IntArrayMap<StrongKey> getSackEntries() {
        return hasSackData() ? new Object2IntArrayMap<>(container) : new Object2IntArrayMap<>();
    }

    /**
     * Cross reference a pending delta with the current container data to determine the adjusted net value.
     */
    static int fromExternalSource(String id, PendingDelta d) {
        if (container.isEmpty()) return d.net();
        boolean hasUuid = !d.uuid().isBlank();
        int storedN = 0;
        for (var entry : container.object2IntEntrySet()) {
            var key = entry.getKey();
            if (hasUuid && key.uuid().equals(d.uuid())) return 0;
            if (!hasUuid && key.id().equals(id)) storedN += entry.getIntValue();
        }

        return hasUuid ? d.net() : Math.max(0, d.net() - storedN);
    }

    public static void reset(ScreenCloseEvent e) {
        stored = "";
        container.clear();
        hash = 0;
    }

    /**
     * Initialize container data with the contents of the given chest.
     */
    public static void init(Container chest) {
        if (enabled() && chest != null) {

            var title = McApi.screen() != null ? McApi.screen().getTitle() : null;
            var pending = title != null ? title.getString() : stored;
            var pendingHash = chest.hashCode();

            container.clear();
            for (var iterator = chest.iterator(); iterator.hasNext();) {
                var stack = iterator.next();
                if (stack != null && !stack.isEmpty()) {
                    adjust(toContent(stack, pending), 1);
                }
            }

            stored = pending;
            hash = pendingHash;
        }
    }

    private static void adjust(Set<Contents> content, int sign) {
        for (var c : content) {
            var key = new StrongKey(c.id(), c.uuid(), c.styled());
            int count = container.getOrDefault(key, 0) + sign * c.n();
            if (count > 0) container.put(key, count);
            else container.removeInt(key);
        }
    }

    private static Set<Contents> toContent(ItemStack stack, String open) {
        int n;
        String name = stack.getHoverName().getString();
        String id = name.toLowerCase();

        if (open.contains("Stash")) {
            var info = stripAndGetN(name);
            id = info.getKey();
            n = info.getValue();
        } else if (open.endsWith("Sack")) {
            if (open.contains("Runes")) return parseRunes(stack, name);
            if (open.contains("Gemstones")) return parseGems(stack, name);
            else n = getSackStoredN(stack);
        } else {
            n = stack.getCount();
        }

        return Set.of(ProfitUtil.toContent(stack, id, n));
    }

    private static Map.Entry<String, Integer> stripAndGetN(String name) {
        int xIndex = name.lastIndexOf(" x");
        if (xIndex == -1) return Map.entry(name, 1);
        var itemName = name.substring(0, xIndex);
        try {
            var quantity = Integer.parseInt(name.substring(xIndex + 2));
            return Map.entry(itemName.toLowerCase().replace(" ", ""), quantity);
        } catch (NumberFormatException _) {
            return Map.entry(itemName.toLowerCase(), 1);
        }
    } 

    private static int getSackStoredN(ItemStack stack) {
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return 0;

        var tt = lore.lines(); // Stored: 12,010/22.2k
        if (tt.size() < 3) return 0;

        int targetIdx = -1;
        String lineStr = null;
        for (int i = 0; i < tt.size(); i++) {
            var line = tt.get(i).getString();
            if (line.contains("Stored: ")) {
                targetIdx = i;
                lineStr = line;
                break;
            }
        }

        if (targetIdx <= 0 || targetIdx >= tt.size()) return 0;

        int start = lineStr.indexOf("Stored: ") + 8;
        int end = lineStr.indexOf("/", start);
        if (start != -1 && end != -1) {
            try {
                return Integer.parseInt(lineStr.substring(start, end).replace(",", ""));
            } catch (NumberFormatException _) {
                return 0;
            }
        }

        return 0;
    }

    private static Set<Contents> parseRunes(ItemStack stack, String name) {
        return Set.copyOf(getTieredN(stack, clean(name), ContainerData::parseRuneLore));
    }

    private static Set<Contents> parseGems(ItemStack stack, String name) {
        return Set.copyOf(getTieredN(
            stack, clean(name),
            ContainerData::parseGemLore)
        );
    }

    private static List<Contents> getTieredN(ItemStack stack, String name, Parser parser) {
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return List.of();
        
        var tt = lore.lines();
        if (tt.isEmpty()) return List.of();

        var result = new ArrayList<Contents>();
        var style = stack.getHoverName().getStyle();
        if (style == null) return List.of();

        for (var line : tt) {
            var cont = parser.parse(style, name, line.getString());
            if (cont != null) result.add(cont);
        }
        return result;
    }

    private static Contents parseRuneLore(Style style, String name, String lineStr) {
        int start = lineStr.indexOf(": ");
        if (start == -1) return null;

        int end = lineStr.indexOf("/", start); // III: 12,010/20,000
        if (end == -1) return null;

        var tier = lineStr.substring(0, start).trim();
        if (end != -1) {
            try {
                return new Contents(
                    (name + " " + tier).toLowerCase(),
                    Component.literal(name + " " + tier).setStyle(style), "",                 
                    Integer.parseInt(lineStr.substring(start + 2, end).replace(",", "")), 0);
            } catch (NumberFormatException _) {
                return null;
            }
        }
        return null;
    }

    private static Contents parseGemLore(Style style, String name, String lineStr) {
        if (name.contains("Gemstones")) {
            return parseTieredGems(style, name.replace("Gemstones", "Gemstone"), lineStr);
        } else {
            return parseGem(style, name, lineStr);
        }

    }

    private static Contents parseGem(Style style, String name, String lineStr) {
        if (!lineStr.contains("Amount: ")) return null;

        int colonIdx = lineStr.indexOf(": ");
        if (colonIdx == -1) return null;

        int start = colonIdx + 2;
        if (start == -1) return null;

        int end = lineStr.length(); // Amount: 33,410
        try {
            int value = Integer.parseInt(lineStr.substring(start, end).replace(",", ""));
            return new Contents(
                (name).toLowerCase(),
                Component.literal(name).setStyle(style), "",
                value, 0);
        } catch (NumberFormatException _) {
            return null;
        }
    }

    private static Contents parseTieredGems(Style style, String name, String lineStr) {
        int colonIdx = lineStr.indexOf(": ");
        if (colonIdx == -1) return null;

        int start = colonIdx + 2;
        if (start == -1) return null;

        int end = lineStr.indexOf(" (", start); // Fine: 33,410 (333,000)
        if (end == -1) return null;

        var tier = lineStr.substring(0, colonIdx).trim();
        try {
            int value = Integer.parseInt(lineStr.substring(start, end).replace(",", ""));
            return new Contents(
                (tier + " " + name).toLowerCase(),
                Component.literal(tier + " " + name).setStyle(style), "",                 
                value, 0);
        } catch (NumberFormatException _) {
            return null;
        }
    }

    static String clean(String name) {
        if (name == null) return "";
        return name.replaceAll("\\s+", " ")
                .replaceAll("[^\\p{L}\\p{N}\\s-]", "").trim();
    }
    
    private static boolean enabled() {
        return ProfitTracker.trackingInventory() || Config.get(BooleanKey.HUD_SACK_DISPLAY);
    }

    @FunctionalInterface
    private interface Parser {
        Contents parse(Style style, String name, String lineStr);
    }

    private ContainerData() {}
}
