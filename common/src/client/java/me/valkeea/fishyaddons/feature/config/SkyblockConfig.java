package me.valkeea.fishyaddons.feature.config;

import me.valkeea.fishyaddons.feature.skyblock.EqDetector;
import me.valkeea.fishyaddons.feature.skyblock.timer.EffectTimers;
import me.valkeea.fishyaddons.hud.elements.interactive.ProfitDisplay;
import me.valkeea.fishyaddons.hud.ui.EqDisplay;
import me.valkeea.fishyaddons.tracker.PriceUtil;
import me.valkeea.fishyaddons.tracker.SkillTracker;
import me.valkeea.fishyaddons.tracker.monitoring.ActivityMonitor;
import me.valkeea.fishyaddons.tracker.profit.ValuableMobs;
import me.valkeea.fishyaddons.vconfig.annotation.*;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import me.valkeea.fishyaddons.vconfig.api.DoubleKey;
import me.valkeea.fishyaddons.vconfig.api.IntKey;
import me.valkeea.fishyaddons.vconfig.api.StringKey;
import me.valkeea.fishyaddons.vconfig.core.UICategory;

@VCModule(UICategory.SKYBLOCK)
public class SkyblockConfig {

    @VCInit
    public static void init() {
        SkillTracker.init();              
        EqDetector.init();
        EffectTimers.getInstance().init();
    }

    private static final String EQ = "*Equipment* Display";

    @UIContainer(
        key = BooleanKey.EQ_DISPLAY, name = EQ,
        description = {
            "Renders a secondary armor display with your current active set.",
            "Data updates when any equipment menu is opened."
        }
    )
    private static boolean eqDisplay;

    @UIToggle(
        key = BooleanKey.EQ_DISPLAY_TOOLTIP,
        name = "Show Equipment Tooltips",
        description = "Render tooltips for the saved equipment.",
        parent = EQ
    )
    private static boolean eqDisplayTooltip;

    @UIToggle(
        key = BooleanKey.EQ_DISPLAY_ALWAYS,
        name = "Always Show Equipment Display",
        description = "Show the display even when your inventory is closed.",
        parent = EQ
    )
    @UIHudRedirect
    private static boolean eqDisplayAlways;

    @UIToggle(
        key = BooleanKey.EQ_DISPLAY_ANCHOR,
        name = "Anchor Equipment Display to armor Y-level",
        description = "Slider adjusts the positive X-offset (max = align with shield slot).",
        parent = EQ
    )
    @UISlider(
        key = DoubleKey.EQ_DISPLAY_ANCHOR_PCT,
        min = 0.0, max = 5.25, format = "+%.2f slots",
        parent = EQ
    )
    private static boolean eqDisplayAnchor;

    @UISlider(
        altKey = IntKey.EQ_DISPLAY_CMD,
        name = "Equipment Command",
        description = {
            "Change the command linked to the equipment display (/eq|/ld|/stats)."
        },
        min = 0, max = 2, parent = EQ,
        labels = {"/equipment", "/loadouts", "/stats"}
    )
    private static int eqDisplayCmd;

    @VCListener(BooleanKey.EQ_DISPLAY)
    private static void onEqDisplayChange() {
        EqDisplay.reset();
    }

    @VCListener(BooleanKey.EQ_DISPLAY_ANCHOR)
    private static void onEqDisplayAnchorChange(boolean newValue) {
        EqDisplay.initPositions(newValue, Config.get(DoubleKey.EQ_DISPLAY_ANCHOR_PCT));
    }

    @VCListener(doubles = DoubleKey.EQ_DISPLAY_ANCHOR_PCT)
    private static void onEqDisplayAnchorPctChange(double newValue) {
        EqDisplay.initPositions(Config.get(BooleanKey.EQ_DISPLAY_ANCHOR), newValue);
    }

    @UIToggle(
        key = BooleanKey.HUD_HEALTH_ENABLED,
        name = "*Mob Health* Bar",
        description = "Hud element to display the current health of relevant mobs (mostly fishing)."
    )
    private static boolean mobHealthBar;

    @VCListener(BooleanKey.HUD_HEALTH_ENABLED)
    private static void onMobHealthBarChange() {
        ValuableMobs.refresh();
    }

    private static final String PET = "*Pet* Display";

    @UIContainer(
        key = BooleanKey.HUD_PET_ENABLED,
        name = PET,
        description = {
            "Active pet display, optionally with xp.",
            "Enable tab widget for accurate data §7/tablist."
        },
        tooltip = {
            "Pet Display:",
            "Optional XP",
            "Edit color"
        }
    )
    private static final boolean PET_SETTINGS = false;

