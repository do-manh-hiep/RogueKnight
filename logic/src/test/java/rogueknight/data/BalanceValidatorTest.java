package rogueknight.data;

import org.junit.jupiter.api.Test;
import rogueknight.data.dto.BalanceData;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BalanceValidatorTest {

    @Test
    void acceptsBalanceFromResources() throws IOException {
        BalanceData balance = new BalanceLoader().load();

        assertDoesNotThrow(() -> new BalanceLoader.Validator().validate(balance));
    }

    @Test
    void rejectsPawnWithZeroCycle() throws IOException {
        BalanceData original = new BalanceLoader().load();

        Map<String, rogueknight.data.dto.BalanceData.PieceStatsData> pieces = new HashMap<>(original.pieces());
        pieces.put("PAWN", new rogueknight.data.dto.BalanceData.PieceStatsData(1, 1, 0, null, null));

        BalanceData invalid = new BalanceData(pieces);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> new BalanceLoader.Validator().validate(invalid)
        );

        assertTrue(
                error.getMessage().contains("PAWN.cycle"),
                "Thông báo thực tế: " + error.getMessage()
        );
    }

    @Test
    void rejectsPawnWithoutDamage() throws IOException {
        BalanceData original = new BalanceLoader().load();
        Map<String, rogueknight.data.dto.BalanceData.PieceStatsData> pieces = new HashMap<>(original.pieces());

        pieces.put("PAWN", new rogueknight.data.dto.BalanceData.PieceStatsData(1, null, 2, null, null));
        BalanceData invalid = new BalanceData(pieces);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> new BalanceLoader.Validator().validate(invalid)
        );

        assertTrue(
                error.getMessage().contains("PAWN.damage"),
                "Thông báo thực tế: " + error.getMessage()
        );
    }

    @Test
    void rejectsNegativePawnDamage() throws IOException {
        BalanceData original = new BalanceLoader().load();
        Map<String, rogueknight.data.dto.BalanceData.PieceStatsData> pieces =
            new HashMap<>(original.pieces());

        pieces.put(
            "PAWN",
            new rogueknight.data.dto.BalanceData.PieceStatsData(1, -1, 2, null, null)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new BalanceLoader.Validator().validate(new BalanceData(pieces))
        );
    }

    @Test
    void rejectsNegativeSwordDamage() throws IOException {
        BalanceData original = new BalanceLoader().load();
        Map<String, rogueknight.data.dto.BalanceData.PieceStatsData> pieces =
            new HashMap<>(original.pieces());

        pieces.put(
            "KNIGHT",
            new rogueknight.data.dto.BalanceData.PieceStatsData(5, null, null, -1, 2)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new BalanceLoader.Validator().validate(new BalanceData(pieces))
        );
    }

    @Test
    void rejectsNegativeCaptureDamage() throws IOException {
        BalanceData original = new BalanceLoader().load();
        Map<String, rogueknight.data.dto.BalanceData.PieceStatsData> pieces =
            new HashMap<>(original.pieces());

        pieces.put(
            "KNIGHT",
            new rogueknight.data.dto.BalanceData.PieceStatsData(5, null, null, 1, -1)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new BalanceLoader.Validator().validate(new BalanceData(pieces))
        );
    }
}