package me.valkeea.fishyaddons.tracker.profit;

import java.util.List;

import me.valkeea.fishyaddons.api.hypixel.PriceServiceManager;
import me.valkeea.fishyaddons.api.skyblock.SkyblockAreas.Island;
import me.valkeea.fishyaddons.event.impl.EnvironmentChangeEvent;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.tracker.collection.CollectionTracker;
import me.valkeea.fishyaddons.util.text.FromText;
import me.valkeea.fishyaddons.vconfig.annotation.VCInit;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import net.minecraft.network.chat.Component;

/**
 * <h4>General tracking for most areas and drop types;</h4>
 * <li>Shards from chat, rest from inventory and sack hoverevents</li>
 * <p>Excluded by area: Private Island, Dungeon, Unknown Areas</p>
 * <p>Excluded from inventory tracking: Critter Safari</p>
 */
@VCModule
public final class ProfitTracker {
    private static boolean trackableArea = false;
        
    public record ProfitConfig(boolean chat, boolean sack, boolean inventory,
        boolean notifyDrops, boolean priceTt, boolean hud)
    {}

    private static ProfitConfig config = new ProfitConfig(
        false, false, false, false, false, false
    );

    @VCInit
    public static void init() {
        FaEvents.ENVIRONMENT_CHANGE.register(ProfitTracker::refresh);
    }

    private static void refresh(EnvironmentChangeEvent e) {
        trackableArea = trackablearea(e.newIsland);
    }

    private static boolean trackablearea(Island is) {
        return is != Island.PRIVATE && is != Island.NA &&
            is != Island.DUNGEON && is != Island.DG_HUB;
    }

    @VCListener({
        BooleanKey.HUD_PROFIT_TRACKER, BooleanKey.ITEM_PRICE_TT,
        BooleanKey.HUD_COLLECTION, BooleanKey.TRACKER_NOTIS}
    )
    public static void refresh() {
        boolean hud = Config.get(BooleanKey.HUD_PROFIT_TRACKER);
        boolean collection = Config.get(BooleanKey.HUD_COLLECTION);
        boolean tt = Config.get(BooleanKey.ITEM_PRICE_TT);
        boolean notify = hud && Config.get(BooleanKey.TRACKER_NOTIS);
        boolean sack = hud || collection;
        boolean inventory = hud || collection || notify;

        if (!PriceServiceManager.isInitialized() && (hud || collection || tt)) {
            PriceServiceManager.initialize();
        }
        
        CollectionTracker.initIfNeeded(collection);
        TrackedItemData.init(hud || collection);
        config = new ProfitConfig(hud, sack, inventory, notify, tt, hud);
    }

    public static boolean trackingChat() { return config.chat && trackableArea;}
    public static boolean trackingSack() { return config.sack && trackableArea;}
    public static boolean trackingInventory() { return config.inventory && trackableArea;}
    public static boolean hud() { return config.hud && trackableArea;}
    public static boolean notifyDrops() { return config.notifyDrops;}
    public static boolean priceTt() { return config.priceTt;}
    
    public static void refreshPrices() {
        var service = PriceServiceManager.getInstanceOrNull();
        if (service != null ) service.refreshAllAsync();
    }

    public static void shutdown() {
        TrackerProfiles.clearDefault();
        PriceServiceManager.shutdown();
    }

    public static boolean handleChat(String s) {
        var result = ChatChannel.parseMessage(s);
        
        if (result != null) {
            if (result.coin()) TrackedItemData.addCoins(result.n);
            else handleDrop(result);
            return true;
        }

        return false;
    }

    private static void handleDrop(ChatChannel.ParseResult r) {
        if (r.pending()) InventoryChannel.registerNotifiedDrop(r.id);
        else TrackedItemData.addDrop(r.id, r.n);
    }

    public static boolean checkForHoverEvents(Component message) {
        var hoverEvent = FromText.findAllShowText(message);
        return !hoverEvent.isEmpty() && processSackHover(hoverEvent);
    }

    private static boolean processSackHover(List<Component> hoverText) {
        var sackDrops = SackChannel.parseSackHoverEvent(hoverText);
        if (!sackDrops.isEmpty()) {
            handleSackDrops(sackDrops);
            return true;
        } else return false;
    }

    private static void handleSackDrops(List<ChatChannel.ParseResult> drops) {
        if (config.hud && TrackedItemData.acceptsSack()) TrackedItemData.addDrops(drops);
        for (var drop : drops) {
            if (drop != null) {
                CollectionTracker.addDrop(drop.id, drop.n);
            }
        }
    }
    
    private ProfitTracker() {}
}
