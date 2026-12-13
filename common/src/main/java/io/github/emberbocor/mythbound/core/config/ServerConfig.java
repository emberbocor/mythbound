package io.github.emberbocor.mythbound.core.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.jetbrains.annotations.Nullable;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlFormat;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.data.ServerSettings;
import io.github.emberbocor.mythbound.core.platform.Services;

/** {@code config/mythbound-server.toml}, read when the server starts. */
public final class ServerConfig {
    static final String FILE_NAME = Mythbound.MODID + "-server.toml";
    private static final String DEFAULT_TEXT = """
            # Mythbound server config. Changes take effect after a server restart.
            # A missing or invalid value uses its default (invalid values are reported in the log).

            [levels]
            # Highest origin level and highest class level (1-1000).
            originMaxLevel = 50
            classMaxLevel = 50

            [xp]
            # XP needed to go from level L to L+1: base + scale * (L - 1) ^ exponent (rounded).
            originBase = 100.0
            originScale = 20.0
            originExponent = 1.3
            classBase = 100.0
            classScale = 20.0
            classExponent = 1.3
            # Multiplies all origin / class XP gained (0 disables gaining XP).
            originMultiplier = 1.0
            classMultiplier = 1.0

            [points]
            # Skill points at level 1 and per level gained, per path.
            originStartingPoints = 1
            classStartingPoints = 1
            originPointsPerLevel = 1
            classPointsPerLevel = 1

            [slots]
            # Active skill slots per path (0-6; 6 slot keybinds are registered per path).
            originSlots = 3
            classSlots = 2

            [skills]
            # Multiplies the cooldown and the resource cost of every active skill.
            cooldownMultiplier = 1.0
            costMultiplier = 1.0

            [abilities]
            # A player counts as in combat for this many ticks after dealing damage to or taking damage from a living entity.
            combatTimeout = 100
            # Who counts as an ally for abilities that affect allies:
            # "all_players" = every other player, your tamed animals, your summons and iron golems;
            # "team_only" = only players on your scoreboard team, plus your tamed animals and summons.
            allyMode = "all_players"

            [death]
            # On death a player loses this percentage of the XP gained in the current level (never a level).
            penaltyEnabled = true
            originPenaltyPercent = 25.0
            classPenaltyPercent = 25.0

            [items]
            # false disables the item: it does nothing when used. Admin commands always work.
            changeOriginItem = true
            changeClassItem = true
            respecItem = true

            [messages]
            # Tell the other players in chat when a player evolves (origin) or specializes (class).
            announceEvolution = true

            [creation]
            # Give the origin and class starter kits after the character creation screen.
            starterKits = true
            # Also give the new starter kit when an origin or class is changed with an item.
            starterKitOnChange = false
            # Players take no damage until they finished the character creation screen.
            invulnerableUntilCreated = true
            """;

    private static volatile Values values = new Values(null);

    private ServerConfig() {
    }

    public static Values get() {
        return values;
    }

