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
    Map<String, PresentationPiece> piecesById,
    int knightMaxHp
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
        if (knightMaxHp < 1) throw new IllegalArgumentException("knightMaxHp must be >= 1");
    }

    /** Compatibility constructor for existing fixtures without a passive HP loadout item. */
    public BattleViewSnapshot(int globalTurn, Position knightPosition, Set<Position> rocks,
            Map<String, PresentationPiece> piecesById) {
        this(globalTurn, knightPosition, rocks, piecesById, 5);
    }

    public boolean hasEnemyAt(Position position) {
        return position != null
            && piecesById.values().stream().anyMatch(
                piece ->
                    piece.type() != PieceType.KNIGHT
                    && piece.position().equals(position)
            );
    }

    public record PresentationPiece(
        String id,
        PieceType type,
        int hp,
        Position position,
        int cycle,
        int nextActivationTurn
    ) {
        public PresentationPiece {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException(
                    "piece id must not be blank"
                );
            }

            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(position, "position");

            if (hp < 0 || cycle < 0 || nextActivationTurn < 0) {
                throw new IllegalArgumentException(
                    "hp, cycle and nextActivationTurn must be >= 0"
                );
            }
        }

        // Giữ tương thích với presenter và test hiện tại.
        public PresentationPiece(
            String id,
            PieceType type,
            int hp,
            Position position
        ) {
            this(id, type, hp, position, 0, 0);
        }

        public PresentationPiece at(Position newPosition) {
            return new PresentationPiece(
                id, type, hp, newPosition,
                cycle, nextActivationTurn
            );
        }

        public PresentationPiece withHp(int newHp) {
            return new PresentationPiece(
                id, type, newHp, position,
                cycle, nextActivationTurn
            );
        }

        public PresentationPiece withType(PieceType newType) {
            return new PresentationPiece(
                id, newType, hp, position,
                cycle, nextActivationTurn
            );
        }

        /** Số lượt toàn cục còn lại trước mốc kích hoạt. */
        public int turnsUntilActivation(int globalTurn) {
            return Math.max(0, nextActivationTurn - globalTurn);
        }
    }
}