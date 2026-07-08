package logic;

/**
 * A single numbered tile (1-13) on the BrainBall.
 * <p>
 * A tile has an immutable {@link #number} and a mutable {@link #color}.
 * The color is never set directly from outside the {@code logic} package;
 * instead {@link #changeColor(BrainBallState)} is used, which also keeps
 * the owning {@link BrainBallState}'s white-tile counter in sync.
 */
public class BrainBallTile implements Cloneable {

    private static final String ANSI_YELLOW_BACKGROUND = "\u001b[43m";
    private static final String ANSI_WHITE_BACKGROUND = "\u001b[47m";
    private static final String ANSI_BLACK_TEXT = "\u001b[30m";
    private static final String RESET = "\u001b[0m";

    private BrainBallColor color;
    private final int number;

    /**
     * Creates a new tile.
     *
     * @param number the tile's number, 1-13
     * @param color  the tile's initial color
     */
    BrainBallTile(int number, BrainBallColor color) {
        this.number = number;
        this.color = color;
    }

    public BrainBallColor getColor() {
        return this.color;
    }

    /**
     * Flips this tile's color (WHITE &lt;-&gt; YELLOW) and updates the
     * white-tile counter of the given state accordingly.
     *
     * @param state the state this tile belongs to; its white-tile counter
     *              is incremented or decremented to match the new color
     */
    public void changeColor(BrainBallState state) {
        if (this.color == BrainBallColor.WHITE) {
            state.decreaseWhiteTiles();
            this.setColor(BrainBallColor.YELLOW);
        } else {
            state.increaseWhiteTiles();
            this.setColor(BrainBallColor.WHITE);
        }
    }

    public void setColor(BrainBallColor color) {
        this.color = color;
    }

    public int getNumber() {
        return this.number;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        } else if (o != null && this.getClass() == o.getClass()) {
            BrainBallTile that = (BrainBallTile) o;
            return this.number == that.number && this.color == that.color;
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        return 31 * this.color.hashCode() + this.number;
    }

    @Override
    public BrainBallTile clone() {
        return new BrainBallTile(this.getNumber(), this.getColor());
    }

    @Override
    public String toString() {
        String background = this.color == BrainBallColor.WHITE ? ANSI_WHITE_BACKGROUND : ANSI_YELLOW_BACKGROUND;
        return background + ANSI_BLACK_TEXT + this.number + RESET;
    }

    /**
     * Renders this tile as a fixed-width two-character label (e.g. " 7" or
     * "13"), with an ANSI background matching its color. Used by the
     * console UI to draw the tiles arranged in a circle.
     *
     * @param highlighted if true, the label is additionally rendered bold,
     *                    to mark a tile as being affected by the move that
     *                    is currently being visualized
     * @return the ANSI-colored, fixed-width label for this tile
     */
    public String toLabel(boolean highlighted) {
        String background = this.color == BrainBallColor.WHITE ? ANSI_WHITE_BACKGROUND : ANSI_YELLOW_BACKGROUND;
        String bold = highlighted ? "\u001b[1m" : "";
        String text = String.format("%2d", this.number);
        return background + ANSI_BLACK_TEXT + bold + text + RESET;
    }
}