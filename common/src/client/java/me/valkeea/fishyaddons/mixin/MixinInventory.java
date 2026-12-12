package me.valkeea.fishyaddons.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import me.valkeea.fishyaddons.tracker.profit.InventoryChannel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

@Mixin(Inventory.class)
public abstract class MixinInventory {

    /** Removal bypasses {@code setItem} (splits the stack in place). */
    @Inject(
        method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;",
        at = @At("RETURN")
    )
    private void faOnRemoveItem(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack removed = cir.getReturnValue();
        if (!removed.isEmpty()) {
            InventoryChannel.onRemoved(removed, removed.getCount());
        }
    }

    /**
     * Target indices are stable (0-35 hotbar+main, 36-42 equipment), from which accessible are 0-35 excluding 8.
     */
    @Inject(
        method = "setItem",
        at = @At("HEAD")
    )
    private void faOnSetItem(int slot, ItemStack updated, CallbackInfo ci) {
        if (slot >= 0 && slot <= 35 && slot != 8 && updated != null) {
            var tracked = ((Inventory)(Object)this).getItem(slot);
            InventoryChannel.onSetItem(tracked, updated.copy());
        }
    }
}
