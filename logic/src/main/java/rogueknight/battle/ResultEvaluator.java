package rogueknight.battle;


/*
 * ResultEvaluator.java  |  T-03.01  |  TD: 2.7 (R-R01..R-R03), 4.8 (C-06), 5.2, DEC-11
 *
 * Tính kết quả trận từ state sau một Action đã resolve trọn. Thuần đọc;
 * BattleController (và EnemyTurnRunner thay mặt nó) mới ghi result/phase và phát BattleEnded.
 * - DEFEAT: không còn Knight sống (Knight HP về 0 bị gỡ khỏi Board như mọi quân).
 * - VICTORY: King chết, hoặc không còn Enemy non-King sống (Queen phong cấp tính là non-King).
 * - DEC-11 (đã chốt): state bất thường thỏa cả hai thì DEFEAT được ưu tiên.
 * Lưu ý fixture: thiếu King hoặc thiếu Enemy non-King ngay từ đầu sẽ thành VICTORY sau Action đầu tiên.
 */
final class ResultEvaluator {

    private ResultEvaluator() { }

    static rogueknight.battle.BattleSnapshot.BattleResult evaluate(StateView view) {
        boolean knightAlive = false;
        boolean kingAlive = false;
        boolean nonKingEnemyAlive = false;

        for (PieceState piece : view.livePieces()) {
            if (piece.hp() <= 0) continue;
            if (piece.type() == rogueknight.battle.PieceState.PieceType.KNIGHT) knightAlive = true;
            else if (piece.type() == rogueknight.battle.PieceState.PieceType.KING) kingAlive = true;
            else nonKingEnemyAlive = true;
        }

        if (!knightAlive) return rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT; // DEC-11: Defeat takes priority.
        if (!kingAlive || !nonKingEnemyAlive) return rogueknight.battle.BattleSnapshot.BattleResult.VICTORY;
        return rogueknight.battle.BattleSnapshot.BattleResult.ONGOING;
    }
}
