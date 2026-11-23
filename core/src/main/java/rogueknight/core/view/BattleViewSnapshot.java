package rogueknight.core.view;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Dữ liệu bất biến dành cho giao diện.
 */
public record BattleViewSnapshot(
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