    @UIToggle(
        key = BooleanKey.PET_INCLUDEXP,
        name = "Include Pet XP",
        description = "Toggle to include pet XP. You can toggle overflow in /tablist.",
        parent = PET
    )
    @UIColorPicker(key = IntKey.HUD_PETXP_COLOR)
    private static boolean petIncludeXp;

    @UIToggle(
        key = BooleanKey.PET_SHORT_XP,
        name = "Short Pet XP Line",
        description = "Truncate pet XP values (e.g. 10,100.1 -> 10k).",
        parent = PET
    )
    private static boolean petShortXp;

    @UIToggle(
        key = BooleanKey.ITEM_PRICE_TT,
        name = "*Item Price* Tooltip",
        description = "Add the lowest auction/bazaar (cached) price of an item to its tooltip if available."
    )
    private static boolean priceTooltip;
    
    private static final String PROFIT = "*Profit* Tracker §7(WIP)";
    @UIContainer(
        key = BooleanKey.HUD_PROFIT_ENABLED,
        name = PROFIT,
        description = "Configure settings for the Profit Tracker. Use /fp for available commands.",
        tooltip = {
            "Profit Tracker:",
            "Book drop message",
            "Value filter",
            "Display options",
            "Commands: /fp"
        }
    )
    private static final boolean PROFIT_SETTINGS = false;

    @VCListener({
        BooleanKey.HUD_PROFIT_ENABLED, BooleanKey.PER_ITEM, BooleanKey.ITEM_PRICE_TT,
        BooleanKey.TRACK_SACK, BooleanKey.HUD_COLLECTION_ENABLED}
    )
    private static void onProfitTrackerChange() {
        PriceUtil.refresh();
    }

    @UIToggle(
        key = BooleanKey.PER_ITEM,
        name = "Price per Item",
        description = "Adds additional price data to the display.",
        parent = PROFIT
    )
    private static boolean perItem;

    @UIToggle(
        key = BooleanKey.TRACK_SACK,
        name = "Track Sack Drops",
        description = "Requires sack notifications on to function.",
        parent = PROFIT
    )
    private static boolean trackSack;

    @UISlider(
        key = DoubleKey.FILTER_MIN_VALUE,
        name = "Filter by Minimum Value",
        description = "Hides items under this value, set to 0 to disable.",
        min = 0.0, max = 50000.0, format = "%.0f",
        parent = PROFIT
    )
    private static double filterMinValue;

    @VCListener(doubles = DoubleKey.FILTER_MIN_VALUE)
    private static void onFilterMinValueChange() {
        ProfitDisplay.refreshDisplay();
    }

    @UIToggle(
        key = BooleanKey.TRACKER_NOTIS,
        name = "Tracker Drop Notifications",
        description = "Adds a drop message to tracked items without one.",
        parent = PROFIT
    )
    private static boolean trackerNotis;

    @UIToggle(
        key = BooleanKey.HUD_COLLECTION_ENABLED,
        name = "*Collection* Progress Display §7(§8Requires sack messages§7)",
        description = {
            "Works best if you open /collection <item> before a session.",
            "Or, toggle the rankings view (updates slow, only used with no session gains),"
        }
    )
    @UIHudRedirect
    private static boolean collectionDisplay;

    private static final String TRACKERS = "Trackers (Statistics)";

    @UIContainer(
        name = TRACKERS,
        description = "Trackers for skill xp, diana and slayer.",
        tooltip = {
            "Trackers (Stats):",
            "Diana burrows, bph,",
            "chim rate etc.",
            "Slayer XP per hour",
            "Skill XP per hour",
            "(with catch rate)"
        }
    )
    private static final boolean TRACKER_SETTINGS = false;

    @UIToggle(
        key = BooleanKey.TRACK_DIANA,
        name = "Track various *Diana* stats",
        description = "Burrows, burrows / inq, bph, chim rate etc. Use /fa diana for details.",
        parent = TRACKERS,
        subcategory = "diana tracker"
    )
    private static boolean trackDiana;

    @VCListener({BooleanKey.TRACK_DIANA, BooleanKey.TRACK_SLAYER})
    private static void onTrackDianaChange() {
        ActivityMonitor.refresh();
    }

    @UIToggle(
        key = BooleanKey.TRACK_SLAYER,
        name = "Track *Slayer* XP per hour §7(§8/fa slayer§7)",
        description = "Adds bosses and XP per hour to the slayer completion messages.",
        parent = TRACKERS,
        subcategory = "slayer xp tracker"
    )
    private static boolean trackSlayer;

