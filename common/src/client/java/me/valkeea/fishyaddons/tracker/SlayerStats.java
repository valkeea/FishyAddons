package me.valkeea.fishyaddons.tracker;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.valkeea.fishyaddons.api.skyblock.SlayerTables;
import me.valkeea.fishyaddons.api.skyblock.SlayerTables.SlayerType;
import me.valkeea.fishyaddons.tracker.monitoring.ActivityMonitor;
import me.valkeea.fishyaddons.tracker.monitoring.Currently;
import me.valkeea.fishyaddons.tracker.monitoring.UptimeTracker;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.config.impl.StatConfig;
import net.minecraft.network.chat.Component;

@VCModule
@SuppressWarnings("squid:S6548")
public final class SlayerStats {
    private static final Logger LOGGER = LoggerFactory.getLogger("FishyAddons/SlayerStats");

    private static SlayerStats instance;
    private static boolean enabled;

    private final UptimeTracker uptime = new UptimeTracker(120, true);

    private long fightStartTimeNs;
    private long questStartTimeNs = -1;
    private long pendingMessageTimeNs;
    private int sessionBosses;
    private int sessionXp;
    private SlayerType currentType;
    private SlayerType pendingType;

    private final java.util.List<Long> killTimes = new java.util.ArrayList<>();

    private static final long MESSAGE_TIMEOUT_NS = TimeUnit.SECONDS.toNanos(5);
    private static final String TOTAL_BOSSES_KEY = "slayer_%s_total_bosses";
    private static final String TOTAL_XP_KEY = "slayer_%s_total_xp";
    private static final String TOTAL_PLAYTIME_KEY = "slayer_%s_total_playtime_minutes";   
    private static final String BU_SESSIONSTART = "backup_slayer_%s_start_seconds";
    private static final String BU_BOSSES = "backup_slayer_%s_bosses";
    private static final String BU_XP = "backup_slayer_%s_xp";
    private static final String BU_CURRENT_TYPE = "backup_slayer_current_type";

    private SlayerStats() {
        validate();
        
        if (!loadBackup()) {
            resetSession();
        }
    }

    public static boolean loaded() {
        return instance != null;
    }

