package rogueknight.battle;

/*
 * PieceState bất biến; vị trí chỉ do Board giữ.
 * currentDirection chỉ áp dụng cho Pawn.
 */
public record PieceState(
    String id,
    PieceType type,
    int hp,
    int cycle,
    int nextActivationTurn,
    int spawnOrder,
    Direction currentDirection
) {
    public enum PieceType { KNIGHT, PAWN, ROOK, BISHOP, KING, QUEEN }
    public enum Direction {
        NORTH(0, 1), NORTH_EAST(1, 1), EAST(1, 0), SOUTH_EAST(1, -1),
        SOUTH(0, -1), SOUTH_WEST(-1, -1), WEST(-1, 0), NORTH_WEST(-1, 1);
        private final int deltaColumn, deltaRow;
        Direction(int deltaColumn, int deltaRow) { this.deltaColumn = deltaColumn; this.deltaRow = deltaRow; }
        public int deltaColumn() { return deltaColumn; }
        public int deltaRow() { return deltaRow; }
        public static Direction fromDelta(int dc, int dr) {
            for (Direction direction : values())
                if (direction.deltaColumn == dc && direction.deltaRow == dr) return direction;
            throw new IllegalArgumentException("Invalid direction delta: (" + dc + ", " + dr + ")");
        }
        public Direction rotate45Clockwise() { return values()[(ordinal() + 1) % 8]; }
        public Direction rotate45CounterClockwise() { return values()[(ordinal() + 7) % 8]; }
    }


    public PieceState {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Piece id must not be blank");
        }

        if (type == null) {
            throw new IllegalArgumentException("Piece type must not be null");
        }

        if (hp < 0 || cycle < 0 || nextActivationTurn < 0) {
            throw new IllegalArgumentException(
                "hp, cycle, nextActivationTurn must be >= 0"
            );
        }

        if (type == PieceType.PAWN && currentDirection == null) {
            throw new IllegalArgumentException("Pawn must have currentDirection");
        }

        if (type != PieceType.PAWN && currentDirection != null) {
            throw new IllegalArgumentException("Only Pawn can have currentDirection");
        }
    }

    // Tương thích với code cũ dùng sáu tham số.
    public PieceState(
        String id,
        PieceType type,
        int hp,
        int cycle,
        int nextActivationTurn,
        int spawnOrder
    ) {
        this(
            id, type, hp, cycle, nextActivationTurn, spawnOrder,
            type == PieceType.PAWN ? Direction.SOUTH : null
        );
    }

    public PieceState withHp(int newHp) {
        return new PieceState(
            id, type, Math.max(0, newHp),
            cycle, nextActivationTurn, spawnOrder, currentDirection
        );
    }

    public PieceState withDirection(Direction newDirection) {
        if (type != PieceType.PAWN) {
            throw new IllegalStateException("Only Pawn can change direction");
        }

        return new PieceState(
            id, type, hp,
            cycle, nextActivationTurn, spawnOrder, newDirection
        );
    }

    public PieceState withNextActivationTurn(int newNextActivationTurn) {
        return new PieceState(
            id, type, hp,
            cycle, newNextActivationTurn, spawnOrder, currentDirection
        );
    }
}