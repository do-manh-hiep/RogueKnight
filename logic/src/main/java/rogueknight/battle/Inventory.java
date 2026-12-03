package rogueknight.battle;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Immutable loadout containing zero to two distinct equipment items. */
public record Inventory(List<EquipmentState> equipment) {
    public static final int MAX_LOADOUT_SIZE = 2;
    public static final int INITIAL_CHARGES = 1;

    public Inventory {
        Objects.requireNonNull(equipment, "equipment");
        equipment = List.copyOf(equipment);
        if (equipment.size() > MAX_LOADOUT_SIZE)
            throw new IllegalArgumentException("Inventory must contain at most two equipment items");
        var types = new HashSet<EquipmentState.EquipmentType>();
        for (EquipmentState item : equipment) {
            Objects.requireNonNull(item, "equipment item");
            if (!types.add(item.type())) throw new IllegalArgumentException("Duplicate equipment type: " + item.type());
        }
    }

    /** Null slots are treated as empty, allowing callers to pass a 0–2 item lobby selection. */
    public static Inventory initial(EquipmentState.EquipmentType first, EquipmentState.EquipmentType second) {
        List<EquipmentState> selected = new ArrayList<>(MAX_LOADOUT_SIZE);
        if (first != null) selected.add(new EquipmentState(first, initialCharges(first)));
        if (second != null && second != first) selected.add(new EquipmentState(second, initialCharges(second)));
        if (second != null && second == first) throw new IllegalArgumentException("Duplicate equipment type: " + second);
        return new Inventory(selected);
    }

    private static int initialCharges(EquipmentState.EquipmentType type) {
        return type == EquipmentState.EquipmentType.HP_BOOST ? 0 : INITIAL_CHARGES;
    }

    public Optional<EquipmentState> equipment(EquipmentState.EquipmentType type) {
        Objects.requireNonNull(type, "type");
        return equipment.stream().filter(item -> item.type() == type).findFirst();
    }

    public int chargesOf(EquipmentState.EquipmentType type) { return equipment(type).map(EquipmentState::charges).orElse(0); }
    public boolean contains(EquipmentState.EquipmentType type) { return equipment(type).isPresent(); }

    public Inventory consumeOneCharge(EquipmentState.EquipmentType type) {
        Objects.requireNonNull(type, "type");
        boolean found = false;
        var updated = new ArrayList<EquipmentState>(equipment.size());
        for (EquipmentState item : equipment) {
            if (item.type() == type) { updated.add(item.consumeOneCharge()); found = true; }
            else updated.add(item);
        }
        if (!found) throw new IllegalArgumentException("Equipment is not selected: " + type);
        return new Inventory(updated);
    }
}
