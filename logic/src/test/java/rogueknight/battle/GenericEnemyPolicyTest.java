package rogueknight.battle;

import rogueknight.ai.*;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Set;
import org.junit.jupiter.api.Test;
import rogueknight.action.ActionRequest;
import rogueknight.board.Position;

/*
 * GenericEnemyPolicyTest  |  T-03.02  |  R-E02, R-E03, R-E05..R-E07, FX-09, FX-16, DEC-02
 * DEC-02 đã chốt theo đề xuất TD: moveAttack > safe > threat > Chebyshev > column > row.
 * Expected của mỗi fixture được tính tay trong comment, không gọi lại policy để tính expected.
 */
class GenericEnemyPolicyTest {

    private final GenericEnemyPolicy policy = new GenericEnemyPolicy();

    private static Position at(String notation) {
        return Position.fromNotation(notation);
    }

    private static BattleState battle(Set<Position> rocks) {
        return new BattleState(rocks, Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
    }

    private static PieceState knight(int hp) {
        return new PieceState("K", rogueknight.battle.PieceState.PieceType.KNIGHT, hp, 0, 0, 0);
    }

    private static PieceState enemy(String id, rogueknight.battle.PieceState.PieceType type, int hp, int spawnOrder) {
        return new PieceState(id, type, hp, 3, 3, spawnOrder, null);
    }

    private static rogueknight.action.EnemyPolicy.EnemyDecision move(String id, String square) {
        return rogueknight.action.EnemyPolicy.EnemyDecision.act(ActionRequest.move(id, at(square)));
    }

    @Test
    void attacksImmediatelyWhenKnightIsInRange() {
        BattleState state = battle(Set.of());
        state.addPiece(knight(5), at("d3"));
        state.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("d4"));
        state.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 2), at("h8"));

        assertEquals(rogueknight.action.EnemyPolicy.EnemyDecision.act(ActionRequest.attack("R", at("d3"))), policy.choose(state, "R"));
    }

    @Test
    void choosesTheSquareThatAllowsMoveThenAttack() {
        // TD 5.12B: Knight c2, Rook d4. Orthogonal neighbours of c2 are b2, c1, c3, d2; only d2 is reachable.
        BattleState state = battle(Set.of());
        state.addPiece(knight(1), at("c2"));
        state.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("d4"));
        state.addPiece(enemy("B", rogueknight.battle.PieceState.PieceType.BISHOP, 2, 2), at("f6"));
        state.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 3), at("h8"));

        assertEquals(move("R", "d2"), policy.choose(state, "R"));
    }

    @Test
    void raysStopBeforeTheKnightAndTheBestSquareIsAdjacent() {
        // Rook a4 with Knight d4 on the same rank: legal east squares are b4 and c4 only; c4 attacks next.
        BattleState state = battle(Set.of(at("a3"), at("a5")));
        state.addPiece(knight(5), at("d4"));
        state.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("a4"));
        state.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 2), at("h8"));

        assertEquals(move("R", "c4"), policy.choose(state, "R"));
    }

    @Test
    void avoidsKnightCaptureSquareOnlyWhenEnemyHpIsAtMostTwo() {
        // Knight d4, Rook b8, King h1. No square allows Move->Attack.
        // Threat squares at distance 2: b3, b4, b5 (next activation reaches d3, c4, d5).
        // b3 and b5 are L-squares from d4, so with HP 2 the Knight could Capture there.
        BattleState hp2 = battle(Set.of());
        hp2.addPiece(knight(5), at("d4"));
        hp2.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("b8"));
        hp2.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 2), at("h1"));
        assertEquals(move("R", "b4"), policy.choose(hp2, "R"), "safe beats lexicographic order");

        // With HP 3 the default Capture is impossible, so every square is safe and b3 wins by column/row.
        BattleState hp3 = battle(Set.of());
        hp3.addPiece(knight(5), at("d4"));
        hp3.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 3, 1), at("b8"));
        hp3.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 2), at("h1"));
        assertEquals(move("R", "b3"), policy.choose(hp3, "R"), "capture safety must check HP <= 2");
    }

    @Test
    void skipsWhenThereIsNoLegalMove() {
        BattleState state = battle(Set.of(at("a2"), at("b1")));
        state.addPiece(knight(5), at("e5"));
        state.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("a1"));
        state.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 2), at("h8"));

        assertEquals(rogueknight.action.EnemyPolicy.EnemyDecision.skip("NO_LEGAL_ACTION"), policy.choose(state, "R"));
    }

    @Test
    void sameStateGivesSameDecisionRegardlessOfInsertionOrderAndDoesNotMutate() {
        BattleState first = battle(Set.of());
        first.addPiece(knight(1), at("c2"));
        first.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("d4"));
        first.addPiece(enemy("B", rogueknight.battle.PieceState.PieceType.BISHOP, 2, 2), at("f6"));
        first.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 3), at("h8"));

        BattleState second = battle(Set.of());
        second.addPiece(enemy("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 3), at("h8"));
        second.addPiece(enemy("B", rogueknight.battle.PieceState.PieceType.BISHOP, 2, 2), at("f6"));
        second.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("d4"));
        second.addPiece(knight(1), at("c2"));

        BattleSnapshot before = first.snapshot();
        rogueknight.action.EnemyPolicy.EnemyDecision decision = policy.choose(first, "R");

        assertEquals(decision, policy.choose(first, "R"));
        assertEquals(decision, policy.choose(second, "R"));
        assertEquals(decision, policy.choose(second, "R"));
        assertEquals(before, first.snapshot());
    }

    @Test
    void hypotheticalViewMovesOnlyTheChosenPieceAndRejectsOccupiedSquares() {
        BattleState state = battle(Set.of(at("e4")));
        state.addPiece(knight(5), at("c2"));
        state.addPiece(enemy("R", rogueknight.battle.PieceState.PieceType.ROOK, 2, 1), at("d4"));
        BattleSnapshot before = state.snapshot();

        GenericEnemyPolicy.HypotheticalView view = new GenericEnemyPolicy.HypotheticalView(state, "R", at("d2"));

        assertEquals(at("d2"), view.positionOf("R").orElseThrow());
        assertEquals("R", view.pieceAt(at("d2")).orElseThrow());
        assertEquals(true, view.isEmpty(at("d4")));
        assertEquals(at("c2"), view.positionOf("K").orElseThrow());
        assertEquals(before, state.snapshot());
        assertThrows(IllegalArgumentException.class, () -> new GenericEnemyPolicy.HypotheticalView(state, "R", at("c2")));
        assertThrows(IllegalArgumentException.class, () -> new GenericEnemyPolicy.HypotheticalView(state, "R", at("e4")));
    }


}
