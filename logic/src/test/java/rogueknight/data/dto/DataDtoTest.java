package rogueknight.data.dto;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** JSON mapping contracts for the small immutable data-transfer records. */
class DataDtoTest {

    @Test
    void readsStatsByPieceType() {
        String json = """
                {
                    "pieces": {
                        "PAWN": {"hp": 1, "damage": 1, "cycle": 2},
                        "KNIGHT": {"hp": 5, "swordDamage": 1, "captureDamage": 2}
                    }
                }
                """;

        BalanceData balance = new Gson().fromJson(json, BalanceData.class);

        assertEquals(Integer.valueOf(2), balance.pieces().get("PAWN").cycle());
        assertEquals(Integer.valueOf(5), balance.pieces().get("KNIGHT").hp());
        assertNull(balance.pieces().get("KNIGHT").cycle());
    }

    @Test
    void readsMapWithRocksAndPieces() {
        String json = """
                {
                    "width": 8,
                    "height": 8,
                    "rocks": [{"column": 2, "row": 3}],
                    "pieces": [{
                        "id": "knight",
                        "type": "KNIGHT",
                        "column": 3,
                        "row": 0,
                        "spawnOrder": 0
                    }]
                }
                """;

        MapData map = new Gson().fromJson(json, MapData.class);

        assertNotNull(map);
        assertEquals(Integer.valueOf(8), map.width());
        assertEquals(Integer.valueOf(8), map.height());
        assertNotNull(map.rocks());
        assertEquals(1, map.rocks().size());
        assertNotNull(map.rocks().get(0));
        assertEquals(Integer.valueOf(2), map.rocks().get(0).column());
        assertEquals(Integer.valueOf(3), map.rocks().get(0).row());
        assertNotNull(map.pieces());
        assertEquals(1, map.pieces().size());
        assertNotNull(map.pieces().get(0));
        assertEquals("knight", map.pieces().get(0).id());
        assertEquals("KNIGHT", map.pieces().get(0).type());
        assertEquals(Integer.valueOf(3), map.pieces().get(0).column());
        assertEquals(Integer.valueOf(0), map.pieces().get(0).row());
        assertEquals(Integer.valueOf(0), map.pieces().get(0).spawnOrder());
    }

    @Test
    void readsCoordinatesAndPreservesMissingNullableFields() {
        Gson gson = new Gson();
        rogueknight.data.dto.MapData.PositionData position = gson.fromJson("""
                {"column": 2, "row": 3}
                """, rogueknight.data.dto.MapData.PositionData.class);
        rogueknight.data.dto.MapData.PositionData missingColumn = gson.fromJson("""
                {"row": 3}
                """, rogueknight.data.dto.MapData.PositionData.class);

        assertEquals(Integer.valueOf(2), position.column());
        assertEquals(Integer.valueOf(3), position.row());
        assertNull(missingColumn.column());
        assertEquals(Integer.valueOf(3), missingColumn.row());
    }
}
