package me.valkeea.fishyaddons.tracker.profit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;

import me.valkeea.fishyaddons.api.hypixel.PriceServiceManager;
import me.valkeea.fishyaddons.hud.core.HudElementState;
import me.valkeea.fishyaddons.util.text.Color;
import me.valkeea.fishyaddons.util.text.StringUtils;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.api.DoubleKey;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class DisplayData {
    private DisplayData() {}
    private static boolean paused = false;
    private static boolean dirty = true;

    private record ItemValueData(String itemName, int n, double totalValue) {}

    public static void setDirty() {
        dirty = true;
        paused = false;
    }

    public static boolean dirty() {
        return (dirty && assertActive()) || !PriceServiceManager.isInitialized();
    }

    public static @NotNull List<Component> get(HudElementState state) {
        var allItems = sortedLines(TrackedItemData.allItems(), TrackedItemData.allPrices());
        if (allItems.isEmpty()) {
            dirty = false;
            return List.of();
        }

        var result = new ArrayList<Component>();
        allItems.forEach(l -> result.add(getLine(l, state.color())));
        dirty = false;
        return result;
    }

    /**
     * to-do: UptimeTracker pause dispatch
     * Currently this misses indicator changes if no other invalidation occurs
     */
    private static boolean assertActive() {
        boolean newPaused = TrackedItemData.isPaused();
        if (paused && newPaused) return false;
        paused = newPaused;
        return true;
    }

    private static Component getLine(ItemValueData data, int color) {
        var lineText = style(String.format("+%d ", data.n), Color.desaturateAndDarken(color, 0.3f))
            .append(style(enhance(data.itemName), Color.desaturate(color, 0.8f)));

        if (data.totalValue > 0) {
            lineText.append(literal(" §7("))
                .append(style(ProfitUtil.formatShort(data.totalValue), Color.brighten(color, 0.6f)))
                .append("§7)");
        }

        return lineText;
    }

    private static List<ItemValueData> sortedLines(Map<String, Integer> items, Map<String, Double> prices) {
        var known = new ArrayList<ItemValueData>();
        var unknown = new ArrayList<ItemValueData>();
        double minValue = Config.get(DoubleKey.FILTER_MIN_VALUE);

        items.entrySet().forEach(e -> {
            String id = e.getKey();
            int n = e.getValue();
            double unitPrice = prices.getOrDefault(id, 0.0);
            double totalValue = unitPrice * n;
            if (minValue > 0 && unitPrice > 0 && unitPrice < minValue) return;
            var ivd = new ItemValueData(id, n, totalValue);
            if (totalValue > 0) known.add(ivd);
            else unknown.add(ivd);
        });

        known.sort((a, b) -> Double.compare(b.totalValue, a.totalValue));
        unknown.sort((a, b) -> Integer.compare(b.n, a.n));

        var allItems = new ArrayList<ItemValueData>();
        allItems.addAll(known);
        allItems.addAll(unknown);

        return allItems;
    }

    public static @NotNull List<Component> getPlaceholder() {
        List<Component> lines = new ArrayList<>();
        lines.add(literal("Profit Tracker (5m)"));
        lines.add(literal("§b+3 §fRecombobulator 3000"));
        lines.add(literal("Items: §3"));
        lines.add(literal("Value: §b27m"));
        return lines;
    }

    public static Component titleLine(HudElementState state) {
        var profile = TrackerProfiles.getCurrentLoaded();
        var title = "default".equals(profile) ? "Profit Tracker" : profile;
        long uptime = TrackedItemData.getUptimeMinutes();

        var timeStr = uptime > 60
            ? String.format(" (%dh %dmin)", uptime / 60, uptime % 60)
            : String.format(" (%dmin)", uptime);

        return style(title, Color.saturate(state.color(), 0.9f)).append(timeStr)
            .append(style(" ●", paused ? Colors.DISABLED_RED : Colors.ENABLED_GREEN));
    }

    public static Component totalLine(HudElementState state) {
        double total = TrackedItemData.getTotalSessionValue();
        return style("Total: ", Color.saturate(state.color(), 0.9f))
                .append(style(ProfitUtil.formatShort(total), Color.brighten(state.color(), 0.6f)));
    }

    public static String enhance(String name) {
        if (name == null || name.isBlank()) return "";

        return name.startsWith("enchantment")
            ? enchanceBook(name)
            : StringUtils.capitalize(name);
    }

    private static String enchanceBook(String name) {
        name =  name.replaceFirst("enchantment ", "");
        if (name.startsWith("ultimate ")) {
            name = name.replaceFirst("ultimate ", "");
        }
        return ProfitUtil.toRoman(StringUtils.capitalize(name));
    }

    private static Component literal(String s) {
        return Component.literal(s);
    }

    private static MutableComponent style(String s, int color) {
        return Component.literal(s).withStyle(style -> style.withColor(color));
    }
}
