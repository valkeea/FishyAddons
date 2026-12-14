package me.valkeea.fishyaddons.command.handler;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import me.valkeea.fishyaddons.api.hypixel.PriceService;
import me.valkeea.fishyaddons.command.CommandBuilderUtils;
import me.valkeea.fishyaddons.command.GatedGreedyString;
import me.valkeea.fishyaddons.tracker.profit.DisplayData;
import me.valkeea.fishyaddons.tracker.profit.ProfitTracker;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil;
import me.valkeea.fishyaddons.tracker.profit.TrackedItemData;
import me.valkeea.fishyaddons.tracker.profit.TrackerProfiles;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.util.text.ChatButton;
import me.valkeea.fishyaddons.util.text.StringUtils;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.api.StringKey;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

public final class FpRoot implements CommandHandler {
    
    @Override
    public String[] getRootNames() {
        return new String[]{"profit", "fp"};
    }
    
    @Override
    public void register(LiteralArgumentBuilder<FabricClientCommandSource> builder) {
        builder
            .then(toggleCmd())
            .then(statsCmd())
            .then(refreshCmd())
            .then(clearCmd())
            .then(ignoredCmd())
            .then(typeCmd())
            .then(priceCmd())
            .then(profileCmd())
            .then(restoreCmd())
            .executes(ctx -> {
                FishyNotis.fp();
                return 1;
            });
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> toggleCmd() {
        return literal("toggle").executes(ctx -> handleToggle() ? 1 : 0);
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> statsCmd() {
        return literal("stats").executes(ctx -> handleStats() ? 1 : 0);
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> refreshCmd() {
        return literal("refresh").executes(ctx -> handleRefresh() ? 1 : 0);
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> clearCmd() {
        return literal("clear").executes(ctx -> handleClear() ? 1 : 0);
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> ignoredCmd() {
        return literal("ignored").executes(ctx -> handleIgnored() ? 1 : 0);
    }
    
    private static final String PROFILE = "profile";
    private static final String PRICE = "price";
    private static final String DELETE = "delete";
    private static final String RESTORE = "restore";
    private static final String INSTA = "insta_sell";
    private static final String OFFER = "sell_offer";
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> typeCmd() {
        return literal("type")
            .then(literal(INSTA).executes(ctx -> handlePriceType(new String[]{"type", INSTA}) ? 1 : 0))
            .then(literal(OFFER).executes(ctx -> handlePriceType(new String[]{"type", OFFER}) ? 1 : 0))
        .executes(ctx -> handlePriceType(new String[]{"type"}) ? 1 : 0);
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> priceCmd() {
        return literal(PRICE).then(ClientCommands.argument("item", StringArgumentType.greedyString())
            .executes(ctx -> {
                var item = StringArgumentType.getString(ctx, "item");
                return handlePrice(new String[]{PRICE, item}) ? 1 : 0;
            }))
        .executes(ctx -> handlePrice(new String[]{PRICE}) ? 1 : 0);
    }
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> profileCmd() {
        return literal(PROFILE).then(literal(DELETE).then(ClientCommands.argument(PROFILE, StringArgumentType.greedyString())
            .executes(ctx -> {
                var profileName = StringArgumentType.getString(ctx, PROFILE);
                return handleProfile(new String[]{PROFILE, DELETE, profileName}) ? 1 : 0;
            })))
        .then(ClientCommands.argument("name", GatedGreedyString.excluding(Set.of(DELETE)))
            .executes(ctx -> {
                var profileName = StringArgumentType.getString(ctx, "name");
                return handleProfile(new String[]{PROFILE, profileName}) ? 1 : 0;
            }))
        .executes(ctx -> {
            sendProfileClickable();
            return 1;
        });
    }

    private static final String ALL = "all";
    
    private static LiteralArgumentBuilder<FabricClientCommandSource> restoreCmd() {
        return literal(RESTORE).then(literal(ALL)
            .executes(ctx -> handleRestore(new String[]{RESTORE, ALL}) ? 1 : 0))
        .then(ClientCommands.argument("item", GatedGreedyString.excluding(Set.of(ALL)))
            .executes(ctx -> {
                var item = StringArgumentType.getString(ctx, "item");
                return handleRestore(new String[]{RESTORE, item}) ? 1 : 0;
            }))
        .executes(ctx -> handleRestore(new String[]{RESTORE}) ? 1 : 0);
    }

    private static boolean handleToggle() {
        boolean newState = !Config.get(BooleanKey.HUD_PROFIT_TRACKER);
        Config.set(BooleanKey.HUD_PROFIT_TRACKER, newState);
        if (newState && TrackerProfiles.hasJsonFile()) TrackerProfiles.loadFromJson();
        FishyNotis.toggle("Profit Tracker", newState);
        return true;
    }

    private static boolean handlePriceType(String[] args) {
        var cmdArgs = new CommandBuilderUtils.CommandArgs(args);
        if (!cmdArgs.has(1)) {
            FishyNotis.themed("Usage: /fp type §3<insta_sell | sell_offer>");
            return false;
        }

        String newType = cmdArgs.get(1).equals(INSTA) ? "sellPrice" : "buyPrice";
        PriceService.setPriceType(newType);
        Config.set(StringKey.PRICE_TYPE, newType);
        DisplayData.setDirty();
        FishyNotis.alert(String.format("§bPrice type set to §3%s", newType));
        return true;
    }

    private static boolean handleClear() {
        TrackedItemData.clearAll();
        FishyNotis.notice("Profit Tracker data cleared");
        return true;
    }

    private static boolean handleStats() {
        var items = TrackedItemData.allItems();
        if (items.isEmpty()) {
            FishyNotis.alert("§7No items tracked this session.\n" +
            "Use §3/fp toggle §7to enable, §3/fp §7to see available commands.");
            return false;
        }

        long uptime = TrackedItemData.getUptimeMs();
        int totalItems = TrackedItemData.plainCount();
        double totalValue = TrackedItemData.getTotalSessionValue();
        if (TrackedItemData.getUptimeMs() <= 0 || totalValue <= 0) {
            FishyNotis.alert("§7No activity recorded yet.");
            return false;
        }

        uptime /= 1000 * 60;
        var uptimeStr = String.format("§7Playtime: §3%d h %02d min", uptime / 60, uptime % 60);
        FishyNotis.themed("\u03b1 Profit Tracker Stats \u03b1");
        if (TrackedItemData.isPaused()) {
            long inactiveMinutes = TrackedItemData.getInactiveMinutes();
            uptimeStr += String.format(" §8(paused for %d min)", inactiveMinutes);
        }
        
        var valueStr = formatCoins(totalValue);
        FishyNotis.alert(uptimeStr + String.format("\n§7Total items: §3%d", totalItems) +
            String.format("\n§7Value: §e%s", valueStr) +
            String.format("\n§7Per hour: §e%s", formatCoins(totalValue / Math.max(1, uptime) * 60)) +
            String.format("\n§7Top items (by value):", valueStr)
        );

        record ItemDisplayData(String id, int n, double unit, double total) {}

        items.entrySet().stream()
            .map(e -> {
                var id = e.getKey();
                int n = e.getValue();
                double unit = ProfitUtil.getPrice(id);
                return new ItemDisplayData(id, n, unit, unit * n);
            })
            .filter(data -> data.total > 0)
            .sorted((a, b) -> Double.compare(b.total, a.total)).limit(5)
            .forEach(data -> {
                FishyNotis.alert(
                    String.format("  §a+%d §f%s §7(§e%s§7 each, §b%s§7 total)", 
                    data.n, StringUtils.capitalize(data.id),
                    ProfitUtil.format(data.unit),
                    formatCoins(data.total)));
            });
        
        return true;
    }

    private static boolean handleRefresh() {
        FishyNotis.notice("§b§oRefreshing prices...");        
        ProfitTracker.refreshPrices();
        return true;
    }
    
    private static boolean handleProfile(String[] args) {
        var cmdArgs = new CommandBuilderUtils.CommandArgs(args);
        if (!cmdArgs.has(1)) {
            sendProfileClickable();
            return true;
        }

        if (cmdArgs.matches(1, DELETE)) return profileDelete(cmdArgs);
        else return profileSwitchOrCreate(cmdArgs.get(1));
    }

    private static boolean profileDelete(CommandBuilderUtils.CommandArgs args) {
        if (!args.has(2)) {
            FishyNotis.themed("Usage: §7/fp profile delete §b<name>");
            return false;
        }

        if ("default".equals(args.get(2))) {
            FishyNotis.alert("§7Profile '§8default§7' cannot be deleted: cleared current session");
            TrackedItemData.clearAll();
        } else {
            var target = args.get(2);
            if (!TrackerProfiles.deleteProfile(target)) {
                FishyNotis.alert("§cProfile '§7" + target + "§c' not found or cannot be deleted");
            }
        }
        return true;
    }

    private static boolean profileSwitchOrCreate(String name) {
        if (!Config.get(BooleanKey.HUD_PROFIT_TRACKER)) Config.set(BooleanKey.HUD_PROFIT_TRACKER, true);
        if (name.equals(TrackerProfiles.getCurrentLoaded())) {
            FishyNotis.send(Component.literal("§7Already using profile: §3" + name));
            return true;
        }

        if (TrackerProfiles.getAvailable().contains(name)) {
            TrackerProfiles.setCurrentProfile(name);
            FishyNotis.send(Component.literal("§7Switched to profile: §3" + name));
        } else {
            FishyNotis.alert(TrackerProfiles.createProfile(name, true)
                ? "§7Created and switched to new profile: §a" + name
                : "§7Failed to create profile: §c" + name
            );
        }
        return true;
    }

    private static void sendProfileClickable() {
        var current = TrackerProfiles.getCurrentLoaded();
        var available = TrackerProfiles.getAvailable();

        FishyNotis.alert(
            "§b§lCurrent Profile: §3" + current +
            "\n§7Click chat to switch to an existing profile");

        for (var profile : available) {
            var marker = profile.equals(current) ? "§a▶ " : "§8  ";
            FishyNotis.alert(Component.literal(marker + "§7"  + profile)
                .withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/fp profile " + profile))));
        }

        FishyNotis.alert("§3  /fp profile <name> §8- §bSwitch to or create profile" +
            "\n§3  /fp profile §8- §bList all profiles");
    }

    private record PriceQuery(int n, String itemName, boolean valid) {}    

    private static boolean handlePrice(String[] args) {
        var cmdArgs = new CommandBuilderUtils.CommandArgs(args);
        
        if (!cmdArgs.has(1)) {
            FishyNotis.alert("§cUsage: /fp price <amount> <item>");
            return false;
        }

        var query = parsePriceArgs(cmdArgs.get(1));
        if (!query.valid) return false;

        FishyNotis.alert(Component.literal(query.n > 1 
                ? String.format("§bPrice for §3%dx %s", query.n, query.itemName)
                : String.format("§bPrice for §3%s", query.itemName)
        ));
        handlePrice(ProfitUtil.getPrice(query.itemName), query.n);
        return true;
    }

    private static PriceQuery parsePriceArgs(String arg) {
        String[] splitArgs = arg.split(" ");
        int n = 1;
        int startIdx = 0;

        if (splitArgs.length > 1) {
            try {
                n = Integer.parseInt(splitArgs[0]);
                if (n <= 0) {
                    FishyNotis.send("§cAmount must be a positive number");
                    return new PriceQuery(1, "", false);
                }

                startIdx = 1;
                if (splitArgs.length < 2) {
                    FishyNotis.send("§cUsage: /fp price <amount> <item>");
                    return new PriceQuery(1, "", false);
                }
            } catch (NumberFormatException _) {
                n = 1;
                startIdx = 0;
            }
        }

        var itemName = new StringBuilder();
        for (int i = startIdx; i < splitArgs.length; i++) {
            if (i > startIdx) itemName.append(" ");
            itemName.append(splitArgs[i]);
        }

        return new PriceQuery(n, itemName.toString(), true);
    }

    private static void handlePrice(double value, int n) {
        if (value > 0) {
            FishyNotis.alert(Component.literal(String.format("§7§e%s", ProfitUtil.format(value)))
            .append(n > 1
                ? Component.literal(String.format("§7Total for %dx: §e%s", n, ProfitUtil.format(value * n)))
                : Component.empty()));
        } else {
            FishyNotis.alert(Component.literal("§cNo price data found"));
        }
    }
    
    private static boolean handleIgnored() {
        var ignored = getIgnoredItems();
        if (ignored.isEmpty()) {
            FishyNotis.alert(Component.literal("§7No items are currently ignored"));
            return true;
        }
        
        FishyNotis.themed("\u03b1 Ignored Items \u03b1");
        
        for (var item : ignored) {
            var displayed = StringUtils.capitalize(item);
            FishyNotis.alert(Component.literal(" §8[§a⟳§8] §f" + displayed)
                .withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/fp restore " + item))));
        }

        var restoreAll = ChatButton.create("/fp restore all", "§dRestore All Items");
        FishyNotis.alert(restoreAll);
        
        return true;
    }
    
    private static boolean handleRestore(String[] args) {
        var cmdArgs = new CommandBuilderUtils.CommandArgs(args);
        if (!cmdArgs.has(1)) {
            FishyNotis.alert("§cUsage: /fp restore <item_name> or /fp restore all");
            return false;
        }
        
        var target = cmdArgs.get(1);
        if (ALL.equals(target)) {
            restoreAllIgnored();
            return true;
        }
        
        if (target.startsWith("\"") && target.endsWith("\"")) {
            target = target.substring(1, target.length() - 1);
        }
        
        if (!getIgnoredItems().contains(target)) {
            var displayName = StringUtils.capitalize(target);
            FishyNotis.alert(Component.literal("§c" + displayName + " is not in the ignored list"));
            return false;
        }
        
        restoreIgnored(target);
        return true;
    }

    private static void restoreIgnored(String itemName) {
        var ignored = new HashSet<>(
            Arrays.asList(Config.get(StringKey.PROFIT_IGNORED).split(",")));

        ignored.remove(itemName);
        ignored.removeIf(String::isBlank);

        Config.set(StringKey.PROFIT_IGNORED, String.join(",", ignored));
        FishyNotis.alert(Component.literal("§7Restored §r" + StringUtils.capitalize(itemName)
            + "§8§o.\nFuture drops of this item will be tracked."
            ).withColor(Colors.ENABLED_GREEN));
    }

    private static void restoreAllIgnored() {
        var ignored = Config.get(StringKey.PROFIT_IGNORED);
        if (ignored.isEmpty()) {
            FishyNotis.notice("No ignored items to restore");
            return;
        }
        Config.set(StringKey.PROFIT_IGNORED, "");
        FishyNotis.alert(
            Component.literal("Restored all ignored items.\n§8§oFuture drops of these items will be tracked.")
            .withColor(Colors.ENABLED_GREEN));
    }

    private static Set<String> getIgnoredItems() {
        var ignored = Config.get(StringKey.PROFIT_IGNORED);
        return ignored.isBlank() ? new HashSet<>() : new HashSet<>(Arrays.asList(ignored.split(",")));
    }

    private static String formatCoins(double coins) {
        return ProfitUtil.formatShort(coins);
    }    

    private static LiteralArgumentBuilder<FabricClientCommandSource> literal(String name) {
        return ClientCommands.literal(name);
    }
}
