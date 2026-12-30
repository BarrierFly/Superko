package dev.superko.mixin;

import com.mojang.brigadier.CommandDispatcher;
//? if >=1.19 {
import com.mojang.brigadier.ParseResults;
//?}
import dev.superko.config.SuperkoCommands;
import dev.superko.hooks.SuperkoHooks;
import net.minecraft.commands.CommandSourceStack;
//? if >=1.19 {
import net.minecraft.commands.CommandBuildContext;
//?}
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Registers {@code /superko} directly into the vanilla dispatcher so no Fabric API is
 * required, and opens a chain around command execution. {@code performCommand} covers
 * console, RCON, chat commands, command blocks and {@code /function} invocations (the
 * function body runs inside the invoking command's chain). Scheduled or {@code #tick}/
 * {@code #load} function bodies start outside any command and are not covered here. The
 * chain is only started for the outermost command (commands nested in a packet /
 * block-entity / enclosing-function chain keep that chain).
 *
 * <p>The constructor gained a {@code CommandBuildContext} parameter and {@code performCommand}
 * switched from a raw source/string pair to {@code ParseResults} in 1.19.
 */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Shadow
    @Final
    private CommandDispatcher<CommandSourceStack> dispatcher;

    //? if >=1.19 {
    @Inject(method = "<init>(Lnet/minecraft/commands/Commands$CommandSelection;"
                    + "Lnet/minecraft/commands/CommandBuildContext;)V",
            at = @At("TAIL"))
    private void superko$register(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        this.dispatcher.register(SuperkoCommands.build());
    }

    //? if >=1.21.11 {
    /*@Inject(method = "performCommand", at = @At("HEAD"))
    private void superko$beginCommand(ParseResults<CommandSourceStack> parseResults, String command,
                                      CallbackInfo ci) {
        SuperkoHooks.beginCommandChain(parseResults.getContext().getSource());
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void superko$endCommand(ParseResults<CommandSourceStack> parseResults, String command,
                                    CallbackInfo ci) {
        SuperkoHooks.endCommandChain();
    }
    *///?} else {
    @Inject(method = "performCommand", at = @At("HEAD"))
    private void superko$beginCommand(ParseResults<CommandSourceStack> parseResults, String command,
                                      CallbackInfoReturnable<Integer> cir) {
        SuperkoHooks.beginCommandChain(parseResults.getContext().getSource());
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void superko$endCommand(ParseResults<CommandSourceStack> parseResults, String command,
                                    CallbackInfoReturnable<Integer> cir) {
        SuperkoHooks.endCommandChain();
    }
    //?}
    //?} else {
    /*@Inject(method = "<init>(Lnet/minecraft/commands/Commands$CommandSelection;)V", at = @At("TAIL"))
    private void superko$register(Commands.CommandSelection selection, CallbackInfo ci) {
        this.dispatcher.register(SuperkoCommands.build());
    }

    @Inject(method = "performCommand", at = @At("HEAD"))
    private void superko$beginCommand(CommandSourceStack source, String command, CallbackInfoReturnable<Integer> cir) {
        SuperkoHooks.beginCommandChain(source);
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void superko$endCommand(CommandSourceStack source, String command, CallbackInfoReturnable<Integer> cir) {
        SuperkoHooks.endCommandChain();
    }
    *///?}
}
