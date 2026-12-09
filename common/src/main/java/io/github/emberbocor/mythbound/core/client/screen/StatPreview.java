package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.emberbocor.mythbound.core.ability.AttributeAbility;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/**
 * The important player stats with their difference to vanilla. Computed from the attribute abilities of the given
 * passives, so nothing is applied to the player.
 */
public final class StatPreview {
    private static final List<Stat> STATS = List.of(
            new Stat("max_health", Attributes.MAX_HEALTH, Unit.HEALTH),
            new Stat("armor", Attributes.ARMOR, Unit.NUMBER),
            new Stat("armor_toughness", Attributes.ARMOR_TOUGHNESS, Unit.NUMBER),
            new Stat("attack_damage", Attributes.ATTACK_DAMAGE, Unit.NUMBER),
            new Stat("attack_speed", Attributes.ATTACK_SPEED, Unit.NUMBER),
            new Stat("movement_speed", Attributes.MOVEMENT_SPEED, Unit.PERCENT_OF_VANILLA),
            new Stat("knockback_resistance", Attributes.KNOCKBACK_RESISTANCE, Unit.PERCENT));
    public static final int ROWS = STATS.size();

    private enum Unit {
        HEALTH, NUMBER, PERCENT_OF_VANILLA, PERCENT
    }

    private record Stat(String key, Holder<Attribute> attribute, Unit unit) {
    }

    public record Row(Component label, Component value, int color) {
    }

    private StatPreview() {
    }

    /** The passives of a path at level 1, with the automatic nodes that level 1 already unlocks. */
    public static List<PassiveAbility> levelOne(PathDefinition definition, SkillTree tree) {
        PathProgress progress = new PathProgress();
        boolean changed = true;
        while (changed && tree != null) {
            changed = false;
            for (var entry : tree.nodes().entrySet()) {
                if (entry.getValue().auto() && CharacterLogic.unlockState(tree, progress, entry.getKey(), Integer.MAX_VALUE)
                        == CharacterLogic.UnlockState.AVAILABLE) {
                    progress.nodes().add(entry.getKey());
                    changed = true;
                }
            }
        }
        return CharacterLogic.passives(definition, tree, progress);
    }

    public static List<Row> rows(List<PassiveAbility> passives) {
        List<Row> rows = new ArrayList<>();
        for (Stat stat : STATS) {
            double base = DefaultAttributes.getSupplier(EntityType.PLAYER).getBaseValue(stat.attribute());
            double value = value(stat.attribute(), base, passives);
            double shown = display(stat.unit(), base, value);
            double vanilla = display(stat.unit(), base, base);
            double difference = shown - vanilla;
            boolean same = Math.abs(difference) < 0.005;
            String text = format(stat.unit(), shown);
            if (!same) {
                text += " (" + (difference > 0 ? "+" : "−") + format(stat.unit(), Math.abs(difference)) + ")";
            }
            int color = same ? Palette.TEXT : difference > 0 ? Palette.GOOD : Palette.BAD;
            rows.add(new Row(Component.translatable("mythbound.stat." + stat.key()), Component.literal(text), color));
        }
        return rows;
    }

    private static double value(Holder<Attribute> attribute, double base, List<PassiveAbility> passives) {
        double added = base;
        double multipliedBase = 0;
        double multiplier = 1;
        for (PassiveAbility passive : passives) {
            if (passive instanceof AttributeAbility ability && ability.attribute().equals(attribute)) {
                if (ability.operation() == AttributeModifier.Operation.ADD_VALUE) {
                    added += ability.amount();
                } else if (ability.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                    multipliedBase += ability.amount();
                } else {
                    multiplier *= 1 + ability.amount();
                }
            }
        }
        return attribute.value().sanitizeValue((added + added * multipliedBase) * multiplier);
    }

    private static double display(Unit unit, double base, double value) {
        return switch (unit) {
            case PERCENT_OF_VANILLA -> base == 0 ? 0 : value / base * 100;
            case PERCENT -> value * 100;
            default -> value;
        };
    }

    private static String format(Unit unit, double value) {
        String number = Math.abs(value - Math.round(value)) < 0.005
                ? Long.toString(Math.round(value)) : String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
        return switch (unit) {
            case HEALTH -> Component.translatable("mythbound.stat.unit.health", number).getString();
            case PERCENT_OF_VANILLA, PERCENT -> number + "%";
            default -> number;
        };
    }

    public static int height() {
        return ROWS * MythDraw.LINE_HEIGHT;
    }

    /** Draws the rows inside {@code width}, scaled down when a row would not fit. */
    public static void render(GuiGraphicsExtractor graphics, List<Row> rows, int x, int y, int width) {
        int needed = 0;
        for (Row row : rows) {
            needed = Math.max(needed, MythDraw.width(row.label()) + 6 + MythDraw.width(row.value()));
        }
        float scale = needed > width ? Math.max(0.5F, width / (float) needed) : 1;
        int scaledWidth = (int) (width / scale);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float rowY = y + i * MythDraw.LINE_HEIGHT * scale;
            MythDraw.scaled(graphics, row.label(), x, rowY, scale, Palette.MUTED, true);
            MythDraw.scaled(graphics, row.value(), x + (scaledWidth - MythDraw.width(row.value())) * scale, rowY, scale, row.color(), true);
        }
    }
}
