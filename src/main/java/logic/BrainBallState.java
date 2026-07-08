package logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/**
 * Represents one configuration ("state") of the BrainBall puzzle.
 * <p>
 * The BrainBall is a spherical puzzle with 13 numbered tiles (1-13)
 * arranged in a ring. Each tile is either {@link BrainBallColor#WHITE} or
 * {@link BrainBallColor#YELLOW}. Two kinds of physical moves exist:
 * <ul>
 *     <li>{@link #turn180()} - flips the whole ball over. Every tile
 *     changes color and the ring's order is reversed.</li>
 *     <li>{@link #turnSides(int)} - rotates the ball around an axis
 *     through one tile. This splits the ring into a group of 3
 *     consecutive tiles and a group of 4 consecutive tiles on the
 *     opposite side; both groups are internally reversed and every tile
 *     in them changes color.</li>
 * </ul>
 * The puzzle is solved ({@link #isSolved()}) when all 13 tiles are white
 * again and in their original numeric order (1, 2, 3, ..., 13) (clockwise).
 * <p>
 * This class is also used as a search-tree node by {@link BrainBallSolver}:
 * it carries the IDA* bookkeeping fields ({@code g}, {@code h}, {@code f})
 * as well as metadata about which move created it ({@link #lastMoveIndex},
 * {@link #isFlippedAfterMove()}), so that a solved path can later be
 * replayed and visualized step by step.
 */
public class BrainBallState {

    /** Total number of tiles on the ball. */
    public static final int TILE_COUNT = 13;

    /** The reference "solved" configuration: all tiles white, in order 1-13. */
    private static final BrainBallState SOLVED = new BrainBallState();

    private final BrainBallTile[] state;
    private int whiteTiles;

    // --- IDA* bookkeeping (mutable, set by BrainBallSolver during search) ---
    private double hScore = Double.MIN_VALUE;
    private double gScore = 0.0;
    private double fScore = 0.0;

    // --- Move metadata: which move produced this state, used for both
    //     reverse-move pruning in the solver and for visualizing the
    //     solution step by step. ---

    /**
     * The {@code turnSides} index that was used to create this state from
     * its parent, or {@code -1} if this state is a root/starting state that
     * was not produced by a move (e.g. freshly constructed or mixed).
     */
    private int lastMoveIndex = -1;

    /**
     * Whether, after the {@code turnSides} move identified by
     * {@link #lastMoveIndex}, an additional {@link #turn180()} was applied
     * to bring the "white majority" side back up. This happens inside
     * {@link #getChildren(int)} whenever the move leaves fewer than 7
     * white tiles.
     */
    private boolean flippedAfterMove = false;

    /**
     * Creates the canonical solved state: all 13 tiles white, numbered
     * 1 to 13 in order.
     */
    public BrainBallState() {
        this.state = new BrainBallTile[]{
                new BrainBallTile(1, BrainBallColor.WHITE),
                new BrainBallTile(2, BrainBallColor.WHITE),
                new BrainBallTile(3, BrainBallColor.WHITE),
                new BrainBallTile(4, BrainBallColor.WHITE),
                new BrainBallTile(5, BrainBallColor.WHITE),
                new BrainBallTile(6, BrainBallColor.WHITE),
                new BrainBallTile(7, BrainBallColor.WHITE),
                new BrainBallTile(8, BrainBallColor.WHITE),
                new BrainBallTile(9, BrainBallColor.WHITE),
                new BrainBallTile(10, BrainBallColor.WHITE),
                new BrainBallTile(11, BrainBallColor.WHITE),
                new BrainBallTile(12, BrainBallColor.WHITE),
                new BrainBallTile(13, BrainBallColor.WHITE)};
        this.whiteTiles = TILE_COUNT;
    }

    /**
     * Creates a state from an explicit tile arrangement. Used internally
     * when a move produces a new state.
     *
     * @param state the 13 tiles, in ring order
     */
    public BrainBallState(BrainBallTile[] state) {
        this.state = state;
        this.whiteTiles = (int) Arrays.stream(state)
                .filter(tile -> tile.getColor() == BrainBallColor.WHITE)
                .count();
    }

    /**
     * Flips the whole ball. Every tile changes color and the ring order is
     * reversed (clockwise becomes counter-clockwise).
     */
    public void turn180() {
        for (int i = 0; i < this.state.length / 2; ++i) {
            BrainBallTile tile1 = this.state[i];
            BrainBallTile tile2 = this.state[this.state.length - 1 - i];
            tile1.changeColor(this);
            tile2.changeColor(this);
            this.state[i] = tile2;
            this.state[this.state.length - 1 - i] = tile1;
        }
        this.state[this.state.length / 2].changeColor(this);
    }

