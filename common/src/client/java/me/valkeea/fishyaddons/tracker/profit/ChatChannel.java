package me.valkeea.fishyaddons.tracker.profit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;

import me.valkeea.fishyaddons.util.text.Glyphs;

/**
 * Parsing for drops without separate client events (shards) and
 * determining if a notification was already shown
 */
final class ChatChannel {
    private static final String SHARD_KW = "shard";
    private static final String SHARD_PLURAL = "shards";
    private static final String COINS_KW = "coins";
    private static final String COIN_KW = "coin";

    private static final Pattern COIN_ITEM_PATTERN = Pattern.compile("([\\d,]+)\\s+coins?!?");
    private static final List<DropPattern> DROP_PATTERNS = new ArrayList<>();

    private static final Set<String> SHARDS = new HashSet<>();

    enum DropKeyword {

        // Tier keywords
        FLOOR_DROP("floor drop", true),
        RARE_DROP("rare drop"),
        VERY_RARE_DROP("very rare drop"),
        CRAZY_RARE_DROP("crazy rare drop"),
        EXTREMELY_RARE_DROP("extremely rare drop"),
        INSANE_DROP("insane drop"),
        PRAY_TO_RNGESUS_DROP("pray to rngesus drop"),
        PET_DROP("pet drop"),

        // Other drop indicators
        CATCH("catch!"),
        WOW_DUG_OUT("wow! you dug out"),
        YOU_CAUGHT("you caught", true),
        CHARM("charm", true),
        NAGA("naga", true),
        CAPTURE("capture!", true),
        SALT_YOU_CHARMED("salt you charmed", true),
        LOOT_SHARE("loot share"),
        TROPHY(Glyphs.TFISH + " trophy"),
        GIVEN("you have been given", true);

        private static final DropKeyword[] ALL = values();
        final String keyword;
        final boolean alwaysShard;
        
        DropKeyword(String keyword, boolean alwaysShard) {
            this.keyword = keyword;
            this.alwaysShard = alwaysShard;
        }

        DropKeyword(String keyword) {
            this.keyword = keyword;
            this.alwaysShard = false;
        }

        /**
         * Check if the message contains any drop keyword
         */
        static boolean containsAny(String message) {
            for (DropKeyword kw : ALL) {
                if (message.contains(kw.keyword)) return true;
            }
            return false;
        }

        static boolean potentialPending(String message) {
            for (DropKeyword kw : ALL) {
                if (!kw.alwaysShard && message.contains(kw.keyword)) return true;
            }
            return false;
        }
    }

    static {
        initPatterns();
    }

