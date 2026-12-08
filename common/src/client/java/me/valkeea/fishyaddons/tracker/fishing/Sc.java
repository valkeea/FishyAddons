package me.valkeea.fishyaddons.tracker.fishing;

import java.util.List;

import me.valkeea.fishyaddons.api.skyblock.SkyblockAreas;

public class Sc {
    public static final String THUNDER = "thunder";
    public static final String RAGNAROK = "ragnarok";
    public static final String SCUTTLER = "fiery_scuttler";
    public static final String PLHLEG = "plhlegblast";
    public static final String JAWBUS = "lord_jawbus";
    public static final String CH_MINER = "abyssal_miner";
    public static final String DRAKE = "reindrake";
    public static final String TIKI = "wiki_tiki";
    public static final String OCTOPUS = "blue_ringed_octopus";
    public static final String ALLIGATOR = "alligator";
    public static final String YETI = "yeti";
    public static final String ENT = "ent";
    public static final String EMP = "the_loch_emperor";
    public static final String NESSIE = "nessie";
    public static final String TITANOBOA = "titanoboa";
    public static final String WATER_HYDRA = "water_hydra";
    public static final String GRIM_REAPER = "grim_reaper";
    public static final String GW = "great_white_shark";
    public static final String HSPT_THUNDER = "thunder_hotspot";
    public static final String HSPT_JAWBUS = "lord_jawbus_hotspot";
    public static final String POOL_THUNDER = "thunder_pool";
    public static final String POOL_JAWBUS = "lord_jawbus_pool";
    public static final String PRINCE = "frog_prince";
    public static final String JUMPER = "puddle_jumper";
    public static final String CAPTAIN = "drowned_captain";
    public static final String ISOPOD = "giant_isopod";
    public static final String SILKBREEZE = "silkbreeze";
    public static final String TORRID = "torrid";
    public static final String HUB_GUARDIAN = "hub_guardian";
    public static final String OUTPOST_PROTECTOR = "outpost_protector";

    public static String genAreaKey(String creature) {
        String baseKey = creature.toLowerCase().replaceAll("§[0-9a-fk-or]", "").replaceAll("[^a-z0-9_]", "_");
        
        if (SkyblockAreas.isCrimson() && (baseKey.equals(Sc.THUNDER) || baseKey.equals(Sc.JAWBUS))) {
            if (ScStats.isPool()) {
                return baseKey + "_pool";
            } else if (ScStats.isHspt()) {
                return baseKey + "_hotspot";
            } else {
                return baseKey;
            }
        }
        
        return baseKey;
    }    

    public static boolean isTracked(String creatureId) {
        return ScRegistry.getInstance().isTracked(creatureId);
    }

    public static boolean canSpawnIn(String creatureId, SkyblockAreas.Island area) {
        return ScRegistry.getInstance().canSpawnIn(creatureId, area);
    }    

    public static List<String> getTrackedCreatures() {
        return ScRegistry.getInstance().getTrackedCreatures();
    }    

    public static String displayName(String creatureKey) {
        return ScRegistry.getInstance().getDisplayName(creatureKey);
    } 

    private Sc() {}
}