    public static void load() {
        Path file = Services.PLATFORM.configDirectory().resolve(FILE_NAME);
        String text = DEFAULT_TEXT;
        if (Files.exists(file)) {
            try {
                text = Files.readString(file, StandardCharsets.UTF_8);
            } catch (IOException e) {
                Mythbound.LOGGER.warn("Could not read {}, using defaults: {}", file, e.getMessage());
            }
        } else {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, DEFAULT_TEXT, StandardCharsets.UTF_8);
                Mythbound.LOGGER.info("Created {}", file);
            } catch (IOException e) {
                Mythbound.LOGGER.warn("Could not write {}: {}", file, e.getMessage());
            }
        }
        UnmodifiableConfig config = null;
        try {
            config = TomlFormat.instance().createParser().parse(text);
        } catch (RuntimeException e) {
            Mythbound.LOGGER.warn("Could not parse {}, using defaults: {}", file, e.getMessage());
        }
        values = new Values(new Reader(file, config));
    }

    /** All values, read once. */
    public static final class Values {
        public final int originMaxLevel;
        public final int classMaxLevel;
        private final double[] xpBase = new double[2];
        private final double[] xpScale = new double[2];
        private final double[] xpExponent = new double[2];
        private final double[] xpMultiplier = new double[2];
        private final int[] startingPoints = new int[2];
        private final int[] pointsPerLevel = new int[2];
        private final int[] slots = new int[2];
        public final double cooldownMultiplier;
        public final double costMultiplier;
        public final int combatTimeout;
        public final boolean teamOnlyAllies;
        public final boolean deathPenalty;
        private final double[] penaltyPercent = new double[2];
        public final boolean changeOriginItem;
        public final boolean changeClassItem;
        public final boolean respecItem;
        public final boolean starterKits;
        public final boolean starterKitOnChange;
        public final boolean invulnerableUntilCreated;
        public final boolean announceEvolution;

        Values(@Nullable Reader r) {
            r = r == null ? new Reader(null, null) : r;
            originMaxLevel = r.integer("levels.originMaxLevel", 50, 1, 1000);
            classMaxLevel = r.integer("levels.classMaxLevel", 50, 1, 1000);
            for (PathType path : PathType.values()) {
                String p = path == PathType.ORIGIN ? "origin" : "class";
                int i = path.ordinal();
                xpBase[i] = r.decimal("xp." + p + "Base", 100, 1, 1e9);
                xpScale[i] = r.decimal("xp." + p + "Scale", 20, 0, 1e9);
                xpExponent[i] = r.decimal("xp." + p + "Exponent", 1.3, 0, 10);
                xpMultiplier[i] = r.decimal("xp." + p + "Multiplier", 1, 0, 1000);
                startingPoints[i] = r.integer("points." + p + "StartingPoints", 1, 0, 10000);
                pointsPerLevel[i] = r.integer("points." + p + "PointsPerLevel", 1, 0, 10000);
                slots[i] = r.integer("slots." + p + "Slots", path == PathType.ORIGIN ? 3 : 2, 0, PathProgress.MAX_SLOTS);
                penaltyPercent[i] = r.decimal("death." + p + "PenaltyPercent", 25, 0, 100);
            }
            cooldownMultiplier = r.decimal("skills.cooldownMultiplier", 1, 0, 100);
            costMultiplier = r.decimal("skills.costMultiplier", 1, 0, 100);
            combatTimeout = r.integer("abilities.combatTimeout", 100, 0, 72000);
            teamOnlyAllies = r.choice("abilities.allyMode", "all_players", "all_players", "team_only").equals("team_only");
            deathPenalty = r.bool("death.penaltyEnabled", true);
            changeOriginItem = r.bool("items.changeOriginItem", true);
            changeClassItem = r.bool("items.changeClassItem", true);
            respecItem = r.bool("items.respecItem", true);
            starterKits = r.bool("creation.starterKits", true);
            starterKitOnChange = r.bool("creation.starterKitOnChange", false);
            invulnerableUntilCreated = r.bool("creation.invulnerableUntilCreated", true);
            announceEvolution = r.bool("messages.announceEvolution", true);
        }

        public int maxLevel(PathType path) {
            return path == PathType.ORIGIN ? originMaxLevel : classMaxLevel;
        }

        public long xpToNext(PathType path, int level) {
            int i = path.ordinal();
            return Math.max(1, Math.round(xpBase[i] + xpScale[i] * Math.pow(level - 1, xpExponent[i])));
        }

        public double xpMultiplier(PathType path) {
            return xpMultiplier[path.ordinal()];
        }

        public int startingPoints(PathType path) {
            return startingPoints[path.ordinal()];
        }

        public int pointsPerLevel(PathType path) {
            return pointsPerLevel[path.ordinal()];
        }

        public int slots(PathType path) {
            return slots[path.ordinal()];
        }

        public double penaltyPercent(PathType path) {
            return penaltyPercent[path.ordinal()];
        }

        public ServerSettings settings() {
            return new ServerSettings(slots(PathType.ORIGIN), slots(PathType.CLASS), originMaxLevel, classMaxLevel,
                    changeOriginItem, changeClassItem, respecItem, (float) costMultiplier);
        }
    }

    private record Reader(@Nullable Path file, @Nullable UnmodifiableConfig config) {
        int integer(String key, int fallback, int min, int max) {
            Object value = value(key);
            if (value == null) {
                return fallback;
            }
            if ((value instanceof Integer || value instanceof Long) && ((Number) value).longValue() >= min && ((Number) value).longValue() <= max) {
                return ((Number) value).intValue();
            }
            warn("{} must be a whole number from {} to {}, got '{}'; using {}", key, min, max, value, fallback);
            return fallback;
        }

        double decimal(String key, double fallback, double min, double max) {
            Object value = value(key);
            if (value == null) {
                return fallback;
            }
            if (value instanceof Number number && Double.isFinite(number.doubleValue()) && number.doubleValue() >= min && number.doubleValue() <= max) {
                return number.doubleValue();
            }
            warn("{} must be a number from {} to {}, got '{}'; using {}", key, min, max, value, fallback);
            return fallback;
        }

        String choice(String key, String fallback, String... allowed) {
            Object value = value(key);
            if (value == null) {
                return fallback;
            }
            for (String option : allowed) {
                if (option.equals(value)) {
                    return option;
                }
            }
            warn("{} must be one of {}, got '{}'; using {}", key, java.util.Arrays.toString(allowed), value, fallback);
            return fallback;
        }

        boolean bool(String key, boolean fallback) {
            Object value = value(key);
            if (value == null) {
                return fallback;
            }
            if (value instanceof Boolean bool) {
                return bool;
            }
            warn("{} must be true or false, got '{}'; using {}", key, value, fallback);
            return fallback;
        }

        @Nullable
        private Object value(String key) {
            return config == null ? null : config.get(key);
        }

        private void warn(String message, Object... args) {
            Mythbound.LOGGER.warn("{}: {}", file, org.slf4j.helpers.MessageFormatter.arrayFormat(message, args).getMessage());
        }
    }
}
