package rogueknight.battle;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InventoryTest {
    @Test void initialLoadoutHasTwoDistinctItemsWithOneChargeEach() {
        Inventory inventory = Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK);
        assertEquals(2, inventory.equipment().size());
        assertEquals(1, inventory.chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertEquals(1, inventory.chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
        assertFalse(inventory.contains(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
    }
    @Test void acceptsEmptyAndSingleItemLoadoutsButRejectsMoreThanTwo() {
        assertEquals(List.of(), new Inventory(List.of()).equipment());
        assertEquals(1, new Inventory(List.of(
            new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, 1)
        )).equipment().size());
        assertThrows(IllegalArgumentException.class, () -> new Inventory(List.of(
            new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, 1),
            new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK, 1),
            new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER, 1))));
    }

    @Test void initialAcceptsZeroToTwoSelectedItems() {
        assertEquals(0, Inventory.initial(null, null).equipment().size());
        assertEquals(1, Inventory.initial(
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, null
        ).equipment().size());
        assertEquals(2, Inventory.initial(
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK
        ).equipment().size());
    }
    @Test void rejectsDuplicateEquipmentTypes() {
        assertThrows(IllegalArgumentException.class, () -> new Inventory(List.of(
                new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, 1), new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, 1))));
    }
    @Test void rejectsNegativeCharges() {
        assertThrows(IllegalArgumentException.class, () -> new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK, -1));
    }
    @Test void consumingChargeReturnsNewInventoryAndKeepsExhaustedEntry() {
        Inventory original = Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
        Inventory consumed = original.consumeOneCharge(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT);
        assertEquals(1, original.chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertEquals(0, consumed.chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertTrue(consumed.contains(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertEquals(1, consumed.chargesOf(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
    }
    @Test void rejectsConsumptionOfUnselectedOrExhaustedEquipment() {
        Inventory inventory = Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK);
        assertThrows(IllegalArgumentException.class, () -> inventory.consumeOneCharge(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
        Inventory exhausted = inventory.consumeOneCharge(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK);
        assertThrows(IllegalStateException.class, () -> exhausted.consumeOneCharge(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
    }
    @Test void equipmentListIsDefensivelyCopiedAndImmutable() {
        var source = new java.util.ArrayList<>(List.of(new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, 1),
                new EquipmentState(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK, 1)));
        Inventory inventory = new Inventory(source); source.clear();
        assertEquals(2, inventory.equipment().size());
        assertThrows(UnsupportedOperationException.class, () -> inventory.equipment().clear());
    }
}
