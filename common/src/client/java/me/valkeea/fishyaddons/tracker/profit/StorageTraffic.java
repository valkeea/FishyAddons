package me.valkeea.fishyaddons.tracker.profit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.valkeea.fishyaddons.tracker.collection.RecipeScanner;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil.Contents;
import me.valkeea.fishyaddons.util.Keyboard;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class StorageTraffic {
    private static final List<Contents> invOffsets = new ArrayList<>();  // From sack, ground
    private static final List<Contents> sackOffsets = new ArrayList<>(); // From container

    private static final Pattern CRAFT_NAME_CHAR = Pattern.compile("[^\\d\\w\\s/,(,)]");
    private static final Pattern NON_DIGIT = Pattern.compile("[^\\d]");

    private static final long OFFSET_TTL_NS = 60 * 1_000_000_000L;

    enum Destination { INVENTORY, SACK, BOTH }

    private static final Pattern BZ_BOUGHT = Pattern.compile(
        "\\[Bazaar\\]\\s*Bought\\s*(\\d{1,3}(?:,\\d{3})*)x\\s*(.+?)\\s*for",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BZ_SELL_CANCEL = Pattern.compile(
        "\\[Bazaar\\]\\s*Cancelled! Refunded\\s*(\\d{1,3}(?:,\\d{3})*)x\\s*(.+?)\\s*from",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BZ_CLAIM = Pattern.compile(
        "\\[Bazaar\\]\\s*Claimed\\s*(\\d{1,3}(?:,\\d{3})*)x\\s*(.+?)\\s*worth",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SACK_TO_INV = Pattern.compile(
        "Moved\\s*(\\d{1,3}(?:,\\d{3})*)\\s+(.+?)\\s*from your Sacks to your inventory",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BAIT_BOX = Pattern.compile(
        "BAIT! You opened the box and found (.+?) x(\\d{1,3}) inside!",
        Pattern.CASE_INSENSITIVE
    );

    /**
     * Notify traffic for the given item and quantity.
     * @param id The name of the transfered item
     * @param n The quantity of the transfer
     * @param dest The destination of the transfer (inventory, sack, or both)
     * <p>
     * <i>negative = reconciled by new drops, positive = removed from offsets</i>
     */ 
    static int mergeOffset(String id, int n, Destination dest) {

        long now = System.nanoTime();
        invOffsets.removeIf(c -> c.timeNs() + OFFSET_TTL_NS < now);
        sackOffsets.removeIf(c -> c.timeNs() + OFFSET_TTL_NS < now);

        boolean toInv = dest == Destination.INVENTORY;
        boolean toSack = dest == Destination.SACK;

        if (toInv || dest == Destination.BOTH) {
            int before = getInvOffset(id);
            onStorageTransfer(invOffsets, id, n);
            if (toInv) return Math.max(0, n + Math.min(before, 0));
        }
        if (toSack || dest == Destination.BOTH) {
            int before = getSackOffset(id);
            onStorageTransfer(sackOffsets, id, n);
            if (toSack) return Math.max(0, n + Math.min(before, 0));
        }
        return 0;
    }

    private static int getSackOffset(String id) {
        String normalized = ProfitUtil.cleanName(id.trim());
        var moved = sackOffsets.stream().filter(c -> c.id().equals(normalized)).findFirst().orElse(null);
        return moved == null ? 0 : moved.n();
    }

    private static int getInvOffset(String id) {
        String normalized = ProfitUtil.cleanName(id.trim());
        var moved = invOffsets.stream().filter(c -> c.id().equals(normalized)).findFirst().orElse(null);
        return moved == null ? 0 : moved.n();
    }

    private static void onStorageTransfer(List<Contents> storage, String id, int n) {
        long now = System.nanoTime();
        String normalized = ProfitUtil.cleanName(id.trim());
        var moved = storage.stream().filter(c -> c.id().equals(normalized)).findFirst().orElse(null);
        
        if (moved != null) {
            int newN = moved.n() + n;
            if (newN < 0) storage.set(storage.indexOf(moved), itemCount(moved.id(), newN, now));
        } else if (n < 0) {
            storage.add(itemCount(normalized, n, now));
        }

        storage.removeIf(c -> c.n() == 0 || c.timeNs() + OFFSET_TTL_NS < now);
    }

    private static Contents itemCount(String id, int n, long now) {
        return new Contents(id, null, "", n, now);
    }

    static void clear() {
        invOffsets.clear();
        sackOffsets.clear();
    }    

    // -- Crafting --

    static void onSupercraft(int btnNum, ItemStack recipeStack, String stackName, NonNullList<Slot> slots) {
        if (!Keyboard.isMouseLeftClick(btnNum)) return;

        var cSlot = slots.get(25);
        if (cSlot == null || cSlot.getItem() == null || cSlot.getItem().isEmpty()) return;

        var craft = CRAFT_NAME_CHAR.matcher(cSlot.getItem().getHoverName().getString()).replaceAll("").trim();
        int mul = getMultiplier(stackName);
        var recipe = scanCraftFor(recipeStack);
        if (recipe.isEmpty()) return;

        recipe.replaceAll((k, v) -> v * mul);
        recipe.put(craft, -mul);
        SackChannel.setActiveCrafts(recipe);
    }

    private static Map<String, Integer> scanCraftFor(ItemStack stack) {
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return Collections.emptyMap();
        var tt = lore.lines();
        for (var line : tt) if (line.getString().contains("✖")) return Collections.emptyMap();
        return RecipeScanner.extractAllIngredients(stack);
    }

    private static int getMultiplier(String name) {
        int start = name.lastIndexOf(" (");
        if (start == -1) return 1;
        int end = name.lastIndexOf(")");
        if (end == -1) return 1;
        var mulStr = NON_DIGIT.matcher(name.substring(start + 2, end)).replaceAll("");
        try {
            return Integer.parseInt(mulStr);
        } catch (NumberFormatException _) {
            return 1;
        }
    }

    // -- Non-drop markers --

    public static boolean notGain(String s) {
        if (s == null || s.isBlank()) return false;
        if (s.startsWith("[bazaar]")) {
            return onBazaar(s);
        } else if (s.startsWith("moved")) {
            return onGfsMove(s);
        } else if (s.startsWith("bait!")) {
            return onBaitBox(s);
        } else {
            return s.startsWith("from stash:") && onStashMove(s);
        }
    }

    private static boolean onBazaar(String s) {
        Matcher m = BZ_BOUGHT.matcher(s);
        if (m.find() && tryParse(m.group(2), m.group(1))) {
            return true;
        }

        Matcher m2 = BZ_CLAIM.matcher(s);
        if (m2.find() && tryParse(m2.group(2), m2.group(1), Destination.BOTH)) {
            return true;
        }

        Matcher m3 = BZ_SELL_CANCEL.matcher(s);
        return (m3.find() && tryParse(m3.group(2), m3.group(1)));
    }

    private static boolean onGfsMove(String s) {
        Matcher m = SACK_TO_INV.matcher(s);
        return m.find() && tryParse(m.group(2), m.group(1));
    }

    private static boolean onStashMove(String s) {
        var name = s.substring("from stash:".length()).trim();
        return tryParse(name, "1");
    }

    private static boolean onBaitBox(String s) {
        Matcher m = BAIT_BOX.matcher(s);
        return m.find() && tryParse(m.group(1), m.group(2), Destination.SACK);
    }

    private static boolean tryParse(String nameStr, String nStr) {
        return tryParse(nameStr, nStr, Destination.INVENTORY);
    }

    private static boolean tryParse(String nameStr, String nStr, Destination dest) {
        if (nameStr == null || nameStr.trim().isEmpty() ||
            nStr == null || nStr.trim().isEmpty()) {
            return false;
        }

        try {
            int n = Integer.parseInt(nStr.replace(",", "").trim());
            registerIfValid(nameStr, n, dest);
            return true;
        } catch (NumberFormatException _) {
            return false;
        }
    } 

    private static void registerIfValid(String nameStr, int n, Destination dest) {
        nameStr = ProfitUtil.cleanName(nameStr.trim());
        if (nameStr != null && !nameStr.trim().isEmpty()) {
            mergeOffset(nameStr, -n, dest);
        }
    }

    static boolean eventUreliable() {
        var marker = sackOffsets.stream().filter(e -> e.id().contains("insert inventory")).findFirst();
        if (marker.isPresent()) {
            sackOffsets.remove(marker.get());
            return true;
        } else return false;
    }

    private StorageTraffic() {}
}
