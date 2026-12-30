package io.github.emberbocor.mythbound.core.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.util.GsonHelper;

/**
 * {@code config/mythbound-client.json}: HUD placement, local appearance settings, the evolution animation and how long the evolution confirmation
 * is held. Read when the client starts; a file missing a key is written again with its default. Files without {@code configVersion}
 * come from before the HUD moved to the screen corner: their {@code hotbar_right} (the old default) becomes
 * {@code bottom_right} once, and the file is written again with the version.
 */
public final class ClientConfig {
    private static final String FILE_NAME = Mythbound.MODID + "-client.json";
    private static final int VERSION = 2;
    private static final Gson JSON = new Gson();

    public enum Quality { FULL, REDUCED, MINIMAL }

    public record Animation(Quality you, Quality others, boolean lod, int full, int reduced, int minimal, boolean pulse) {
        static final Animation DEFAULT = new Animation(Quality.FULL, Quality.FULL, true, 24, 48, 96, true);

        private static Quality quality(JsonObject json, String key) {
            if (json.get(key) instanceof JsonPrimitive value && value.isString()) {
                for (Quality option : Quality.values()) {
                    if (option.name().equals(value.getAsString())) return option;
                }
            }
            return Quality.FULL;
        }

        private static int distance(JsonObject json, String key) {
            if (json.get(key) instanceof JsonPrimitive value && value.isNumber()) {
                try {
                    return value.getAsBigDecimal().intValueExact();
                } catch (ArithmeticException | NumberFormatException ignored) {
                    // A fractional or overflowing number cannot represent a block threshold.
                }
            }
            return 0;
        }

        private static Animation read(JsonObject json, Path file) {
            int[] values = {distance(json, "animationFullDistance"), distance(json, "animationReducedDistance"),
                    distance(json, "animationMinimalDistance")};
            int[] defaults = {24, 48, 96};
            // Keep the largest feasible subset. Prefer earlier boundaries on ties.
            for (int mask : new int[]{7, 3, 5, 6, 1, 2, 4, 0}) {
                long last = 0;
                int[] result = new int[3];
                for (int i = 0; i < 3; i++) {
                    long limit = Integer.MAX_VALUE - (2 - i);
                    for (int j = i + 1; j < 3; j++) {
                        if ((mask & (1 << j)) != 0) {
                            limit = (long) values[j] - (j - i);
                            break;
                        }
                    }
                    if (last >= limit) break;
                    long v = (mask & (1 << i)) != 0 ? values[i] : Math.clamp((long) defaults[i], last + 1, limit);
                    if (v <= last || v > limit) break;
                    result[i] = (int) v;
                    last = v;
                    if (i == 2) {
                        return new Animation(quality(json, "animationQualityYou"), quality(json, "animationQualityOthers"),
                                bool(json, "animationLodEnabled", true, file), result[0], result[1], result[2],
                                bool(json, "emissivePulseEnabled", true, file));
                    }
                }
            }
            return DEFAULT;
        }

        private void put(JsonObject json) {
            json.addProperty("animationQualityYou", you.name());
            json.addProperty("animationQualityOthers", others.name());
            json.addProperty("animationLodEnabled", lod);
            json.addProperty("animationFullDistance", full);
            json.addProperty("animationReducedDistance", reduced);
            json.addProperty("animationMinimalDistance", minimal);
            json.addProperty("emissivePulseEnabled", pulse);
        }
    }

    private static Animation animation = Animation.DEFAULT;

    public static Animation animation() {
        return animation;
    }

    public enum Anchor {
        HOTBAR_RIGHT, HOTBAR_LEFT, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT
    }

    private static Appearance appearance = Appearance.DEFAULT;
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

    /** Local settings only. The player's own appearance choice lives in server storage. */
    public record Appearance(boolean showAppearanceOthers, boolean emissiveDetailsYou, boolean emissiveDetailsOthers,
                             boolean hideCapeWithWingsYou, boolean hideCapeWithWingsOthers) {
        public static final Appearance DEFAULT = new Appearance(true, true, true, true, true);

        private static Appearance read(JsonObject json, Path file) {
            return new Appearance(
                    bool(json, "showAppearanceOthers", true, file),
                    bool(json, "emissiveDetailsYou", true, file),
                    bool(json, "emissiveDetailsOthers", true, file),
                    bool(json, "hideCapeWithWingsYou", true, file),
                    bool(json, "hideCapeWithWingsOthers", true, file));
        }

        private void put(JsonObject json) {
            json.addProperty("showAppearanceOthers", showAppearanceOthers);
            json.addProperty("emissiveDetailsYou", emissiveDetailsYou);
            json.addProperty("emissiveDetailsOthers", emissiveDetailsOthers);
            json.addProperty("hideCapeWithWingsYou", hideCapeWithWingsYou);
            json.addProperty("hideCapeWithWingsOthers", hideCapeWithWingsOthers);
        }
    }

