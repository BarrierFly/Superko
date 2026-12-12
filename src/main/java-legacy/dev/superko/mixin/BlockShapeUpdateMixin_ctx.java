package dev.superko.mixin;

import dev.superko.core.SuperkoJudge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shape-update traversal tracking for 1.16.5–1.18.2.
 *
 * <p>Before 1.19 the shape update is not queued: {@code BlockStateBase.updateNeighbourShapes}
 * loops over the six faces, calls {@code updateShape} on the neighbor, then immediately
 * applies the result through {@code Block.updateOrDestroy}. This mixin records which face's
 * shape update is in flight; {@code BlockUpdateOrDestroyMixin_ctx} tags the resulting
 * {@code setBlock} with that face. The depth stack restores the outer face when an
 * {@code updateShape} implementation runs a nested shape traversal.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockShapeUpdateMixin_ctx {
    private static final String UPDATE_NEIGHBOUR_SHAPES =
            "updateNeighbourShapes(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V";
    private static final String UPDATE_INDIRECT_NEIGHBOUR_SHAPES =
            "updateIndirectNeighbourShapes(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V";
    private static final String UPDATE_SHAPE =
            "updateShape(Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;";

    @Inject(method = UPDATE_NEIGHBOUR_SHAPES, at = @At("HEAD"))
    private void superko$enterShapeTraversal(LevelAccessor level, BlockPos pos, int flags,
                                             int recursionLeft, CallbackInfo ci) {
        SuperkoJudge.enterShapeTraversal();
    }

    @Inject(method = UPDATE_NEIGHBOUR_SHAPES, at = @At("RETURN"))
    private void superko$exitShapeTraversal(LevelAccessor level, BlockPos pos, int flags,
                                            int recursionLeft, CallbackInfo ci) {
        SuperkoJudge.exitShapeTraversal();
    }

    /**
     * Redstone wire and pistons validate indirect neighbors inline before 1.19; in 1.19+
     * the same calls are queued shape updates. Bracket them too so diagonal wire/piston
     * writes carry the same face context on both generations.
     */
    @Inject(method = UPDATE_INDIRECT_NEIGHBOUR_SHAPES, at = @At("HEAD"))
    private void superko$enterIndirectShapeTraversal(LevelAccessor level, BlockPos pos, int flags,
                                                     int recursionLeft, CallbackInfo ci) {
        SuperkoJudge.enterShapeTraversal();
    }

    @Inject(method = UPDATE_INDIRECT_NEIGHBOUR_SHAPES, at = @At("RETURN"))
    private void superko$exitIndirectShapeTraversal(LevelAccessor level, BlockPos pos, int flags,
                                                    int recursionLeft, CallbackInfo ci) {
        SuperkoJudge.exitShapeTraversal();
    }

    @Inject(method = UPDATE_SHAPE, at = @At("RETURN"))
    private void superko$noteShapeDirection(Direction direction, BlockState queried, LevelAccessor level,
                                            BlockPos currentPos, BlockPos offsetPos,
                                            CallbackInfoReturnable<BlockState> cir) {
        SuperkoJudge.noteShapeDirection(direction.ordinal());
    }
}