    /**
     * Rotates the ball around the axis through the tile at {@code index}.
     * This turns two disjoint groups of tiles: a group of 3 consecutive
     * tiles centered on {@code index} (see {@link #getThreeSidePositions})
     * and a group of 4 consecutive tiles on the opposite side of the ball
     * (see {@link #getFourSidePositions}). Both groups are internally
     * reversed and every tile in them changes color. This does not modify
     * the current state; it returns a new one.
     *
     * @param index index of the middle tile on the 3-tile side, 0-12
     * @return a new {@link BrainBallState} after applying the move
     * @throws IllegalArgumentException if index is not between 0 and 12
     */
    public BrainBallState turnSides(int index) {
        if (index < 0 || index > 12) {
            throw new IllegalArgumentException(
                    "Index must be between 0 and 12 because the BrainBall only has 13 numbers. The given index was: " + index
            );
        }

        BrainBallState newState = new BrainBallState(
                Stream.of(this.state).map(BrainBallTile::clone).toArray(BrainBallTile[]::new));
        newState.turn3Side(index);
        newState.turn4Side(index);
        newState.lastMoveIndex = index;
        return newState;
    }

    /**
     * The three ring positions affected by the 3-tile side of
     * {@link #turnSides(int)} for the given index: the tile directly left
     * of {@code index}, {@code index} itself, and the tile directly right
     * of it.
     *
     * @param index the {@code turnSides} index, 0-12
     * @return the three affected positions, in ring order
     */
    public static int[] getThreeSidePositions(int index) {
        int len = TILE_COUNT;
        return new int[]{(index - 1 + len) % len, index, (index + 1) % len};
    }

    /**
     * The four ring positions affected by the 4-tile side of
     * {@link #turnSides(int)} for the given index, i.e. the four
     * consecutive tiles starting 5 positions after {@code index}.
     *
     * @param index the {@code turnSides} index, 0-12
     * @return the four affected positions, in ring order
     */
    public static int[] getFourSidePositions(int index) {
        int len = TILE_COUNT;
        int i = (index + 5) % len;
        return new int[]{i, (i + 1) % len, (i + 2) % len, (i + 3) % len};
    }

    private void turn4Side(int turnSidesIndex) {
        int[] positions = getFourSidePositions(turnSidesIndex);
        // positions == {i1, i2, i3, i4} in ring order; reverse the group:
        // (i1 <-> i4) and (i2 <-> i3), flipping color on every tile.
        swapAndColor(positions[0], positions[3]);
        swapAndColor(positions[1], positions[2]);
    }

    private void turn3Side(int i) {
        int[] positions = getThreeSidePositions(i);
        int left = positions[0];
        int right = positions[2];

        this.state[i].changeColor(this);

        swapAndColor(left, right);
    }

    /**
     * Swaps the tiles at the two given positions and flips both of their
     * colors.
     *
     * @param idx1 first ring position
     * @param idx2 second ring position
     */
    private void swapAndColor(int idx1, int idx2) {
        this.state[idx1].changeColor(this);
        this.state[idx2].changeColor(this);
        BrainBallTile temp = this.state[idx1];
        this.state[idx1] = this.state[idx2];
        this.state[idx2] = temp;
    }

    /**
     * Randomly scrambles this state in place (Fisher-Yates shuffle of tile
     * positions, with a coin flip per swapped tile to also randomize its
     * color). Intended for generating a random puzzle to solve; does not
     * correspond to a sequence of legal {@link #turnSides(int)} moves, so
     * the result may occasionally be unsolvable to a full match depending
     * on the puzzle's parity constraints.
     */
    public void mix() {
        Random rnd = new Random();
        for (int i = this.state.length - 1; i > 0; --i) {
            int index = rnd.nextInt(i + 1);
            BrainBallTile temp = this.state[index];
            if (Math.random() < 0.5) {
                temp.changeColor(this);
            }
            this.state[index] = this.state[i];
            this.state[i] = temp;
        }
    }

    /**
     * Two states are equal if their tile rings match up to rotation, i.e.
     * if there is some rotation offset that makes every tile (number and
     * color) coincide. Reflections are NOT considered equal.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        } else if (o == null || this.getClass() != o.getClass()) {
            return false;
        }

        BrainBallState that = (BrainBallState) o;
        BrainBallTile[] otherState = that.getState();
        int firstNumber = otherState[0].getNumber();

        int index;
        for (index = 0; this.state[index].getNumber() != firstNumber; ++index) {
            // find the rotation offset that aligns the two rings
        }

        for (BrainBallTile tile : otherState) {
            if (index == TILE_COUNT) {
                index = 0;
            }
            if (!this.state[index].equals(tile)) {
                return false;
            }
            ++index;
        }
        return true;
    }

    /**
     * Rotation-invariant hash code, consistent with {@link #equals(Object)}.
     * <p>
     * Note: the original implementation of this class derived the hash
     * code from the mutable {@code hScore}/{@code gScore} fields and from
     * the array in its current (non-canonical) rotation. That violated the
     * {@code equals}/{@code hashCode} contract, since two states considered
     * equal (same ring, different rotation) could get different hash
     * codes - which silently breaks any {@code HashMap}/{@code HashSet} of
     * states (such as the solver's pattern database). This implementation
     * fixes that by first rotating to a canonical starting point (the tile
     * numbered 1) and hashing only the immutable tile data.
     */
    @Override
    public int hashCode() {
        int index = 0;
        while (this.state[index].getNumber() != 1) {
            index = (index + 1) % this.state.length;
        }

        int result = 1;
        for (int j = 0; j < this.state.length; ++j) {
            int i = (index + j) % this.state.length;
            result = 31 * result + this.state[i].hashCode();
        }
        return result;
    }

