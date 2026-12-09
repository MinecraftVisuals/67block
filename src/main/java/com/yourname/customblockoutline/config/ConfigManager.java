package com.yourname.customblockoutline.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.yourname.customblockoutline.CustomBlockOutline;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Saves and loads the module's settings to {@code config/customblockoutline.json}
 * in your Minecraft folder. The JSON itself comes from the module's own
 * toJson / fromJson, so the file holds the enabled flag and every setting by name.
 */
public final class ConfigManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("CustomBlockOutline");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ConfigManager() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("customblockoutline.json");
    }

    /** Reads the saved settings. A missing or broken file leaves the defaults in place. */
    public static void load() {
        Path file = file();
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root != null && root.isJsonObject()) {
                CustomBlockOutline.get().fromJson(root.getAsJsonObject());
            }
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Could not read {}; using default settings", file, e);
        }
    }

    /** Writes the current settings. Writes to a temp file first so a crash cannot corrupt the config. */
    public static void save() {
        Path file = file();
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(temp)) {
                GSON.toJson(CustomBlockOutline.get().toJson(), writer);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.warn("Could not save {}", file, e);
        }
    }
}
