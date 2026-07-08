package logic;

import java.util.Collections;
import java.util.List;

/**
 * The outcome of a {@link BrainBallSolver#solveWithIDAStar(BrainBallState)}
 * call.
 * <p>
 * Besides whether a solution was found, this carries everything a UI needs
 * to replay the solution step by step: whether the solver had to flip the
 * starting state before searching (because it started with fewer than 7
 * white tiles facing up), and the full sequence of states from the
 * (possibly flipped) start to the solved state.
 */
public final class SolveResult {

    private final boolean solved;
    private final boolean initialFlipApplied;
    private final List<BrainBallState> path;

    SolveResult(boolean solved, boolean initialFlipApplied, List<BrainBallState> path) {
        this.solved = solved;
        this.initialFlipApplied = initialFlipApplied;
        this.path = path == null ? Collections.emptyList() : path;
    }

    /** @return true if a path to the goal was found */
    public boolean isSolved() {
        return this.solved;
    }

    /**
     * @return true if the solver applied a {@link BrainBallState#turn180()}
     * to the starting state before searching, because it started out with
     * fewer than 7 white tiles facing up
     */
    public boolean isInitialFlipApplied() {
        return this.initialFlipApplied;
    }

    /**
     * @return the full sequence of states from the (possibly flipped)
     * start state to the solved state, inclusive on both ends; empty if
     * no solution was found
     */
    public List<BrainBallState> getPath() {
        return this.path;
    }
}