    @UIToggle(
        key = BooleanKey.HUD_SKILL_XP,
        name = "*Skill Xp* per hour §7(§8Includes catches / hour§7)",
        description = "Displays your skill xp gain rate. (Needs tabwidget if skill isn't maxed)",
        parent = TRACKERS,
        subcategory = "skill xp tracker"
    )
    private static boolean skillXp;

    private static final String TIMERS = "Timers";

    @UIContainer(
        name = TIMERS,
        description = "Configure settings for various timers.",
        tooltip = {"Timers:","Moby", "Flask", "Gummy", "Truffle", "Century Cake",}
    )
    private static final boolean TIMER_SETTINGS = false;

    @UIToggle(
        key = BooleanKey.CAKE_NOTI,
        name = "*Century Cake* Notifications",
        description = "Notifies you when a century cake is about to expire or expires.",
        parent = TIMERS,
        subcategory = "century cake timer"
    )
    private static boolean cakeNoti;

    @UIToggle(
        key = BooleanKey.HUD_CENTURY_CAKE_ENABLED,
        name = "*Century Cake* Display",
        description = "Enables a HUD timer for century cakes.",
        parent = TIMERS,
        subcategory = "century cake timer"
    )
    private static boolean hudCenturyCakeEnabled;

    @UIToggle(
        key = BooleanKey.HUD_EFFECTS_ENABLED,
        name = "Active *Effects* Display",
        description = "Flask, moby, gummy and truffle duration / cooldown display.",
        parent = TIMERS,
        subcategory = "temporary effects"
    )
    @UIHudRedirect
    private static boolean tempEffects;

    private static final String ALARMS = "*Alarms*";

    @UIContainer(
        name = ALARMS,
        description = {
            "Notifications for Foraging Beacon cooldown and ",
            "Star Cult meetings."
        },
        tooltip = "/fa starcult"
    )
    private static final boolean ALARM_SETTINGS = false;

    @UIToggle(
        key = BooleanKey.BEACON_ALARM,
        name = "Alarm",
        description = "Alerts you when the minigame minigame is ready.",
        parent = ALARMS,
        subcategory = "foraging beacon alarm"
    )
    private static boolean beaconAlarm;

    @UIToggle(
        key = BooleanKey.HUD_TIMER_ENABLED,
        name = "Timer Display",
        description = "Adds a HUD timer for the cooldown.",
        parent = ALARMS,
        subcategory = "foraging beacon alarm"
    )
    @UIHudRedirect
    private static boolean hudTimerEnabled;

    @UIToggle(
        key = BooleanKey.CULT_ALARM,
        name = "Star Cult Notifications",
        description = "Notifies you when a Star Cult meeting starts.",
        parent = ALARMS,
        subcategory = "star cult timer"
    )
    private static boolean cultNoti;

    @UIToggle(
        key = BooleanKey.CULT_TIMER,
        name = "Star Cult Timer",
        description = "Enables a HUD timer for active Star Cult meetings.",
        parent = ALARMS,
        subcategory = "star cult timer"
    )
    @UIHudRedirect
    private static boolean cultTimer;

    @UIToggle(
        key = BooleanKey.CLEAN_HYPE,
        name = "Clean *Hyperion*",
        description = {
            "Removes explosion particles and any sound effects caused by",
            "wither blade abilities."
        }
    )
    private static boolean cleanHype;

    private static final String NPC = "Accept *NPC* Dialogue";

    @UIContainer(
        name = NPC,
        description = {
            "Automatically chooses the confirm option to progress NPC dialogues.",
            "Affects most common dialogue types and Trevor the Trapper."
        },
        tooltip = {
            "§cUAYOR",
            "§fInstead of commands,",
            "§fnow automates the",
            "§fpacket associated with",
            "§fdialogue prompts."
        }
    )
    private static boolean npcDialogue;

    @UIToggle(
        key = BooleanKey.ACCEPT_NPC,
        name = "Accept Dual-Choice NPC Dialogue",
        description = "Enables this feature for dual-choice NPC dialogues. (most common types)",
        parent = NPC
    )
    private static boolean acceptDual;

    @UIToggle(
        key = BooleanKey.ACCEPT_NPC_MULTI,
        name = "Accept Multiple-Choice NPC Dialogue",
        description = "Enables this feature for multiple-choice NPC dialogues. (e.g. Carnival)",
        parent = NPC
    )
    private static boolean acceptMulti;

    @UIKeybind(
        key = StringKey.KEY_HIDE_GUI,
        name = "Hide and *Block buttons* in Skyblock GUIs",
        description = {
            "Set the key to hide Skyblock gui icons. Tap the key to add/remove",
            "hovered slots once per press, peek and bypass block by holding shift."
        }
    )
    private static String keyHideGui;

    private SkyblockConfig() {}
}
