package io.github.emberbocor.mythbound.core.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.util.GsonHelper;

/**
 * {@code config/mythbound-client.json}: HUD placement, the evolution animation and how long the evolution confirmation
 * is held. Read when the client starts; a file missing a key is written again with its default. Files without {@code configVersion}
 * come from before the HUD moved to the screen corner: their {@code hotbar_right} (the old default) becomes
 * {@code bottom_right} once, and the file is written again with the version.
 */
public final class ClientConfig {
    private static final String FILE_NAME = Mythbound.MODID + "-client.json";
    private static final int VERSION = 2;

    public enum Anchor {
        HOTBAR_RIGHT, HOTBAR_LEFT, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT
    }

    private static boolean hudEnabled = true;
    private static Anchor hudAnchor = Anchor.BOTTOM_RIGHT;
    private static int hudOffsetX;
    private static int hudOffsetY;
    private static boolean showKeyLabels = true;
    private static boolean showResourceNumbers = true;
    private static boolean inventoryButton = true;
    private static int inventoryButtonOffsetX;
    private static int inventoryButtonOffsetY;
    private static boolean evolutionAnimation = true;
    private static int confirmHoldTicks = 30;

    private ClientConfig() {
    }

    public static void load() {
        Path file = Services.PLATFORM.configDirectory().resolve(FILE_NAME);
        if (!Files.exists(file)) {
            write(file);
            return;
        }
        try {
            JsonObject json = GsonHelper.parse(Files.readString(file, StandardCharsets.UTF_8));
            hudEnabled = bool(json, "hudEnabled", true, file);
            hudAnchor = anchor(json, file);
            hudOffsetX = integer(json, "hudOffsetX", file);
            hudOffsetY = integer(json, "hudOffsetY", file);
            showKeyLabels = bool(json, "showKeyLabels", true, file);
            showResourceNumbers = bool(json, "showResourceNumbers", true, file);
            inventoryButton = bool(json, "inventoryButton", true, file);
            inventoryButtonOffsetX = integer(json, "inventoryButtonOffsetX", file);
            inventoryButtonOffsetY = integer(json, "inventoryButtonOffsetY", file);
            evolutionAnimation = bool(json, "evolutionAnimation", true, file);
            confirmHoldTicks = json.has("confirmHoldTicks") ? Math.clamp(integer(json, "confirmHoldTicks", file), 1, 200) : 30;
            if (!json.has("configVersion")) {
                if (hudAnchor == Anchor.HOTBAR_RIGHT) {
                    hudAnchor = Anchor.BOTTOM_RIGHT;
                    Mythbound.LOGGER.info("{}: hudAnchor hotbar_right was the old default, changed to bottom_right", file);
                }
                write(file);
            } else if (!json.has("evolutionAnimation") || !json.has("confirmHoldTicks")) {
                write(file);
            }
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not read {}, using defaults: {}", file, e.getMessage());
        }
    }

    private static void write(Path file) {
        String json = String.format(Locale.ROOT, """
                {
                  "configVersion": %d,
                  "hudEnabled": %s,
                  "hudAnchor": "%s",
                  "hudOffsetX": %d,
                  "hudOffsetY": %d,
                  "showKeyLabels": %s,
                  "showResourceNumbers": %s,
                  "inventoryButton": %s,
                  "inventoryButtonOffsetX": %d,
                  "inventoryButtonOffsetY": %d,
                  "evolutionAnimation": %s,
                  "confirmHoldTicks": %d
                }
                """, VERSION, hudEnabled, hudAnchor.name().toLowerCase(Locale.ROOT), hudOffsetX, hudOffsetY, showKeyLabels, showResourceNumbers,
                inventoryButton, inventoryButtonOffsetX, inventoryButtonOffsetY, evolutionAnimation, confirmHoldTicks);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException e) {
            Mythbound.LOGGER.warn("Could not write {}: {}", file, e.getMessage());
        }
    }

    private static boolean bool(JsonObject json, String key, boolean fallback, Path file) {
        if (json.get(key) instanceof JsonPrimitive value && value.isBoolean()) {
            return value.getAsBoolean();
        }
        if (json.has(key)) {
            Mythbound.LOGGER.warn("{}: {} must be true or false; using {}", file, key, fallback);
        }
        return fallback;
    }

    private static int integer(JsonObject json, String key, Path file) {
        if (json.get(key) instanceof JsonPrimitive value && value.isNumber()) {
            return value.getAsInt();
        }
        if (json.has(key)) {
            Mythbound.LOGGER.warn("{}: {} must be a whole number; using 0", file, key);
        }
        return 0;
    }

    private static Anchor anchor(JsonObject json, Path file) {
        if (json.get("hudAnchor") instanceof JsonPrimitive value && value.isString()) {
            for (Anchor anchor : Anchor.values()) {
                if (anchor.name().equalsIgnoreCase(value.getAsString())) {
                    return anchor;
                }
            }
        }
        if (json.has("hudAnchor")) {
            Mythbound.LOGGER.warn("{}: hudAnchor must be one of bottom_right, bottom_left, hotbar_right, hotbar_left, top_left, top_right; using bottom_right", file);
        }
        return Anchor.BOTTOM_RIGHT;
    }

    public static boolean inventoryButton() {
        return inventoryButton;
    }

    public static int inventoryButtonOffsetX() {
        return inventoryButtonOffsetX;
    }

    public static int inventoryButtonOffsetY() {
        return inventoryButtonOffsetY;
    }

    public static boolean hudEnabled() {
        return hudEnabled;
    }

    public static Anchor hudAnchor() {
        return hudAnchor;
    }

    public static int hudOffsetX() {
        return hudOffsetX;
    }

    public static int hudOffsetY() {
        return hudOffsetY;
    }

    public static boolean showKeyLabels() {
        return showKeyLabels;
    }

    public static boolean showResourceNumbers() {
        return showResourceNumbers;
    }

    /** Play the evolution animation on screen (the world effect and sound are not affected). */
    public static boolean evolutionAnimation() {
        return evolutionAnimation;
    }

    /** Ticks the evolve button (or Enter) must be held in the evolution dialog (1-200, default 30 = 1.5 s). */
    public static int confirmHoldTicks() {
        return confirmHoldTicks;
    }
}