    public static Appearance appearance() {
        return appearance;
    }

    public static boolean resetAppearance() {
        return saveAppearance(Appearance.DEFAULT);
    }

    public static boolean saveAppearance(Appearance settings) {
        return saveAppearance(settings, animation.you(), animation.others());
    }

    /** Persist a single GUI action without rewriting unrelated or externally edited settings. */
    public static boolean saveAppearance(Appearance settings, Quality you, Quality others) {
        Path file = Services.PLATFORM.configDirectory().resolve(FILE_NAME);
        try {
            boolean missing = Files.notExists(file);
            JsonObject json = missing ? currentSettings() : readFile(file);
            JsonObject updated = json.deepCopy();
            if (integer(json, "configVersion", file) > VERSION) return false;
            settings.put(updated);
            Animation next = new Animation(you, others, animation.lod(), animation.full(), animation.reduced(),
                    animation.minimal(), animation.pulse());
            if (missing) next.put(updated);
            updated.addProperty("animationQualityYou", you.name());
            updated.addProperty("animationQualityOthers", others.name());
            if (!updated.equals(json) && !write(file, updated)) {
                return false;
            }
            appearance = settings;
            animation = next;
            return true;
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not save appearance in {}: {}", file, e.getMessage());
            return false;
        }
    }

    public static void load() {
        Path file = Services.PLATFORM.configDirectory().resolve(FILE_NAME);
        try {
            if (Files.notExists(file)) {
                JsonObject json = currentSettings();
                appearance = Appearance.DEFAULT;
                animation = Animation.DEFAULT;
                animation.put(json);
                appearance.put(json);
                write(file, json);
                return;
            }
            JsonObject json = readFile(file);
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
            appearance = Appearance.read(json, file);
            animation = Animation.read(json, file);
            if (json.has("configVersion") && integer(json, "configVersion", file) > VERSION) return;
            JsonObject updated = json.deepCopy();
            if (!json.has("configVersion") && hudAnchor == Anchor.HOTBAR_RIGHT) {
                hudAnchor = Anchor.BOTTOM_RIGHT;
                updated.addProperty("hudAnchor", "bottom_right");
                Mythbound.LOGGER.info("{}: hudAnchor hotbar_right was the old default, changed to bottom_right", file);
            }
            currentSettings().entrySet().forEach(entry -> {
                if (!updated.has(entry.getKey())) {
                    updated.add(entry.getKey(), entry.getValue());
                }
            });
            appearance.put(updated);
            animation.put(updated);
            if (!updated.equals(json)) {
                write(file, updated);
            }
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not read {}, keeping current settings: {}", file, e.getMessage());
        }
    }

    private static JsonObject readFile(Path file) throws IOException {
        try (var reader = new JsonReader(Files.newBufferedReader(file, StandardCharsets.UTF_8))) {
            reader.setStrictness(Strictness.STRICT);
            JsonObject json = JSON.fromJson(reader, JsonObject.class);
            if (json == null || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Expected a single JSON object");
            }
            return json;
        }
    }

    private static JsonObject currentSettings() {
        JsonObject json = new JsonObject();
        json.addProperty("configVersion", VERSION);
        json.addProperty("hudEnabled", hudEnabled);
        json.addProperty("hudAnchor", hudAnchor.name().toLowerCase(Locale.ROOT));
        json.addProperty("hudOffsetX", hudOffsetX);
        json.addProperty("hudOffsetY", hudOffsetY);
        json.addProperty("showKeyLabels", showKeyLabels);
        json.addProperty("showResourceNumbers", showResourceNumbers);
        json.addProperty("inventoryButton", inventoryButton);
        json.addProperty("inventoryButtonOffsetX", inventoryButtonOffsetX);
        json.addProperty("inventoryButtonOffsetY", inventoryButtonOffsetY);
        json.addProperty("evolutionAnimation", evolutionAnimation);
        json.addProperty("confirmHoldTicks", confirmHoldTicks);
        return json;
    }

    private static boolean write(Path file, JsonObject json) {
        try {
            Files.createDirectories(file.getParent());
            Path temporary = Files.createTempFile(file.getParent(), FILE_NAME, ".tmp");
            try {
                try (var writer = new JsonWriter(Files.newBufferedWriter(temporary, StandardCharsets.UTF_8))) {
                    writer.setIndent("  ");
                    GsonHelper.writeValue(writer, json, null);
                }
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return true;
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not write {}: {}", file, e.getMessage());
            return false;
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
