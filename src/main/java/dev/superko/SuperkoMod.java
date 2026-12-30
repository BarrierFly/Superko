package dev.superko;

import dev.superko.compat.ComponentCompat;
import dev.superko.compat.TisInstantUpdaterCompat;
import dev.superko.config.SuperkoConfig;
import dev.superko.core.SuperkoLog;
import dev.superko.core.UpdateContext;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.21.11 {
/*import net.minecraft.server.permissions.Permissions;
*///?}

public class SuperkoMod implements ModInitializer {
    public static final String MOD_ID = "superko";

    private static volatile MinecraftServer server;

    public static MinecraftServer server() {
        return server;
    }

    /** Called by MinecraftServerMixin; the broadcast sink needs the player list. */
    public static void bindServer(MinecraftServer srv) {
        server = srv;
    }

    /**
     * Console output goes through the version-appropriate logger; the "broadcast" level
     * additionally sends the message to online operators. The server reference is
     * resolved lazily so no extra mixin is needed for it.
     */
    public static final SuperkoLog.Sink LOG_SINK = new SuperkoLog.Sink() {
        @Override
        public void console(String message) {
            SuperkoLogger.LOGGER.info("{}", message);
        }

        @Override
        public void broadcast(String message) {
            MinecraftServer srv = server;
            if (srv != null) {
                for (ServerPlayer player : srv.getPlayerList().getPlayers()) {
                    //? if >=1.21.11 {
                    /*if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                    *///?} else {
                    if (player.hasPermissions(2)) {
                    //?}
                        //? if >=1.19 {
                        player.sendSystemMessage(ComponentCompat.literal(message));
                        //?} else {
                        /*player.sendMessage(ComponentCompat.literal(message), net.minecraft.Util.NIL_UUID);
                        *///?}
                    }
                }
            }
        }
    };

    @Override
    public void onInitialize() {
        SuperkoLog.setContextNamer(ctx -> {
            if (ctx == UpdateContext.NEIGHBOR) {
                return "neighbor";
            }
            if (ctx >= UpdateContext.SHAPE_BASE && ctx - UpdateContext.SHAPE_BASE < Direction.values().length) {
                return "shape:" + Direction.values()[ctx - UpdateContext.SHAPE_BASE].getName();
            }
            return "self";
        });
        SuperkoConfig.load();
        //? if >=1.19
        TisInstantUpdaterCompat.logAdvice();
        SuperkoLogger.LOGGER.info("[Superko] initialized (enabled={}, logLevel={})",
                SuperkoConfig.get().enabled, SuperkoConfig.get().logLevel);
    }
}
