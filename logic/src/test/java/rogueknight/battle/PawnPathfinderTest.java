package rogueknight.battle;


import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.action.ActionRequest;
import rogueknight.action.ActionResult;
import rogueknight.action.BattleEvent;
import rogueknight.ai.*;
import rogueknight.ai.PawnPathfinder;
import rogueknight.board.Position;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PawnPathfinderTest {


    private static Inventory loadout() {
        return Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
    }

    @Test
    @DisplayName("Pawn moves straight SOUTH when no obstacles are present")
    void movesStraightSouthWithoutObstacles() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6)); // d7

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        assertEquals(new Position(3, 5), move.get()); // d6
    }

    @Test
    @DisplayName("Pawn sidesteps around Rock obstacle towards row 0")
    void sidestepsRockObstacle() {
        // Rock directly south of Pawn at d6 (3, 5)
        Set<Position> rocks = Set.of(new Position(3, 5));
        BattleState state = new BattleState(rocks, loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        // Can step diagonally down (c5: 2,5 or e5: 4,5). Tie-breaking column asc picks c5 (2, 5)
        assertEquals(new Position(2, 5), move.get());
    }

    @Test
    @DisplayName("Pawn sidesteps around another Enemy piece")
    void sidestepsEnemyPiece() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6));
        // Another enemy at d6 (3, 5)
        state.addPiece(new PieceState("rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 2), new Position(3, 5));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        assertEquals(new Position(2, 5), move.get());
    }

    @Test
    @DisplayName("Knight directly in front blocks first step, forcing Pawn to pick alternative path")
    void knightBlocksFirstStepForcingAlternative() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6));
        // Knight at d6 (3, 5)
        state.addPiece(new PieceState("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0), new Position(3, 5));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        // Cannot land on Knight at (3, 5), picks diagonal down (2, 5)
        assertEquals(new Position(2, 5), move.get());
    }

    @Test
    @DisplayName("Pawn completely boxed in returns empty")
    void trappedPawnReturnsEmpty() {
        // Corner at (0, 7) boxed by rocks at (0, 6), (1, 6), (1, 7)
        Set<Position> rocks = Set.of(
                new Position(0, 6),
                new Position(1, 6),
                new Position(1, 7)
        );
        BattleState state = new BattleState(rocks, loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(0, 7));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isEmpty());
    }

    @Test
    @DisplayName("Pawn already at row 0 returns empty")
    void pawnAlreadyAtRow0ReturnsEmpty() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 0));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isEmpty());
    }
    @Test
    void targetsPromotionRowInsteadOfKnight() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(3, 7),
            Set.of()
        );

        BattleSnapshot before = battle.snapshot();

        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(before, "pawn-1")
        );

        assertEquals(before, battle.snapshot());
    }

    @Test
    void prefersStraightSouthAmongShortestPaths() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of()
        );

        // SOUTH, SOUTH_WEST và SOUTH_EAST đều có thể
        // bắt đầu đường dài ba bước tới row = 0.
        // Ưu tiên SOUTH.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void avoidsRockAndBreaksTieByColumnThenRow() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of(new Position(3, 2))
        );

        // SOUTH bị đá chặn.
        // Hai đường chéo ngắn bằng nhau: chọn bên trái.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void avoidsOtherEnemyPieces() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of()
        );

        battle.addPiece(
            new PieceState(
                "rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 2
            ),
            new Position(3, 2)
        );

        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void ignoresKnightWhenCalculatingInitialPath() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(3, 2),
            Set.of()
        );

        BattleSnapshot before = battle.snapshot();

        // Theo TD, bỏ qua Knight khi tính đường ban đầu.
        // Đây chỉ là tính hướng, không Move vào ô Knight.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(before, "pawn-1")
        );

        assertEquals(before, battle.snapshot());
    }

    @Test
    void usesSouthWhenNoPromotionPathExists() {
        Set<Position> rocks = new HashSet<>();

        // Chặn toàn bộ row = 1, ngăn đường xuống row = 0.
        for (int column = 0; column < Position.BOARD_SIZE; column++) {
            rocks.add(new Position(column, 1));
        }

        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            rocks
        );

        BattleSnapshot before = battle.snapshot();

        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(before, "pawn-1")
        );

        assertEquals(before, battle.snapshot());
    }

    @Test
    void allowsDiagonalWithoutAdditionalCornerRule() {
        BattleState battle = createBattle(
            new Position(3, 1),
            new Position(7, 7),
            Set.of(
                new Position(3, 0),
                new Position(2, 1)
            )
        );

        // SOUTH bị chặn; ô chéo (2,0) vẫn hợp lệ cho BFS,
        // dù hai ô cạnh góc là đá.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void choosesShortestPathBeforeStraightSouthPreference() {
        Set<Position> rocks = new HashSet<>();

        // Row = 1 chỉ còn lối đi tại column = 0.
        for (int column = 1; column < Position.BOARD_SIZE; column++) {
            rocks.add(new Position(column, 1));
        }

        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            rocks
        );

        // Đi chéo trái tới (2,2) cho đường ngắn hơn.
        // SOUTH không được ưu tiên nếu làm đường dài hơn.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void rejectsUnknownPawnOrWrongPieceType() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of()
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PawnPathfinder.initialDirection(battle.snapshot(), "missing")
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PawnPathfinder.initialDirection(battle.snapshot(), "knight")
        );
    }


    private BattleState createBattle(
        Position pawnPosition,
        Position knightPosition,
        Set<Position> rocks
    ) {
        BattleState battle = new BattleState(
            rocks,
            Inventory.initial(
                rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,
                rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER
            )
        );

        battle.addPiece(
            new PieceState(
                "knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0
            ),
            knightPosition
        );

        battle.addPiece(
            new PieceState(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1
            ),
            pawnPosition
        );

        return battle;
    }

    @Nested
    class PawnTurnLifecycle {
        
        
            private static Position at(String notation) {
                return Position.fromNotation(notation);
            }
        
            private static BattleState battle(Set<Position> rocks, Position knight, int knightHp) {
                BattleState state = new BattleState(rocks,
                        Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
                state.addPiece(new PieceState("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, knightHp, 0, 0, 0), knight);
                state.addPiece(new PieceState("king-1", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 99, 9), at("h8"));
                return state;
            }
        
            private static PieceState pawn(String id, rogueknight.battle.PieceState.Direction facing, int nextTurn, int spawnOrder) {
                return new PieceState(id, rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, nextTurn, spawnOrder, facing);
            }
        
            private static BattleController controller(BattleState state) {
                return new BattleController(state, new EnemyAI());
            }
        
            private static ActionResult waitOneTurn(BattleController controller) {
                ActionResult result = controller.submit(ActionRequest.waitAction("knight"));
                assertTrue(result.accepted());
                return result;
            }
        
            @Test
            void pawnStepsStraightSouthAndSchedulesItsNextCycle() {
                BattleState state = battle(Set.of(), at("d1"), 5);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.SOUTH, 2, 1), at("d7"));
        
                ActionResult result = waitOneTurn(controller(state));
        
                assertEquals(List.of(
                        new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.WAIT, "knight"),
                        new BattleEvent.TurnAdvanced(1, 2),
                        new BattleEvent.ActorActivated("pawn-1", at("d7"), 2),
                        new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.MOVE, "pawn-1"),
                        new BattleEvent.PieceMoved("pawn-1", at("d7"), at("d6"))), result.events());
                BattleSnapshot.PieceView pawn = result.after().pieceById("pawn-1").orElseThrow();
                assertEquals(4, pawn.nextActivationTurn());
                assertEquals(rogueknight.battle.PieceState.Direction.SOUTH, pawn.currentDirection());
            }
        
            @Test
            void pawnAttacksKnightInsideItsConeWithoutMoving() {
                BattleState state = battle(Set.of(), at("d2"), 5);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.SOUTH, 2, 1), at("d3"));
        
                ActionResult result = waitOneTurn(controller(state));
        
                List<BattleEvent> events = result.events();
                assertEquals(List.of(
                        new BattleEvent.ActorActivated("pawn-1", at("d3"), 2),
                        new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.ATTACK, "pawn-1"),
                        new BattleEvent.PieceDamaged("knight", 1, 4)), events.subList(2, events.size()));
                BattleSnapshot.PieceView pawn = result.after().pieceById("pawn-1").orElseThrow();
                assertEquals(at("d3"), pawn.position());
                assertEquals(4, pawn.nextActivationTurn());
            }
        
            @Test
            void pawnDoesNotAttackAfterMovingIntoRange() {
                // FX-10: Pawn d7 -> d6; its new cone (d5, c5, e5) holds the Knight on c5, but no Attack after Move.
                BattleState state = battle(Set.of(), at("c5"), 5);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.SOUTH, 2, 1), at("d7"));
        
                ActionResult result = waitOneTurn(controller(state));
        
                List<BattleEvent> events = result.events();
                assertEquals(new BattleEvent.PieceMoved("pawn-1", at("d7"), at("d6")), events.get(events.size() - 1));
                assertEquals(5, result.after().pieceById("knight").orElseThrow().hp());
            }
        
            @Test
            void pawnKeepsItsStoredDirectionAndRoutesAroundTheKnightOnTheFirstStep() {
                // R-P02: facing EAST (e4, e5, e6), the Knight directly south is not attackable; no re-aiming first.
                // R-P06: d4 is on a shortest path but holds the Knight, so the first step is c4 or e4 (3 steps each);
                // without a straight SOUTH step the column/row tie-break picks c4.
                BattleState state = battle(Set.of(), at("d4"), 5);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.EAST, 2, 1), at("d5"));
        
                ActionResult result = waitOneTurn(controller(state));
        
                BattleSnapshot.PieceView pawn = result.after().pieceById("pawn-1").orElseThrow();
                assertEquals(at("c4"), pawn.position());
                assertEquals(rogueknight.battle.PieceState.Direction.SOUTH_WEST, pawn.currentDirection());
                assertEquals(5, result.after().pieceById("knight").orElseThrow().hp());
            }
        
            @Test
            void promotionAtTurnSixThenQueenActsOnTurnsElevenAndFifteen() {
                // IT-05 / FX-12: Pawn a2 -> a1 at Turn 6 becomes a Queen (same ID, HP 2, cycle 4, next 11). The Queen on a1
                // is next to the Knight on b2 but does not attack in the promotion activation, nor on 7..10.
                BattleState state = battle(Set.of(), at("b2"), 5);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.SOUTH, 6, 1), at("a2"));
                for (int turn = 1; turn < 5; turn++) state.advanceTurn(); // fixture starts at Turn 5
                BattleController controller = controller(state);
        
                ActionResult turn6 = waitOneTurn(controller);
        
                assertEquals(List.of(
                        new BattleEvent.ActorActivated("pawn-1", at("a2"), 6),
                        new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.MOVE, "pawn-1"),
                        new BattleEvent.PieceMoved("pawn-1", at("a2"), at("a1")),
                        new BattleEvent.PiecePromoted("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, rogueknight.battle.PieceState.PieceType.QUEEN, at("a1"), 2, 4, 11)),
                        turn6.events().subList(2, turn6.events().size()));
                BattleSnapshot.PieceView queen = turn6.after().pieceById("pawn-1").orElseThrow();
                assertEquals(rogueknight.battle.PieceState.PieceType.QUEEN, queen.type());
                assertEquals(2, queen.hp());
                assertEquals(4, queen.cycle());
                assertEquals(11, queen.nextActivationTurn());
                assertEquals(1, queen.spawnOrder());
                assertNull(queen.currentDirection());
                assertEquals(5, turn6.after().pieceById("knight").orElseThrow().hp());
        
                List<Integer> activations = new ArrayList<>(activationTurns(turn6, "pawn-1"));
                ActionResult last = turn6;
                while (last.after().globalTurn() < 16) {
                    last = waitOneTurn(controller);
                    activations.addAll(activationTurns(last, "pawn-1"));
                }
        
                assertEquals(List.of(6, 11, 15), activations, "never 7, 8 or 12 (no modulo, no overwritten schedule)");
                assertEquals(19, last.after().pieceById("pawn-1").orElseThrow().nextActivationTurn());
                assertEquals(3, last.after().pieceById("knight").orElseThrow().hp(), "the Queen attacked on 11 and 15 only");
            }
        
            @Test
            void pawnAttackKillingTheKnightIsDefeatAndLaterEnemiesDoNotAct() {
                BattleState state = battle(Set.of(), at("d2"), 1);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.SOUTH, 2, 1), at("d3"));
                state.addPiece(pawn("pawn-2", rogueknight.battle.PieceState.Direction.SOUTH, 2, 2), at("e7"));
        
                ActionResult result = waitOneTurn(controller(state));
        
                List<BattleEvent> events = result.events();
                assertEquals(List.of(
                        new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.ATTACK, "pawn-1"),
                        new BattleEvent.PieceDamaged("knight", 1, 0),
                        new BattleEvent.PieceRemoved("knight", at("d2")),
                        new BattleEvent.BattleEnded(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT)), events.subList(events.size() - 4, events.size()));
                assertTrue(activationTurns(result, "pawn-2").isEmpty());
                BattleSnapshot after = result.after();
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT, after.result());
                assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.FINISHED, after.phase());
                assertEquals(at("e7"), after.pieceById("pawn-2").orElseThrow().position());
            }
        
            @Test
            void trappedPawnSkipsItsActivationButTheScheduleStillAdvances() {
                BattleState state = battle(Set.of(at("a8"), at("b8"), at("b7"), at("b6"), at("a6")), at("h1"), 5);
                state.addPiece(pawn("pawn-1", rogueknight.battle.PieceState.Direction.SOUTH, 2, 1), at("a7"));
        
                ActionResult result = waitOneTurn(controller(state));
        
                assertEquals(List.of(
                        new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.WAIT, "knight"),
                        new BattleEvent.TurnAdvanced(1, 2),
                        new BattleEvent.ActorActivated("pawn-1", at("a7"), 2)), result.events());
                assertEquals(4, result.after().pieceById("pawn-1").orElseThrow().nextActivationTurn());
            }
        
            private static List<Integer> activationTurns(ActionResult result, String pieceId) {
                return result.events().stream()
                        .filter(event -> event instanceof BattleEvent.ActorActivated activated && activated.actorId().equals(pieceId))
                        .map(event -> ((BattleEvent.ActorActivated) event).turn())
                        .toList();
            }
    }
}
