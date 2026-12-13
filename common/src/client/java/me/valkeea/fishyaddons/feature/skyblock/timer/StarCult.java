package me.valkeea.fishyaddons.feature.skyblock.timer;

import me.valkeea.fishyaddons.api.skyblock.GameTime;
import me.valkeea.fishyaddons.hud.ui.FishyToast;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.tool.PlaySound;

@VCModule
public final class StarCult {
    private StarCult() {}
    private static final long DURATION = (GameTime.hourInMs() * 6) / 1000;

    private static boolean enabled;
    private static long meetingStart;
    private static boolean notified;

    @VCListener({BooleanKey.HUD_STARCULT_TIMER, BooleanKey.CULT_ALARM})
    public static void register() {
        enabled = Config.get(BooleanKey.CULT_ALARM) || Config.get(BooleanKey.HUD_STARCULT_TIMER);
        if (!enabled) reset();
    }

    static void reset() {
        meetingStart = 0L;
        notified = false;
    }

    public static void tick() {
        if (!enabled) return;
        if (update(System.currentTimeMillis() / 1000)) toast();
    }

    static boolean update(long now) {
        if (meetingStart == 0L || now >= meetingStart + DURATION) {
            meetingStart = meetingTimeSeconds(now - DURATION);
            notified = false;
        }
        if (!notified && now >= meetingStart) {
            notified = true;
            return true;
        }
        return false;
    }

    public static long meetingTimeSeconds() {
        return meetingTimeSeconds(System.currentTimeMillis() / 1000);
    }

    private static long meetingTimeSeconds(long nowSeconds) {
        var now = nowSeconds * 1000;
        var monthStart = GameTime.monthStartMs(now);
        var monthD = GameTime.monthInMs();
        var day = GameTime.dayInMs();

        // First meeting of the month (7th day at midnight)
        var cultNext = monthStart + 6 * day;

        // Loop until next meeting after the current time is hit
        var interval = 7 * GameTime.dayInMs();
        while (cultNext <= now) {
            cultNext += interval;

            if (cultNext >= monthStart + monthD) {
                monthStart += monthD;
                cultNext = monthStart + 6 * day;
            }
        }
        return cultNext / 1000;
    }

    public static void toast() {
        FishyToast.show(
            "Star Cult Meeting Started!",
            "Meeting is active."
        );
        PlaySound.beaconAlarm();
    }

    public static long getTimeIfActive() {
        return getTimeIfActive(System.currentTimeMillis() / 1000);
    }

    static long getTimeIfActive(long now) {
        return meetingStart != 0L && now >= meetingStart && now < meetingStart + DURATION
            ? meetingStart + DURATION - now : 0L;
    }    

    public static void send() {
        long active = getTimeIfActive();
        long t = meetingTimeSeconds();
        long d = active > 0L ? active : t - System.currentTimeMillis() / 1000;
        
        var msg = "§5Cult of the Fallen Star§7 ";
        msg += active > 0L
            ? "meeting is active, ends in §f" + GameTime.toHrMinSecString(d)
            : "will meet at §f" +
               GameTime.toTimestamp(t) + " §8(" + GameTime.toHrMinSecString(d) + ")";

        FishyNotis.send(msg);
    }
}
