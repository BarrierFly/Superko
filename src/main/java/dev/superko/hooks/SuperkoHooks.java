package dev.superko.hooks;

import dev.superko.config.SuperkoConfig;
import dev.superko.core.SuperkoJudge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The only place where Minecraft types meet the version-independent core. Called from the
 * mixins; keeps the core working purely on packed positions and state ids.
 */
public final class SuperkoHooks {
    private SuperkoHooks() {
    }

    /** Log origin label for a server level, shared by the chain-boundary mixins. */
    public static String originOf(ServerLevel level) {
        //? if >=1.21.11 {
        /*return level.dimension().identifier().toString();
        *///?} else {
        return level.dimension().location().toString();
        //?}
    }

    /**
     * Judgment for the HEAD of {@code Level.setBlock(BlockPos, BlockState, int, int)}.
     *
     * @return true when the change must be rejected (the mixin cancels the setBlock)
     */
    public static boolean judgeSetBlock(Level level, BlockPos pos, BlockState newState, int flags) {
        if (level.isClientSide() || !SuperkoJudge.enabled) {
            return false;
        }
        BlockState oldState = level.getBlockState(pos);
        // BlockState instances are canonical, so identity is the cheapest possible
        // "no state change" test — and no-ops are common during cascades. Keep in sync
        // with the Q9 guard in SuperkoJudge.beforeSetBlock (both encode "no state change
        // => not an action"); this layer just skips the subsequent id/exemption lookups.
        if (oldState == newState) {
            return false;
        }
        // Exempt blocks are recorded but never rejected (the core treats them as record-only),
        // so the snapshot stays global; exemption only suppresses rejection of that block.
        boolean exempt = SuperkoConfig.isExempt(oldState.getBlock()) || SuperkoConfig.isExempt(newState.getBlock());
        boolean reject = SuperkoJudge.beforeSetBlock(pos.asLong(), Block.getId(oldState), Block.getId(newState), flags, exempt);
        if (!reject && SuperkoJudge.hasActiveChain()) {
            // Push a per-call mark; the record hook pops it. A stack survives the nested
            // setBlock calls that onRemove/onPlace may run before this call's record point.
            // Out-of-chain changes are never recorded, so no mark is pushed for them.
            SuperkoJudge.pushWriteMark(pos.asLong(), flags, SuperkoJudge.currentContext());
        }
        return reject;
    }

    /**
     * Called by the mixin at the {@code getBlockState(pos)} call inside
     * {@code Level.setBlock}, which vanilla only reaches on the success path (right after
     * the chunk write). Pops this call's write mark and records the actual world state.
     */
    public static void recordJudgedWrite(Level level, BlockPos pos) {
        SuperkoJudge.Mark mark = SuperkoJudge.popWriteMark(pos.asLong());
        if (mark == null) {
            return;
        }
        BlockState actual = level.getBlockState(pos);
        SuperkoJudge.afterSetBlock(mark.pos, Block.getId(actual), mark.flags, mark.ctx);
    }

    /**
     * Command-chain boundary for {@code Commands.performCommand}: covers console, RCON and
     * scheduled/tick functions (which run outside any other chain). Commands nested in an
     * existing chain keep that chain. The origin is the executing level's dimension.
     */
    public static void beginCommandChain(net.minecraft.commands.CommandSourceStack source) {
        String origin = "";
        try {
            ServerLevel level = source.getLevel();
            if (level != null) {
                origin = originOf(level);
            }
        } catch (Throwable ignored) {
            // source without a level (should not happen for block-changing commands)
        }
        SuperkoJudge.beginCommandChain(origin);
    }

    public static void endCommandChain() {
        SuperkoJudge.endCommandChain();
    }
}
