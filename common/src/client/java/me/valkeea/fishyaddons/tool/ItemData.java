package me.valkeea.fishyaddons.tool;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.ItemStack;

public class ItemData {
    private ItemData() {}

     /** Get UUID from an ItemStack's custom data if present, else an empty string. */
    public static String extractUUID(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null)  return "";
        var uuidElement = data.copyTag().get("uuid");
        return uuidElement instanceof StringTag uuid ? uuid.asString().orElse("") : "";
    }

    /** Get enchantments from an ItemStack's custom data if present, else an empty list. */
    public static List<String> extractEnchantments(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return List.of();

        var tag = data.copyTag().get("enchantments");
        return tag instanceof CompoundTag compound
            ? compound.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).toList()
            : List.of();

    }
}
