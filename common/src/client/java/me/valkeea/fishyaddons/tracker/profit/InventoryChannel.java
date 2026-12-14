package me.valkeea.fishyaddons.tracker.profit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.NotNull;

import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import me.valkeea.fishyaddons.api.skyblock.GameMode;
import me.valkeea.fishyaddons.api.skyblock.SkyblockAreas;
import me.valkeea.fishyaddons.api.skyblock.SkyblockAreas.Island;
import me.valkeea.fishyaddons.tool.RunDelayed;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil.Contents;
import me.valkeea.fishyaddons.tracker.profit.ProfitUtil.ItemKey;
import me.valkeea.fishyaddons.tracker.profit.StorageTraffic.Destination;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.vconfig.annotation.VCInit;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@VCModule
public final class InventoryChannel {
    private static final Set<String> seenUUIDs = new HashSet<>();
    private static final Object2IntArrayMap<ItemKey> inventory = new Object2IntArrayMap<>(36);

    // Pending drop notifications to be reconciled before sending anything
    private static final List<PendingMessage> seen = new ArrayList<>(); 

    static record PendingDelta(Component styled, int net, boolean eligible, String uuid) {}
    // Per-tick net delta pool, keyed by item id; flushed and cleared every client tick (35 as mixin skips idx 8)
    private static final Object2ObjectMap<String, PendingDelta> pending = new Object2ObjectLinkedOpenHashMap<>(35);

    static record SlotUpdate(Contents content, int diff) {}

    private static final long PENDING_TTL_NS = 5_000_000_000L;
    private static final long CHAT_BUFFER_MS = 2000L; // Chat packets come after the actual inventory update

    private static boolean ready;

    public static void ready(Minecraft mc, boolean state) {
        if (mc.player == null) return;
        ready = state;
    }

    // -- Container Listeners --

    public static void onSetItem(ItemStack tracked, @NotNull ItemStack updated) {
        if (!(enabled() && validEnv()) || unchanged(updated, tracked)) return;
        reportSlotChange(tracked, updated, ready, true);
    }