    private static void initPatterns() {
        String[] shardNames = {

            // Galatea
            "spike", "mochibear", "seagull", "bambuleaf", "heron", "sparrow", "crow", "birries", "phanflare",
            "phanpyre", "hideonleaf", "chameleon", "gecko", "eel", "crocodile", "viper", "mossybit",
            "harpy", "shellwise", "inferno koi", "joydive", "dreadwing", "ant", "silentdepth", "piranha",
            "honeyhog", "honey badger", "parched", "woodlouse", "cheeky tiki", "red panda",
            "sneaky tiki", "packrat", "shrieky tiki", "woodpecker", "honeymite", "queen ant",
            "hawk", "vulture", "murkbat", "grizzly bear", "queen bee", "blue jay", "bunbun", "drybark",
            "azure", "chill", "salmon", "coralot", "verdant", "cod", "drowned", "dustybit", "ember",
            "firefox", "goldolot", "groundhog", "hideonsun", "hivethief", "mountain goat", "pangolin",
            "puck", "sepialot", "solar", "timil", "water snake", "badger", "hewver",

            // Critter Safari
            "areita", "billygoat", "bloodbat", "bluebird", "cavernfish", "chuckwalla", "doomspiral",
            "driftling", "duplico", "flitter", "fluffling", "foxtrot", "gazer", "gemzie", "gimmiegold",
            "hideonfloor", "hideonwall", "hideyho", "honeybug", "litterbug", "macaw", "mantis shrimp",
            "nozzlenose", "parakeet", "polaris", "rockmite", "scrappy", "shuddersquid", "shyworm",
            "snoozle", "solsnatcher", "strongarm", "tepid", "treefrog", "troodon", "woodchucker", "wumpa",

            // Fishing
            "tadgang", "lumisquid", "carrot king", "brineling", "sprawl", "giant water bug", "torrid",
            "giant isopod", "silkbreeze", "alligator", "lava flame", "loch emperor", "magma slug",
            "lord jawbus", "nessie", "water hydra", "fire eel", "taurus", "dumpster diver", "bogged",
            "lotusfish", "titanoboa", "stridersurfer", "ent", "inkling", "haggard", "wetwing", "sea witch",
            "shinyfish", "bayou sludge", "lava leech", "wiki tiki", "thunder", "stingray", "abyssal miner",

            // Mobs
            "apex dragon", "cinderbat", "bal", "miner zombie", "xyz", "revenant", "abyssal lanternfish",
            "glacite walker", "thorn", "kada knight", "wither spectre", "obsidian defender", "bezal",
            "zealot", "voracious spider", "lapis zombie", "minos hunter", "flare", "soul of the alpha",
            "power dragon", "zealot bruiser", "matcho", "sycophant", "rain slime", "golden ghoul",
            "flaming spider", "howling spirit", "ghost", "hellwisp", "thyst", "star sentry", "primordial",
            "rainbug", "flora", "paragon", "timestalk clone", "seer", "cretan bull", "minotaur", "king minos",
            "sphinx", "yog", "tewtil", "flipflopper", "lotum", "seashine", "treasure hoarder", "scatha",
            "littlefoot", "end stone protector", "wolverine", "barbarian duke x", "dive ghast", "inferno demonlord",
            "osedax", "hummingbird", "stoneworm", "zombuddy", "black widow", "special zealot",

            // Bugs
            "dragonfly", "firefly", "lunar moth", "invisibug", "praying mantis", "mudworm", "beeheemoth",
            "honeybuzz", "pollendart", "june bug", "dung beetle", "rat", "keeled slug", "mite", "moth", "mosquito",
            "beetle", "cricket", "fly", "locust", "stag beetle", "field mouse", "earthworm", "cocoaleech",

            // Dungeon
            "prince", "tank zombie", "mimic", "bonzo", "zombie soldier", "scarf", "skeletor",
        };

        for (String shard : shardNames) {
            SHARDS.add(shard.toLowerCase());
        }

        // Pattern 1b: "FLOOR DROP! You found <creatureName shard> Shard on the ground!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile(DropKeyword.FLOOR_DROP.keyword + "!\\s*you found\\s+(.+?)\\s+shard on the ground!",
            Pattern.CASE_INSENSITIVE), "floor drop!", DropType.SHARD, -1, 1
        ));

        // Pattern 2: "Wow! You dug out X coins!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile(DropKeyword.WOW_DUG_OUT.keyword + " ([\\d,]+)\\s+coins!", Pattern.CASE_INSENSITIVE),
            "you dug out", DropType.COIN, 1, -1
        ));

        // Pattern 3a: "CHARM/SALT/NAGA You charmed a <creatureName> and captured X Shards"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("(?:salt|charm|naga)\\s+you charmed an?\\s+(.+?)\\s+and captured (\\d+)\\s+shards?",
            Pattern.CASE_INSENSITIVE), "you charmed", DropType.SHARD, 2, 1
        ));

        // Pattern 3b: "CHARM/SALT/NAGA You charmed a <creatureName> and captured its Shard."
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("(?:salt|charm|naga)\\s+you charmed an?\\s+(.+?)\\s+and captured its shard.",
            Pattern.CASE_INSENSITIVE), "you charmed", DropType.SHARD, -1, 1
        ));

        // Pattern 3c: "CHARM! You charmed the <creatureName> and received <amount as number OR a/an> <shardName Shard>(s)!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("(?:salt|charm|naga)!\\s+you charmed the\\s+(.+?)\\s+and received\\s+(?:(\\d+)\\s+|an?\\s+)(.+?)\\s*shard(?:s)?!",
            Pattern.CASE_INSENSITIVE), "you charmed", DropType.SHARD, 2, 3
        ));

        // Pattern 3d: "capture! .. gained|gave you.. <dx|a|an> <shardName Shard>!
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("capture!.*?\\s+(?:gained|gave you)\\s+(?:(\\d+)x\\s+|an?\\s+)(.+?)\\s*shard(?:s)?!", Pattern.CASE_INSENSITIVE),
            "capture!", DropType.SHARD, 1, 2
        ));

        // Pattern 4a: "You caught xX ItemName Shards!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("you caught x(\\d+)\\s+(.+?)\\s*shards?!", Pattern.CASE_INSENSITIVE),
            "you caught", DropType.SHARD, 1, 2
        ));

        // Pattern 4b: "You caught a/an ItemName Shard!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("you caught an?\\s+(.+?)\\s*shard!", Pattern.CASE_INSENSITIVE),
            "you caught", DropType.SHARD, -1, 1
        ));

        // Pattern 5a: "LOOT SHARE You received <Amountx|a|an> <shardName Shard(s)> for assisting <someone>!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("loot share\\s+you received (?:(\\d+)x?\\s+|an?\\s+)(.+?)\\s*shards? for assisting\\s+\\w+!", Pattern.CASE_INSENSITIVE),
            "loot share", DropType.SHARD, 1, 2
        ));

        // Pattern 5b: "LOOT SHARE! You received <Amountx|a|an> <shardName Shard> from someone catching a|an shardName!"
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("loot share!\\s+you received (?:(\\d+)x\\s+|an?\\s+)(.+?)\\s*shard from\\s+\\w+ catching an?\\s+.+?!",
            Pattern.CASE_INSENSITIVE), "loot share!", DropType.SHARD, 1, 2
        ));

        // Pattern 5c: "LOOT SHARE! You received <Amountx|a|an> <shardName Shard> for assisting\r\n" + //
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("loot share!\\s+you received (?:(\\d+)x?\\s+|an?\\s+)(.+?)\\s*shards? for assisting\\s+.+!", Pattern.CASE_INSENSITIVE),
            "loot share!", DropType.SHARD, 1, 2
        ));

        // Pattern 6: "You have been given a <shardName>!
        DROP_PATTERNS.add(new DropPattern(
            Pattern.compile("you have been given an?\\s+(.+?)!", Pattern.CASE_INSENSITIVE),
            "you have been given", DropType.SHARD, -1, 1
        ));
    }

    /**
     * Parse a chat message for drop information
     */
    public static @Nullable ParseResult parseMessage(String message) {
        if (message == null || message.trim().isEmpty()) return null;

        var lower = message.trim().toLowerCase();
        if (shouldIgnore(lower)) return null;
        if (!DropKeyword.containsAny(lower)) return null;

        for (var p : DROP_PATTERNS) {
            if (!lower.contains(p.trigger)) continue;
            Matcher m = p.pattern.matcher(lower);
            if (!m.find()) continue;

            ParseResult r = tryPattern(p, m);
            if (r != null) return r;
        }

        if (isNotification(lower)) return new ParseResult(lower, 1, DropType.PENDING);
        return null;
    }

    private static ParseResult tryPattern(DropPattern pattern, Matcher m) {
        try {
            var rawItemName = extractItemName(pattern, m);
            int quantity = extractQuantity(pattern, m);
            var type = pattern.type;

            if (type.equals(DropType.COIN)) {
                return new ParseResult(COINS_KW, quantity, DropType.COIN);
            }
            if (rawItemName == null) return null;

            var coins = COIN_ITEM_PATTERN.matcher(rawItemName);
            if (coins.matches()) {
                int coinQuantity = Integer.parseInt(coins.group(1).replace(",", ""));
                return new ParseResult(COINS_KW, coinQuantity, DropType.COIN);
            } else if (quantity > 0 && type.equals(DropType.SHARD)) {
                rawItemName = ensureShardSuffix(rawItemName);
                return rawItemName.isEmpty() ? null : new ParseResult(rawItemName, quantity, type);
            }

            return null;

        } catch (NumberFormatException _) {
            return null; // Parsing failed for this pattern
        }
    }

    private static String ensureShardSuffix(String rawItemName) {
        if (!SHARDS.contains(rawItemName)) return "";
        if (!rawItemName.endsWith(SHARD_KW)) rawItemName = rawItemName.concat(" " + SHARD_KW);
        if (rawItemName.endsWith(SHARD_PLURAL)) rawItemName = rawItemName.replace(SHARD_PLURAL, " " + SHARD_KW);
        return rawItemName;
    }

    private static String extractItemName(DropPattern pattern, Matcher m) {
        if (pattern.itemGroup == -1) return null;
        return m.group(pattern.itemGroup);
    }

    private static int extractQuantity(DropPattern pattern, Matcher m) {
        if (pattern.quantityGroup == -1) return 1;
        String quantityStr = m.group(pattern.quantityGroup);
        if (quantityStr == null) return 1;
        return Integer.parseInt(quantityStr.replace(",", ""));
    }

    /**
     * Check if item should be tracked
     */
    private static boolean isNotification(String lower) {
        if (lower.equals(COINS_KW) || lower.equals(COIN_KW)) return false;
        return DropKeyword.potentialPending(lower);
    }

    private static boolean shouldIgnore(String lower) {
        return lower.contains("double hook") || lower.contains("you've hooked an") ||
            lower.startsWith("salt:");
    }

    private static class DropPattern {
        final Pattern pattern;
        final String trigger;
        final DropType type;
        final int quantityGroup;  // -1 = quantity is 1
        final int itemGroup;      // -1 = no item (coins)

        DropPattern(Pattern pattern, String trigger, DropType type, int quantityGroup, int itemGroup) {
            this.pattern = pattern;
            this.trigger = trigger;
            this.type = type;
            this.quantityGroup = quantityGroup;
            this.itemGroup = itemGroup;
        }
    }

    public static class ParseResult {
        public final String id;
        public final int n;
        public final DropType type;

        public ParseResult(String itemName, int quantity) {
            this(itemName, quantity, DropType.PENDING);
        }

        public ParseResult(String itemName, int quantity, DropType dropType) {
            this.id = itemName;
            this.n = quantity;
            this.type = dropType;
        }

        public boolean coin() {
            return type == DropType.COIN;
        }

        public boolean pending() {
            return type == DropType.PENDING;
        }

        @Override
        public String toString() {
            if (type == DropType.COIN) {
                return String.format("%s %s", String.format("%,d", n), id);
            }
            return String.format("%s x%d", id, n);
        }
    }

    public enum DropType {
        COIN, SHARD, PENDING
    }

    private ChatChannel() {}
}
