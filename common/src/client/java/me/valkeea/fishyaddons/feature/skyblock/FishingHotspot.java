package me.valkeea.fishyaddons.feature.skyblock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import me.valkeea.fishyaddons.api.skyblock.GameChat;
import me.valkeea.fishyaddons.feature.waypoints.TempWaypoint;
import me.valkeea.fishyaddons.tracker.fishing.ScStats;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.util.NearbyEntities;
import me.valkeea.fishyaddons.util.text.ChatButton;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

@VCModule
public class FishingHotspot {
    private FishingHotspot() {}

    // --- Hotspot Tracker ---
    private static final Set<String> visited = new HashSet<>();
    private static boolean track = false;
    private static boolean trackActivity = false;
    private static boolean announce = false;

    @VCListener(
        {BooleanKey.HOTSPOT_TRACK, BooleanKey.HOTSPOT_COORDS, BooleanKey.HOTSPOT_ANNOUNCE}
    )    
    public static void refresh() {
        track = Config.get(BooleanKey.HOTSPOT_TRACK);
        trackActivity = Config.get(BooleanKey.HOTSPOT_TRACK) || Config.get(BooleanKey.TRACK_SCS);
        announce = Config.get(BooleanKey.HOTSPOT_ANNOUNCE);
        visited.clear();
    }

    /**
     * Warns if a tracked hotspot armor stand is removed and the player is still within range
     */
    public static void onEntityRemoved(Entity entity) {
        if (!track) return;
        if (entity instanceof ArmorStand armorStand) {
            String labelText = extractLabel(armorStand);
            if (!isValidLabel(labelText)) return;

            if (visited.contains(createKey(armorStand.blockPosition(), labelText))) {
                ArmorStand closest = findClosestVisible(Minecraft.getInstance());

                if (closest != null && extractLabel(closest).equals(labelText)) {
                    FishyNotis.warn2("Hotspot expired!");
                    me.valkeea.fishyaddons.tool.PlaySound.hotspotAlarm();
                }
            }
        }
    }

    private static ArmorStand findClosestVisible(Minecraft client) {
        if (visited.size() > 3) {
            visited.clear();
        }

        ArmorStand target = null;
        double targetDistance = Double.MAX_VALUE;
        
        for (ArmorStand candidate : findHotspotArmorStands(50.0, false)) {
            double distance = client.player.distanceTo(candidate);
            if (distance < targetDistance) {
                targetDistance = distance;
                target = candidate;
            }
        }
        return target;
    }    

    /**
     * Finds armor stands that match hotspot criteria
     */
    public static List<ArmorStand> findHotspotArmorStands(double radius, boolean forHiding) {

        List<ArmorStand> hotspots = new ArrayList<>();
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var world = mc.level;

        if (player == null || world == null) return hotspots;
        
        for (ArmorStand armorStand : NearbyEntities.findArmorStands(world, player, radius)) {
            String labelText = extractLabel(armorStand);
            boolean isValid = isValidLabel(labelText);

            boolean isRelevantHotspot = isValid &&
                (forHiding ? isHotspotForHiding(labelText) : isHotspotType(labelText));

            if (isRelevantHotspot) {
                hotspots.add(armorStand);
            }
        }
        
        return hotspots;
    }      

    /**
     * Called by EntityTracker to check if an armor stand represents a hotspot
     */
    public static void update(List<ArmorStand> nearbyHspts) {
        if (!trackActivity) return;

        var mc = Minecraft.getInstance();
        if (mc.player == null) return;

        ArmorStand closestHotspot = null;

        for (ArmorStand armorStand : nearbyHspts) {
            if (NearbyEntities.lookingAt(armorStand)) {
                Component label = armorStand.getName();
                String labelString = label.getString();
                var pos = armorStand.blockPosition();
                if (mc.player.distanceTo(armorStand) <= 14.0) {
                    closestHotspot = armorStand;
                }
                String hotspotKey = createKey(pos, labelString);

                if (!visited.contains(hotspotKey) && track) {
                    announce(armorStand, labelString, label);
                    visited.add(hotspotKey);
                }
            }
        }

        ScStats.setSubArea(closestHotspot);
    }

