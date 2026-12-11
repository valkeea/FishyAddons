package me.valkeea.fishyaddons.api.skyblock;

import me.valkeea.fishyaddons.event.impl.EnvironmentChangeEvent;
import me.valkeea.fishyaddons.event.impl.FaEvents;

public class SkyblockAreas {
    private SkyblockAreas() {}

    public enum Island {
        CI("crimson_isle", false, true),
        HUB("hub"),
        PRIVATE("private_island"),
        DH("dungeon_hub"),
        CH("crystal_hollows"),
        DEEP("deep_caverns"),
        GOLEMFORGE("golemforge"),
        DM("dwarven_mines"),
        END("the_end"),
        FI("the_farming_islands"),
        GT("glacite_tunnels"),
        PARK("the_park"),
        DEN("spiders_den"),
        DEF("default"),
        GAL("galatea", false),
        TORRHUS("torrhus_canyon", false),
        SAFARI("safari", false, true),
        BAYOU("backwater_bayou", false),
        JERRY("jerrys_workshop", false),
        DUNGEON("dungeon"),
        DG_HUB("dungeon_hub"),
        MINESHAFT("mineshaft"),
        PLHLEGBLAST("crimson_plhleg"),
        CI_HOTSPOT("crimson_hotspot", false),
        RIFT("the_rift"),
        LOTUS("lotus_atoll", false),
        LIMBO("limbo", false),
        NA("unknown");

        private final String key;
        private final boolean basic;
        private final boolean hasRegions;

        Island(String key) {
            this.key = key;
            this.basic = true;
            this.hasRegions = false;
        }

        Island(String key, boolean basic) {
            this.key = key;
            this.basic = basic;
            this.hasRegions = false;
        }

        Island(String key, boolean basic, boolean hasRegions) {
            this.key = key;
            this.basic = basic;
            this.hasRegions = hasRegions;
        }

        public String key() {
            return key;
        }

        public boolean isBasic() {
            return basic;
        }

        public boolean hasRegions() {
            return hasRegions;
        }

        public String displayName() {

            String[] words = key.split("_");
            var displayName = new StringBuilder();

            for (String word : words) {
                displayName.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(" ");
            }
            return displayName.toString().trim();
        }

    }

    private static volatile boolean checked = false;
    private static volatile Island currentIsland = Island.NA;
    private static final Object lock = new Object();

    public static void reset() {
        synchronized (lock) {
            checked = false;
            currentIsland = Island.NA;
        }
    }

    public static Island getIsland() {
        return currentIsland;
    }

    public static void setIsland(Island island) {
        synchronized (lock) {
            if (checked) return;
            checked = true;
            currentIsland = island;
            var event = new EnvironmentChangeEvent(currentIsland);
            FaEvents.ENVIRONMENT_CHANGE.fire(event);
        }
    }

    public static void setIslandByMap(String mapName) {
        var normalized = mapName.toLowerCase().replace(" ", "_").replaceAll("[^a-z0-9_]", "");
        for (var island : Island.values()) {
            if (island.key().equals(normalized)) {
                setIsland(island);
                return;
            }
        }
        
        setIsland(Island.NA);
    }

    public static void setIslandDelayed(Island island) {
        synchronized (lock) {
            if (currentIsland.equals(island) && checked) return;
            checked = true;
            currentIsland = island;
            var event = new EnvironmentChangeEvent(currentIsland);
            FaEvents.ENVIRONMENT_CHANGE.fire(event);
        }
    }

    public static boolean isCrimson() {
        return currentIsland == Island.CI;
    }

    public static boolean isGalatea() {
        return currentIsland == Island.GAL;
    }

    public static boolean isSafari() {
        return currentIsland == Island.SAFARI;
    }

    public static boolean isLimbo() {
        return currentIsland == Island.LIMBO;
    }

    public static boolean isRainArea() {
        return currentIsland == Island.BAYOU || currentIsland == Island.PARK
            || currentIsland == Island.LOTUS || currentIsland == Island.DEN;
    }
}
