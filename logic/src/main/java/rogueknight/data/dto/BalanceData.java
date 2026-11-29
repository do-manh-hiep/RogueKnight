package rogueknight.data.dto;

import java.util.Map;

/** JSON balance root; stats are grouped with their owning document type. */
public record BalanceData(Map<String, PieceStatsData> pieces) {
    public record PieceStatsData(Integer hp, Integer damage, Integer cycle, Integer swordDamage, Integer captureDamage) { }
}
