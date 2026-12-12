package dev.superko.mixin;

import dev.superko.core.SuperkoJudge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the face context recorded by {@link BlockShapeUpdateMixin_ctx} to the
 * {@code setBlock} performed by {@code Block.updateOrDestroy} during a shape traversal.
 * Calls made outside a shape traversal (piston movement, chunk upgrade data) are left
 * untagged, mirroring the direct calls that are not a queued shape update in 1.19+.
 * Direct/indirect shape traversals are both bracketed by {@link BlockShapeUpdateMixin_ctx}.
 */
@Mixin(Block.class)
public abstract class BlockUpdateOrDestroyMixin_ctx {
    private static final String UPDATE_OR_DESTROY =
            "updateOrDestroy(Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;"
                    + "Lnet/minecraft/core/BlockPos;II)V";

    @Inject(method = UPDATE_OR_DESTROY, at = @At("HEAD"))
    private static void superko$pushShapeContext(BlockState oldState, BlockState newState, LevelAccessor level,
                                                 BlockPos pos, int flags, int recursionLeft, CallbackInfo ci) {
        if (SuperkoJudge.inShapeUpdate()) {
            SuperkoJudge.pushContext(SuperkoJudge.shapeContext());
        }
    }

    @Inject(method = UPDATE_OR_DESTROY, at = @At("RETURN"))
    private static void superko$popShapeContext(BlockState oldState, BlockState newState, LevelAccessor level,
                                                BlockPos pos, int flags, int recursionLeft, CallbackInfo ci) {
        if (SuperkoJudge.inShapeUpdate()) {
            SuperkoJudge.popContext();
        }
    }
}
