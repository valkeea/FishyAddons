package me.valkeea.fishyaddons.tracker.profit;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import me.valkeea.fishyaddons.api.hypixel.PriceService;
import me.valkeea.fishyaddons.api.hypixel.PriceServiceManager;
import me.valkeea.fishyaddons.tool.ItemData;
import me.valkeea.fishyaddons.util.text.StringUtils;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.api.StringKey;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ProfitUtil {
    private ProfitUtil() {}
    private static final NumberFormat PRICE_FORMAT = NumberFormat.getNumberInstance();
    private static final NumberFormat SHORT_PRICE_FORMAT = NumberFormat.getCompactNumberInstance();

    public record ItemKey(String id, Component styled) {}
    public record Contents(String id, Component styled, String uuid, int n, long timeNs) {}

    /**
     * @param name The raw item name
     * @return The price, or estimated value if not found
     */
    public static double getPrice(String name) {
        if (name == null || name.trim().isEmpty()) {
            return 0.0;
        }

        String id = cleanName(name);
        var priceService = PriceServiceManager.getInstanceOrNull();
        if (priceService == null) return 0.0;
        
        double price = priceService.getPrice(id);
        if (price <= 0 && name.matches(".*\\b([1-9]|10)\\b$")) {
            price = getBookPrice(id, priceService);
        }

        return price <= 0 ? getEstimatedValue(id) : price;
    }

    // Books; dont assume the qualifier was included (caller may be a command)
    private static double getBookPrice(String id, PriceService priceService) {
        var ultimate = "enchantment ultimate " + id;
        double price = priceService.getPrice(ultimate);

        if (price <= 0) {
            var enchantment = "enchantment " + id;
            price = priceService.getPrice(enchantment);
        }

        return price;
    }

    static double getEstimatedValue(String itemName) {
        switch (itemName.toLowerCase()) {
            case "enchanted book":
                return 1.0;
            case "ender chestplate", "ender leggings", "ender boots", "ender helmet":
                return 10000.0;
            case "crown of greed":
                return 1000000.0;
            default:
                return 2.0;
        }
    }

    // -- Item Data --

    /**
     * Extract book name and styling from an ItemStack
     * @return ItemKey containing the styled component and tracked id
     */
    public static @Nullable ItemKey getBookInfo(ItemStack stack) {
        var enchantments = ItemData.extractEnchantments(stack);
        if (enchantments.isEmpty() || enchantments.size() > 1) return null;

        String id = enchantments.get(0).replace("_", " ").trim();
        String styledId = StringUtils.capitalize(id.replaceFirst("ultimate ", "").trim());
        var style = id.contains("ultimate")
            ? Style.EMPTY.withBold(true).withColor(ChatFormatting.LIGHT_PURPLE)
            : stack.getHoverName().getStyle();
        var styled = Component.literal(toRoman(styledId)).withStyle(style);

        id = "enchantment " + id;
        return new ItemKey(id, styled);
    }

    static Contents toContent(ItemStack item) {
        if (item == null || item.isEmpty()) item = Items.AIR.getDefaultInstance();
        return toContent(item, item.getHoverName().getString(), item.getCount());
    }

    static Contents toContent(@NotNull ItemStack stack, String name, int n) {
        name = name.endsWith(" x" + n) ? name.substring(0, name.lastIndexOf(" x" + n)).trim() : name;
        var bookInfo = stack.getItem() == Items.ENCHANTED_BOOK ? getBookInfo(stack) : null;
        var styled = bookInfo == null ? stack.getHoverName() : bookInfo.styled();
        var id = bookInfo == null ? name.toLowerCase() : bookInfo.id();
        var uuid = ItemData.extractUUID(stack);
        return new Contents(cleanName(id), styled, uuid, n, System.nanoTime());
    }

    // -- Ignored items --

    public static void ignoreItem(String id) {
        if (id == null || id.isBlank()) return;

        var parts = id.split(" ");
        if (parts.length > 1) {
            String last = parts[parts.length - 1];
            if (ARABIC_TO_ROMAN.containsValue(last)) {
                id = toArabic(id);
            }
        }
        // Not frequent enough to justify storing conversions along display lines
        String searchId = id.toLowerCase();
        var key = TrackedItemData.allItems().keySet().stream()
                .filter(k -> k.contains(searchId))
                .findFirst()
                .orElse(null);

        if (key == null) return;

        var ignored = Config.get(StringKey.PROFIT_IGNORED);
        var ignoredSet = new HashSet<>(Arrays.asList(ignored.split(",")));

        ignoredSet.add(key);
        ignoredSet.removeIf(String::isBlank);
        Config.set(StringKey.PROFIT_IGNORED, String.join(",", ignoredSet));
        TrackedItemData.removeItem(key, TrackedItemData.countFor(key));
    }

    // -- Formatting --
    
    public static String format(double price) {
        return price > 0.0 ? PRICE_FORMAT.format(price) : "0";
    }

    public static String formatShort(double price) {
        return price > 0.0 ? SHORT_PRICE_FORMAT.format(price) : "0";
    }

    static String toRoman(String s) {
        var parts = s.split(" ");
        if (parts.length < 2) return s;
        String n = parts[parts.length - 1];
        String base = String.join(" ", Arrays.copyOf(parts, parts.length - 1));
        return base + " " + ARABIC_TO_ROMAN.getOrDefault(n, n);
    }

    static String toArabic(String s) {
        var parts = s.split(" ");
        if (parts.length < 2) return s;
        String n = parts[parts.length - 1];
        String base = String.join(" ", Arrays.copyOf(parts, parts.length - 1));
        return base + " " + ARABIC_TO_ROMAN.entrySet().stream()
                .filter(entry -> entry.getValue().equals(n))
                .map(Map.Entry::getKey)
                .findFirst().orElse(n);
    }

    private static final Map<String, String> ARABIC_TO_ROMAN = Map.of(
        "1", "I", "2", "II", "3", "III", "4", "IV",
        "5", "V", "6", "VI", "7", "VII", "8", "VIII",
        "9", "IX", "10", "X"
    );

    static String cleanName(String name) {
        if (name == null) return "";
        String stripped = me.valkeea.fishyaddons.util.text.TextUtils.stripColor(name.toLowerCase());
        return stripped.replaceAll("\\s+", " ")
                .replaceAll("[^\\p{L}\\p{N}\\s-]", "").trim();
    }
}
