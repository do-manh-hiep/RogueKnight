package rogueknight.core.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import rogueknight.battle.PieceState.PieceType;

class PieceTooltipTest {
    @Test
    void exposesBalanceStatsForCompactEnemyHud() {
        PieceTooltip tooltip = new PieceTooltip();

        assertEquals(2, tooltip.maxHp(PieceType.ROOK));
        assertEquals(1, tooltip.attackDamage(PieceType.ROOK));
        assertEquals(3, tooltip.maxCycle(PieceType.ROOK));
    }

    @Test
    void providesDetailedRulesForEveryPieceType() {
        PieceTooltip tooltip = new PieceTooltip();

        for (PieceType type : PieceType.values()) {
            assertTrue(tooltip.guideLines(type).size() >= 2, type.name());
        }
        assertTrue(tooltip.guideLines(PieceType.KNIGHT).stream()
            .anyMatch(line -> line.startsWith("Capture:")));
        assertTrue(tooltip.guideLines(PieceType.PAWN).stream()
            .anyMatch(line -> line.startsWith("Promotion:")));
    }
}
