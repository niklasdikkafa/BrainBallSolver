package logic;

/**
 * The two possible colors a {@link BrainBallTile} can have.
 * <p>
 * Every tile starts out {@link #WHITE}. Whenever a tile takes part in a
 * turn (either a full {@link BrainBallState#turn180()} or a
 * {@link BrainBallState#turnSides(int)} move) its color is flipped by
 * {@link BrainBallTile#changeColor(BrainBallState)}. The puzzle is solved
 * when all 13 tiles are {@link #WHITE} again and are back in their
 * original numeric order.
 */
public enum BrainBallColor {
    WHITE,
    YELLOW
}