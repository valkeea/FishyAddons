package me.valkeea.fishyaddons.feature.qol;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import me.valkeea.fishyaddons.vconfig.config.impl.AlertConfig;

public class FishyPresets {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String JSON = ".json";
    private static final String CFG = "config";
    private static final String FISHY = "fishyaddons";
    private static final String ALERT_PRESET = "preset.alert.";

    public enum PresetType { COMMANDS, KEYBINDS, CHAT, ALERT }

    public static Path getPresetPath(PresetType type) {
        String name = switch (type) {
            case COMMANDS -> "commands";
            case KEYBINDS -> "keybinds";
            case CHAT -> "chat";
            case ALERT -> "alert";
        };
        return Paths.get(CFG, FISHY, "preset", name + JSON);
    }

    public static Path getPresetDir() {
        return Paths.get(CFG, FISHY, "preset");
    }

    public static java.util.List<String> listPresetSuffixes(PresetType type) {
        java.util.List<String> result = new ArrayList<>();
        Path dir = getPresetDir();

        if (!Files.exists(dir)) return result;

        try (var stream = Files.list(dir)) {
            var pattern = Pattern.compile("preset\\." + Pattern.quote(getTypeName(type)) + "\\.(.+)\\.json");
            stream.forEach(path -> {
                String fileName = path.getFileName().toString();
                Matcher matcher = pattern.matcher(fileName);
                if (matcher.matches()) {
                    result.add(matcher.group(1));
                }
            });

        } catch (Exception e) {
            System.err.println("Failed to list preset suffixes: " + e.getMessage());
        }

        return result;
    }

    private static String getTypeName(PresetType type) {
        return switch (type) {
            case COMMANDS -> "commands";
            case KEYBINDS -> "keybinds";
            case CHAT -> "chat";
            case ALERT -> "alert";
        };
    }

    public static final Map<String, String> EXAMPLE_COMMANDS_PRESET = Map.of(
        "/m7", "/joininstance MASTER_CATACOMBS_FLOOR_SEVEN",
        "/m6", "/joininstance MASTER_CATACOMBS_FLOOR_SIX",
        "/m5", "/joininstance MASTER_CATACOMBS_FLOOR_FIVE",
        "/m4", "/joininstance MASTER_CATACOMBS_FLOOR_FOUR",
        "/m3", "/joininstance MASTER_CATACOMBS_FLOOR_THREE",
        "/m2", "/joininstance MASTER_CATACOMBS_FLOOR_TWO",
        "/m1", "/joininstance MASTER_CATACOMBS_FLOOR_ONE"
    );

    public static final Map<String, String> EXAMPLE_KEYBINDS_PRESET = Map.of(
        "MOUSE3", "/pets",
        "MOUSE4", "/wardrobe",
        "GLFW_KEY_B", "/wardrobe"
    );

    public static final Map<String, String> EXAMPLE_CHAT_PRESET = Map.of(
        ":cat:", "ᗢᘏᓗ",
        ":hi:", "ඞ",
        "\u003c3", "❤",
        ":star", "✮",
        ":yes:", "✔",
        ":no:", "✖",
        ":java:", "☕",
        ":arrow:", "➜", 
        ":shrug:", "¯\\_(ツ)_/¯",
        ":tableflip:", "(╯°□°）╯︵ ┻━┻"
    );

    public static final Map<String, AlertConfig.AlertData> EXAMPLE_ALERT_PRESET = Map.of(
        "This is what will be detected from chat.", new AlertConfig.AlertData(
            "this is what you will send in chat!",
            "Title Screen Alert",
            0xFF00FF,
            "minecraft:entity.player.levelup",
            1.0F,
            true,
            false
        )
    );

    public static void ensureDefaultPresets() {
        var path = getPresetDir().resolve("preset.commands.default.json");
        if (!Files.exists(path)) {
            saveStringPreset(PresetType.COMMANDS, "mastermode", EXAMPLE_COMMANDS_PRESET);
            saveStringPreset(PresetType.KEYBINDS, "example", EXAMPLE_KEYBINDS_PRESET);
            saveStringPreset(PresetType.CHAT, "hypixel", EXAMPLE_CHAT_PRESET);
            saveAlertPreset("example", EXAMPLE_ALERT_PRESET);
            addJsonPreset("fishing");
        }
    }

    public static Map<String, String> loadStringPreset(PresetType type, String suffix) {
        var path = getPresetDir().resolve("preset." + getTypeName(type) + "." + suffix + JSON);
        if (!Files.exists(path)) return Map.of();
        try {
            String json = Files.readString(path);
            return GSON.fromJson(json, new TypeToken<Map<String, String>>(){}.getType());
        } catch (Exception e) {
            System.err.println("Failed to load string preset: " + e.getMessage());
            return Map.of();
        }
    }

    public static Map<String, AlertConfig.AlertData> loadAlertPreset(String suffix) {
        var path = getPresetDir().resolve(ALERT_PRESET + suffix + JSON);
        if (!Files.exists(path)) return Map.of();
        try {
            String json = Files.readString(path);
            return GSON.fromJson(json, new TypeToken<Map<String, AlertConfig.AlertData>>(){}.getType());
        } catch (Exception e) {
            System.err.println("Failed to load alert preset: " + e.getMessage());
            return Map.of();
        }
    }

    public static void saveStringPreset(PresetType type, String suffix, Map<String, String> data) {
        var path = getPresetDir().resolve("preset." + getTypeName(type) + "." + suffix + JSON);
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, GSON.toJson(data));
            }
        } catch (Exception e) {
            System.err.println("Failed to save string preset: " + e.getMessage());
        }
    }

    public static void saveAlertPreset(String suffix, Map<String, AlertConfig.AlertData> data) {
        var path = getPresetDir().resolve(ALERT_PRESET + suffix + JSON);
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, GSON.toJson(data));
            }
        } catch (Exception e) {          
            System.err.println("Failed to save alert preset: " + e.getMessage());
        }
    }

    public static void addJsonPreset(String suffix) {

        String resourcePath = "/assets/" + FISHY + "/data/" + ALERT_PRESET + suffix + JSON;
        Path target = getPresetDir().resolve(ALERT_PRESET + suffix + JSON);

        try (var inputStream = FishyPresets.class.getResourceAsStream(resourcePath)) {
            if (inputStream == null) {
                System.err.println("Resource not found: " + resourcePath);
                return;
            }
            
            Files.createDirectories(target.getParent());
            
            String shippedJson = new String(inputStream.readAllBytes());
            Map<String, AlertConfig.AlertData> shippedData = GSON.fromJson(
                shippedJson, 
                new TypeToken<Map<String, AlertConfig.AlertData>>(){}.getType()
            );
            
            if (!Files.exists(target)) {
                Files.writeString(target, GSON.toJson(shippedData));

            } else {
                String existingJson = Files.readString(target);
                Map<String, AlertConfig.AlertData> existingData = GSON.fromJson(
                    existingJson,
                    new TypeToken<Map<String, AlertConfig.AlertData>>(){}.getType()
                );
                
                Map<String, AlertConfig.AlertData> mergedData = new HashMap<>(existingData);
                
                boolean hasChanges = false;
                for (var entry : shippedData.entrySet()) {
                    if (!mergedData.containsKey(entry.getKey())) {
                        mergedData.put(entry.getKey(), entry.getValue());
                        hasChanges = true;
                    }
                }
                
                if (hasChanges) {
                    Files.writeString(target, GSON.toJson(mergedData));
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to add JSON preset: " + e.getMessage());
        }
    }
}
