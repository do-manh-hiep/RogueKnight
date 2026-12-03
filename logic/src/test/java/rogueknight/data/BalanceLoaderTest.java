package rogueknight.data;


import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.data.dto.BalanceData;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BalanceLoaderTest {


    @Test
    void malformedJsonIsReportedAsSetupIOException() {
        byte[] json = "{not-json".getBytes(StandardCharsets.UTF_8);
        IOException error = assertThrows(IOException.class, () ->
            new BalanceLoader().load(new ByteArrayInputStream(json), "/data/balance.json"));
        assertTrue(error.getMessage().contains("/data/balance.json"));
        assertTrue(error.getCause() instanceof com.google.gson.JsonParseException);
    }

    @Test
    void invalidBalanceIsReportedAsSetupIOException() {
        byte[] json = ("{\"pieces\":{},\"difficulties\":{"
            + "\"EASY\":{\"knightHp\":5,\"enemyCycleModifier\":0},"
            + "\"NORMAL\":{\"knightHp\":4,\"enemyCycleModifier\":-1},"
            + "\"HARD\":{\"knightHp\":2,\"enemyCycleModifier\":-1}}}")
            .getBytes(StandardCharsets.UTF_8);
        IOException error = assertThrows(IOException.class, () ->
            new BalanceLoader().load(new ByteArrayInputStream(json), "/data/balance.json"));
        assertTrue(error.getCause() instanceof IllegalArgumentException);
        assertTrue(error.getMessage().contains("KNIGHT"));
    }

    @Test
    void loadsBalanceFromResources() throws IOException {
        BalanceData balance = new BalanceLoader().load();

        assertNotNull(balance);
        assertNotNull(balance.pieces(), "Thiếu bảng pieces trong balance.json");

        rogueknight.data.dto.BalanceData.PieceStatsData pawn = balance.pieces().get("PAWN");
        rogueknight.data.dto.BalanceData.PieceStatsData knight = balance.pieces().get("KNIGHT");

        assertNotNull(pawn, "Thiếu thông số PAWN");
        assertNotNull(knight, "Thiếu thông số KNIGHT");

        assertEquals(Integer.valueOf(2), pawn.cycle());
        assertEquals(Integer.valueOf(5), knight.hp());
    }

    @Nested
    class BalanceValidation {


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
}
