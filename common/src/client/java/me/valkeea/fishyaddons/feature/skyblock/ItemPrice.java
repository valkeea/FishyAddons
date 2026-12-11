package me.valkeea.fishyaddons.feature.skyblock;

import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import me.valkeea.fishyaddons.api.skyblock.GameMode;
import me.valkeea.fishyaddons.api.skyblock.Rarity;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil;
import me.valkeea.fishyaddons.util.Keyboard;
import me.valkeea.fishyaddons.util.text.FromText;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ItemPrice {
    private static final Map<String, Double> seen = new HashMap<>();
    private static final int MAX_SIZE = 50;

    /**
     * Get the price of an item stack, formatted for tooltip display
     */
    public static @Nullable Component getTooltipLine(ItemStack stack) {
        if (!(GameMode.skyblock() && Config.get(BooleanKey.ITEM_PRICE_TT))) return null;

        var id = stack.getHoverName().getString();
        if (id == null || id.isEmpty()) return null;

        var n = stack.getCount();
        id = handleSpecialCases(id, stack, n);

        double price = seen.computeIfAbsent(id, ProfitUtil::getPrice);
        if (seen.size() > MAX_SIZE) seen.clear();
        if (invalidPrice(n, price)) return null;

        boolean mul = stack.getCount() > 1 && Keyboard.isShiftDown();
        var value = ProfitUtil.format(mul ? price * n : price);

        return Component.literal("§6" + value + (mul ? " §8(" + n + "x)" : ""));
    }

    private static boolean invalidPrice(int n, double price) {
        int relevantCutoff = 100;
        double highestValid = 2.1;
        return (n == 1 && price < relevantCutoff) || price < highestValid;
    }

    /**
     * Workaround for now to manually add rarity to the name string when necessary,
     * or extract the enchantment from lore.
     */
    private static String handleSpecialCases(String id, ItemStack stack, int n) {

        if (stack.getItem() == Items.ENCHANTED_BOOK) {
            var bookInfo = ProfitUtil.getBookInfo(stack);
            if (bookInfo != null) {
                id = bookInfo.id();
            }
        }

        if (id.startsWith("[Lvl") || id.contains("Exp Boost")) {
            var rarity = getRarityTier(stack.getHoverName());
            id = rarity + id;
        }
        
        return id.endsWith(" x" + n) ? id.substring(0, id.lastIndexOf(" x" + n)).trim() : id;
    }

    public static String getRarityTier(Component text) {
        var color = FromText.findFirstTextColor(text, ItemPrice::isRarityColor);
        var def = "common ";
        if (color == null) return def;

        var rarity = Rarity.fromTextColor(color.toString());
        return rarity == null ? def : rarity + " ";
    }

    public static boolean isRarityColor(TextColor color) {
        return Rarity.fromTextColor(color.toString()) != null;
    }    


    private ItemPrice() {}
}
