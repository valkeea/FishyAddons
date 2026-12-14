package me.valkeea.fishyaddons.tracker.profit;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.jetbrains.annotations.NotNull;

import me.valkeea.fishyaddons.api.hypixel.PriceServiceManager;
import me.valkeea.fishyaddons.event.EventGroup;
import me.valkeea.fishyaddons.event.impl.EssenceGainEvent;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.hud.elements.interactive.ProfitDisplay;
import me.valkeea.fishyaddons.tracker.monitoring.UptimeTracker;
import me.valkeea.fishyaddons.tracker.profit.TrackerProfiles.TrackerData;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.IntKey;
import me.valkeea.fishyaddons.vconfig.api.StringKey;

@VCModule
public final class TrackedItemData {
    private static final Map<String, Integer> itemCounts = new ConcurrentHashMap<>();
    private static final UptimeTracker uptime = new UptimeTracker(120, true);
    private static final AtomicLong assertedAt = new AtomicLong(0); // Guard for active gameplay
    private static final EventGroup events = new EventGroup();

    private static Set<String> ignored = new HashSet<>();
    private static double sessionCoins = 0.0;

    static void init(boolean v) {
        events.subscribe(v, () -> {
            events.addAll(
                () -> FaEvents.ESSENCE_GAIN.register(TrackedItemData::addEssence),
                () -> FaEvents.XP_GAIN.register(e -> {
                    if (!"Carpentry".equals(e.skill)) assertActivity();
                }));
        });
    }

    @VCListener(ints = IntKey.PROFIT_INACTIVITY_S)
    private static void onProfitInactivityChange(int s) {
        uptime.setThreshold(s);
    }

    @VCListener(strings = StringKey.PROFIT_IGNORED)
    private static void onExcludedItemsChange(String items) {
        ignored.clear();

        if (items != null && !items.isBlank()) {
            for (var i : items.split(",")) {
                if (i != null && !i.isBlank()) ignored.add(i);
            }
        }

        DisplayData.setDirty();
    }

    private static void assertActivity() {
        if (uptime.isPaused()) DisplayData.setDirty();
        uptime.keepAlive();
        assertedAt.set(System.currentTimeMillis());
    }

    /** Requires recent activity within the last 5 seconds to accept inventory drops. */
    public static boolean acceptsInventory() {
        return System.currentTimeMillis() - assertedAt.get() < 5000;
    }

    /** Requires recent activity within the last 30 seconds to accept sack drops. */
    public static boolean acceptsSack() {
        return System.currentTimeMillis() - assertedAt.get() < 30000;
    }

    /** If the supplied inactivity has passed since the tracker went inactive */
    public static boolean timePastAfk(int inactivityMs) {
        return System.currentTimeMillis() - uptime.getLastActiveMs()
            > (inactivityMs + uptime.getAfkThresholdMs());
    }

    public static boolean hasData() {
        return !itemCounts.isEmpty() || sessionCoins > 0;
    }
    
    public static void addDrop(String id, int n) {
        if (!(id == null || id.isBlank() || ignored.contains(id))) {
            uptime.keepAliveOrStart();
            itemCounts.merge(id, n, (oldVal, newVal) -> oldVal + newVal);
            DisplayData.setDirty();
        }
    }

    public static void addDrops(List<ChatChannel.ParseResult> drops) {
        if (drops != null && !drops.isEmpty()) {
            uptime.keepAliveOrStart();
            for (var drop : drops) {
                if (!(drop == null || drop.id.isBlank() || ignored.contains(drop.id))) {
                    itemCounts.merge(drop.id, drop.n, (oldVal, newVal) -> oldVal + newVal);
                }
            }
            DisplayData.setDirty();
        }
    }

    public static void addCoins(double coinAmount) {
        sessionCoins += coinAmount;
        DisplayData.setDirty();
    }

    private static void addEssence(EssenceGainEvent e) {
        var id = "essence " + e.type.toLowerCase();
        addDrop(id, e.amount);
        assertedAt.set(System.currentTimeMillis());
    }

    /** Get prices for all tracked items. */
    public static Map<String, Double> allPrices() {
        
        var ids = allItems().keySet();
        var results = new HashMap<String, Double>();
        if (ids == null || ids.isEmpty()) return results;
        
        List<String> normalized = ids.stream().map(TrackedItemData::clean).toList();
        
        var service = PriceServiceManager.getInstanceOrNull();
        if (service != null) {

            var data = service.getPrices(normalized);
            for (var e : data.entrySet()) {
                double price = e.getValue();
                if (price <= 0) price = ProfitUtil.getEstimatedValue(e.getKey());
                if (price > 0) results.put(e.getKey(), price);
            }
        }
        
        return results;
    }

    public static String ratePerHour() {
        return ProfitUtil.format(uptime.isStarted()
            ? getTotalSessionValue() / Math.max(1, getUptimeMinutes()) * 60.0
            : 0.0);
    }

    /**
     * Get the total session value including coins and all tracked items.
     */
    public static double getTotalSessionValue() {
        double totalValue = sessionCoins;
        
        for (var e : itemCounts.entrySet()) {
            String id = e.getKey();
            int n = e.getValue();
            double unitPrice = ProfitUtil.getPrice(id);
            totalValue += unitPrice * n;
        }
        return totalValue;
    }

    public static double getSessionCoins() {
        return sessionCoins;
    }

    /** Get the total number of items tracked */
    public static int plainCount() {
        return itemCounts.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Get the quantity of a specific item */
    public static int countFor(String id) {
        return itemCounts.getOrDefault(clean(id), 0);
    }

    /**
     * Remove a specific quantity of an item from the tracked data
     * @param id The tracker id of the item to remove
     * @param n The quantity to remove
     */
    public static void removeItem(String id, int n) {
        if (id == null || id.trim().isEmpty() || n <= 0) return;
        
        itemCounts.merge(id, -n, Integer::sum);
        if (itemCounts.getOrDefault(id, 0) <= 0) {
            itemCounts.remove(id);
        }

        TrackerProfiles.saveProfile();
        DisplayData.setDirty();
    }

    public static double coinsOnly() {
        return sessionCoins;
    }
    
    public static Map<String, Integer> allItems() {
        return new HashMap<>(itemCounts);
    }

    public static void setSession(@NotNull TrackerData data) {
        clear();
        itemCounts.putAll(data.itemCounts());
        sessionCoins = data.coins();
        long now = System.currentTimeMillis();
        uptime.setStartAt(now - (data.uptime() > 0 ? data.uptime() : 0));
        uptime.setLastActiveAt(now);
        DisplayData.setDirty();
    }
    
    public static void clearAll() {
        clear();
        DisplayData.setDirty();
    }

    private static void clear() {
        itemCounts.clear();
        sessionCoins = 0.0;
        uptime.reset(true);
        StorageTraffic.clear();
        ProfitDisplay.resetVisible();
    }

    static long getLastActive() { return uptime.getLastActiveMs();}
    static long getPausedTime() { return uptime.getDowntimeMs();}
    public static long getStart() { return uptime.getStart();}
    public static long getUptimeMinutes() { return uptime.getUptimeMinutes();}
    public static long getUptimeMs() { return uptime.getUptimeMs();}
    public static boolean isPaused() { return uptime.isPaused();}
    public static long getInactiveMinutes() { return uptime.getCurrentDowntimeMs() / (60 * 1000L);}

    private static String clean(String name) {
        return ProfitUtil.cleanName(name);
    }

    private TrackedItemData() {}
}
