package logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * Solves the BrainBall puzzle using IDA* (Iterative Deepening A*).
 * <p>
 * The search treats every {@link BrainBallState} as a node with unit edge
 * cost (one physical {@code turnSides} move, possibly followed by an
 * automatic {@link BrainBallState#turn180()} normalization - see
 * {@link BrainBallState#getChildren(int)}). Two techniques keep the search
 * tractable despite the branching factor of 13:
 * <ul>
 *     <li><b>Reverse-move pruning</b>: a node never immediately re-applies
 *     the {@code turnSides} index that produced it, cutting the effective
 *     branching factor to 12.</li>
 *     <li><b>Pattern database</b>: a one-time backward breadth-first search
 *     from the solved state (see {@link #ensurePatternDatabase()}) records
 *     the exact distance-to-goal for every state within
 *     {@link #PDB_MAX_DEPTH} moves. Where available, this exact distance
 *     replaces the (weaker, merely admissible) formula-based heuristic in
 *     {@link #calcHeuristics(BrainBallState)}, which drastically improves
 *     pruning power near the goal.</li>
 * </ul>
 */
public class BrainBallSolver {

    /**
     * Maximum depth of the backward breadth-first search used to build the
     * {@link #patternDatabase}. 6 is a compromise between the time/memory
     * needed to build the database and its usefulness as a heuristic
     * (branching factor ~12 means roughly 12^6 ≈ 3 million entries at
     * depth 6, which comfortably fits in memory).
     */
    private static final int PDB_MAX_DEPTH = 6;

    /**
     * Minimum number of matching tiles required to consider a
     * non-{@code isSolved} goal reached; see
     * {@link #solveWithIDAStar(BrainBallState, int)}.
     */
    private static final int FULLY_SOLVED_TARGET = 13;

    /**
     * Maps a state (compared canonically via {@link BrainBallState#equals}
     * / {@link BrainBallState#hashCode()}) to its exact distance, in
     * moves, to the solved state. Built lazily on first use.
     */
    private static Map<BrainBallState, Integer> patternDatabase = null;

    private BrainBallSolver() {
        // utility class
    }

    /**
     * Solves the puzzle completely, i.e. until
     * {@link BrainBallState#isSolved()} is true.
     *
     * @param root the starting state; may be mutated in place (a
     *             normalizing {@link BrainBallState#turn180()} is applied
     *             if it starts with fewer than 7 white tiles)
     * @return the {@link SolveResult} describing the outcome
     */
    public static SolveResult solveWithIDAStar(BrainBallState root) {
        return solveWithIDAStar(root, FULLY_SOLVED_TARGET);
    }

    /**
     * Solves the puzzle up to the given match target.
     *
     * @param root          the starting state; may be mutated in place (a
     *                      normalizing {@link BrainBallState#turn180()} is
     *                      applied if it starts with fewer than 7 white
     *                      tiles)
     * @param targetMatches if {@code >= 13}, the goal is an exact solve
     *                      ({@link BrainBallState#isSolved()}); otherwise
     *                      the goal is "all tiles white and at least
     *                      {@code targetMatches} of them in the correct
     *                      relative order" ({@link BrainBallState#testMatches(int)})
     * @return the {@link SolveResult} describing the outcome
     */
    public static SolveResult solveWithIDAStar(BrainBallState root, int targetMatches) {
        ensurePatternDatabase();

        boolean initialFlipApplied = false;
        if (root.getWhiteTiles() < 7) {
            root.turn180();
            initialFlipApplied = true;
        }

        ArrayList<BrainBallState> path = new ArrayList<>();
        path.add(root);
        double currentFBound = calcHeuristics(root);

        double smallestNewFBound;
        do {
            smallestNewFBound = recurIDAStar(0.0, currentFBound, path, targetMatches);
            if (smallestNewFBound == 0.0) {
                return new SolveResult(true, initialFlipApplied, new ArrayList<>(path));
            }
            currentFBound = smallestNewFBound;
        } while (smallestNewFBound != Double.MAX_VALUE);

        return new SolveResult(false, initialFlipApplied, null);
    }

    /**
     * One IDA* depth-first probe bounded by {@code currentThreshold}.
     *
     * @param graphCost       the cost (number of moves) to reach the last
     *                        state in {@code path}
     * @param currentThreshold the current f-bound; branches with a higher
     *                        f-value are cut off and their f-value is
     *                        returned as a candidate for the next
     *                        iteration's threshold
     * @param path            the current path from the root; used both to
     *                        detect cycles ({@code path.contains}) and, on
     *                        success, as the solution to return
     * @param targetMatches   see {@link #solveWithIDAStar(BrainBallState, int)}
     * @return {@code 0.0} if the goal was found (the caller can then read
     * the solution out of {@code path}), {@link Double#MAX_VALUE} if the
     * whole subtree was exhausted without a promising bound, or otherwise
     * the smallest out-of-bound f-value encountered, to be used as the
     * next iteration's threshold
     */
    private static double recurIDAStar(double graphCost, double currentThreshold,
                                       List<BrainBallState> path, int targetMatches) {
        BrainBallState currentState = path.get(path.size() - 1);
        currentState.setH(calcHeuristics(currentState));
        currentState.setG(graphCost);
        currentState.setF(graphCost + currentState.getH());

        if (currentState.getF() > currentThreshold) {
            return currentState.getF();
        }

        boolean goalReached = (targetMatches >= FULLY_SOLVED_TARGET)
                ? currentState.isSolved()
                : currentState.testMatches(targetMatches);

        if (goalReached) {
            return 0.0;
        }

        double minFFound = Double.MAX_VALUE;

        // Reverse-move pruning: don't immediately re-apply the move that produced currentState.
        for (BrainBallState child : currentState.getChildren(currentState.getLastMoveIndex())) {
            if (path.contains(child)) {
                continue;
            }

            path.add(child);
            double minFOverBound = recurIDAStar(currentState.getG() + 1.0, currentThreshold, path, targetMatches);
            if (minFOverBound == 0.0) {
                return 0.0;
            }
            if (minFOverBound < minFFound) {
                minFFound = minFOverBound;
            }
            path.remove(path.size() - 1);
        }

        return minFFound;
    }

    /**
     * Builds {@link #patternDatabase} once, via a breadth-first search
     * backward from the solved state, up to {@link #PDB_MAX_DEPTH} moves
     * deep. No-op if already built.
     * <p>
     * Note: the same reverse-move pruning used during the main search is
     * also applied while building the database, for consistency and speed.
     * In the extremely unlikely case that this prevents reaching a state
     * within {@code PDB_MAX_DEPTH} moves that is only reachable by
     * immediately reversing a move, that state's distance would be
     * (harmlessly) treated as "more than {@code PDB_MAX_DEPTH}" by
     * {@link #calcHeuristics(BrainBallState)} instead of its true, smaller
     * value - IDA* remains correct in that case, it just may need one
     * extra iteration to find the optimal path.
     */
    private static void ensurePatternDatabase() {
        if (patternDatabase != null) {
            return;
        }

        patternDatabase = new HashMap<>();
        BrainBallState start = new BrainBallState(); // the solved configuration
        patternDatabase.put(start, 0);

        Queue<BrainBallState> queue = new ArrayDeque<>();
        queue.add(start);

        while (!queue.isEmpty()) {
            BrainBallState current = queue.poll();
            int depth = patternDatabase.get(current);
            if (depth >= PDB_MAX_DEPTH) {
                continue;
            }

            for (BrainBallState child : current.getChildren(current.getLastMoveIndex())) {
                if (!patternDatabase.containsKey(child)) {
                    patternDatabase.put(child, depth + 1);
                    queue.add(child);
                }
            }
        }
    }

    /**
     * The IDA* heuristic (estimated remaining moves to the goal).
     * <p>
     * Uses the exact distance from {@link #patternDatabase} when available
     * (perfectly sharp, no overestimation). Otherwise falls back to a
     * formula-based estimate:
     * {@code (misplaced colors + misplaced numbers) / 7}, divided by 7
     * because a single {@code turnSides} move can affect at most 7 tiles
     * (3 + 4) at once - dividing by 7 keeps the estimate from overestimating
     * the true remaining cost. The fallback is additionally floored at
     * {@code PDB_MAX_DEPTH + 1}, since any state not found in the database
     * is, by construction, more than {@code PDB_MAX_DEPTH} moves away from
     * the goal.
     *
     * @param state the state to estimate
     * @return the estimated number of moves remaining to the goal
     */
    private static double calcHeuristics(BrainBallState state) {
        Integer exact = patternDatabase != null ? patternDatabase.get(state) : null;
        if (exact != null) {
            return exact;
        }

        double misplacedColor = BrainBallState.TILE_COUNT - state.getWhiteTiles();
        double misplacedNumber = BrainBallState.TILE_COUNT - state.countMaxNumberMatches();

        return Math.max((misplacedColor + misplacedNumber) / 7.0, PDB_MAX_DEPTH + 1);
    }
}