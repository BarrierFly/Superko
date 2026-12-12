package dev.superko.mixin;

import dev.superko.SuperkoMod;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a server reference for the broadcast log sink (no Fabric API lifecycle events
 * needed). {@code runServer} exists with the same signature in every supported version;
 * the constructor's argument list changes substantially across 1.16–1.19, so hooking the
 * run loop start is both simpler and version-independent.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "runServer", at = @At("HEAD"))
    private void superko$bindServer(CallbackInfo ci) {
        SuperkoMod.bindServer((MinecraftServer) (Object) this);
    }
}
