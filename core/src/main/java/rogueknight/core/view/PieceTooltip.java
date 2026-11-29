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