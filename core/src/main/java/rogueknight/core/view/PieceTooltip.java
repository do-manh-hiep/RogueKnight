package rogueknight.core.view;

import rogueknight.battle.PieceState.PieceType;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;
import rogueknight.data.BalanceLoader;
import rogueknight.data.dto.BalanceData.PieceStatsData;

import java.io.IOException;
import java.util.Map;

/** Nội dung hover, không phụ thuộc đồ họa và không thay đổi trận đấu. */
public final class PieceTooltip {
    private final Map<String, PieceStatsData> statsByType;

    public PieceTooltip() {
        try {
            statsByType = Map.copyOf(
                new BalanceLoader().load().pieces()
            );
        } catch (IOException exception) {
            throw new IllegalStateException(
                "Không thể đọc balance cho thông tin quân",
                exception
            );
        }
    }

    public int maxHp(PieceType type) {
        return statsByType.get(type.name()).hp();
    }

    public int attackDamage(PieceType type) {
        PieceStatsData stats = statsByType.get(type.name());
        return type == PieceType.KNIGHT ? stats.swordDamage() : stats.damage();
    }

    public int maxCycle(PieceType type) {
        return statsByType.get(type.name()).cycle();
    }

    /** Full rule notes for the in-battle guide. */
    public java.util.List<String> guideLines(PieceType type) {
        PieceStatsData stats = statsByType.get(type.name());
        return switch (type) {
            case KNIGHT -> java.util.List.of(
                "Move: 1 adjacent square or an L-jump.",
                "Sword: adjacent target, " + stats.swordDamage() + " damage.",
                "Capture: L-jump; target must have " + stats.captureDamage() + " HP or less."
            );
            case PAWN -> java.util.List.of(
                "Move: steps 1 square (any direction) along its path toward row 1.",
                "Attack: the 3 squares in front of it - its facing and both front diagonals.",
                "Promotion: becomes a Queen on row 1. A Pawn never attacks after moving."
            );
            case ROOK -> java.util.List.of(
                "Move: slides any distance along its row or column until blocked.",
                "Attack: the 4 squares next to it (up, down, left, right).",
                "Move + Attack: attacks right after a move that puts the Knight in range."
            );
            case BISHOP -> java.util.List.of(
                "Move: slides any distance along a diagonal until blocked.",
                "Attack: the 4 diagonal squares next to it.",
                "Move + Attack: attacks right after a move that puts the Knight in range."
            );
            case QUEEN -> java.util.List.of(
                "Move: slides any distance in any of the 8 directions until blocked.",
                "Attack: all 8 squares around it.",
                "Move + Attack: attacks right after a move that puts the Knight in range."
            );
            case KING -> java.util.List.of(
                "Move: steps 1 square in any of the 8 directions.",
                "Attack: all 8 squares around it.",
                "Move + Attack: attacks right after a move that puts the Knight in range."
            );
        };
    }

    public String text(PresentationPiece piece, int globalTurn) {
        PieceStatsData stats = statsByType.get(piece.type().name());

        StringBuilder text = new StringBuilder();
        text.append(piece.type().name())
            .append(" ")
            .append(piece.position().toNotation())
            .append("\nHP: ")
            .append(piece.hp());

        if (piece.type() == PieceType.KNIGHT) {
            text.append("\nKiếm: ")
                .append(stats.swordDamage())
                .append("\nCapture: ")
                .append(stats.captureDamage());
        } else {
            text.append("\nSát thương: ")
                .append(stats.damage());
        }

        text.append("\n\nĐi: ")
            .append(moveDescription(piece.type()))
            .append("\n\nĐánh: ")
            .append(attackDescription(piece.type()));

        if (piece.type() != PieceType.KNIGHT) {
            text.append("\n\nChu kỳ: ")
                .append(piece.cycle())
                .append("\nLượt kích: ")
                .append(piece.nextActivationTurn())
                .append("\nCòn: ")
                .append(piece.turnsUntilActivation(globalTurn))
                .append(" lượt");
        }

        return text.toString();
    }

    /** Short lines for the in-battle hover card (name and HP are drawn separately). */
    public java.util.List<String> compactLines(PresentationPiece piece, int globalTurn) {
        java.util.List<String> lines = new java.util.ArrayList<>(switch (piece.type()) {
            case KNIGHT -> java.util.List.of("Move: L-jump or 1 step", "Sword: adjacent, 1 dmg", "Capture: L-jump, HP <= 2");
            case PAWN -> java.util.List.of("Step to row 1", "Attack: 3 ahead");
            case ROOK -> java.util.List.of("Slide straight", "Attack: adjacent");
            case BISHOP -> java.util.List.of("Slide diagonal", "Attack: diagonal");
            case KING -> java.util.List.of("Step 1 tile", "Attack: adjacent");
            case QUEEN -> java.util.List.of("Slide any line", "Attack: adjacent");
        });
        if (piece.type() != PieceType.KNIGHT) {
            int turns = piece.turnsUntilActivation(globalTurn);
            lines.add(turns <= 1 ? "Acts next turn!" : "Acts in " + turns + " turns");
        }
        return lines;
    }

    private static String moveDescription(PieceType type) {
        return switch (type) {
            case KNIGHT -> "1 ô kề hoặc chữ L.";
            case PAWN -> "1 ô theo 8 hướng.";
            case ROOK -> "Trượt ngang hoặc dọc.";
            case BISHOP -> "Trượt chéo.";
            case QUEEN -> "Trượt theo 8 hướng.";
            case KING -> "1 ô theo 8 hướng.";
        };
    }

    private static String attackDescription(PieceType type) {
        return switch (type) {
            case KNIGHT -> "Kiếm: ô kề. Capture: chữ L.";
            case PAWN -> "3 ô kề theo hướng đang quay.";
            case ROOK -> "Ô kề ngang hoặc dọc.";
            case BISHOP -> "Ô kề chéo.";
            case QUEEN, KING -> "Ô kề theo 8 hướng.";
        };
    }
}