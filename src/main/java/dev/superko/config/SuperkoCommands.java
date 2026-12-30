package dev.superko.config;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.superko.compat.ComponentCompat;
import dev.superko.compat.RegistryCompat;
import dev.superko.core.SuperkoJudge;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.Commands;

import java.util.Arrays;
import java.util.List;

/**
 * {@code /superko} is registered into the vanilla dispatcher by {@code CommandsMixin}, so
 * no Fabric API is required. Permission level 2 (ops).
 */
public final class SuperkoCommands {
    private static final String PREFIX = "[Superko] ";

    private SuperkoCommands() {
    }

    private static boolean canUse(CommandSourceStack src) {
        //? if >=1.21.11 {
        /*return src.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
        *///?} else {
        return src.hasPermission(2);
        //?}
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("superko")
                .requires(SuperkoCommands::canUse)
                .then(Commands.literal("on").executes(ctx -> {
                    SuperkoConfig.setEnabled(true);
                    ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(PREFIX + "enabled"), true);
                    return 1;
                }))
                .then(Commands.literal("off").executes(ctx -> {
                    SuperkoConfig.setEnabled(false);
                    ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(PREFIX + "disabled (chains run vanilla behavior)"), true);
                    return 1;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    SuperkoConfig c = SuperkoConfig.get();
                    ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(PREFIX
                            + "enabled=" + c.enabled
                            + ", logLevel=" + c.logLevel
                            + ", exemptBlocks=" + SuperkoConfig.exemptList()), false);
                    ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(PREFIX
                            + "chains started=" + SuperkoJudge.chainsStarted
                            + ", judged setBlocks=" + SuperkoJudge.judgedSetBlocks
                            + ", recorded setBlocks=" + SuperkoJudge.recordedSetBlocks
                            + ", rejected setBlocks=" + SuperkoJudge.rejectedSetBlocks
                            + ", chains given up=" + SuperkoJudge.bypassedChains), false);
                    ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(PREFIX
                            + "last ended chain: touched=" + SuperkoJudge.lastChainTouched
                            + ", snapshots=" + SuperkoJudge.lastChainHistory
                            + " (these grow while a chain records changes)"), false);
                    return 1;
                }))
                .then(Commands.literal("log")
                        .then(Commands.argument("level", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        Arrays.asList("none", "console", "broadcast", "debug"), b))
                                .executes(ctx -> {
                                    String level = StringArgumentType.getString(ctx, "level").toLowerCase(java.util.Locale.ROOT);
                                    if (!level.equals("none") && !level.equals("console")
                                            && !level.equals("broadcast") && !level.equals("debug")) {
                                        ctx.getSource().sendFailure(ComponentCompat.literal(
                                                PREFIX + "unknown log level '" + level + "' (none|console|broadcast|debug)"));
                                        return 0;
                                    }
                                    SuperkoConfig.setLogLevel(level);
                                    ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(PREFIX + "log level set to " + level), true);
                                    return 1;
                                })))
                .then(Commands.literal("exempt")
                        .then(Commands.literal("add")
                                .then(Commands.argument("block", StringArgumentType.string())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(
                                                RegistryCompat.blockKeys(), b))
                                        .executes(ctx -> {
                                            String id = StringArgumentType.getString(ctx, "block");
                                            if (SuperkoConfig.addExempt(id)) {
                                                ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(
                                                        PREFIX + "exempted " + SuperkoConfig.parseBlockId(id)), true);
                                                return 1;
                                            }
                                            ctx.getSource().sendFailure(ComponentCompat.literal(
                                                    PREFIX + "cannot exempt '" + id + "' (unknown block or already listed)"));
                                            return 0;
                                        })))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("block", StringArgumentType.string())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                                SuperkoConfig.exemptList(), b))
                                        .executes(ctx -> {
                                            String id = StringArgumentType.getString(ctx, "block");
                                            if (SuperkoConfig.removeExempt(id)) {
                                                ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(
                                                        PREFIX + "no longer exempting " + id), true);
                                                return 1;
                                            }
                                            ctx.getSource().sendFailure(ComponentCompat.literal(
                                                    PREFIX + "'" + id + "' is not on the exempt list"));
                                            return 0;
                                        })))
                        .then(Commands.literal("list").executes(ctx -> {
                            List<String> list = SuperkoConfig.exemptList();
                            ComponentCompat.sendSuccess(ctx.getSource(), ComponentCompat.literal(
                                    PREFIX + "exempt blocks: " + (list.isEmpty() ? "(none)" : list)), false);
                            return 1;
                        })));
    }
}