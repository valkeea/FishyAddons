package me.valkeea.fishyaddons.tracker.profit;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import me.valkeea.fishyaddons.compat.McApi;
import me.valkeea.fishyaddons.ui.element.ChoicePopup;
import me.valkeea.fishyaddons.ui.screen.Overlay;
import me.valkeea.fishyaddons.util.FishyNotis;
import me.valkeea.fishyaddons.vconfig.ui.widget.FaTextField;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class TrackerProfiles {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrackerProfiles.class);

    private static final String BASE_PATH = "config/fishyaddons/tracker/";
    private static final String BU_DIR = "config/fishyaddons/backup/tracker/";
    private static final String JSON = ".json";
    private static final String NAME_PATTERN = "[^a-zA-Z0-9_ ]";
    private static final String DEFAULT_PROFILE = "default";

    private static String loaded = DEFAULT_PROFILE;

    record TrackerData(Map<String, Integer> itemCounts, double coins, long uptime) {}

    public static void saveProfile() {
        if (!DEFAULT_PROFILE.equals(loaded)) saveToJson();
    }

    public static boolean hasJsonFile() {
        return Files.exists(Paths.get(getCurrentTrackerFilePath()));
    }

    /** Called while a session is active to create or rename a profile */
    public static void createOrRename() {
        createOrRenamePopup(!loaded.equals(DEFAULT_PROFILE));
    }

    /** Create a new profile with the given name. Returns true if successful. */
    public static boolean createProfile(String input, boolean freshProfile) {
        if (input == null || input.isBlank()) return false;
        
        String cleanName = input.replaceAll(NAME_PATTERN, "");
        if (cleanName.isBlank() || getAvailable().contains(cleanName)) {
            return false;
        } else {
            create(cleanName, freshProfile);
            return true;
        }
    }

    private static String getCurrentTrackerFilePath() {
        return BASE_PATH + loaded + JSON;
    }
    
    private static String getTrackerFilePath(String profile) {
        return BASE_PATH + profile + JSON;
    }
    
    public static void setCurrentProfile(String profile) {
        if (profile == null || profile.trim().isEmpty()) profile = DEFAULT_PROFILE;
        saveToJson();
        loaded = profile.replaceAll(NAME_PATTERN, "");
        loadFromJson();
    }

    public static String getCurrentLoaded() {
        return loaded;
    }

    public static List<String> getAvailable() {
        List<String> profiles = new ArrayList<>();
        try {
            var trackerDir = Paths.get(BASE_PATH);
            if (Files.exists(trackerDir)) {
                try (var stream = Files.list(trackerDir)) {
                    stream
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(JSON))
                        .forEach(path -> {
                            String fileName = path.getFileName().toString();
                            String profileName = fileName.substring(0, fileName.length() - JSON.length());
                            profiles.add(profileName);
                        });
                }
            }
        } catch (IOException e) {
            LOGGER.error("Error listing profiles", e);
        }

        if (!profiles.contains(DEFAULT_PROFILE)) profiles.add(0, DEFAULT_PROFILE);
        return profiles;
    }

    /** Delete profile and switch to default if needed */
    public static boolean deleteProfile(String profile) {
        if (DEFAULT_PROFILE.equals(profile)) return false;
        if (profile.equals(loaded)) {
            FishyNotis.alert(Component.literal("§8§oSwitched profile to default."));
            setCurrentProfile(DEFAULT_PROFILE);
        }
        
        try {
            var path = Paths.get(getTrackerFilePath(profile));
            if (Files.exists(path)) {
                Files.delete(path);
                FishyNotis.send(Component.literal("§cDeleted profile: " + profile));
                return true;
            }
        } catch (IOException e) {
            LOGGER.error("Error deleting profile " + profile, e);
        }
        return false;
    }

    public static void clearDefault() {
        var defaultPath = Paths.get(getTrackerFilePath(DEFAULT_PROFILE));
        try {
            if (Files.exists(defaultPath)) {
                Files.delete(defaultPath);
            }
        } catch (IOException e) {
            LOGGER.error("Error clearing default profile", e);
        }
    }
    
    public static void saveToJson() {
        try {
            var path = Paths.get(getCurrentTrackerFilePath());
            Files.createDirectories(path.getParent());

            var data = new TrackerData(
                new HashMap<>(TrackedItemData.allItems()),
                TrackedItemData.getSessionCoins(),
                TrackedItemData.getUptimeMs()
            );

            var gson = new GsonBuilder().setPrettyPrinting().create();
            var json = gson.toJson(data);
            try (var writer = new FileWriter(path.toFile())) {
                writer.write(json);
            }
        } catch (IOException e) {
            LOGGER.error("Error saving tracker profile data", e);
        }
    }

    private static void saveEmpty(String profile) {
        var path = Paths.get(getTrackerFilePath(profile));
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.createFile(path);
            }
        } catch (IOException e) {
            LOGGER.error("Error saving empty tracker profile for " + profile, e);
        }
    }

    private static void create(String input, boolean fresh) {
        saveToJson();

        input = input + JSON;
        var newFilePath = Paths.get(BASE_PATH, input);
        var defaultFilePath = Paths.get(getCurrentTrackerFilePath());

        try {
            Files.createDirectories(newFilePath.getParent());
            if (!fresh) Files.copy(defaultFilePath, newFilePath);
            else saveEmpty(input.replace(JSON, ""));
            setCurrentProfile(input.replace(JSON, ""));

        } catch (IOException e) {
            LOGGER.error("Error creating new tracker data file", e);
        }
    }

    public static boolean renameProfile(String oldName, String newName) {
        if (oldName == null || newName == null || oldName.isBlank() || newName.isBlank()) {
            FishyNotis.alert(Component.literal("§cInvalid profile name(s)"));
            return false;
        }

        if (oldName.equals(loaded)) saveToJson();
        String previous = oldName.replaceAll(NAME_PATTERN, "");
        String renamed = newName.replaceAll(NAME_PATTERN, "");

        if (previous.isBlank() || renamed.isBlank()) return false;

        var available = getAvailable();
        if (available.contains(previous) && !available.contains(renamed)) {

            try {
                var oldPath = Paths.get(getTrackerFilePath(previous));
                var newPath = Paths.get(getTrackerFilePath(renamed));
                Files.move(oldPath, newPath);
                if (Files.exists(oldPath)) Files.delete(oldPath);
                loaded = renamed;
                loadFromJson();            

                return true;
            } catch (IOException e) {
                LOGGER.error("Error renaming profile " + oldName + " to " + newName, e);
            }
        }
        return false;
    }

    public static boolean loadFromJson() {
        try {
            var path = Paths.get(getCurrentTrackerFilePath());
            if (!Files.exists(path)) return false;
            return apply(Files.readString(path));
        } catch (IOException e) {
            LOGGER.error("Error loading tracker data", e);
            return restoreAndReload();
        } catch (JsonSyntaxException | JsonIOException e) {
            LOGGER.error("Error parsing tracker data", e);
            return restoreAndReload();
        }
    }

    private static TrackerData migrate(String old) {
        var gson = new Gson();
        var json = gson.fromJson(old, JsonObject.class);

        if (json.has("sessionStartTime") && json.has("lastActivityTime") && json.has("totalPausedTime")) {
            long start = json.get("sessionStartTime").getAsLong();
            long lastActive = json.get("lastActivityTime").getAsLong();
            long pausedFor = json.get("totalPausedTime").getAsLong();
            long sessionDuration = lastActive - start - pausedFor;
            json.addProperty("uptime", sessionDuration);
            json.remove("sessionStartTime");
            json.remove("lastActivityTime");
            json.remove("totalPausedTime");
        }

        return gson.fromJson(json, TrackerData.class);
    }

    /** Parse and apply tracker JSON. Returns false if the content has no usable data. */
    private static boolean apply(String json) {
        if (json == null || json.isEmpty()) {
            TrackedItemData.clearAll();
            FishyNotis.notice("No tracker data found or new profile, resetting session");
            return true;
        }
        TrackerData data = migrate(json);
        if (data != null && data.itemCounts != null) {
            TrackedItemData.setSession(data);
            return true;
        } else return false;
    }

    /** Restore the loaded profile from its backup and reload the restored data, if possible. */
    private static boolean restoreAndReload() {
        if (!restoreBackup()) return false;

        try {
            var path = Paths.get(getCurrentTrackerFilePath());
            if (!Files.exists(path)) return false;
            FishyNotis.notice(
                "The file for profile '" + loaded + "' was corrupted and has been restored from backup.");
            return apply(Files.readString(path));

        } catch (IOException | JsonSyntaxException | JsonIOException e) {
            LOGGER.error("Error loading restored tracker data", e);
            FishyNotis.notice(
                "Backup for profile '" + loaded + "' was corrupted and could not be restored.");
            return false;
        }
    }

    public static void backupAll() {
        try {
            Path buDir = Paths.get(BU_DIR);
            Files.createDirectories(buDir);
            for (String profile : getAvailable()) {
                Path src = Paths.get(getTrackerFilePath(profile));
                if (Files.exists(src)) {
                    Path buFile = buDir.resolve(profile + JSON);
                    Files.copy(src, buFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException e) {
            LOGGER.error("Error saving tracker profile backups", e);
        }
    }

    private static boolean restoreBackup() {
        try {
            Path buFile = Paths.get(BU_DIR, loaded + JSON);
            Path dest = Paths.get(getTrackerFilePath(loaded));
            if (Files.exists(buFile)) {
                Files.copy(buFile, dest, StandardCopyOption.REPLACE_EXISTING);
                return true;
            }
        } catch (IOException e) {
            LOGGER.error("Error restoring tracker profile backup", e);
        }
        return false;
    }

    public static void createOrRenamePopup(boolean rename) {
        var parent = McApi.screen();
        var screen = new Overlay(parent);
        McApi.setScreen(screen);
        var tf = new FaTextField(Minecraft.getInstance().font,
            0, 0, 100, 20, Component.literal("e.g 'fishing'")
        );

        var popup = new ChoicePopup(
            rename ? "Rename profile:" : "Name for new profile:",
            Component.literal("Save"),
            Component.literal("Cancel"),
            () -> {
                var profile = tf.getValue();
                if (rename) renameProfile(loaded, profile);
                else createProfile(profile, false);
                McApi.setScreen(null);
            }, 
            () -> McApi.setScreen(null),
            tf,
            screen
        );

        screen.setWidget(popup);
    }

    private TrackerProfiles() {}
}