    public static SlayerStats getInstance() {
        if (instance == null && enabled) {
            instance = new SlayerStats();
        }
        return instance;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void refresh() {
        enabled = Config.get(BooleanKey.TRACK_SLAYER);
    }

    // --- Internal methods ---

    private void validate() {
        StatConfig.beginBatch();
        
        long now = System.currentTimeMillis() / 1000;
        long maxValidS = now + 300; 
        
        for (var type : SlayerType.values()) {
            long playtime = StatConfig.getSlayer(String.format(TOTAL_PLAYTIME_KEY, type.name()), 0);
            if (playtime < 0) {
                LOGGER.warn("Detected corrupted playtime for {}: {} minutes. Resetting to 0.", type.name(), playtime);
                StatConfig.setSlayer(String.format(TOTAL_PLAYTIME_KEY, type.name()), 0);
            }
            
            if (!isBackupValid(type, maxValidS)) {
                clearBackupForType(type);
            }
        }
        
        StatConfig.endBatch();
    }

    private boolean isBackupValid(SlayerType type, long maxValid) {
        long backupSeconds = StatConfig.getSlayer(String.format(BU_SESSIONSTART, type.name()), 0);
        if (backupSeconds <= 0 || backupSeconds > maxValid) {
            if (backupSeconds != 0) {
                LOGGER.warn("Invalid backup timestamp for {}: {} seconds. Clearing backup.", type.name(), backupSeconds);
            }
            return false;
        }
        return true;
    }

    private void clearBackupForType(SlayerType type) {
        StatConfig.setSlayer(String.format(BU_BOSSES, type.name()), 0);
        StatConfig.setSlayer(String.format(BU_SESSIONSTART, type.name()), 0);
        StatConfig.setSlayer(String.format(BU_XP, type.name()), 0);
    }

    private boolean loadBackup() {
        String savedType = StatConfig.getSlayerString(BU_CURRENT_TYPE, "");
        if (savedType.isEmpty()) {
            return false;
        }
        
        SlayerType type;
        try {
            type = SlayerType.valueOf(savedType);
        } catch (IllegalArgumentException _) {
            LOGGER.warn("Invalid slayer type in backup: {}", savedType);
            return false;
        }
        
        var buType = type.name();
        int buBosses = StatConfig.getSlayer(String.format(BU_BOSSES, buType), 0);
        if (buBosses <= 0) return false;
        
        long startTimeSeconds = StatConfig.getSlayer(String.format(BU_SESSIONSTART, buType), 0);
        if (!isTimestampValid(startTimeSeconds)) {
            clearBackupForType(type);
            return false;
        }
        
        currentType = type;
        sessionBosses = buBosses;
        uptime.setStartAt(TimeUnit.SECONDS.toMillis(startTimeSeconds));
        sessionXp = StatConfig.getSlayer(String.format(BU_XP, buType), 0);

        return true;
    }

    private boolean isTimestampValid(long timestampSeconds) {
        return timestampSeconds > 0 && timestampSeconds <= (System.currentTimeMillis() / 1000);
    }

    private void clearBackup() {
        if (currentType == null) return;
        
        StatConfig.beginBatch();
        clearBackupForType(currentType);
        StatConfig.setSlayerString(BU_CURRENT_TYPE, "");
        StatConfig.endBatch();
    }    

    // --- Public methods ---

    public void saveSession() {
        if (!hasActiveSession()) return;
        
        StatConfig.beginBatch();
        StatConfig.setSlayer(String.format(BU_BOSSES, currentType.name()), sessionBosses);
        StatConfig.setSlayer(String.format(BU_SESSIONSTART, currentType.name()), msToS(uptime.getStart()));
        StatConfig.setSlayer(String.format(BU_XP, currentType.name()), sessionXp);
        StatConfig.setSlayerString(BU_CURRENT_TYPE, currentType.name());
        StatConfig.endBatch();
    }

    private boolean hasActiveSession() {
        return sessionBosses > 0 && currentType != null;
    }

    public void resetSession() {
        uptime.reset(true);
        sessionBosses = 0;
        sessionXp = 0;
        questStartTimeNs = -1;
        currentType = null;
        pendingType = null;
        pendingMessageTimeNs = 0;
        killTimes.clear();        
    }

    public static void resetAll() {
        StatConfig.beginBatch();
        
        for (SlayerType type : SlayerType.values()) {
            StatConfig.setSlayer(String.format(TOTAL_BOSSES_KEY, type.name()), 0);
            StatConfig.setSlayer(String.format(TOTAL_XP_KEY, type.name()), 0);
            StatConfig.setSlayer(String.format(TOTAL_PLAYTIME_KEY, type.name()), 0);
        }

        if (instance != null) {
            instance.clearBackup();
            instance.resetSession();
        }
        
        StatConfig.endBatch();
    }
    
    public static void resetType(SlayerType type) {
        StatConfig.beginBatch();
        
        StatConfig.setSlayer(String.format(TOTAL_BOSSES_KEY, type.name()), 0);
        StatConfig.setSlayer(String.format(TOTAL_XP_KEY, type.name()), 0);
        StatConfig.setSlayer(String.format(TOTAL_PLAYTIME_KEY, type.name()), 0);
        
        if (instance != null && instance.currentType == type) {
            instance.clearBackup();
            instance.resetSession();
        }
        
        StatConfig.endBatch();
    }

    private void newKillTime(long ns, String compMsg) {
        killTimes.add(ns);
        FishyNotis.send(compMsg);
    }

    public static boolean handleMsg(String message) {
        if (!enabled) return false;
        if (handleSlayerCompletion(message)) return true;
        
        var s = message.trim();
        if (s.startsWith("» Slay ") && s.contains("Combat XP worth of")) {
            return getInstance().handleQuestDescription(s);
        }

        if (s.startsWith("SLAYER BOSS! The ") && s.contains(" spawned!")) {
            getInstance().markFightStart();
            return true;
        }

        if (s.equalsIgnoreCase("YOU COCOONED YOUR SLAYER BOSS")) {
            getInstance().onCocooned(); 
            return true;
        }
        
        return false;
    }    

    /** Identify type and mark pending quest completion */
    public static boolean handleSlayerCompletion(String message) {
        var type = SlayerType.fromString(message);
        if (type != null && message.contains("Slayer LVL")) {
            var tracker = getInstance();
            if (tracker != null) {
                tracker.setPendingType(type);
                return true;
            }
        }
        return false;
    }

    private void onCocooned() {
        if (currentType != null) {
            setPendingType(currentType);
            markQuestStart();
            markFightStart();
        }
    }    

    private void markQuestStart() {
        questStartTimeNs = System.nanoTime();
    }

    private void markFightStart() {
        fightStartTimeNs = System.nanoTime();
    }

    private void setPendingType(SlayerType type) {
        pendingType = type;
        pendingMessageTimeNs = System.nanoTime();
    }

    /** Identifies slayer tier from required XP and accepts pending completion.*/
    public boolean handleQuestDescription(String message) {
        if (!isPendingTypeValid()) {
            pendingType = null;
            return false;
        }

        int xpRequired = SlayerTables.parseXpFromMessage(message);
        if (xpRequired <= 0) return false;

        int tier = SlayerTables.getTierFromXp(pendingType, xpRequired);
        if (tier <= 0) return false;

        int xpGained = SlayerTables.getXpGained(pendingType, tier);
        recordQuestCompletion(pendingType, tier, xpGained);
        pendingType = null;
        return true;
    }

    private boolean isPendingTypeValid() {
        if (pendingType == null) return false;
        long timeDiff = System.nanoTime() - pendingMessageTimeNs;
        return timeDiff <= MESSAGE_TIMEOUT_NS;
    }

    private void recordQuestCompletion(SlayerType type, int tier, int xp) {

        if (currentType != null && currentType != type) {
            save();
            resetSession();
        }

        if (currentType == null) {
            currentType = type;
        }

        uptime.keepAliveOrStart();
        ActivityMonitor.getInstance().recordActivity(Currently.SLAYER);
        sessionBosses++;
        sessionXp += xp;
        
        sendQuestCompletionMessage(type, tier);
        markQuestStart();
    }

    private void sendQuestCompletionMessage(SlayerType type, int tier) {
        double bossesPerHour = getSessionBossesPerHour();
        double xpPerHour = getSessionXpPerHour();

        String prefix = String.format("§7[§dT%d§7] %s §8|", tier, type.getCmdName());
        String rateMsg = String.format("%s §b%.1f/hr §7(§3%d§7) §8| §5%.0f XP/hr",
            prefix,
            bossesPerHour,
            sessionBosses,
            xpPerHour
        );
        FishyNotis.send(rateMsg);

        if (Config.get(BooleanKey.SLAYER_KILL_TIME)) {
            long t = System.nanoTime() - fightStartTimeNs;
            var d = Duration.ofNanos(t);
            var compMsg = String.format("%s Killing the boss took %s", prefix, formatDr(d));
            newKillTime(t, compMsg);
        }

        if (Config.get(BooleanKey.SLAYER_QUEST_TIME) && questStartTimeNs != -1) {
            var questTime = Duration.ofNanos(System.nanoTime() - questStartTimeNs);
            var questMsg = String.format("%s Quest took %s", prefix, formatDr(questTime));
            FishyNotis.send(questMsg);
        }
    }

    public void save() {
        if (!enabled || !hasActiveSession()) return;
        var name = currentType.name();
        StatConfig.beginBatch();
        
        int totalBosses = StatConfig.getSlayer(String.format(TOTAL_BOSSES_KEY, name), 0);
        StatConfig.setSlayer(String.format(TOTAL_BOSSES_KEY, name), totalBosses + sessionBosses);

        int totalXp = StatConfig.getSlayer(String.format(TOTAL_XP_KEY, name), 0);
        StatConfig.setSlayer(String.format(TOTAL_XP_KEY, name), totalXp + sessionXp);

        long totalPlaytime = StatConfig.getSlayer(String.format(TOTAL_PLAYTIME_KEY, name), 0);
        long sessionMinutes = getSessionDurationMinutes();
        StatConfig.setSlayer(String.format(TOTAL_PLAYTIME_KEY, name), (int)(totalPlaytime + sessionMinutes));

        clearBackup();
        StatConfig.endBatch();
    }

    // --- Getters for current session ---
    
    public int getSessionBosses() {
        return sessionBosses;
    }

    public int getSessionXp() {
        return sessionXp;
    }

    public long getSessionDurationMinutes() {
        return uptime.getUptimeMinutes();
    }

    // --- Getters for totals ---
    
    public int getTotalBosses() {
        return getTotalBosses(currentType);
    }
    
    public int getTotalBosses(SlayerType type) {
        if (type == null) return 0;
        int persistent = StatConfig.getSlayer(String.format(TOTAL_BOSSES_KEY, type.name()), 0);
        return persistent + (type == currentType ? sessionBosses : 0);
    }

    public int getTotalXp() {
        return getTotalXp(currentType);
    }
    
    public int getTotalXp(SlayerType type) {
        if (type == null) return 0;
        int persistent = StatConfig.getSlayer(String.format(TOTAL_XP_KEY, type.name()), 0);
        return persistent + (type == currentType ? sessionXp : 0);
    }

    public long getTotalPlaytimeMinutes() {
        return getTotalPlaytimeMinutes(currentType);
    }
    
    public long getTotalPlaytimeMinutes(SlayerType type) {
        if (type == null) return 0;

        long persistent = StatConfig.getSlayer(String.format(TOTAL_PLAYTIME_KEY, type.name()), 0);
        if (persistent < 0) return 0;
        
        return persistent + (type == currentType ? getSessionDurationMinutes() : 0);
    }

    // --- Calculated stats ---
    
    public double getSessionBossesPerHour() {
        return calculateRatePerHour(sessionBosses, getSessionDurationMinutes());
    }

    public double getSessionXpPerHour() {
        return calculateRatePerHour(sessionXp, getSessionDurationMinutes());
    }
    
    private double calculateRatePerHour(double value, long minutes) {
        if (value <= 0) return 0.0;
        long effectiveMinutes = Math.max(1, minutes);
        return (value / effectiveMinutes) * 60.0;
    }

    private Duration getAvgKillTime() {
        long avg = killTimes.isEmpty() ? 0 : (long)killTimes.stream().mapToLong(Long::longValue).average().orElse(0.0);
        return Duration.ofNanos(avg);
    }

    public double getTotalBossesPerHour() {
        return getTotalBossesPerHour(currentType);
    }
    
    public double getTotalBossesPerHour(SlayerType type) {
        if (type == null) return 0.0;
        return calculateRatePerHour(getTotalBosses(type), getTotalPlaytimeMinutes(type));
    }

    public double getTotalXpPerHour() {
        return getTotalXpPerHour(currentType);
    }
    
    public double getTotalXpPerHour(SlayerType type) {
        if (type == null) return 0.0;
        return calculateRatePerHour(getTotalXp(type), getTotalPlaytimeMinutes(type));
    }

    public double getAverageXpPerBoss() {
        return getAverageXpPerBoss(currentType);
    }
    
    public double getAverageXpPerBoss(SlayerType type) {
        if (type == null) return 0.0;
        int totalBosses = getTotalBosses(type);
        if (totalBosses == 0) return 0.0;
        return getTotalXp(type) / (double)totalBosses;
    }

    // --- Utility ---

    private int msToS(long ms) {
        try {
            return Math.toIntExact(TimeUnit.MILLISECONDS.toSeconds(ms));
        } catch (ArithmeticException e) {
            LOGGER.warn(e.getMessage(), e);
            return 0; // Handled as invalid timestamp on next load
        }
    }

    private String formatDr(Duration d) {
        var sb = new StringBuilder();
        if (d.toMinutes() > 0) sb.append(String.format("%dmin ", d.toMinutes()));
        sb.append(String.format("%ds %dms", d.toSecondsPart(), d.toMillisPart()));
        return sb.toString();
    }

    public void sendSlayerStats() {
        sendSlayerStats(currentType);
    }
 
    public void sendSlayerStats(SlayerType type) {
        if (!enabled) return;
        if (type == null) {
            sendAllTypeStats();
            return;
        }
        
        boolean hasSession = (type == currentType && sessionBosses > 0);
        int totalBosses = getTotalBosses(type);
        
        if (!hasSession && totalBosses == 0) {
            FishyNotis.alert("§cNo " + type.getCmdName() + " §cslayer data available!");
            return;
        }

        FishyNotis.themed2("\u03b1 ", Component.literal(type.getCmdName() + " Slayer Stats"), " \u03b1");
        
        if (hasSession) {
            var pt = String.format("§7Session playtime: §3%dh %dmin", getSessionDurationMinutes() / 60, getSessionDurationMinutes() % 60);
            var bossPerHr = String.format("\n§7Session: §b%.1f/hr §8(§3%d §7bosses§8)", getSessionBossesPerHour(), sessionBosses);
            var xpPerHr = String.format("\n§7Session XP: §5%.0f/hr §8(§3%d §7total§8)", getSessionXpPerHour(), sessionXp);
            var avgKillT = getAvgKillTime();
            var avgK = String.format("\n§7Average kill time this session: §d%s§7", formatDr(avgKillT)); 
            FishyNotis.alert(Component.literal(pt).append(text(bossPerHr)).append(text(xpPerHr)).append(text(avgKillT.isZero() ? "" : avgK)));
        }
        
        if (totalBosses > 0) {
            long totalMin = getTotalPlaytimeMinutes(type);
            var totalPt = String.format("§7Total playtime: §3%dh %dmin", totalMin / 60, totalMin % 60);
            var bossPerHr = String.format("\n§7Total: §b%.1f/hr §8(§3%d §7bosses§8)", getTotalBossesPerHour(type), totalBosses);
            var xpPerHr = String.format("\n§7Total XP: §5%.0f/hr §8(§3%d §7total§8)", getTotalXpPerHour(type), getTotalXp(type));
            var avg = String.format("\n§7Average XP per boss: §d%.0f", getAverageXpPerBoss(type));
            FishyNotis.alert(Component.literal(totalPt).append(text(bossPerHr)).append(text(xpPerHr)).append(text(avg)));
        }
    }
    
    private void sendAllTypeStats() {
        FishyNotis.themed("\u03b1 All Slayer Stats \u03b1");
        boolean hasAnyData = false;
        
        for (var type : SlayerType.values()) {
            int totalBosses = getTotalBosses(type);
            if (totalBosses > 0) {
                hasAnyData = true;
                long totalMinutes = getTotalPlaytimeMinutes(type);
                double bossesPerHour = totalMinutes > 0 ? (totalBosses / (double)totalMinutes) * 60.0 : 0;
                FishyNotis.alert(String.format("§3%s§8: §b%.1f/hr §8(§3%d §7bosses, §3%d §7xp§8)",
                    type.getCmdName(), bossesPerHour, totalBosses, getTotalXp(type)));
            }
        }
        
        if (!hasAnyData) {
            FishyNotis.alert("§cNo slayer data available!");
        } else if (currentType != null && sessionBosses > 0) {
            FishyNotis.alert(String.format("§7Current session: §d%s §8(§3%d §7bosses§8)",
                currentType.getCmdName(), sessionBosses));
        }
    }

    private static Component text(String s) {
        return Component.literal(s);
    }
}
