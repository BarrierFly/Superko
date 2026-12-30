package dev.superko.mixin;

import dev.superko.core.ChainType;
import dev.superko.core.SuperkoJudge;
//? if >=1.19 {
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
//?}
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCommandBlockPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * One chain per handled packet (§5.1 row 1), covering the handlers that can synchronously
 * change blocks: dig/place/use/interact, chat commands (/setblock, /fill, ...), the
 * command-block mode switch, player/vehicle movement (frost walker, trampling, powder snow,
 * bed occupancy via action states), container clicks/buttons (lectern) and jigsaw generation.
 * Handlers that only touch inventories, block-entity data or chat never call setBlock and need
 * no chain; command execution itself is additionally covered by the Commands.performCommand
 * funnel (console/RCON/scheduled functions).
 *
 * <p>These handlers first hop from the network thread onto the server thread (via
 * {@code PacketUtils.ensureRunningOnSameThread}, which exits by exception). On the network
 * thread invocation {@code isSameThread()} is false, so no chain is opened there; the
 * server-thread continuation gets HEAD/RETURN boundaries as usual.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin_chain {
    @Shadow
    //? if <1.21.11 {
    @Final
    //?}
    public ServerPlayer player;

    private net.minecraft.world.level.Level superko$level() {
        //? if >=1.20 {
        /*return this.player.level();
        *///?} else {
        return this.player.getLevel();
        //?}
    }

    private void superko$begin() {
        if (this.superko$level().getServer().isSameThread()) {
            //? if >=1.21.11 {
            /*String origin = this.superko$level().dimension().identifier().toString();
            *///?} else {
            String origin = this.superko$level().dimension().location().toString();
            //?}
            SuperkoJudge.beginChain(ChainType.PACKET, origin);
        }
    }

    private void superko$end() {
        if (this.superko$level().getServer().isSameThread()) {
            SuperkoJudge.endChain();
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"))
    private void superko$beginPlayerAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handlePlayerAction", at = @At("RETURN"))
    private void superko$endPlayerAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        superko$end();
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"))
    private void superko$beginUseItemOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleUseItemOn", at = @At("RETURN"))
    private void superko$endUseItemOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        superko$end();
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"))
    private void superko$beginUseItem(ServerboundUseItemPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleUseItem", at = @At("RETURN"))
    private void superko$endUseItem(ServerboundUseItemPacket packet, CallbackInfo ci) {
        superko$end();
    }

    @Inject(method = "handleInteract", at = @At("HEAD"))
    private void superko$beginInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleInteract", at = @At("RETURN"))
    private void superko$endInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
        superko$end();
    }

    //? if >=1.19 {
    @Inject(method = "handleChatCommand", at = @At("HEAD"))
    private void superko$beginChatCommand(ServerboundChatCommandPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleChatCommand", at = @At("RETURN"))
    private void superko$endChatCommand(ServerboundChatCommandPacket packet, CallbackInfo ci) {
        superko$end();
    }
    //?} else {
    /*// Before 1.19 chat commands arrive through handleChat -> the private, unique
    // handleCommand(String) funnel; there is no ServerboundChatCommandPacket. Hooking
    // handleCommand avoids the overloaded handleChat and only runs on the server thread.
    @Inject(method = "handleCommand(Ljava/lang/String;)V", at = @At("HEAD"))
    private void superko$beginChatCommand(String command, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleCommand(Ljava/lang/String;)V", at = @At("RETURN"))
    private void superko$endChatCommand(String command, CallbackInfo ci) {
        superko$end();
    }
    *///?}

    @Inject(method = "handleSetCommandBlock", at = @At("HEAD"))
    private void superko$beginSetCommandBlock(ServerboundSetCommandBlockPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleSetCommandBlock", at = @At("RETURN"))
    private void superko$endSetCommandBlock(ServerboundSetCommandBlockPacket packet, CallbackInfo ci) {
        superko$end();
    }

    // Movement: frost-walker ice, farmland/turtle-egg trampling, powder snow, dripleaf tilt,
    // pointed-dripstone/frogspawn landing — all synchronous block changes driven by move().
    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void superko$beginMovePlayer(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void superko$endMovePlayer(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        superko$end();
    }

    @Inject(method = "handleMoveVehicle", at = @At("HEAD"))
    private void superko$beginMoveVehicle(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleMoveVehicle", at = @At("RETURN"))
    private void superko$endMoveVehicle(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
        superko$end();
    }

    // Container interactions can change blocks (e.g. taking the book from a lectern).
    @Inject(method = "handleContainerClick", at = @At("HEAD"))
    private void superko$beginContainerClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleContainerClick", at = @At("RETURN"))
    private void superko$endContainerClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
        superko$end();
    }

    @Inject(method = "handleContainerButtonClick", at = @At("HEAD"))
    private void superko$beginContainerButtonClick(ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleContainerButtonClick", at = @At("RETURN"))
    private void superko$endContainerButtonClick(ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
        superko$end();
    }

    // Player action states: sleeping sets/clears a bed's OCCUPIED block state.
    @Inject(method = "handlePlayerCommand", at = @At("HEAD"))
    private void superko$beginPlayerCommand(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handlePlayerCommand", at = @At("RETURN"))
    private void superko$endPlayerCommand(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        superko$end();
    }

    // Jigsaw structure generation places blocks synchronously.
    @Inject(method = "handleJigsawGenerate", at = @At("HEAD"))
    private void superko$beginJigsawGenerate(ServerboundJigsawGeneratePacket packet, CallbackInfo ci) {
        superko$begin();
    }

    @Inject(method = "handleJigsawGenerate", at = @At("RETURN"))
    private void superko$endJigsawGenerate(ServerboundJigsawGeneratePacket packet, CallbackInfo ci) {
        superko$end();
    }
}
