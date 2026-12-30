package dev.superko.mixin;

import dev.superko.core.ChainType;
import dev.superko.core.SuperkoJudge;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chain boundary for block entity ticks (§5.1 row 4): one chain per block entity per
 * tick. {@code Level.tickBlockEntities} has exactly one call site of
 * {@code TickingBlockEntity.tick()} (1.17+) / {@code TickableBlockEntity.tick()} (1.16.5),
 * so bracketing that INVOKE gives per-block-entity boundaries. This deliberately avoids
 * mixin-ing the inner-class implementations: their
 * synthetic outer-field reference has no entry in the mappings and cannot be shadowed
 * (which crashed the mixin apply at chunk-tick time in production).
 */
@Mixin(Level.class)
public abstract class LevelMixin_blockEntities {
    //? if 1.16.5 {
    /*private static final String TICK_INVOKE =
            "Lnet/minecraft/world/level/block/entity/TickableBlockEntity;tick()V";
    *///?} else {
    private static final String TICK_INVOKE =
            "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V";
    //?}

    @Inject(method = "tickBlockEntities", at = @At(value = "INVOKE", target = TICK_INVOKE))
    private void superko$beginBlockEntityTick(CallbackInfo ci) {
        if (!((Level) (Object) this).isClientSide()) {
            //? if >=1.21.11 {
            /*String origin = ((Level) (Object) this).dimension().identifier().toString();
            *///?} else {
            String origin = ((Level) (Object) this).dimension().location().toString();
            //?}
            SuperkoJudge.beginChain(ChainType.BLOCK_ENTITY_TICK, origin);
        }
    }

    @Inject(method = "tickBlockEntities", at = @At(value = "INVOKE", target = TICK_INVOKE, shift = At.Shift.AFTER))
    private void superko$endBlockEntityTick(CallbackInfo ci) {
        if (!((Level) (Object) this).isClientSide()) {
            SuperkoJudge.endChain();
        }
    }
}
