package me.valkeea.fishyaddons.util;

import me.valkeea.fishyaddons.tool.FishyMode;
import me.valkeea.fishyaddons.util.text.ChatButton;
import me.valkeea.fishyaddons.util.text.Color;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.ui.render.VCText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.chat.Style;

public class FishyNotis {
    private FishyNotis() {}
    private static final String FORMAT1 = "   [ ";
    private static final String FORMAT2 = " ] ";
    private static final String SPACE = "     ";

    private static void chat(Component message) {
        var mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.execute(() -> 
            mc.player.sendSystemMessage(message));
        }
    }

    private static Component prefix() {
        int theme = FishyMode.getCmdColor();
        int theme2 = Color.mulRGB(theme, 0.7f);
        return Component.literal("[").withStyle(style -> style.withColor(theme2))
                .append(Component.literal("α").withStyle(style -> style.withColor(theme)))
                .append(Component.literal("]").withStyle(style -> style.withColor(theme2)))
            .append(Component.literal(" ▸ ").withStyle(style -> style.withColor(ChatFormatting.DARK_GRAY)));
    }

    /** Send text with prefix and custom formatting */
    public static void format(Component message) {
        chat(prefix().copy().append(message));
    }       

    /** Send text with prefix and default styling if none present */
    public static void send(Component message) {
        Component styledMsg = message.copy().withStyle(style -> style.withColor(ChatFormatting.GRAY));
        chat(prefix().copy().append(styledMsg));
    }

    /** Send plain string with prefix and default styling */
    public static void send(String message) {
        Component styledMsg = Component.literal(message).withStyle(style -> style.withColor(ChatFormatting.GRAY));
        chat(prefix().copy().append(styledMsg));
    }

    /** Send styled text as is */
    public static void alert(Component message) {
        chat(message);
    }

    /** Send plain string as is */
    public static void alert(String message) {
        chat(Component.literal(message));
    }

    public static void off(String message) {
        Component styledMsg = Component.literal(message).withStyle(style -> style.withColor(ChatFormatting.GRAY));
        Component off = Component.literal(" OFF").withStyle(style -> style.withColor(0xFF8080));
        chat(prefix().copy().append(styledMsg).append(off));
    }

    public static void on(String message) {
        Component styledMsg = Component.literal(message).withStyle(style -> style.withColor(ChatFormatting.GRAY));
        Component on = Component.literal(" ON").withStyle(style -> style.withColor(0xCCFFCC));
        chat(prefix().copy().append(styledMsg).append(on));
    }

    public static void toggle(String message, boolean state) {
        Component status = Component.literal(state ? " ON" : " OFF").withStyle(style -> style.withColor(state ? 0xCCFFCC : 0xFF8080));
        send(Component.literal(message).append(status));
    }

    /** warning / notice for issues */
    public static void warn(String message) {
        chat(Component.literal("|FA] " + message).withStyle(style -> style.withColor(0xFF8080).withItalic(true)));
    }

    /** warning used for alert features */
    public static void warn2(String message) {
        Component styledMsg = Component.literal(message).withStyle(style -> style.withColor(0xA10303).withBold(true));
        chat(prefix().copy().append(styledMsg));
    }

    /** non-intrusive message for minor info */
    public static void notice(String message) {
        chat(Component.literal(message).withStyle(style -> style.withColor(ChatFormatting.DARK_GRAY).withItalic(true)));
    }

    /** Send text with current theme color */
    public static void themed(String message) {
        Component text = Component.literal(message).withStyle(style -> style.withColor(FishyMode.getCmdColor()));
        chat(text);
    }

    /** Send text with current theme color for start and end */
    public static void themed2(String before, Component middle, String after) {
        int theme = FishyMode.getCmdColor();
        var combined = Component.literal(before).withStyle(style -> style.withColor(theme))
            .append(middle)
            .append(Component.literal(after).withStyle(style -> style.withColor(theme)));
        chat(combined);
    }

    /** Send text as an overlay message */
    public static void action(Component message) {
        var mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendSystemMessage(message);
        }
    }        

    public static void ccNoti(String copied) {
        var event = new ShowText(Component.literal(copied).setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
        var text = Component.literal("Copied to clipboard").withStyle(s -> s.withColor(ChatFormatting.GRAY).withHoverEvent(event));
        send(text);
    }
    
    public static void trackerNoti(Component styledItemName, String priceStr, int quantity, Runnable onAccept) {
        if (Config.get(BooleanKey.TRACKER_NOTIS)) {

            var prefix = ChatButton.styledCallback(
                VCText.themeWave("TRACKED DROP! ",
                Style.EMPTY.withBold(true)
                .withHoverEvent(
                    new HoverEvent.ShowText(
                        Component.literal("§8Click to delete this drop\nfrom the currently active tracker")
                    ))
                ), onAccept
            );

            var message = prefix.copy().append(styledItemName)
            .append(Component.literal(quantity > 1 ? " §8x" + quantity : ""))
            .append(Component.literal(priceStr.isBlank() ? "" : priceStr));

            FishyNotis.alert(message);
        }
    }

    public static void helpNoti() {
        chat(VCText.themeWave("\u03b1 Available Commands \u03b1", Style.EMPTY.withBold(true)));
        chat(Component.literal("""
        \n§f/fishyaddons = §b/fa
        §b§l------------------------------------------
        §8/fa §3ping   §8| + §3on | off
        §8/fa §3coords §8| + §3<title>
        §8/fa §3diana §8+ §3reset
        §8/fa §3slayer §8+ §3<type> | reset
        §8/fa §bskill §8+ §3dt | reset
        §8/fa §bsc §8+ §3since | rng | <scname>
        §8/fa §bhud §8| §bstarcult §8| §bguide §8| §bhelp
        §8/fa §bkey §8| §bcmd §8| §bchat §8| §balert §8| §blava §8| §bcamera §8+ §3on | off        
        §b§l------------------------------------------
        §8/fa guard - §b/fg §fclear | add | remove | list
        §8/fa profit - §b/fp §8- §fProfit Tracker commands
        §8/fa waypoint - §b/fwp §8- §fWaypoint Chain commands"""));
    }

    public static void guideNoti2() {
        int theme = FishyMode.getCmdColor();
        chat(Component.literal("α FishyAddons Commands α").withStyle(style -> style.withColor(theme).withBold(true)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA).append(Component.literal("/fishyaddons | /fa").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Open Config Screen").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal("FishyAddons Safeguard:").withStyle(style -> style.withColor(0x8AE2B6)));
        chat(Component.literal(" - ").withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("Protects your items from being dropped or interacted with" + SPACE + "in certain GUIs.").withStyle(ChatFormatting.GRAY)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fg add | remove").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Add or remove held item").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fg list").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("List added UUIDs").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fg clear").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Clear all UUIDs").withStyle(ChatFormatting.WHITE)));

        chat(Component.literal("Visual Features:").withStyle(style -> style.withColor(0x8AE2B6)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa lava on | off").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Toggle lava visibility").withStyle(ChatFormatting.WHITE)));

        chat(Component.literal("General QoL:").withStyle(style -> style.withColor(0x8AE2B6)));
        chat(Component.literal(" - ").withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal(" Custom keybinds, command aliases and chat text replacement.").withStyle(ChatFormatting.GRAY)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa key | add | on | off |").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Open GUI, add keybinds, toggle").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa cmd | add | on | off").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Open GUI, add aliases, toggle all").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa chat | add | on | off").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Add chat replacements, toggle all").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa alert | add | on | off").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))    
            .append(Component.literal("Add alerts, toggle all").withStyle(ChatFormatting.WHITE)));                            
        chat(Component.literal(" - ").withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal(" Ping display, Render coords, Custom f5").withStyle(ChatFormatting.GRAY)));
        chat(Component.literal(" - ").withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal(" Profit Tracker").withStyle(ChatFormatting.GRAY)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa ping | on | off").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Check ping, toggle hud display").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa coords <title>").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Send current coordinates").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa camera | on | off").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Toggle custom f5 perspective").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fa hud").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Edit all hud elements").withStyle(ChatFormatting.WHITE)));
        chat(Component.literal(FORMAT1).withStyle(ChatFormatting.DARK_AQUA)
            .append(Component.literal("/fp").withStyle(ChatFormatting.AQUA))
            .append(Component.literal(FORMAT2).withStyle(ChatFormatting.DARK_AQUA))
            .append(Component.literal("Guide to Profit Tracker commands").withStyle(ChatFormatting.WHITE)));                
    }

    public static void guideNoti() {
        chat(VCText.themeWave("\u03b1 Welcome to FishyAddons! \u03b1\n", Style.EMPTY.withBold(true)));
        chat(Component.literal(" §3- §7Main config opens with §b/fa §7(Keybind in vanilla settings)"));
        chat(ChatButton.create("/fa guide", "§b/fa guide", "§8Click to show the guide")
                .append(Component.literal(" §fShow a detailed guide to commands.")));
        chat(ChatButton.create("/fa help", "§b/fa help", "Click to show the list")
                .append(Component.literal(" §fShow a simple list of commands.")));                
        chat(Component.literal("\n§3I hope you enjoy using FishyAddons! "));
    }

    public static void fp() {
        chat(VCText.themeWave("\u03b1 Profit Tracker Commands \u03b1", Style.EMPTY.withBold(true)));
        chat(Component.literal("""
        \n§f/fa profit = §b/fp
        §8§l------------------------------------------
        §8/fp §3toggle    §8| §7Enable/disable tracking 
        §8/fp §3clear     §8| §7Clear current data
        §8/fp §3refresh §8| §7Manually refresh cached prices
        §8/fp §3stats     §8| §7Show session/profile stats
        \n§8/fp §3profile §8| §7Show current/all profiles
        §8/fp §3profile §b<name> §8| §7Create or switch to a profile
        §8/fp §3profile rename §b<old> <new> §8| §7Rename profile
        §8/fp §3restore §b<item | all> §8| §7Restore ignored items
        §8/fp §3ignored §8| §7Show ignored items
        \n§8/fp §3price §b<amount> <item>          §8| §7Check a price
        §8/fp §3type §b<insta_sell | sell_offer> §8| §7Set price type
        §8§l------------------------------------------"""
        ));
        themed("§8| §rProfile data will save automatically on swap/disconnect.");
    }

    public static void fwp() {
        chat(VCText.themeWave("\u03b1 Waypoint Chain Commands \u03b1", Style.EMPTY.withBold(true)));
        chat(Component.literal("""
        \n§b§l------------------------------------------
        §8/fwp §3list             §8| §7List all waypoint chains
        §8/fwp §3info <chain> §8| §7Chain information
        \n§8/fwp §3toggle <chain> §8| §7Toggle chain visibility
        §8/fwp §3clear <chain>  §8| §7Remove entire chain
        §8/fwp §3reset <chain>  §8| §7Reset completion status
        §8/fwp §3set <chain>     §8| §7Set the last modified chain
        \n§8/fwp §3<chain> <order> §8| §7Add waypoint here
        §8/fwp §3addnext            §8| §7Add to previously modified chain
        \n§8/fwp §3color <chain>                 §8| §7Set chain color
        §8/fwp §3rename <chain> <newName> §8| §7Rename a chain
        §8/fwp §3remove <chain> <order>    §8| §7Remove specific waypoint
        §b§l------------------------------------------"""));
    }
}
