package rogueknight.core.input;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List; import java.util.Set;
import org.junit.jupiter.api.Test;
import rogueknight.battle.BattleController; import rogueknight.ai.EnemyAI;
import rogueknight.battle.BattleSnapshot; import rogueknight.battle.BattleSnapshot.BattlePhase; import rogueknight.battle.EquipmentState.EquipmentType; import rogueknight.battle.Inventory; import rogueknight.board.Position; class BattleControllerAdapterEnemyTurnTest {
 @Test void knightKilledByEnemyTurnShowsDefeatWithoutCrashing(){
  BattleSnapshot setup=new BattleSnapshot(1,rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT,rogueknight.battle.BattleSnapshot.BattleResult.ONGOING,Set.of(),List.of(
   new BattleSnapshot.PieceView("knight",rogueknight.battle.PieceState.PieceType.KNIGHT,1,0,0,0,Position.fromNotation("d4")),
   new BattleSnapshot.PieceView("rook-1",rogueknight.battle.PieceState.PieceType.ROOK,2,3,2,1,Position.fromNotation("d6")),
   new BattleSnapshot.PieceView("king-1",rogueknight.battle.PieceState.PieceType.KING,5,5,5,2,Position.fromNotation("h8"))
  ),Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
  BattleControllerAdapter adapter=new BattleControllerAdapter(BattleController.fromSnapshot(setup,new EnemyAI()));
  UiActionResult result=adapter.submitAction("knight",ActionMode.MOVE,Position.fromNotation("d3"));
  assertTrue(result.accepted()); assertEquals(Position.fromNotation("d3"),result.after().knightPosition());
  assertFalse(result.after().piecesById().containsKey("knight"));
  assertTrue(result.events().stream().anyMatch(event -> event instanceof rogueknight.action.BattleEvent.BattleEnded ended && ended.result() == rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT));
  assertTrue(adapter.legalTargets("knight",ActionMode.MOVE).isEmpty()); assertDoesNotThrow(adapter::snapshot);
 }
}
