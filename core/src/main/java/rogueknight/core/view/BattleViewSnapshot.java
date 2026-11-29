package rogueknight.core.view;

<<<<<<< HEAD
=======
import rogueknight.board.Position;
>>>>>>> origin/main
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Dữ liệu bất biến dành cho giao diện.
 */
public record BattleViewSnapshot(
<<<<<<< HEAD
        int globalTurn,
        BoardPosition knightPosition,
        Set<BoardPosition> rocks,
        Map<BoardPosition, String> enemyPieces,
        Set<BoardPosition> legalMoves,
        String statusMessage,
        boolean isFixtureDemo,
        Map<String, PieceView> piecesById
) {
    public BattleViewSnapshot {
        Objects.requireNonNull(
                knightPosition,
                "knightPosition must not be null"
        );

        rocks = Set.copyOf(rocks != null ? rocks : Set.of());
        enemyPieces = Map.copyOf(
                enemyPieces != null ? enemyPieces : Map.of()
        );
        legalMoves = Set.copyOf(
                legalMoves != null ? legalMoves : Set.of()
        );
        statusMessage = statusMessage != null ? statusMessage : "";
        piecesById = Map.copyOf(
                piecesById != null ? piecesById : Map.of()
        );
    }

    /**
     * Giữ tương thích với fixture và test dùng constructor cũ.
     */
    public BattleViewSnapshot(
            int globalTurn,
            BoardPosition knightPosition,
            Set<BoardPosition> rocks,
            Map<BoardPosition, String> enemyPieces,
            Set<BoardPosition> legalMoves,
            String statusMessage,
            boolean isFixtureDemo
    ) {
        this(
                globalTurn,
                knightPosition,
                rocks,
                enemyPieces,
                legalMoves,
                statusMessage,
                isFixtureDemo,
                Map.of()
        );
=======
    int globalTurn,
    Position knightPosition,
    Set<Position> rocks,
    Map<String, PresentationPiece> piecesById
) {
    /** Stable-identity view data owned by this snapshot schema. */
    public record PresentationPiece(String id, rogueknight.battle.PieceState.PieceType type, int hp, Position position) {
        public PresentationPiece {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("piece id must not be blank");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(position, "position");
            if (hp < 0) throw new IllegalArgumentException("presentation piece HP must not be negative");
        }
        public PresentationPiece at(Position newPosition) { return new PresentationPiece(id, type, hp, newPosition); }
        public PresentationPiece withHp(int newHp) {
            if (newHp < 0) throw new IllegalArgumentException("presentation piece HP must not be negative");
            return new PresentationPiece(id, type, newHp, position);
        }
        public PresentationPiece withType(rogueknight.battle.PieceState.PieceType newType) {
            return new PresentationPiece(id, newType, hp, position);
        }
    }

    public BattleViewSnapshot {
        Objects.requireNonNull(knightPosition, "knightPosition must not be null");
        rocks = Set.copyOf(rocks != null ? rocks : Set.of());
        piecesById = Map.copyOf(piecesById != null ? piecesById : Map.of());
    }

    /** Returns whether an enemy occupies the given tile, using the canonical piece map. */
    public boolean hasEnemyAt(Position position) {
        return position != null && piecesById.values().stream()
            .anyMatch(piece -> piece.type() != rogueknight.battle.PieceState.PieceType.KNIGHT && piece.position().equals(position));
>>>>>>> origin/main
    }

    public BattleViewSnapshot withMessage(String newMessage) {
        return new BattleViewSnapshot(
                globalTurn,
                knightPosition,
                rocks,
                enemyPieces,
                legalMoves,
                newMessage,
                isFixtureDemo,
                piecesById
        );
    }

    public record PieceView(
            String id,
            String type,
            int hp,
            BoardPosition position
    ) {
        public PieceView {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(position, "position");
        }
    }
}