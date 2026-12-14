package me.valkeea.fishyaddons.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.util.JsonUtil;
import me.valkeea.fishyaddons.util.text.ChatButton;
import me.valkeea.fishyaddons.vconfig.config.impl.ItemConfig;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;

public class CmdHelper {
    private CmdHelper() {}

    public static void sendSortedProtectedList() {

        String colorOrder = "4a956dbc\0";
        List<Map.Entry<String, String>> items = new ArrayList<>(ItemConfig.getProtectedUUIDs().entrySet());

        items.sort((a, b) -> {
            var aName = JsonUtil.deserializeText(a.getValue());
            var bName = JsonUtil.deserializeText(b.getValue());

            char aColor = getFirstColorCode(aName);
            char bColor = getFirstColorCode(bName);

            int aIdx = colorOrder.indexOf(aColor);
            int bIdx = colorOrder.indexOf(bColor);

            if (aIdx == -1) aIdx = colorOrder.length();
            if (bIdx == -1) bIdx = colorOrder.length();
            if (aIdx != bIdx)  return Integer.compare(aIdx, bIdx);

            var aAlpha = aName.getString();
            var bAlpha = bName.getString();
            return aAlpha.compareToIgnoreCase(bAlpha);
        });

        FishyNotis.themed("§lProtected Items:\n");
        
        if (items.isEmpty()) {
            FishyNotis.notice("No items are currently protected."
            + "\nUse /fg add while holding an item to add it to the protected list.");

        } else {
            items.forEach(i -> {
                var styled = JsonUtil.deserializeText(i.getValue());
                FishyNotis.alert(
                ChatButton.create("/fg remove " + i.getKey(),
                "🗑", "§8Click to remove " + styled.getString(), Colors.DISABLED_GREY)
                .append(Component.literal(" "))
                .append(styled)
            );});
        }
    }

    private static char getFirstColorCode(Component text) {

        var color = getActualColor(text);
        char code = '\0';
        
        if (color != null) {
            var formatting = getFormattingFromTextColor(color);
            if (formatting != null) code = "0123456789abcdefklmnor".charAt(formatting.ordinal());
        }

        return code;
    }

    private static TextColor getActualColor(Component text) {

        var siblings = text.getSiblings();
        if (siblings.isEmpty()) return text.getStyle().getColor();

        else return siblings.stream()
            .filter(s -> !s.getString().isEmpty() && Character.isAlphabetic(s.getString().charAt(0)))
            .map(s -> s.getStyle().getColor())
            .findFirst()
            .orElse(null);
    }

    private static ChatFormatting getFormattingFromTextColor(TextColor color) {
        
        int rgb = color.getValue() & 0xFFFFFFFF;
        for (var candidate : ChatFormatting.values()) {
            var legacyColor = TextColor.fromLegacyFormat(candidate);
            if (legacyColor != null && legacyColor.getValue() == rgb) {
                return candidate;
            }
        }

        return null;
    }

    public static void confirmation(String id) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        
        var yes = Component.literal("[Yes]")
            .withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/fa_callback " + id + " yes"))
            .withColor(0xFFCCFFCC));
        var no = Component.literal("[No]")
            .withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/fa_callback " + id + " no"))
            .withColor(0xFFFF8080));

        FishyNotis.alert(Component.literal(" ")
            .append(yes).append(Component.literal(" ")).append(no));
    }
    
    public static int checkGUI() {
        var screen = McApi.screen();
        if (screen != null && !(screen instanceof ChatScreen)) {
            return 1;
        }
        return 0;
    }    
}