    @VCInit
    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(InventoryChannel::flush);
    }

    /** Removal bypasses {@code setItem} (splits the stack in place), so it is reported separately. */
    public static void onRemoved(ItemStack hovered, int count) {
        if (!enabled() || !validEnv() || hovered == null || hovered.isEmpty() || count <= 0) return;
        var content = ProfitUtil.toContent(hovered, hovered.getHoverName().getString(), count);
        // when removed, it may be a throw and appear back in the sack or inventory even 30s later
        if (content.uuid().isBlank()) StorageTraffic.mergeOffset(content.id(), -content.n(), Destination.INVENTORY);
        if (ready) addDelta(content.id(), -content.n(), content.styled(), content.uuid(), false);
    }

    // -- Cursor --

    /** The cursor is tracked as just another slot feeding the same reconciliation pool, never a drop origin itself. */
    public static void onCarriedChange(ItemStack oldCarried, ItemStack newCarried) {
        if (!ready || !enabled() || !validEnv()) return;
        reportSlotChange(oldCarried, newCarried, true, false);
    }

    /** Clicking the Supercraft stack (slot 32) registers the expected ingredient consumption. */
    public static void onSupercraftClick(int btnNum, NonNullList<Slot> slots) {
        if (!enabled() || !validEnv()) return;
        var stack = slots.get(32).getItem();
        if (stack == null || stack.isEmpty()) return;
        StorageTraffic.onSupercraft(btnNum, stack, stack.getHoverName().getString(), slots);
    }

    // -- Inventory Data --

    private static void reportSlotChange(ItemStack oldStack, ItemStack newStack, boolean ready, boolean eligible) {
        var update = ProfitUtil.toContent(newStack);
        if (!ready) {
            registerUuidIfNew(update.uuid());
            return;
        }
        var tracked = ProfitUtil.toContent(oldStack);
        addDelta(update.id(), update.n(), update.styled(), update.uuid(), eligible);
        addDelta(tracked.id(), -tracked.n(), tracked.styled(), tracked.uuid(), eligible);
    }

    private static void addDelta(String id, int delta, Component styled, String uuid, boolean eligible) {
        if (id == null || id.isEmpty() || delta == 0) return;
        boolean fresh = (uuid.isBlank() || registerUuidIfNew(uuid)) && eligible;
        pending.merge(id, new PendingDelta(styled, delta, delta > 0 && fresh, uuid),
            (a, b) -> new PendingDelta(
                b.styled != null ? b.styled : a.styled,
                a.net + b.net, fresh, a.uuid
            ));
    }

    private static void flush(Minecraft mc) {
        if (pending.isEmpty()) return;

        var batch = new HashMap<>(pending);
        pending.clear();

        if (!ready) return;
        if (inventory.isEmpty()) initData(mc);

        var aggregate = new Object2IntArrayMap<ItemKey>(35);
        for (var e : batch.entrySet()) {

            var delta = e.getValue();
            if (delta.net <= 0) {
                if (delta.net < 0 && delta.uuid.isBlank()) {
                    StorageTraffic.mergeOffset(e.getKey(), delta.net, Destination.SACK);
                }
                continue;
            }

            var id = e.getKey();
            int n = ContainerData.fromExternalSource(id, delta);
            n = n > 0 ? StorageTraffic.mergeOffset(id, n, Destination.INVENTORY) : 0;
            if (n > 0 && delta.eligible) aggregate.put(
                new ItemKey(id, delta.styled != null ? delta.styled : Component.empty()), n
            );
        }

        var newInv = scanInventory(mc);
        for (var e : newInv.object2IntEntrySet()) {
            var key = e.getKey();
            if (e.getIntValue() > inventory.getOrDefault(key, 0) && aggregate.containsKey(key)) {
                handleNewDrop(key, aggregate.getInt(key));
                aggregate.removeInt(key);
            }
        }

        inventory.clear();
        inventory.putAll(newInv);
    }

    private static void initData(Minecraft mc) {
        inventory.putAll(scanInventory(mc));
        var inv = mc.player.getInventory();
        if (inv == null || inv.getContainerSize() < 40) return;
        for (int i = 36; i <= 39; i++) {
            var stack = inv.getItem(i);
            if (stack == null || stack.isEmpty()) continue;
            var cont = ProfitUtil.toContent(stack);
            registerUuidIfNew(cont.uuid());
        }
    }

    private static Object2IntArrayMap<ItemKey> scanInventory(Minecraft mc) {
        var newInventory = new Object2IntArrayMap<ItemKey>(36);
        var inv = mc.player.getInventory().getNonEquipmentItems();
        for (var iterator = inv.iterator(); iterator.hasNext();) {
            var stack = iterator.next();
            if (stack == null || stack.isEmpty()) continue;
            var cont = ProfitUtil.toContent(stack);
            registerUuidIfNew(cont.uuid());
            var key = new ItemKey(cont.id(), cont.styled());
            newInventory.merge(key, cont.n(), Integer::sum);
        }
        return newInventory;
    }

    // -- New Drops --
    
    private static void handleNewDrop(ItemKey key, int delta) {
        RunDelayed.run(() -> {
            if (TrackedItemData.acceptsInventory()) {
                TrackedItemData.addDrop(key.id(), delta);
                if (consumeOrNotify(key) && ProfitTracker.notifyDrops()) notifyDrop(key, delta);
            }
        }, CHAT_BUFFER_MS, key.id() + "_" + System.currentTimeMillis());
    }

    private static record PendingMessage(String dropName, long timestamp) {
        private boolean isExpired() {
            return System.nanoTime() - timestamp > PENDING_TTL_NS;
        }
    }

    /** Adds an item to be be reconciled before sending a notification */
    static void registerNotifiedDrop(String itemName) {
        if (itemName == null || itemName.isBlank()) return;
        String normalizedName = ProfitUtil.cleanName(itemName);
        seen.add(new PendingMessage(normalizedName, System.nanoTime()));
        refreshSeen();
    }

    private static void refreshSeen() {
        seen.removeIf(PendingMessage::isExpired);
    }

    private static boolean consumeOrNotify(ItemKey key) {
        refreshSeen();

        var styledDrop = key.styled().getString().toLowerCase();
        for (var iterator = seen.iterator(); iterator.hasNext();) {
            PendingMessage pm = iterator.next();
            if (pm.dropName.contains(styledDrop) || ProfitUtil.toRoman(pm.dropName()).contains(styledDrop)) {
                iterator.remove();
                return false;
            }
        }
        return true;
    }

    public static void notifyDrop(ItemKey key, int delta) {

        double price = ProfitUtil.getPrice(key.id());
        String priceStr = price > 0 ? " §8(§6" + ProfitUtil.formatShort(price * delta) + "§8)" : "";
        if (price <= 100000) return; // Might add a configurable threshold later

        Runnable revertCb = () -> {
            TrackedItemData.removeItem(key.id(), delta);
            FishyNotis.alert(Component.literal("§7Removed §8" + delta + "x ")
                .append(key.styled()).append(
                    Component.literal("\n§8§oYou can fully ignore this drop type\nby clicking its tracker line."))
                );
        };

        FishyNotis.trackerNoti(key.styled(), priceStr, delta, revertCb);
    }

    // -- Util --

    private static boolean validEnv() {
        var is = SkyblockAreas.getIsland();
        return GameMode.skyblock() && is != Island.SAFARI;
    }

    static boolean unchanged(@NotNull ItemStack a, ItemStack b) {
        return ItemStack.matchesIgnoringComponents(a, b, type -> {
            var aData = a.get(type);
            var bData = b.get(type);
            return type == DataComponents.CUSTOM_DATA && aData != null && bData != null && aData.equals(bData);
        });
    }  

    private static boolean enabled() {
        return ProfitTracker.trackingInventory();
    }

    private static boolean registerUuidIfNew(String uuid) {
        return seenUUIDs.add(uuid);
    }

    private InventoryChannel() {}
}