    public static boolean isHotspot(String labelText) {
        return isHotspotType(labelText);
    }
    
    private static String createKey(BlockPos pos, String labelText) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ() + ":" + labelText;
    }    

    // --- Hotspot Hider ---
    public static boolean shouldHide(String labelText) {
        if (!isValidLabel(labelText)) return false;
        if (!SkyblockCleaner.shouldHideHotspot()) return false;
        if (!isHotspotForHiding(labelText)) return false;

        float configuredDistance = SkyblockCleaner.getHotspotDistance();
        if (configuredDistance <= 0.0f) {
            return true;
        }

        return isWithinDistance(labelText, configuredDistance);
    }

    private static boolean isWithinDistance(String labelText, float configuredDistance) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return false;

        for (ArmorStand armorStand : findHotspotArmorStands(configuredDistance + 1.0, true)) {
            if (nameMatches(armorStand, labelText)) {
                double distance = client.player.distanceTo(armorStand);
                return distance <= configuredDistance;
            }
        }
        return false;
    }    

    private static boolean nameMatches(ArmorStand armorStand, String labelText) {
        String name = NearbyEntities.extractLabel(armorStand);
        return name.equals(labelText);
    }
    
    private static String extractLabel(ArmorStand armorStand) {
        return NearbyEntities.extractLabel(armorStand);
    }

    private static boolean isValidLabel(String labelText) {
        return NearbyEntities.isValidLabel(labelText);
    }

    /**
     * Checks if a label represents a hotspot type
     */
    public static boolean isHotspotType(String label) {
        if (label.equals("Chance of Giant Water Bug Shard")) return true;
        if (!label.startsWith("+")) return false;

        var hotspotTypes = new String[] {
            "Fishing Speed",
            "Sea Creature Chance",
            "Double Hook Chance",
            "Trophy Chance",
            "Treasure Chance"
        };

        for (String type : hotspotTypes) {
            if (label.contains(type)) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * Checks if a label represents a hotspot for hiding purposes
     */
    public static boolean isHotspotForHiding(String labelText) {
        return isHotspotLabel(labelText) || isHotspotType(labelText);
    }

    /**
     * Checks if a label contains "HOTSPOT"
     */
    public static boolean isHotspotLabel(String labelText) {
        return labelText.contains("HOTSPOT");
    }    

    private static void announce(ArmorStand hotspot, String labelText, Component label) {

        var blockPos = hotspot.blockPosition();
        double x = blockPos.getX();
        double y = blockPos.getY();
        double z = blockPos.getZ();
        var coords = String.format("x: %.0f, y: %.0f, z: %.0f", x, y, z);

        if (announce && GameChat.isInParty()) {
            Minecraft.getInstance().player.connection.sendChat(
                "/pc " + coords + " " + labelText);

        } else if (Config.get(BooleanKey.HOTSPOT_COORDS)) {
            var pos = String.format("%.0f %.0f %.0f", x, y, z);

            String chatCmd = GameChat.channelPrefix() + coords + " " + labelText;
            String hspCmd = "/fa coords redraw " + pos + " " + labelText;
            String hideCmd = "/fa coords hide " + pos;

            var shareBtn = ChatButton.create(chatCmd, "Chat", "§8Click to share in allchat");
            var redrawBtn = ChatButton.create(hspCmd, "Redraw", "§8Click to redraw the waypoint");
            var hideBtn = ChatButton.create(hideCmd, "Hide", "§8Click to hide the waypoint");

            FishyNotis.alert(label.copy().append(Component.literal(" " + coords + " ").withStyle(
                style -> style.withColor(0xFF808080))).append(shareBtn).append(redrawBtn).append(hideBtn));

            var color = label.getSiblings().isEmpty()
                ? null
                : label.getSiblings().get(0).getStyle().getColor();

            int hsptColor = color != null ? color.getValue() | 0xFF000000 : 0xFF1E90FF;    
            TempWaypoint.setBeacon(hotspot.blockPosition(), hsptColor, labelText, 15000L);
        }
    }    
}
