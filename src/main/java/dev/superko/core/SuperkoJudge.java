package dev.superko.core;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * The judgment core. Owns the per-thread chain stack (a passenger's tick legitimately
 * nests inside its vehicle's chain, everything else must not nest), the pending-record
 * stack for in-flight setBlock calls, and the update-context tag stack. All world access
 * is kept in the hooks layer; this class works purely on packed positions and state ids.
 */
public final class SuperkoJudge {
    /** Global switch, flipped by the config / command. */
    public static volatile boolean enabled = true;

    /** Cumulative counters for /superko status diagnostics. */
    public static volatile long chainsStarted = 0;
    public static volatile long judgedSetBlocks = 0;
    public static volatile long rejectedSetBlocks = 0;
    public static volatile long recordedSetBlocks = 0;
    /** Chains that were passed through unjudged because they exceeded a cost cap. */
    public static volatile long bypassedChains = 0;
    /** Touched/snapshot counts of the most recently ended chain (diagnostics). */
    public static volatile int lastChainTouched = 0;
    public static volatile int lastChainHistory = 0;

    private static final ThreadLocal<ArrayDeque<Scope>> CHAINS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<CtxStack> CONTEXTS = ThreadLocal.withInitial(CtxStack::new);
    private static final ThreadLocal<ShapeTraversal> SHAPE_TRAVERSAL = ThreadLocal.withInitial(ShapeTraversal::new);
    /**
     * Per-call write marks, LIFO. The HEAD judge pushes one for every change that will reach
     * the post-write record hook; the record hook pops the mark belonging to its own call.
     * A stack (not a single slot) is required because {@code LevelChunk.setBlockState} runs
     * {@code onRemove}/{@code onPlace} <em>before</em> the outer record point, and those can
     * synchronously nest further {@code setBlock} calls (redstone wire, tripwire hooks, ...).
     * Each nested call pushes/pops its own mark, so the outer mark survives. {@link
     * #popWriteMark} additionally discards any stale top marks whose position differs (a
     * judged call that never reached its record point, e.g. an exception), so the stack
     * self-heals instead of silently mis-attributing records.
     */
    private static final ThreadLocal<ArrayDeque<Mark>> MARKS = ThreadLocal.withInitial(ArrayDeque::new);
    /** Ownership flags for nested command execution; only the outermost command starts a chain. */
    private static final ThreadLocal<ArrayDeque<Boolean>> COMMAND_OWNED = ThreadLocal.withInitial(ArrayDeque::new);

    private SuperkoJudge() {
    }

    /** Immutable per-call record marker: packed position plus the flags/context captured at HEAD. */
    public static final class Mark {
        public final long pos;
        public final int flags;
        public final int ctx;

        Mark(long pos, int flags, int ctx) {
            this.pos = pos;
            this.flags = flags;
            this.ctx = ctx;
        }
    }

    static final class Scope {
        final ChainType type;
        final String origin;
        ChainTracker tracker;

        Scope(ChainType type, String origin) {
            this.type = type;
            this.origin = origin;
        }
    }

    static final class CtxStack {
        int[] values = new int[8];
        int size = 0;

        void push(int v) {
            if (size == values.length) {
                values = Arrays.copyOf(values, size * 2);
            }
            values[size++] = v;
        }

        int top() {
            return size == 0 ? UpdateContext.SELF : values[size - 1];
        }

        void reset() {
            size = 0;
        }
    }

    /**
     * Shape-update traversal state for the pre-1.19 updater. Vanilla 1.16.5–1.18.2 does
     * not queue shape updates: {@code BlockStateBase.updateNeighbourShapes} calls
     * {@code updateShape} for a face and then immediately applies the result. The legacy
     * mixins record the face during {@code updateShape} and tag the following
     * {@code Block.updateOrDestroy} with it. Kept in the version-independent core so the
     * mixins only make simple calls.
     */
    static final class ShapeTraversal {
        int depth;
        int lastDirection = -1;
        int[] savedDirections = new int[4];

        void enter() {
            if (depth == savedDirections.length) {
                savedDirections = Arrays.copyOf(savedDirections, depth * 2);
            }
            savedDirections[depth++] = lastDirection;
        }

        void exit() {
            if (depth > 0) {
                lastDirection = savedDirections[--depth];
            }
        }

        void note(int direction) {
            if (depth > 0 && direction >= 0) {
                lastDirection = direction;
            }
        }

        boolean active() {
            return depth > 0 && lastDirection >= 0;
        }

        int context() {
            return UpdateContext.SHAPE_BASE + lastDirection;
        }
    }

    // ---- chain boundaries (called from mixins) ----

    public static void beginChain(ChainType type, String origin) {
        ArrayDeque<Scope> stack = CHAINS.get();
        if (!stack.isEmpty()) {
            if (type == ChainType.ENTITY_PASSENGER) {
                // passengers tick inside their vehicle's tickNonPassenger call stack
                stack.push(new Scope(type, origin));
                return;
            }
            // A previous chain start was aborted before its RETURN (e.g. an update
            // suppression exception unwound through it) — discard the stale state.
            stack.clear();
            CONTEXTS.get().reset();
            resetCallState();
        }
        stack.push(new Scope(type, origin));
        chainsStarted++;
    }

    public static void endChain() {
        ArrayDeque<Scope> stack = CHAINS.get();
        if (!stack.isEmpty()) {
            Scope scope = stack.pop();
            if (scope.tracker != null) {
                lastChainTouched = scope.tracker.touched.size();
                lastChainHistory = scope.tracker.momentCount();
            }
        }
        CONTEXTS.get().reset();
        if (stack.isEmpty()) {
            // Outermost chain ended: drop any leaked per-call marks / command ownership flags.
            resetCallState();
        }
    }

    /** Clears per-call auxiliary state (write marks, command ownership) at chain boundaries. */
    private static void resetCallState() {
        MARKS.get().clear();
        COMMAND_OWNED.get().clear();
        ShapeTraversal shape = SHAPE_TRAVERSAL.get();
        shape.depth = 0;
        shape.lastDirection = -1;
    }

    // ---- per-call write marks (called from the hooks layer) ----

    /** True when a chain is active on this thread; out-of-chain changes are never recorded. */
    public static boolean hasActiveChain() {
        return !CHAINS.get().isEmpty();
    }

    public static void pushWriteMark(long pos, int flags, int ctx) {
        MARKS.get().push(new Mark(pos, flags, ctx));
    }

    /**
     * Pops the mark for the setBlock call now reaching its record hook. Stale top marks left
     * by calls that never reached their record point (position mismatch) are discarded, so a
     * leak self-heals rather than mis-attributing the record. Returns null when none matches.
     */
    public static Mark popWriteMark(long pos) {
        ArrayDeque<Mark> marks = MARKS.get();
        while (!marks.isEmpty() && marks.peek().pos != pos) {
            marks.pop();
        }
        return marks.isEmpty() ? null : marks.pop();
    }

    // ---- command chains (console / RCON / scheduled functions; called from the hooks layer) ----

    /**
     * Starts a COMMAND chain only for the outermost command execution. Commands nested inside
     * an existing chain (command-block block-entity tick, chat-command packet, an enclosing
     * function) keep that chain instead of starting a new one.
     */
    public static void beginCommandChain(String origin) {
        boolean owned = CHAINS.get().isEmpty();
        if (owned) {
            beginChain(ChainType.COMMAND, origin);
        }
        COMMAND_OWNED.get().push(owned);
    }

    public static void endCommandChain() {
        ArrayDeque<Boolean> owned = COMMAND_OWNED.get();
        if (!owned.isEmpty() && owned.pop()) {
            endChain();
        }
    }

    // ---- update context tagging (called from mixins) ----

    public static void pushContext(int ctx) {
        CONTEXTS.get().push(ctx);
    }

    public static void popContext() {
        CtxStack s = CONTEXTS.get();
        if (s.size > 0) {
            s.size--;
        }
    }

    public static int currentContext() {
        return CONTEXTS.get().top();
    }

    // ---- legacy shape-update traversal (1.16.5–1.18.2 mixins) ----

    public static void enterShapeTraversal() {
        SHAPE_TRAVERSAL.get().enter();
    }

    public static void exitShapeTraversal() {
        SHAPE_TRAVERSAL.get().exit();
    }

    public static void noteShapeDirection(int direction) {
        SHAPE_TRAVERSAL.get().note(direction);
    }

    public static boolean inShapeUpdate() {
        return SHAPE_TRAVERSAL.get().active();
    }

    public static int shapeContext() {
        return SHAPE_TRAVERSAL.get().context();
    }

    // ---- setBlock judgment (called from the Level.setBlock hook) ----

    /**
     * Called at the HEAD of a server-side {@code Level.setBlock}. The caller has already
     * checked enabled/client-side/exemptions.
     *
     * @return true if the change must be rejected (the caller cancels the setBlock)
     */
    public static boolean beforeSetBlock(long pos, int oldId, int newId, int flags, boolean exempt) {
        Scope scope = CHAINS.get().peek();
        if (scope == null) {
            return false;
        }
        if (oldId == newId) {
            return false; // no state change: not an action (Q9)
        }
        if (scope.tracker == null) {
            scope.tracker = new ChainTracker(scope.type, scope.origin);
        }
        ChainTracker t = scope.tracker;
        if (t.bypass) {
            return false; // caps blown: pass through unrecorded and unjudged
        }
        int ctx = CONTEXTS.get().top();
        if (exempt || ((flags & 1) == 0 && (flags & 16) != 0)) {
            // Record-only, never rejected:
            //  - exempt blocks: still recorded so the snapshot stays GLOBAL (excluding them
            //    could make two genuinely different configurations look identical and wrongly
            //    reject a non-exempt block); exemption only suppresses rejection.
            //  - Q8: flag sets like 2|16 (structure placement) emit no neighbor/shape updates,
            //    so they cannot form an instantaneous loop.
            if (SuperkoLog.isDebug()) {
                SuperkoLog.debug(trace(pos, oldId, newId, ctx, flags, t,
                        "judge: record-only (" + (exempt ? "exempt" : "no update flags") + ")"));
            }
            return false;
        }
        judgedSetBlocks++;
        long actionKey = UpdateContext.packActionKey(ctx, flags, newId);
        if (t.isRejected(pos, actionKey)) {
            rejectedSetBlocks++;
            if (SuperkoLog.isDebug()) {
                SuperkoLog.debug(trace(pos, oldId, newId, ctx, flags, t, "judge: reject (rejected list)"));
            }
            return true; // already reported when it was first rejected
        }
        // Identical post-change configuration found in the history: reject only when the
        // very same action (same block, same update context, same flags) produced that
        // earlier moment; different actions on an identical configuration may still
        // diverge (§2.3).
        int moment = t.findMatchingMoment(pos, newId, ctx, flags);
        if (moment >= 0) {
            t.addRejected(pos, actionKey);
            rejectedSetBlocks++;
            if (SuperkoLog.isDebug()) {
                SuperkoLog.debug(trace(pos, oldId, newId, ctx, flags, t, "judge: reject (superko, moment #" + moment + ")"));
            }
            logReject(t, pos, newId, ctx, flags, moment);
            return true;
        }
        if (SuperkoLog.isDebug()) {
            SuperkoLog.debug(trace(pos, oldId, newId, ctx, flags, t, "judge: pass"));
        }
        return false;
    }

    /**
     * Called by the write hook right after a judged setBlock landed in the world. The
     * context is taken from the HEAD-phase marker (see the hooks layer), not from the
     * current tag stack, to stay immune to post-write tag changes.
     */
    public static void afterSetBlock(long pos, int newStateId, int flags) {
        afterSetBlock(pos, newStateId, flags, CONTEXTS.get().top());
    }

    public static void afterSetBlock(long pos, int newStateId, int flags, int ctx) {
        Scope scope = CHAINS.get().peek();
        if (scope == null || scope.tracker == null) {
            return; // change happened outside a judged chain
        }
        ChainTracker t = scope.tracker;
        if (t.bypass) {
            return;
        }
        recordedSetBlocks++;
        if (SuperkoLog.isDebug()) {
            SuperkoLog.debug("[Superko][debug] record (" + unpackX(pos) + ", " + unpackY(pos) + ", " + unpackZ(pos) + ")"
                    + " -> " + newStateId + " ctx=" + SuperkoLog.contextName(ctx) + " flags=" + flags
                    + " during " + t.type.label + " chain (touched=" + t.touched.size()
                    + ", moments=" + t.momentCount() + ")");
        }
        t.record(pos, newStateId, ctx, flags);
    }

    // ---- helpers ----

    private static String trace(long pos, int oldId, int newId, int ctx, int flags, ChainTracker t, String decision) {
        return "[Superko][debug] setBlock (" + unpackX(pos) + ", " + unpackY(pos) + ", " + unpackZ(pos) + ")"
                + " " + oldId + "->" + newId
                + " ctx=" + SuperkoLog.contextName(ctx) + " flags=" + flags
                + " during " + t.type.label + " chain: " + decision;
    }

    private static void logReject(ChainTracker t, long pos, int newId, int ctx, int flags, int moment) {
        SuperkoLog.intervention("[Superko] Rejected setBlock at (" + unpackX(pos) + ", " + unpackY(pos) + ", " + unpackZ(pos) + ")"
                + (t.origin.isEmpty() ? "" : " [" + t.origin + "]")
                + " during " + t.type.label + " chain"
                + ": ctx=" + SuperkoLog.contextName(ctx) + ", flags=" + flags + ", newStateId=" + newId
                + " — would recreate the configuration of moment #" + moment + " (same action); superko (global sameness) detected.");
    }

    /** Vanilla BlockPos packing: x = bits 38-63, z = bits 12-37, y = bits 0-11. */
    public static int unpackX(long pos) {
        return (int) (pos >> 38);
    }

    public static int unpackY(long pos) {
        return (int) (pos << 52 >> 52);
    }

    public static int unpackZ(long pos) {
        return (int) (pos << 26 >> 38);
    }
}
