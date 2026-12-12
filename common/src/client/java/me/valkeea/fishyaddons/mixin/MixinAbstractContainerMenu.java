package me.valkeea.fishyaddons.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.valkeea.fishyaddons.tracker.profit.ContainerData;
import me.valkeea.fishyaddons.tracker.profit.InventoryChannel;
import me.valkeea.fishyaddons.util.Keyboard;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@Mixin(AbstractContainerMenu.class)
public abstract class MixinAbstractContainerMenu {
    @Shadow
    private ItemStack carried;
    @Shadow @Final
    private NonNullList<Slot> slots;

    @Inject(method = "clicked", at = @At("HEAD"))
    private void faClicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player, CallbackInfo ci) {
        if ((AbstractContainerMenu)(Object)this instanceof ChestMenu && slotIndex == 32 && containerInput == ContainerInput.PICKUP && Keyboard.isMouseLeftClick(buttonNum)
                && player instanceof LocalPlayer && slots != null && slotIndex < slots.size()) {
            InventoryChannel.onSupercraftClick(buttonNum, slots);
        }
    }

    @Inject(method = "setCarried", at = @At("HEAD"))
    private void faSetCarried(ItemStack newCarried, CallbackInfo ci) {
        InventoryChannel.onCarriedChange(carried, newCarried);
    }

    @Inject(method = "initializeContents", at = @At("RETURN"))
    public void faInitializeContents(int stateId, List<ItemStack> items, ItemStack carried, CallbackInfo ci) {  
        if ((AbstractContainerMenu)(Object)this instanceof ChestMenu menu) ContainerData.init(menu.getContainer());
    }   
}
