package rogueknight.data.dto;

import java.util.Map;

/** JSON balance root; stats are grouped with their owning document type. */
public record BalanceData(Map<String, PieceStatsData> pieces, Map<String, DifficultyData> difficulties) {
    public BalanceData(Map<String, PieceStatsData> pieces) {
        this(pieces, Map.of(
            "EASY", new DifficultyData(5, 0),
            "NORMAL", new DifficultyData(4, -1),
            "HARD", new DifficultyData(2, -1)
        ));
    }

    public record PieceStatsData(Integer hp, Integer damage, Integer cycle, Integer swordDamage, Integer captureDamage) { }
    public record DifficultyData(Integer knightHp, Integer enemyCycleModifier) { }
    public enum Difficulty { EASY, NORMAL, HARD }
}
