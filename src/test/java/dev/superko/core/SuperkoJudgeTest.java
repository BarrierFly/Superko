package dev.superko.core;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM tests of the judgment core (test plan §9.1). The hooks layer is stubbed out by
 * driving {@link SuperkoJudge} directly with packed positions and state ids: a successful
 * change is "judge at HEAD, then afterSetBlock at the record point".
 */
class SuperkoJudgeTest {
    private static final int FLAGS = 3;      // UPDATE_NEIGHBORS | UPDATE_CLIENTS
    private static final int NO_UPDATE = 18; // UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE

    private static final long P = pack(0, 64, 0);
    private static final long Q = pack(1, 64, 0);
    private static final long R = pack(2, 64, 0);

    @BeforeEach
    @AfterEach
    void cleanState() {
        ChainTracker.maxTouched = 65536;
        ChainTracker.maxHistory = 65536;
        SuperkoJudge.enabled = true;
        // force-closes anything a failed test may have left behind, then discards it
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "cleanup");
        SuperkoJudge.endChain();
    }

    /** Judges an attempt; when not rejected, confirms the change landed (the record hook). */
    private static void setBlock(long pos, int oldId, int newId, int flags) {
        assertFalse(SuperkoJudge.beforeSetBlock(pos, oldId, newId, flags, false), "expected the change to be allowed");
        SuperkoJudge.afterSetBlock(pos, newId, flags);
    }

    private static long pack(int x, int y, int z) {
        // vanilla BlockPos.asLong() layout: x bits 38-63, z bits 12-37, y bits 0-11
        return ((x & 0x3FFFFFFL) << 38) | ((z & 0x3FFFFFFL) << 12) | ((y & 0xFFFL));
    }

    @Test
    void packingRoundTrip() {
        long pos = pack(123456, 320, -654321);
        assertEquals(123456, SuperkoJudge.unpackX(pos));
        assertEquals(320, SuperkoJudge.unpackY(pos));
        assertEquals(-654321, SuperkoJudge.unpackZ(pos));
    }

    @Test
    void plainCallsOutsideChainsAreNeverJudged() {
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.afterSetBlock(P, 1, FLAGS); // must be a silent no-op
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false)); // still nothing recorded
    }

    @Test
    void sameStateNoopIsIgnored() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        // old == new: not an action; in vanilla this call early-returns before the record
        // point, so nothing is judged and nothing is recorded
        assertFalse(SuperkoJudge.beforeSetBlock(P, 1, 1, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void repeatedOscillationIsRejected() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        setBlock(P, 0, 1, FLAGS); // moment 0: {P=1}
        setBlock(P, 1, 0, FLAGS); // moment 1: {P=0}
        // would recreate moment 0 with the same action -> superko
        assertTrue(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        // rejected list short-circuits any further identical attempts
        assertTrue(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void chainEndResetsEverything() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        setBlock(P, 0, 1, FLAGS);
        SuperkoJudge.endChain();

        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void keySetEqualityRule() {
        // Q3: a configuration that includes a block the earlier moment did not touch is
        // NOT identical, even if that block was meanwhile changed back to its old state.
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        setBlock(P, 0, 1, FLAGS); // {P=1}
        setBlock(Q, 0, 1, FLAGS); // {P=1, Q=1}
        setBlock(P, 1, 0, FLAGS); // {P=0, Q=1}
        // P: 0->1 would give {P=1, Q=1}; the only earlier moment with P=1 also had no Q
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.afterSetBlock(P, 1, FLAGS); // {P=1, Q=1} is now moment 3
        // P: 1->0 would give {P=0, Q=1} = moment 2, produced by the same action -> superko
        assertTrue(SuperkoJudge.beforeSetBlock(P, 1, 0, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void sameConfigurationFromDifferentActionIsAllowed() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        SuperkoJudge.pushContext(UpdateContext.NEIGHBOR);
        setBlock(P, 0, 1, FLAGS); // moment 0 produced by a neighbor update
        SuperkoJudge.popContext();
        setBlock(P, 1, 0, FLAGS); // moment 1 produced by self logic
        // self-logic 0->1 recreates moment 0's configuration, but a different action
        // produced it; that action may still diverge (§2.3)
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void noUpdateFlagsAreRecordedButNeverRejected() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, NO_UPDATE, false));
        SuperkoJudge.afterSetBlock(P, 1, NO_UPDATE); // {P=1} produced by a no-update action
        setBlock(P, 1, 0, FLAGS); // {P=0}
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, NO_UPDATE, false)); // never rejected (Q8)
        SuperkoJudge.afterSetBlock(P, 1, NO_UPDATE); // {P=1} again
        // {P=0} equals moment 1, produced by the same with-update action -> superko
        assertTrue(SuperkoJudge.beforeSetBlock(P, 1, 0, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void exemptBlocksAreRecordedButNeverRejected() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        // Exempt changes are recorded (snapshot stays global) but never rejected.
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, true));
        SuperkoJudge.afterSetBlock(P, 1, FLAGS);
        assertFalse(SuperkoJudge.beforeSetBlock(P, 1, 0, FLAGS, true));
        SuperkoJudge.afterSetBlock(P, 0, FLAGS);
        // recreates moment 0's configuration with the same action, but exempt => allowed
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, true));
        SuperkoJudge.afterSetBlock(P, 1, FLAGS);
        SuperkoJudge.endChain();
        assertEquals(1, SuperkoJudge.lastChainTouched);
        assertEquals(3, SuperkoJudge.lastChainHistory); // all three exempt changes recorded
    }

    @Test
    void passengerChainsNestInsideVehicleChains() {
        SuperkoJudge.beginChain(ChainType.ENTITY, "test");
        setBlock(P, 0, 1, FLAGS); // vehicle moment 0: {P=1}
        SuperkoJudge.beginChain(ChainType.ENTITY_PASSENGER, "test");
        setBlock(Q, 0, 1, FLAGS); // passenger's own chain, empty history
        SuperkoJudge.endChain();
        // back in the vehicle chain: its history survived the passenger nesting
        assertTrue(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void capExceededPassesThrough() {
        ChainTracker.maxHistory = 2;
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        setBlock(P, 0, 1, FLAGS);
        setBlock(P, 1, 0, FLAGS);
        setBlock(Q, 0, 1, FLAGS); // recording this blows the history cap -> bypass
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endChain();
    }

    @Test
    void recordingUpdatesTheTouchedMap() {
        SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "test");
        setBlock(P, 0, 1, FLAGS);
        setBlock(Q, 0, 1, FLAGS);
        setBlock(Q, 1, 0, FLAGS);
        SuperkoJudge.endChain();
        assertEquals(2, SuperkoJudge.lastChainTouched);
        assertEquals(3, SuperkoJudge.lastChainHistory);
    }

    /**
     * The configuration recurs every 2 rounds but the producing action never repeats within
     * 60 rounds. With the action filter applied BEFORE the full comparison, no O(touched)
     * comparison is ever needed, so the verification budget is not consumed. This is the
     * optimization: a recurring configuration with a never-matching action no longer forces
     * a full comparison on every change.
     */
    @Test
    void actionFilterAvoidsNeedlessFullComparisons() {
        int savedBudget = ChainTracker.maxVerifications;
        long savedBypasses = SuperkoJudge.bypassedChains;
        ChainTracker.maxVerifications = 20_000;
        try {
            SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "action-filter");
            Long2IntOpenHashMap world = new Long2IntOpenHashMap();
            world.defaultReturnValue(-1);
            for (int round = 0; round < 60; round++) {
                for (int i = 0; i < 128; i++) {
                    long pos = pack(i, 64, 0);
                    int old = world.get(pos);
                    if (old < 0) {
                        old = 0;
                    }
                    int newId = round % 2;
                    // config recurs every 2 rounds; ctx/flags only every 104 rounds
                    int ctx = 3 + (round % 13);
                    int flags = 3 | ((round % 8) << 5);
                    SuperkoJudge.pushContext(ctx);
                    boolean reject = SuperkoJudge.beforeSetBlock(pos, old, newId, flags, false);
                    assertFalse(reject, "no change may be rejected in this trace");
                    if (old != newId) {
                        SuperkoJudge.afterSetBlock(pos, newId, flags);
                        world.put(pos, newId);
                    }
                    SuperkoJudge.popContext();
                }
            }
            assertEquals(savedBypasses, SuperkoJudge.bypassedChains,
                    "the action filter must avoid needless full comparisons (no bypass)");
            SuperkoJudge.endChain();
        } finally {
            ChainTracker.maxVerifications = savedBudget;
        }
    }

    /**
     * The verification budget still guards the full comparisons that DO run (same action,
     * hash and size hit). With a zero budget the first qualifying comparison is cut off.
     */
    @Test
    void verificationBudgetStillGuardsFullComparisons() {
        int savedBudget = ChainTracker.maxVerifications;
        long savedBypasses = SuperkoJudge.bypassedChains;
        ChainTracker.maxVerifications = 0;
        try {
            SuperkoJudge.beginChain(ChainType.SCHEDULED_TICK, "budget");
            setBlock(P, 0, 1, FLAGS); // moment 0
            setBlock(P, 1, 0, FLAGS); // moment 1
            // candidate recreates moment 0 with the same action; budget 0 => bypass before comparing
            assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
            assertTrue(SuperkoJudge.bypassedChains > savedBypasses,
                    "the verification budget must still cut off a qualifying comparison");
            SuperkoJudge.endChain();
        } finally {
            ChainTracker.maxVerifications = savedBudget;
        }
    }

    /**
     * Write marks nest LIFO so an outer setBlock's mark survives the nested setBlock calls
     * that onRemove/onPlace may run before its record point; a stale top mark (a call that
     * never reached its record point) is discarded on position mismatch.
     */
    @Test
    void writeMarksNestLifoAndSelfHeal() {
        SuperkoJudge.pushWriteMark(P, 3, UpdateContext.SELF);
        SuperkoJudge.pushWriteMark(Q, 2, UpdateContext.NEIGHBOR);
        // nested call records first, popping its own mark
        SuperkoJudge.Mark m = SuperkoJudge.popWriteMark(Q);
        assertNotNull(m);
        assertEquals(Q, m.pos);
        assertEquals(2, m.flags);
        assertEquals(UpdateContext.NEIGHBOR, m.ctx);
        // outer call records afterwards, its mark survived the nesting
        m = SuperkoJudge.popWriteMark(P);
        assertNotNull(m);
        assertEquals(P, m.pos);
        assertEquals(3, m.flags);
        // a leaked mark for R is discarded when a record for P arrives (pos mismatch)
        SuperkoJudge.pushWriteMark(R, 3, UpdateContext.SELF);
        assertNull(SuperkoJudge.popWriteMark(P));
        assertNull(SuperkoJudge.popWriteMark(R));
    }

    /** Only the outermost command execution owns a chain; nested commands keep it. */
    @Test
    void commandChainsNestByOwnership() {
        SuperkoJudge.beginCommandChain("test"); // outermost: starts a COMMAND chain
        SuperkoJudge.beginCommandChain("test"); // nested: no new chain
        setBlock(P, 0, 1, FLAGS);
        SuperkoJudge.endCommandChain(); // nested: does not end the chain
        // still inside the outer command chain: history survives
        assertTrue(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endCommandChain(); // outermost: ends the chain
        // chain ended: a fresh command starts clean
        SuperkoJudge.beginCommandChain("test");
        assertFalse(SuperkoJudge.beforeSetBlock(P, 0, 1, FLAGS, false));
        SuperkoJudge.endCommandChain();
    }
}
