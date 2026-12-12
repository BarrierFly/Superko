package dev.superko.mixin;

import dev.superko.core.SuperkoJudge;
import dev.superko.core.UpdateContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Update-context tagging for the recursive neighbor updater used by 1.16.5–1.18.2.
 *
 * <p>Before 1.19 there is no queued neighbor-update entry to tag: every neighbor callback
 * funnels through {@code Level.neighborChanged(BlockPos, Block, BlockPos)} (called by
 * {@code updateNeighborsAt} / {@code blockUpdated} and by the recursive updater). Every
 * {@code setBlock} executed below that call is therefore a neighbor-update-driven change.
 */
@Mixin(Level.class)
public abstract class LevelNeighborChangedMixin_ctx {
    private static final String NEIGHBOR_CHANGED =
            "neighborChanged(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos;)V";
    /**
     * The comparator/analog-output path calls {@code BlockState.neighborChanged} directly
     * before 1.19; 1.19+ routes it through the queued neighbor updater. Tag it here for
     * parity. The other direct block-to-block calls are untagged in both generations.
     */
    private static final String UPDATE_OUTPUT_SIGNAL =
            "updateNeighbourForOutputSignal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V";

    @Inject(method = NEIGHBOR_CHANGED, at = @At("HEAD"))
    private void superko$pushNeighborContext(BlockPos pos, Block block, BlockPos fromPos, CallbackInfo ci) {
        SuperkoJudge.pushContext(UpdateContext.NEIGHBOR);
    }

    @Inject(method = NEIGHBOR_CHANGED, at = @At("RETURN"))
    private void superko$popNeighborContext(BlockPos pos, Block block, BlockPos fromPos, CallbackInfo ci) {
        SuperkoJudge.popContext();
    }

    @Inject(method = UPDATE_OUTPUT_SIGNAL, at = @At("HEAD"))
    private void superko$pushOutputSignalContext(BlockPos pos, Block block, CallbackInfo ci) {
        SuperkoJudge.pushContext(UpdateContext.NEIGHBOR);
    }

    @Inject(method = UPDATE_OUTPUT_SIGNAL, at = @At("RETURN"))
    private void superko$popOutputSignalContext(BlockPos pos, Block block, CallbackInfo ci) {
        SuperkoJudge.popContext();
    }
}
