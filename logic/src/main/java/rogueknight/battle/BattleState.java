package rogueknight.battle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import rogueknight.battle.BattleSnapshot.PieceView;
import rogueknight.board.Position;

/** Mutable aggregate for one battle; owns Board, PieceState map and Inventory. */
final class BattleState implements StateView {
    private static final int INITIAL_TURN = 1;
    private final Board board;
    private final Map<String, PieceState> pieces = new LinkedHashMap<>();
    private Inventory inventory;
    private boolean kingObjective;
    private int globalTurn = INITIAL_TURN;
    private rogueknight.battle.BattleSnapshot.BattlePhase phase = rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT;
    private rogueknight.battle.BattleSnapshot.BattleResult result = rogueknight.battle.BattleSnapshot.BattleResult.ONGOING;

    BattleState(Set<Position> rocks, Inventory inventory) {
        this.board = new Board(rocks);
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }
    @Override public int globalTurn() { return globalTurn; }
    public rogueknight.battle.BattleSnapshot.BattlePhase phase() { return phase; }
    public rogueknight.battle.BattleSnapshot.BattleResult result() { return result; }
    public Inventory inventory() { return inventory; }
    @Override public Optional<PieceState> pieceState(String id) { return Optional.ofNullable(pieces.get(id)); }
    @Override public Optional<Position> positionOf(String id) { return board.positionOf(id); }
    @Override public Optional<String> pieceAt(Position position) { return board.pieceAt(position); }
    @Override public boolean isRock(Position position) { return board.isRock(position); }
    /** Read-only copy in insertion order; dead pieces are already removed from the aggregate. */
    @Override public List<PieceState> livePieces() { return List.copyOf(pieces.values()); }
    @Override public boolean hasKingObjective() { return kingObjective; }

    void addPiece(PieceState piece, Position position) {
        Objects.requireNonNull(piece, "piece");
        if (piece.hp() == 0) throw new IllegalArgumentException("A piece with zero HP cannot occupy the Board");
        if (pieces.containsKey(piece.id())) throw new IllegalArgumentException("Duplicate piece id: " + piece.id());
        board.place(piece.id(), position);
        pieces.put(piece.id(), piece);
        if (piece.type() == PieceState.PieceType.KING) kingObjective = true;
    }
    void movePiece(String id, Position destination) { requireKnown(id); board.move(id, destination); }
    void removePiece(String id) { requireKnown(id); board.remove(id); pieces.remove(id); }
    void replacePiece(PieceState updated) {
        Objects.requireNonNull(updated, "updated");
        requireKnown(updated.id());
        if (updated.hp() == 0) throw new IllegalArgumentException("A zero-HP piece must be removed from the Board");
        PieceState current = pieces.get(updated.id());
        if (updated.spawnOrder() != current.spawnOrder())
            throw new IllegalArgumentException("spawnOrder is immutable for a piece");
        pieces.put(updated.id(), updated);
    }
    /** Only the battle controller advances the turn, once per accepted Player Action (TD 5.2). */
    void advanceTurn() { globalTurn++; }
    void setPhase(rogueknight.battle.BattleSnapshot.BattlePhase phase) { this.phase = Objects.requireNonNull(phase, "phase"); }
    /** Ending the battle also moves the phase to FINISHED; ONGOING cannot be restored here. */
    void finish(rogueknight.battle.BattleSnapshot.BattleResult result) {
        Objects.requireNonNull(result, "result");
        if (result == rogueknight.battle.BattleSnapshot.BattleResult.ONGOING) throw new IllegalArgumentException("finish requires a terminal result");
        this.result = result;
        this.phase = rogueknight.battle.BattleSnapshot.BattlePhase.FINISHED;
    }
    /** Aggregate mutation point intended for a successful Equipment Action resolver call. */
    void consumeEquipment(rogueknight.battle.EquipmentState.EquipmentType type) { inventory = inventory.consumeOneCharge(type); }

    public BattleSnapshot snapshot() {
        List<PieceView> views = new ArrayList<>();
        for (PieceState piece : pieces.values()) {
            Position position = board.positionOf(piece.id()).orElseThrow(
                    () -> new IllegalStateException("Piece without position: " + piece.id()));
            views.add(new PieceView(
                piece.id(),
                piece.type(),
                piece.hp(),
                piece.cycle(),
                piece.nextActivationTurn(),
                piece.spawnOrder(),
                position,
                piece.currentDirection()
            ));
        }
        Set<String> boardIds = board.pieceIds();
        if (views.size() != boardIds.size() || views.stream().anyMatch(view -> !boardIds.contains(view.id())))
            throw new IllegalStateException("Board occupants and piece states differ");
        return new BattleSnapshot(globalTurn, phase, result, board.rocks(), views, inventory);
    }
    static BattleState fromSnapshot(BattleSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        BattleState state = new BattleState(snapshot.rocks(), snapshot.inventory());
        for (PieceView piece : snapshot.pieces()) {
            state.addPiece(new PieceState(piece.id(), piece.type(), piece.hp(), piece.cycle(),
                piece.nextActivationTurn(), piece.spawnOrder(), piece.currentDirection()), piece.position());
        }
        state.globalTurn = snapshot.globalTurn();
        state.phase = snapshot.phase();
        state.result = snapshot.result();
        return state;
    }

    private void requireKnown(String id) {
        if (!pieces.containsKey(id)) throw new IllegalArgumentException("Unknown piece id: " + id);
    }
}
