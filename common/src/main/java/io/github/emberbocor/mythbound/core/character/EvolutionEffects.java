package io.github.emberbocor.mythbound.core.character;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import io.github.emberbocor.mythbound.core.data.Evolution;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * What happens around an evolution (origin) or specialization (class): the animation payload for the player, a sound
 * and a particle swirl in the world for everyone near, and a chat line for the other players.
 */
public final class EvolutionEffects {
    private static final int EVOLUTION_TICKS = 60;
    private static final int SPECIALIZATION_TICKS = 30;
    private static final Map<UUID, Swirl> SWIRLS = new HashMap<>();

    private EvolutionEffects() {
    }

    private record Swirl(int color, ParticleOptions accent, boolean evolution, int[] age) {
    }

    public static void celebrate(ServerPlayer player, PathType path, String key, SkillTree tree, PathDefinition definition) {
        SkillNode node = tree.node(key);
        if (node == null || node.evolution().isEmpty()) {
            return;
        }
        Evolution evolution = node.evolution().get();
        boolean origin = path == PathType.ORIGIN;
        Services.PLATFORM.sendToPlayer(player, new EvolutionPayload(path, key));
        ServerLevel level = player.level();
        if (origin) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7F, 1.0F);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, origin ? 0.8F : 1.0F);
        int color = CharacterLogic.accentColor(evolution, definition, CharacterService.defs().resources()::get);
        SWIRLS.put(player.getUUID(), new Swirl(color, warm(color) ? ParticleTypes.FLAME : ParticleTypes.END_ROD, origin, new int[1]));
        if (origin) {
            level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, color), player.getX(), player.getY() + 1.0, player.getZ(), 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.2, 0.3, 0.2, 0.12);
        }
        if (ServerConfig.get().announceEvolution) {
            Component name = Component.empty().append(evolution.name()).withColor(color & 0xFFFFFF);
            Component article = evolution.name().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translatable
                    ? Component.translatableWithFallback(translatable.getKey() + ".indefinite", "%s", name) : name;
            Component message = Component.translatable("mythbound.message.announce." + (origin ? "evolution" : "specialization"),
                    player.getDisplayName(), article);
            for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
                if (other != player) {
                    other.sendSystemMessage(message);
                }
            }
        }
    }

    /** Warm accents (red to yellow) swirl with flames, the others with end rod sparks. */
    private static boolean warm(int color) {
        int red = color >> 16 & 0xFF;
        int green = color >> 8 & 0xFF;
        int blue = color & 0xFF;
        return red >= green && red - blue > 70;
    }

    public static void tick(ServerPlayer player) {
        Swirl swirl = SWIRLS.get(player.getUUID());
        if (swirl == null) {
            return;
        }
        int age = swirl.age()[0]++;
        int duration = swirl.evolution() ? EVOLUTION_TICKS : SPECIALIZATION_TICKS;
        if (age >= duration) {
            SWIRLS.remove(player.getUUID());
            return;
        }
        ServerLevel level = player.level();
        float progress = age / (float) duration;
        DustParticleOptions dust = new DustParticleOptions(swirl.color() & 0xFFFFFF, swirl.evolution() ? 1.3F : 0.9F);
        if (swirl.evolution()) {
            double radius = 1.1 - 0.5 * progress;
            double y = player.getY() + 0.1 + 2.2 * progress;
            for (int arm = 0; arm < 3; arm++) {
                double angle = age * 0.45 + arm * Mth.TWO_PI / 3;
                level.sendParticles(dust, player.getX() + Math.cos(angle) * radius, y, player.getZ() + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
            }
            if (age % 3 == 0) {
                double angle = age * 0.45;
                level.sendParticles(swirl.accent(), player.getX() + Math.cos(angle) * radius, y, player.getZ() + Math.sin(angle) * radius, 1, 0, 0.02, 0, 0.01);
            }
        } else {
            double y = player.getY() + 0.1 + 0.6 * progress;
            for (int i = 0; i < 2; i++) {
                double angle = age * 0.42 + i * Math.PI;
                level.sendParticles(dust, player.getX() + Math.cos(angle) * 0.8, y, player.getZ() + Math.sin(angle) * 0.8, 1, 0, 0, 0, 0);
            }
        }
    }

    public static void remove(ServerPlayer player) {
        SWIRLS.remove(player.getUUID());
    }
}
