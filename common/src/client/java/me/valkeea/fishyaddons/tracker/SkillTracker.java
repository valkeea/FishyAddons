package me.valkeea.fishyaddons.tracker;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.valkeea.fishyaddons.api.skyblock.SkillLevelTables;
import me.valkeea.fishyaddons.event.EventGroup;
import me.valkeea.fishyaddons.event.impl.FaEvents;
import me.valkeea.fishyaddons.event.impl.ScCatchEvent;
import me.valkeea.fishyaddons.event.impl.XpGainEvent;
import me.valkeea.fishyaddons.hud.elements.custom.SkillXpDisplay;
import me.valkeea.fishyaddons.tracker.monitoring.UptimeTracker;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.util.TabScanner;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;

@VCModule
public class SkillTracker {
    
    private static class SkillBaseline {
        long xpAbsolute = -1;
        double xpPercentage = -1;
        int baselineLevel = -1;
        boolean isMaxed = false;
        long sessionStartTime = 0;
        
        SkillBaseline() {}
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("FishyAddons/SkillTracker");
    private static final EventGroup events = new EventGroup();
    private final UptimeTracker uptime = new UptimeTracker(90);

    private static boolean enabled = false;
    private boolean downTiming = false;

    private final AtomicInteger catchCount = new AtomicInteger(0);
    private final AtomicInteger mobCount = new AtomicInteger(0);
    private final AtomicInteger catchRate = new AtomicInteger(-1);
    private final AtomicInteger mobRate = new AtomicInteger(-1);  

    // Skill name -> total XP gained this session
    private final Map<String, Integer> trackedSkills = new ConcurrentHashMap<>();
    // Skill name -> known current level, used for percentage to gained XP conversion
    private final Map<String, Integer> knownSkillLevels = new ConcurrentHashMap<>();

    private final Map<String, SkillBaseline> skillBaselines = new ConcurrentHashMap<>();    
    private final Map<String, Integer> skillXpPerHour = new ConcurrentHashMap<>();

    private volatile boolean cacheValid = false;
    private static SkillTracker tracker;
    private SkillTracker() {}
    
    public static synchronized SkillTracker getInstance() {
        if (tracker == null) {
            tracker = new SkillTracker();
        }
        return tracker;
    }

