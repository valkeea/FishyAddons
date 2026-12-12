package me.valkeea.fishyaddons.listener;

import me.valkeea.fishyaddons.api.skyblock.GameMode;
import me.valkeea.fishyaddons.api.skyblock.SkyblockAreas;
import me.valkeea.fishyaddons.api.skyblock.SpawnData;
import me.valkeea.fishyaddons.feature.qol.NetworkMetrics;
import me.valkeea.fishyaddons.feature.skyblock.PetInfo;
import me.valkeea.fishyaddons.feature.skyblock.WeatherTracker;
import me.valkeea.fishyaddons.feature.waypoints.NpcLocation;
import me.valkeea.fishyaddons.feature.waypoints.NpcWaypoints;
import me.valkeea.fishyaddons.feature.waypoints.TempWaypoint;
import me.valkeea.fishyaddons.tracker.profit.InventoryChannel;
import me.valkeea.fishyaddons.util.TabScanner;
import me.valkeea.fishyaddons.util.ZoneUtils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

@SuppressWarnings("squid:S6548")
public class WorldEvent {
    private static final WorldEvent INSTANCE = new WorldEvent();
    public static WorldEvent getInstance() { return INSTANCE; }

    private boolean updateRulesNextTick = false;
    private boolean checkedIsland = false;
    private boolean checkBypass = false;
    private boolean pendingBypass = false;
    private boolean timedCheck = false;

    private int buffer = 0;

    public static void init() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register(INSTANCE::onWorldLoad);
        ClientTickEvents.END_CLIENT_TICK.register(INSTANCE::onTick);
    }

    private void onWorldLoad(Minecraft mc, ClientLevel level) {

        updateRulesNextTick = true;
        buffer = 180;

        PetInfo.onWorldLoad();
        SkyblockAreas.reset();
        ZoneUtils.resetDungeon();
        TempWaypoint.clearBeacons();
        NpcWaypoints.clearBeacons();
        NpcLocation.clearCache();
        NetworkMetrics.reset();
        TabScanner.reset();
        InventoryChannel.ready(mc, false);
        
        if (pendingBypass) {
            checkBypass = true;
            pendingBypass = false;
        }

        checkedIsland = checkBypass;
    }

    private void onTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;

        if (!checkedIsland && !checkBypass) {
            SpawnData.updateIsland();
            ZoneUtils.resetRain();
            WeatherTracker.reset();            
            checkedIsland = true;

        } else if (checkBypass) {
            checkedIsland = true;
            checkBypass = false;
        }

        if (updateRulesNextTick || timedCheck) {
            if (buffer > 0) buffer--;

            if (buffer == 0) {
                timedCheck = false;
                GameMode.getInstance().updateSkyblockStatus();
                InventoryChannel.ready(mc, true);
                ZoneUtils.update();
                updateRulesNextTick = false;
                buffer = 100;
            } else if (buffer == 1) {
                ClientConnected.triggerAction();
                PetInfo.onTablistReady();
            }
        }
    }

    public void bypass() {
        pendingBypass = true;
    }

    public void reset() {
        timedCheck = false;
    }
    
    public void reCheck(int delay) {
        timedCheck = true;
        buffer = delay;
    }

    private WorldEvent() {}
}
