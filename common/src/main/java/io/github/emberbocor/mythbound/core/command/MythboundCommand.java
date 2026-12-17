package io.github.emberbocor.mythbound.core.command;

import java.util.Collection;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.data.Definitions;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /mythbound} (permission level 2): view and change origin, class, levels, XP, points, nodes (evolution
 * included) and reset characters. Admin changes need no item and ignore the item config.
 */
public final class MythboundCommand {
    private MythboundCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("mythbound")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        root.then(Commands.literal("info").then(Commands.argument("player", EntityArgument.player())
                .executes(MythboundCommand::info)));
        root.then(Commands.literal("reset").then(Commands.argument("targets", EntityArgument.players())
                .executes(context -> each(context, "reset", CharacterService::resetCharacter))));
        for (PathType path : PathType.values()) {
            String name = path.getSerializedName();
            root.then(Commands.literal(name).then(Commands.argument("targets", EntityArgument.players())
                    .then(Commands.literal("set").then(Commands.argument("id", IdentifierArgument.id())
                            .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(Definitions.server().paths(path).keySet(), builder))
                            .executes(context -> setPath(context, path))))
                    .then(Commands.literal("level").then(Commands.argument("level", IntegerArgumentType.integer(1))
                            .executes(context -> each(context, name + ".level",
                                    player -> CharacterService.setLevel(player, path, IntegerArgumentType.getInteger(context, "level"))))))
                    .then(Commands.literal("xp").then(Commands.argument("amount", IntegerArgumentType.integer(1))
                            .executes(context -> each(context, name + ".xp",
                                    player -> CharacterService.addXp(player, path, IntegerArgumentType.getInteger(context, "amount"), false)))))
                    .then(Commands.literal("points").then(Commands.argument("amount", IntegerArgumentType.integer())
                            .executes(context -> each(context, name + ".points", player -> {
                                PathProgress progress = CharacterService.get(player).path(path);
                                progress.setBonusPoints(progress.bonusPoints() + IntegerArgumentType.getInteger(context, "amount"));
                                CharacterService.sync(player);
                            }))))
                    .then(Commands.literal("respec").executes(context -> each(context, name + ".respec", player -> CharacterService.respec(player, path))))
                    .then(Commands.literal("node").then(Commands.argument("node", StringArgumentType.word())
                            .suggests((context, builder) -> suggestNodes(context, builder, path))
                            .then(Commands.literal("unlock").executes(context -> unlock(context, path, false))
                                    .then(Commands.literal("silent").executes(context -> unlock(context, path, true))))
                            .then(Commands.literal("lock").executes(context -> each(context, name + ".node",
                                    player -> CharacterService.lockNode(player, path, StringArgumentType.getString(context, "node")))))))));
        }
        dispatcher.register(root);
    }

    private static int unlock(CommandContext<CommandSourceStack> context, PathType path, boolean silent) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        String key = StringArgumentType.getString(context, "node");
        CommandSourceStack source = context.getSource();
        int added = 0;
        for (ServerPlayer player : targets) {
            CharacterService.NodeResult result = CharacterService.forceNode(player, path, key, silent);
            String fallback = switch (result) {
                case ADDED -> null;
                case MISSING -> "%s has no node named %s in this tree.";
                case UNCHANGED -> "%s already has node %s.";
                case NOT_READY -> "Cannot unlock %2$s for %1$s until a datapack reload succeeds.";
                case EQUIPMENT -> "%s must remove incompatible equipment before unlocking %s.";
            };
            if (fallback == null) {
                added++;
            } else {
                String reason = "mythbound.command.unlock_" + result.name().toLowerCase(java.util.Locale.ROOT);
                source.sendFailure(Component.translatableWithFallback(reason, fallback, player.getName(), key));
            }
        }
        Component summary = Component.translatableWithFallback("mythbound.command.unlock_summary",
                "Node %s: %s unlocked, %s failed.", key, added, targets.size() - added);
        if (added == 0) {
            source.sendFailure(summary);
        } else {
            source.sendSuccess(() -> summary, true);
        }
        return added;
    }

    private interface PlayerAction {
        void apply(ServerPlayer player) throws CommandSyntaxException;
    }

    private static int each(CommandContext<CommandSourceStack> context, String key, PlayerAction action) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "targets");
        for (ServerPlayer player : players) {
            action.apply(player);
        }
        context.getSource().sendSuccess(() -> Component.translatable("mythbound.command." + key, players.size()), true);
        return players.size();
    }

    private static int setPath(CommandContext<CommandSourceStack> context, PathType path) throws CommandSyntaxException {
        Identifier id = IdentifierArgument.getId(context, "id");
        if (!Definitions.server().paths(path).containsKey(id)) {
            context.getSource().sendFailure(Component.translatable("mythbound.command.unknown_" + path.getSerializedName(), id.toString()));
            return 0;
        }
        return each(context, path.getSerializedName() + ".set", player -> {
            CharacterData data = CharacterService.get(player);
            if (data.created()) {
                CharacterService.changePath(player, path, id, false);
            } else {
                data.path(path).reset(java.util.Optional.of(id));
                CharacterService.sync(player);
            }
        });
    }

    private static java.util.concurrent.CompletableFuture<Suggestions> suggestNodes(CommandContext<CommandSourceStack> context,
                                                                                   SuggestionsBuilder builder, PathType path) {
        try {
            for (ServerPlayer player : EntityArgument.getPlayers(context, "targets")) {
                SkillTree tree = CharacterService.tree(CharacterService.get(player), path);
                if (tree != null) {
                    return SharedSuggestionProvider.suggest(tree.nodes().keySet(), builder);
                }
            }
        } catch (CommandSyntaxException ignored) {
            // no suggestions without valid targets
        }
        return builder.buildFuture();
    }

    private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        CharacterData data = CharacterService.get(player);
        CommandSourceStack source = context.getSource();
        source.sendSuccess(() -> Component.translatable("mythbound.command.info.header", player.getDisplayName(), String.valueOf(data.created())), false);
        for (PathType path : PathType.values()) {
            PathProgress progress = data.path(path);
            SkillTree tree = CharacterService.tree(data, path);
            PathDefinition definition = CharacterService.definition(data, path);
            Component form = definition == null || CharacterLogic.form(tree, progress).isEmpty() ? Component.literal("-")
                    : CharacterLogic.displayName(definition, tree, progress);
            List<String> nodes = List.copyOf(progress.nodes());
            source.sendSuccess(() -> Component.translatable("mythbound.command.info." + path.getSerializedName(),
                    progress.id().map(Identifier::toString).orElse("-"),
                    CharacterService.definition(data, path) == null ? "missing" : "ok",
                    progress.level(), progress.xp(), CharacterService.points(data, path), form, String.join(", ", nodes)), false);
        }
        return 1;
    }
}