    @VCListener(BooleanKey.HUD_SKILL_XP)
    public static void refresh(boolean v) {
        enabled = v;
        events.subscribe(v, () -> {
            events.add(FaEvents.SEA_CREATURE_CATCH.register(SkillTracker::onCatch));
            events.add(FaEvents.XP_GAIN.register(SkillTracker::onXpGain));
        });
        if (!v && tracker != null) reset();
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public boolean isDownTiming() {
        return downTiming;
    }

    public static void onCatch(ScCatchEvent event) {
        if (tracker == null) tracker = getInstance();
        tracker.catchCount.incrementAndGet();
        tracker.mobCount.addAndGet(event.wasDh ? 2 : 1);
    }

    /**
     * Track skill progress by comparing current XP to baseline.
     */
    public static void onXpGain(XpGainEvent e) {
        if (tracker == null) tracker = getInstance();

        String skill = e.skill;
        var baseline = tracker.skillBaselines.computeIfAbsent(skill, k -> new SkillBaseline());
        Integer currentLevel = tracker.knownSkillLevels.get(skill);
        
        if (baseline.sessionStartTime == 0) {
            if (currentLevel == null && TabScanner.scanForSkills()) {
                currentLevel = tracker.knownSkillLevels.get(skill);
            }
            tracker.setupBaseline(skill, baseline, e.progress, currentLevel);
            return;
        }
        
        long currentXp = calcTotalXp(skill, e.progress, currentLevel);
        long baselineXp = calcBaselineTotalXp(skill, baseline);
        
        
        if (currentXp > 0 && baselineXp > 0) {
            long totalXpGained = currentXp - baselineXp;

            if (totalXpGained > 0) {
                tracker.trackedSkills.put(skill, (int) totalXpGained);
                
                tracker.checkDt();
                tracker.cacheValid = false;
                SkillXpDisplay.refreshDisplay(tracker);
            }
        }
    }

    private void checkDt() {
        if (downTiming) toggleDownTime();
        else uptime.keepAliveOrStart();
    }
    
    private void setupBaseline(String skillName, SkillBaseline baseline, String progressInfo, Integer level) {
        baseline.sessionStartTime = System.currentTimeMillis();
        
        if (progressInfo.contains("/")) {
            String[] parts = progressInfo.split("/");

            if (parts.length >= 1) {
                try {
                    baseline.xpAbsolute = Long.parseLong(parts[0].replace(",", ""));
                    baseline.isMaxed = true;

                } catch (NumberFormatException _) {
                    System.err.println("[FishyAddons] Error parsing baseline absolute XP: " + parts[0]);
                }
            }

        } else if (progressInfo.contains("%") && level != null) {
            try {
                baseline.xpPercentage = Double.parseDouble(progressInfo.replace("%", ""));
                baseline.baselineLevel = level;
                baseline.isMaxed = false;

            } catch (NumberFormatException _) {
                System.err.println("[FishyAddons] Error parsing baseline percentage: " + progressInfo);
            }

        } else {
            LOGGER.warn("Could not set baseline for {} - progressInfo: '{}', level: {}", skillName, progressInfo, level);
        }
    }
    
    private static long calcTotalXp(String skillName, String progressInfo, Integer level) {
        if (progressInfo.contains("/")) {
            String[] parts = progressInfo.split("/");

            if (parts.length >= 1) {
                try {
                    return Long.parseLong(parts[0].replace(",", ""));
                } catch (NumberFormatException _) {
                    LOGGER.warn("Error parsing current absolute XP: {}", parts[0]);
                }
            }

        } else if (progressInfo.contains("%") && level != null) {
            try {
                double percentage = Double.parseDouble(progressInfo.replace("%", ""));
                return SkillLevelTables.calculateCurrentXp(skillName, level, percentage);

            } catch (NumberFormatException _) {
                LOGGER.warn("Error parsing current percentage: {}", progressInfo);
            }

        } else {
            LOGGER.warn("Cannot calculate current XP - missing level or invalid format");
        }

        return -1;
    }

    private static long calcBaselineTotalXp(String skillName, SkillBaseline baseline) {
        if (baseline.isMaxed && baseline.xpAbsolute >= 0) {
            return baseline.xpAbsolute;
        } else if (!baseline.isMaxed && baseline.baselineLevel >= 0 && baseline.xpPercentage >= 0) {
            return SkillLevelTables.calculateCurrentXp(skillName, baseline.baselineLevel, baseline.xpPercentage);
        }
        return -1;
    }

    public static void updateSkillLevel(String skillName, int level) {
        if (tracker != null) {
            tracker.knownSkillLevels.put(skillName, level);
        }
    }

    // After 15 minutes of continuous inactivity, drop the session entirely.
    public static void tick() {
        if (tracker != null && enabled) {
            tracker.checkAutoReset();
        }
    }

    private void checkAutoReset() {
        if (!downTiming && uptime.isPaused() && uptime.getCurrentDowntimeMs() > 900_000) {
            reset();
        }
    }

    public void toggleDownTime() {
        downTiming = !downTiming;
        uptime.setPaused(downTiming);
        if (downTiming) {
            FishyNotis.warn("You are now downtiming! Skill XP tracking has been paused.");
        } else {
            FishyNotis.themed("§oYou are no longer downtiming! Skill XP tracking has been resumed.");
        }
    }

    public boolean isPaused() {
        return uptime.isPaused();
    }

    public int getCatchCount() {
        return catchCount.get();
    }

    public int getMobCount() {
        return mobCount.get();
    }

    public int getCatchRate() {
        if (!cacheValid) {
            updateCache();
        }
        return catchRate.get();
    }

    public int getMobRate() {
        if (!cacheValid) {
            updateCache();
        }
        return mobRate.get();
    }    

    public int getTotalXp(String skillName) {
        if (skillName == null || skillName.trim().isEmpty()) {
            return 0;
        }
        return trackedSkills.getOrDefault(skillName, 0);
    }

    public int getXpPerHour(String skillName) {
        if (!cacheValid) {
            updateCache();
        }
        return skillXpPerHour.getOrDefault(skillName, 0);
    }
    
    private void updateCache() {
        if (cacheValid) return;
        
        long effectiveDuration = uptime.getUptimeMs();

        if (effectiveDuration <= 0) {
            skillXpPerHour.clear();
            mobRate.set(-1);
            catchRate.set(-1);

        } else {
            double hours = effectiveDuration / 3600000.0;
            
            skillXpPerHour.clear();
            for (java.util.Map.Entry<String, Integer> entry : trackedSkills.entrySet()) {
                int skillRate = (int) Math.round(entry.getValue() / hours);
                skillXpPerHour.put(entry.getKey(), skillRate);
            }

            mobRate.set((int) Math.round(mobCount.get() / hours));
            catchRate.set((int) Math.round(catchCount.get() / hours));
        }
        
        cacheValid = true;
    }
    
    public static Set<String> getTrackedSkills() {
        return tracker == null ? new HashSet<>() : new HashSet<>(tracker.trackedSkills.keySet());
    }

    public String getTrackedSkill() {
        if (trackedSkills.size() == 1) {
            return trackedSkills.keySet().iterator().next();
        }
        return null;
    }
    
    public int getSkillXp(String skillName) {
        return trackedSkills.getOrDefault(skillName, 0);
    }

    public long getTimeElapsedMs() {
        return uptime.getUptimeMs();
    }

    public long getCurrentPauseDurationMs() {
        return uptime.getCurrentDowntimeMs();
    }
    
    public boolean hasMultipleSkills() {
        return trackedSkills.size() > 1;
    }

    public static void reset() {
        tracker = null;
    }
}
