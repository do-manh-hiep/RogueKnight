package rogueknight.core.audio;

import java.util.ArrayList;
import java.util.List;
import rogueknight.action.ActionRequest.ActionKind;
import rogueknight.action.BattleEvent;
import rogueknight.battle.BattleSnapshot.BattleResult;

/** Pure event-to-sound mapping. No audio, graphics or domain mutations. */
public final class BattleSoundCues {
    public enum Cue {
        PIECE_MOVE("piece_move"), SWORD_ATTACK("sword_attack"), CAPTURE("capture"),
        CANNON_MOVE("cannon_move"), CANNON_ATTACK("cannon_attack"), SKEWER("skewer"),
        ENEMY_ATTACK("enemy_attack"), KNIGHT_HIT("knight_hit"), PIECE_DEATH("piece_death"),
        PROMOTION("promotion"), VICTORY("victory"), DEFEAT("defeat"),
        UI_CLICK("ui_click"), UI_ERROR("ui_error");
        private final String filename;
        Cue(String filename) { this.filename = filename; }
        public String path() { return "sounds/" + filename + ".wav"; }
    }

    private ActionKind currentAction;

    public List<Cue> accept(BattleEvent event) {
        List<Cue> cues = new ArrayList<>(2);
        if (event instanceof BattleEvent.ActionPerformed action) {
            currentAction = action.kind();
            Cue cue = switch (currentAction) {
                case SWORD -> Cue.SWORD_ATTACK;
                case CAPTURE -> Cue.CAPTURE;
                case CANNON_MOVEMENT -> Cue.CANNON_MOVE;
                case CANNON_ATTACK -> Cue.CANNON_ATTACK;
                case DIAGONAL_SKEWER -> Cue.SKEWER;
                case ATTACK -> Cue.ENEMY_ATTACK;
                default -> null;
            };
            if (cue != null) cues.add(cue);
        } else if (event instanceof BattleEvent.PieceMoved && currentAction == ActionKind.MOVE) {
            cues.add(Cue.PIECE_MOVE);
        } else if (event instanceof BattleEvent.PieceDamaged damaged && damaged.pieceId().equals("knight")) {
            cues.add(Cue.KNIGHT_HIT);
        } else if (event instanceof BattleEvent.PieceRemoved) {
            cues.add(Cue.PIECE_DEATH);
        } else if (event instanceof BattleEvent.PiecePromoted) {
            cues.add(Cue.PROMOTION);
        } else if (event instanceof BattleEvent.BattleEnded ended) {
            if (ended.result() == BattleResult.VICTORY) cues.add(Cue.VICTORY);
            if (ended.result() == BattleResult.DEFEAT) cues.add(Cue.DEFEAT);
        }
        return List.copyOf(cues);
    }

    public void reset() { currentAction = null; }
}