    /**
     * @return true if this state exactly matches the solved configuration
     * (all tiles white, in original numeric order)
     */
    public boolean isSolved() {
        return this.equals(SOLVED);
    }

    public BrainBallTile[] getState() {
        return this.state;
    }

    public int getWhiteTiles() {
        return this.whiteTiles;
    }

    void increaseWhiteTiles() {
        ++this.whiteTiles;
    }

    void decreaseWhiteTiles() {
        --this.whiteTiles;
    }

    public double getH() {
        return this.hScore;
    }

    public void setH(double hScore) {
        this.hScore = hScore;
    }

    public double getG() {
        return this.gScore;
    }

    public void setG(double gScore) {
        this.gScore = gScore;
    }

    public double getF() {
        return this.fScore;
    }

    public void setF(double fScore) {
        this.fScore = fScore;
    }

    /**
     * @return the {@code turnSides} index that produced this state, or
     * {@code -1} if this state was not produced by a move
     */
    public int getLastMoveIndex() {
        return this.lastMoveIndex;
    }

    /**
     * @return true if a {@link #turn180()} was automatically applied right
     * after the {@code turnSides} move that produced this state (see
     * {@link #getChildren(int)})
     */
    public boolean isFlippedAfterMove() {
        return this.flippedAfterMove;
    }

    /**
     * @return all 13 possible successor states, one per {@code turnSides}
     * index (0-12)
     */
    public List<BrainBallState> getChildren() {
        return getChildren(-1);
    }

    /**
     * Like {@link #getChildren()}, but skips the given {@code turnSides}
     * index. Used by {@link BrainBallSolver} to avoid immediately undoing
     * the move that was just made (reverse-move pruning): this lowers the
     * effective branching factor from 13 to 12 and avoids pointless
     * back-and-forth moves.
     * <p>
     * After each {@code turnSides} move, if the result has fewer than 7
     * white tiles, a {@link #turn180()} is additionally applied so the
     * white-majority side always faces up; whether this happened is
     * recorded in {@link #isFlippedAfterMove()} for later visualization.
     *
     * @param excludeIndex a {@code turnSides} index to skip, or any value
     *                     outside 0-12 (e.g. -1) to skip none
     * @return up to 13 successor states
     */
    public List<BrainBallState> getChildren(int excludeIndex) {
        List<BrainBallState> children = new ArrayList<>();

        for (int i = 0; i < TILE_COUNT; ++i) {
            if (i == excludeIndex) {
                continue;
            }

            BrainBallState child = this.turnSides(i);
            if (child.getWhiteTiles() < 7) {
                child.turn180();
                child.flippedAfterMove = true;
            }

            children.add(child);
        }

        return children;
    }

    /**
     * Finds the rotation of this ring that best matches the solved
     * configuration and returns how many tile numbers agree at that
     * rotation.
     *
     * @return the maximum number of matching tile numbers over all 13
     * rotations, 0-13
     */
    public int countMaxNumberMatches() {
        int maxMatches = 0;

        for (int i = 0; i < TILE_COUNT; ++i) {
            int currentMatches = 0;

            for (int j = 0; j < TILE_COUNT; ++j) {
                int runner = i + j;
                if (runner > 12) {
                    runner %= TILE_COUNT;
                }

                if (this.state[runner].getNumber() == SOLVED.getState()[j].getNumber()) {
                    ++currentMatches;
                }
            }

            if (currentMatches > maxMatches) {
                maxMatches = currentMatches;
            }
        }

        return maxMatches;
    }

    /**
     * @param i minimum required number of matching tiles, must be &gt;= 2
     * @return true if all tiles are white and at least {@code i} of them
     * match the solved order at some rotation
     * @throws IllegalArgumentException if {@code i < 2}
     */
    public boolean testMatches(int i) {
        if (i < 2) {
            throw new IllegalArgumentException();
        }
        return this.whiteTiles == TILE_COUNT && this.countMaxNumberMatches() >= i;
    }

    @Override
    public String toString() {
        return Arrays.toString(this.state);
    }

    /**
     * Creates a deep copy of this state's tiles (a fresh {@link BrainBallState}
     * with cloned {@link BrainBallTile}s). Move metadata
     * ({@link #getLastMoveIndex()}, {@link #isFlippedAfterMove()}) is not
     * copied, since the result is intended as an independent state to
     * mutate freely - e.g. the console UI uses this together with
     * {@link #turn180()}'s self-inverse property to reconstruct the
     * intermediate state right after a {@code turnSides} move but before
     * the automatic normalizing flip.
     *
     * @return an independent deep copy of this state
     */
    public BrainBallState copy() {
        BrainBallTile[] cloned = Stream.of(this.state).map(BrainBallTile::clone).toArray(BrainBallTile[]::new);
        return new BrainBallState(cloned);
    }
}