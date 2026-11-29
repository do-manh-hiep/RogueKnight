package rogueknight.core.view;

import rogueknight.battle.PieceState.PieceType;
import rogueknight.board.Position;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Dữ liệu bất biến dành cho giao diện và playback. */
public record BattleViewSnapshot(
    int globalTurn,
    Position knightPosition,
    Set<Position> rocks,
    Map<String, PresentationPiece> piecesById
) {
    public BattleViewSnapshot {
        Objects.requireNonNull(
            knightPosition,
            "knightPosition must not be null"
        );

        rocks = Set.copyOf(
            rocks != null ? rocks : Set.of()
        );

        piecesById = Map.copyOf(
            piecesById != null ? piecesById : Map.of()
        );
    }

    /** Kiểm tra có Enemy tại ô được chọn hay không. */
    public boolean hasEnemyAt(Position position) {
        return position != null
            && piecesById.values().stream().anyMatch(
                piece ->
                    piece.type() != PieceType.KNIGHT
                    && piece.position().equals(position)
            );
    }

    /** Dữ liệu quân cờ có ID ổn định để theo dõi trong playback. */
    public record PresentationPiece(
        String id,
        PieceType type,
        int hp,
        Position position
    ) {
        public PresentationPiece {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException(
                    "piece id must not be blank"
                );
            }

            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(position, "position");

            if (hp < 0) {
                throw new IllegalArgumentException(
                    "presentation piece HP must not be negative"
                );
            }
        }

        public PresentationPiece at(Position newPosition) {
            return new PresentationPiece(
                id,
                type,
                hp,
                newPosition
            );
        }

        public PresentationPiece withHp(int newHp) {
            return new PresentationPiece(
                id,
                type,
                newHp,
                position
            );
        }

        public PresentationPiece withType(PieceType newType) {
            return new PresentationPiece(
                id,
                newType,
                hp,
                position
            );
        }
    }
}