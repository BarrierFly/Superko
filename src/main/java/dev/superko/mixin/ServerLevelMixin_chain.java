package dev.superko.mixin;

import dev.superko.core.ChainType;
import dev.superko.core.SuperkoJudge;
import dev.superko.hooks.SuperkoHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
//? if <1.18.2 {
/*import net.minecraft.world.level.TickNextTickData;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chain boundaries for scheduled ticks and block events, one chain each (§5.1).
 *
 * <p>The scheduled-tick methods were reshaped in 1.18.2: 1.16.5/1.17.1 have
 * {@code tickBlock(TickNextTickData<Block>)} / {@code tickLiquid(TickNextTickData<Fluid>)},
 * while 1.18.2+ have {@code tickBlock(BlockPos, Block)} / {@code tickFluid(BlockPos, Fluid)}.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin_chain {
    //? if >=1.18.2 {
    @Inject(method = "tickBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V",
            at = @At("HEAD"))
    private void superko$beginTickBlock(BlockPos pos, Block block, CallbackInfo ci) {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, SuperkoHooks.originOf((ServerLevel) (Object) this));
    }

    @Inject(method = "tickBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V",
            at = @At("RETURN"))
    private void superko$endTickBlock(BlockPos pos, Block block, CallbackInfo ci) {
        SuperkoJudge.endChain();
    }

    @Inject(method = "tickFluid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;)V",
            at = @At("HEAD"))
    private void superko$beginTickFluid(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, SuperkoHooks.originOf((ServerLevel) (Object) this));
    }

    @Inject(method = "tickFluid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;)V",
            at = @At("RETURN"))
    private void superko$endTickFluid(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        SuperkoJudge.endChain();
    }
    //?} else {
    /*@Inject(method = "tickBlock(Lnet/minecraft/world/level/TickNextTickData;)V", at = @At("HEAD"))
    private void superko$beginTickBlock(TickNextTickData<?> tick, CallbackInfo ci) {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, SuperkoHooks.originOf((ServerLevel) (Object) this));
    }

    @Inject(method = "tickBlock(Lnet/minecraft/world/level/TickNextTickData;)V", at = @At("RETURN"))
    private void superko$endTickBlock(TickNextTickData<?> tick, CallbackInfo ci) {
        SuperkoJudge.endChain();
    }

    @Inject(method = "tickLiquid(Lnet/minecraft/world/level/TickNextTickData;)V", at = @At("HEAD"))
    private void superko$beginTickLiquid(TickNextTickData<?> tick, CallbackInfo ci) {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, SuperkoHooks.originOf((ServerLevel) (Object) this));
    }

    @Inject(method = "tickLiquid(Lnet/minecraft/world/level/TickNextTickData;)V", at = @At("RETURN"))
    private void superko$endTickLiquid(TickNextTickData<?> tick, CallbackInfo ci) {
        SuperkoJudge.endChain();
    }
    *///?}

    @Inject(method = "doBlockEvent", at = @At("HEAD"))
    private void superko$beginBlockEvent(BlockEventData event, CallbackInfoReturnable<Boolean> cir) {
        SuperkoJudge.beginChain(ChainType.BLOCK_EVENT, SuperkoHooks.originOf((ServerLevel) (Object) this));
    }

    @Inject(method = "doBlockEvent", at = @At("RETURN"))
    private void superko$endBlockEvent(BlockEventData event, CallbackInfoReturnable<Boolean> cir) {
        SuperkoJudge.endChain();
    }

    /**
     * Per-chunk tick chain: {@code tickChunk} drives random ticks (block + fluid), precipitation
     * (snow/ice accumulation, cauldron filling) and lightning block changes — all of which can
     * synchronously change blocks and previously ran outside any chain. One chain per chunk tick
     * bounds them; these are independent progressive events, so grouping them per chunk is safe.
     */
    @Inject(method = "tickChunk", at = @At("HEAD"))
    private void superko$beginChunkTick(LevelChunk chunk, int randomTickSpeed, CallbackInfo ci) {
        SuperkoJudge.beginChain(ChainType.CHUNK_TICK, SuperkoHooks.originOf((ServerLevel) (Object) this));
    }

    @Inject(method = "tickChunk", at = @At("RETURN"))
    private void superko$endChunkTick(LevelChunk chunk, int randomTickSpeed, CallbackInfo ci) {
        SuperkoJudge.endChain();
    }
}
