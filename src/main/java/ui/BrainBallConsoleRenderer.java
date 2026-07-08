package ui;

import logic.BrainBallState;
import logic.BrainBallTile;
import logic.SolveResult;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Renders {@link BrainBallState}s and full {@link SolveResult}s to the
 * terminal, with the 13 tiles arranged visually in a circle (as they are
 * physically arranged on the real BrainBall) and step-by-step
 * descriptions of the moves the solver found.
 * <p>
 * For every {@code turnSides} move, the tiles it affects are highlighted
 * (bold) both before and after the move. If the solver's automatic
 * normalizing {@link BrainBallState#turn180()} was applied afterward (see
 * {@link BrainBallState#isFlippedAfterMove()}), that flip is shown as its
 * own, separate step - first the {@code turnSides} move is fully shown,
 * only then the flip.
 * <p>
 * Requires a terminal that understands ANSI color escape codes.
 */
public class BrainBallConsoleRenderer {

    private static final int GRID_WIDTH = 50;
    private static final int GRID_HEIGHT = 21;
    private static final int CENTER_COL = 25;
    private static final int CENTER_ROW = 10;
    // Larger horizontal than vertical radius to compensate for terminal
    // characters being taller than they are wide, so the layout reads as
    // a round circle rather than an ellipse.
    private static final double RADIUS_COL = 20.0;
    private static final double RADIUS_ROW = 8.0;

    /**
     * Prints the full solution described by {@code result}, step by step:
     * the (optional) initial normalizing flip, then every {@code turnSides}
     * move together with its own (optional) normalizing flip, ending with
     * the solved state.
     *
     * @param originalStart the state exactly as it was before
     *                      {@link logic.BrainBallSolver#solveWithIDAStar(BrainBallState)}
     *                      was called (i.e. before any in-place initial
     *                      flip); used only to display the very first
     *                      "before" picture
     * @param result        the outcome returned by the solver
     */
    public void printSolution(BrainBallState originalStart, SolveResult result) {
        System.out.println("=== BrainBall solver ===");

        if (!result.isSolved()) {
            System.out.println("No solution was found within the search limits.");
            return;
        }

        List<BrainBallState> path = result.getPath();
        int stepNumber = 1;

        System.out.println();
        System.out.println("Starting position:");
        printCircle(originalStart, emptyHighlight());

        if (result.isInitialFlipApplied()) {
            System.out.println();
            System.out.println("Step " + stepNumber++ + ": initial 180° flip "
                    + "(fewer than 7 white tiles were facing up, so the ball is flipped "
                    + "before the search starts)");
            printCircle(path.get(0), emptyHighlight());
        }

        for (int i = 0; i + 1 < path.size(); i++) {
            BrainBallState before = path.get(i);
            BrainBallState after = path.get(i + 1);
            int moveIndex = after.getLastMoveIndex();

            Set<Integer> affected = affectedPositions(moveIndex);

            System.out.println();
            System.out.println("Step " + stepNumber++ + ": turnSides(" + moveIndex + ") "
                    + describeAffectedNumbers(before, affected));
            printCircle(before, affected);

            BrainBallState afterTurnSidesOnly = after.isFlippedAfterMove() ? unflip(after) : after;
            System.out.println("  -> after the turn:");
            printCircle(afterTurnSidesOnly, affected);

            if (after.isFlippedAfterMove()) {
                System.out.println();
                System.out.println("Step " + stepNumber++ + ": automatic 180° flip "
                        + "(fewer than 7 white tiles were facing up after the turn, so the "
                        + "ball is flipped to keep the white majority side up)");
                printCircle(after, emptyHighlight());
            }
        }

        System.out.println();
        System.out.println("Solved! Total moves: " + (stepNumber - 1));
    }

    /**
     * Reconstructs the state right after a {@code turnSides} move but
     * before the automatic normalizing flip, by exploiting that
     * {@link BrainBallState#turn180()} is its own inverse: flipping the
     * already-flipped result once more undoes the flip exactly.
     *
     * @param flipped a state whose {@link BrainBallState#isFlippedAfterMove()}
     *                is true
     * @return an independent copy representing the state before the flip
     */
    private BrainBallState unflip(BrainBallState flipped) {
        BrainBallState copy = flipped.copy();
        copy.turn180();
        return copy;
    }

    private Set<Integer> affectedPositions(int moveIndex) {
        Set<Integer> affected = new HashSet<>();
        for (int p : BrainBallState.getThreeSidePositions(moveIndex)) {
            affected.add(p);
        }
        for (int p : BrainBallState.getFourSidePositions(moveIndex)) {
            affected.add(p);
        }
        return affected;
    }

    private Set<Integer> emptyHighlight() {
        return new HashSet<>();
    }

    private String describeAffectedNumbers(BrainBallState state, Set<Integer> affected) {
        StringBuilder sb = new StringBuilder("(affects tiles ");
        boolean first = true;
        for (int position : affected) {
            if (!first) {
                sb.append(", ");
            }
            sb.append(state.getState()[position].getNumber());
            first = false;
        }
        sb.append(")");
        return sb.toString();
    }

    /**
     * Prints one BrainBall state as a circle of its 13 tiles, in the same
     * relative order they have on the physical ball, with each tile shown
     * as its number on a background matching its color.
     *
     * @param state             the state to render
     * @param highlightPositions ring positions (0-12) to render in bold,
     *                          e.g. the tiles affected by the move being
     *                          visualized; may be empty
     */
    public void printCircle(BrainBallState state, Set<Integer> highlightPositions) {
        // label[row][col] != null marks the start column of a 2-character
        // tile label to be printed at that position instead of the raw
        // grid character.
        String[][] label = new String[GRID_HEIGHT][GRID_WIDTH];

        BrainBallTile[] tiles = state.getState();
        int tileCount = tiles.length;

        for (int i = 0; i < tileCount; i++) {
            double angle = -Math.PI / 2 + i * (2 * Math.PI / tileCount);
            int row = CENTER_ROW + (int) Math.round(RADIUS_ROW * Math.sin(angle));
            int col = CENTER_COL + (int) Math.round(RADIUS_COL * Math.cos(angle));
            col = Math.max(0, Math.min(GRID_WIDTH - 2, col));
            row = Math.max(0, Math.min(GRID_HEIGHT - 1, row));

            boolean highlighted = highlightPositions.contains(i);
            label[row][col] = tiles[i].toLabel(highlighted);
        }

        for (int row = 0; row < GRID_HEIGHT; row++) {
            StringBuilder line = new StringBuilder();
            for (int col = 0; col < GRID_WIDTH; col++) {
                if (label[row][col] != null) {
                    line.append(label[row][col]);
                    col++; // the label occupies two character columns
                } else {
                    line.append(' ');
                }
            }
            System.out.println(line);
        }
    }
}