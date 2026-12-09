package me.valkeea.fishyaddons.listener;

import me.valkeea.fishyaddons.api.skyblock.IslandRegion;
import me.valkeea.fishyaddons.feature.qol.NetworkMetrics;
import me.valkeea.fishyaddons.feature.skyblock.CatchAlert;
import me.valkeea.fishyaddons.feature.skyblock.timer.ChatTimers;
import me.valkeea.fishyaddons.feature.skyblock.timer.StarCult;
import me.valkeea.fishyaddons.tracker.SafariStats;
import me.valkeea.fishyaddons.tracker.SkillTracker;
import me.valkeea.fishyaddons.tracker.collection.CollectionTracker;
import me.valkeea.fishyaddons.tracker.monitoring.ActivityMonitor;
import me.valkeea.fishyaddons.util.ModInfo;
import me.valkeea.fishyaddons.util.NearbyEntities;
import me.valkeea.fishyaddons.util.ServerCommand;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class ClientTick {
    private ClientTick() {}

    public static void init() {
        
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;

            var time = mc.level.getGameTime();
            
            ServerCommand.tick();
            ActivityMonitor.getInstance().tick();
            
            if (time % 40 == 0 && NetworkMetrics.isOn()) {
                NetworkMetrics.send();
            }

            if (time % 20 == 0) StarCult.tick();            
            
            if (time % 10 == 0 && ChatTimers.getInstance().isBeaconAlarmOn()) {
                ChatTimers.getInstance().checkTimerAlert();
            }
            
            NearbyEntities.tick();
            SkillTracker.getInstance().tick();
            CatchAlert.tick();
            IslandRegion.tick();
            SafariStats.tick();
            ModInfo.tick();

            if (CollectionTracker.isEnabled()) CollectionTracker.tick();
        });
    }    
}
