package dev.superko.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import dev.superko.config.SuperkoCommands;
import dev.superko.hooks.SuperkoHooks;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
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
 * required, and opens a chain around command execution. {@code performCommand} is the single
 * funnel for every command path — console, RCON, scheduled/tick functions, {@code /function},
 * chat commands and command blocks — so hooking it covers the entries that previously ran
 * outside any chain. The chain is only started for the outermost command (commands nested in
 * a packet / block-entity / enclosing-function chain keep that chain).
 */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Shadow
    @Final
    private CommandDispatcher<CommandSourceStack> dispatcher;

    @Inject(method = "<init>(Lnet/minecraft/commands/Commands$CommandSelection;Lnet/minecraft/commands/CommandBuildContext;)V",
            at = @At("TAIL"))
    private void superko$register(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        this.dispatcher.register(SuperkoCommands.build());
    }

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
}
