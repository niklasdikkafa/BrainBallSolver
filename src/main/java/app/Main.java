package app;

import logic.BrainBallSolver;
import logic.BrainBallState;
import logic.SolveResult;
import ui.BrainBallConsoleRenderer;

/**
 * Entry point: creates a randomly scrambled BrainBall, solves it with
 * {@link BrainBallSolver}, and prints the solution step by step using
 * {@link BrainBallConsoleRenderer}.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        BrainBallState puzzle = new BrainBallState();
        puzzle.mix();

        // Keep an untouched snapshot of the scrambled starting position:
        // solveWithIDAStar may mutate "puzzle" in place (initial normalizing
        // flip), and we want to show the true "before anything happened"
        // picture first.
        BrainBallState originalStart = puzzle.copy();

        long startTime = System.currentTimeMillis();
        SolveResult result = BrainBallSolver.solveWithIDAStar(puzzle);
        long endTime = System.currentTimeMillis();

        BrainBallConsoleRenderer renderer = new BrainBallConsoleRenderer();
        renderer.printSolution(originalStart, result);

        System.out.println("Solution found in " + (endTime - startTime)/1000.0 + " seconds.");
    }
}