package rogueknight.data;


import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.data.dto.MapData;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapLoaderTest {


    @Test
    void malformedJsonIsReportedAsSetupIOException() {
        byte[] json = "{not-json".getBytes(StandardCharsets.UTF_8);
        IOException error = assertThrows(IOException.class, () ->
            new MapLoader().loadMap(new ByteArrayInputStream(json), "/data/map01.json"));
        assertTrue(error.getMessage().contains("/data/map01.json"));
        assertTrue(error.getCause() instanceof com.google.gson.JsonParseException);
    }

    @Test
    void invalidMapIsReportedAsSetupIOException() {
        byte[] json = "{\"width\":8,\"height\":8,\"rocks\":[],\"pieces\":[]}".getBytes(StandardCharsets.UTF_8);
        IOException error = assertThrows(IOException.class, () ->
            new MapLoader().loadMap(new ByteArrayInputStream(json), "/data/map01.json"));
        assertTrue(error.getCause() instanceof IllegalArgumentException);
        assertTrue(error.getMessage().contains("Map thiếu KNIGHT"));
    }

    @Test
    void loadsMap04GardenLayoutFromResources() throws IOException {
        MapData map = new MapLoader().loadMap("map04");
        assertEquals(4, map.rocks().size());
        assertEquals(10, map.pieces().size());
        assertTrue(map.pieces().stream().anyMatch(piece -> "KING".equals(piece.type())));
        assertEquals(4, map.pieces().stream().filter(piece -> "ROOK".equals(piece.type())).count());
        assertEquals(4, map.pieces().stream().filter(piece -> "BISHOP".equals(piece.type())).count());
    }

    @Test
    void loadsMap01FromResources() throws IOException {
        MapData map = new MapLoader().loadMap01();

        assertNotNull(map);
        assertEquals(Integer.valueOf(8), map.width());
        assertEquals(Integer.valueOf(8), map.height());

        assertNotNull(map.rocks());
        assertEquals(6, map.rocks().size());

        assertNotNull(map.pieces());
        assertEquals(6, map.pieces().size());
    }

    @Test
    void loadsCorrectStartingPositions() throws IOException {
        MapData map = new MapLoader().loadMap01();

        Set<String> actualRocks = new HashSet<>();
        for (rogueknight.data.dto.MapData.PositionData rock : map.rocks()) {
            actualRocks.add(rock.column() + "," + rock.row());
        }

        Set<String> expectedRocks = Set.of(
                "2,3", "2,4", "3,2", "4,5", "5,3", "5,4"
        );

        assertEquals(expectedRocks, actualRocks, "Tọa độ các tảng đá");

        Set<String> actualPieces = new HashSet<>();
        for (rogueknight.data.dto.MapData.PieceData piece : map.pieces()) {
            actualPieces.add(
                    piece.id() + ":" + piece.type() + ":" + piece.column() + "," + piece.row()
            );
        }

        Set<String> expectedPieces = Set.of(
            "knight:KNIGHT:3,0",
            "pawn-1:PAWN:2,6",
            "pawn-2:PAWN:3,6",
            "rook-1:ROOK:7,7",
            "bishop-1:BISHOP:2,7",
            "king-1:KING:3,7"
        );

        assertEquals(expectedPieces, actualPieces, "Vị trí các quân ban đầu");
    }

    @Nested
    class MapValidation {


            @Test
            void rejectsNullMapAndMissingDimensions() {
                MapLoader.Validator validator = new MapLoader.Validator();
                assertTrue(assertThrows(IllegalArgumentException.class, () -> validator.validate(null))
                        .getMessage().contains("MapData is null"));
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> validator.validate(new MapData(null, 8, List.of(), List.of())))
                        .getMessage().contains("width/height is null"));
            }

            @Test
            void rejectsMissingCollectionsAndNullEntries() {
                MapLoader.Validator validator = new MapLoader.Validator();
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> validator.validate(new MapData(8, 8, null, List.of())))
                        .getMessage().contains("rocks, pieces"));
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> validator.validate(new MapData(8, 8, java.util.Collections.singletonList(null), List.of())))
                        .getMessage().contains("rocks[0] is null"));
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> validator.validate(new MapData(8, 8, List.of(),
                                java.util.Collections.singletonList(null))))
                        .getMessage().contains("pieces[0] is null"));
            }

            @Test
            void rejectsNullCoordinatesAndBlankIds() {
                MapLoader.Validator validator = new MapLoader.Validator();
                MapData missingCoordinate = new MapData(8, 8, List.of(new rogueknight.data.dto.MapData.PositionData(null, 2)), List.of());
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> validator.validate(missingCoordinate))
                        .getMessage().contains("thieu column, row"));

                MapData blankId = new MapData(8, 8, List.of(),
                        List.of(new rogueknight.data.dto.MapData.PieceData(" ", "PAWN", 2, 3, 1)));
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> validator.validate(blankId))
                        .getMessage().contains("id không rỗng"));
            }

            @Test
            void rejectsNullPieceType() {
                MapData map = new MapData(8, 8, List.of(),
                        List.of(new rogueknight.data.dto.MapData.PieceData("pawn-1", null, 2, 3, 1)));
                assertTrue(assertThrows(IllegalArgumentException.class,
                        () -> new MapLoader.Validator().validate(map))
                        .getMessage().contains("type không hợp lệ: null"));
            }

            @Test
            void acceptsEightByEightBoard() {
                MapData map = new MapData(8, 8, List.of(), List.of(
                        new rogueknight.data.dto.MapData.PieceData("knight", "KNIGHT", 3, 0, 0),
                        new rogueknight.data.dto.MapData.PieceData("king-1", "KING", 3, 7, 1)
                ));
                MapLoader.Validator validator = new MapLoader.Validator();

                assertDoesNotThrow(() -> validator.validate(map));
            }

            @Test
            void rejectsNineByEightBoard() {
                MapData map = new MapData(9, 8, List.of(), List.of());
                MapLoader.Validator validator = new MapLoader.Validator();

                IllegalArgumentException error = assertThrows(
                        IllegalArgumentException.class,
                        () -> validator.validate(map)
                );

                assertTrue(error.getMessage().contains("9x8"));
            }

            @Test
            void acceptRock(){
                MapData map = new MapData(8,8, List.of(new rogueknight.data.dto.MapData.PositionData(7,0)), List.of(
                        new rogueknight.data.dto.MapData.PieceData("knight", "KNIGHT", 3, 0, 0),
                        new rogueknight.data.dto.MapData.PieceData("king-1", "KING", 3, 7, 1)
                ));
                MapLoader.Validator validator = new MapLoader.Validator();
                assertDoesNotThrow(()-> validator.validate(map));
            }

            @Test
            void rejectRock(){
                MapData map = new MapData(8, 8, List.of(new rogueknight.data.dto.MapData.PositionData(8,0)), List.of());
                MapLoader.Validator validator = new MapLoader.Validator();

                IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> validator.validate(map)
                );

                assertTrue(
                    error.getMessage().contains("rocks[0]"),
                    "Thông báo thực tế: " + error.getMessage()
                );
            }

            @Test
            void rejectsPieceOnRock() {
                MapData map = new MapData(
                    8, 8,
                    List.of(new rogueknight.data.dto.MapData.PositionData(2,3)),
                    List.of(new rogueknight.data.dto.MapData.PieceData("knight", "KNIGHT", 2, 3, 0))
                );

                MapLoader.Validator validator = new MapLoader.Validator();

                IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> validator.validate(map)
                );

                assertTrue(
                    error.getMessage().contains("chồng ô tại (2, 3)"),
                    "Thông báo thực tế: " + error.getMessage()
                );
            }

            @Test
            void rejectsDupId(){
                MapData map = new MapData(
                    8, 8,
                    List.of(),
                    List.of(
                        new rogueknight.data.dto.MapData.PieceData("pawn-1","PAWN", 2, 3, 1),
                        new rogueknight.data.dto.MapData.PieceData("pawn-1", "PAWN", 1, 2, 2)
                    )
                );

                MapLoader.Validator validator = new MapLoader.Validator();

                IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> validator.validate(map)
                );

                assertTrue(
                    error.getMessage().contains("có id bị trùng: pawn-1"),
                    "Thông báo thực tế: " + error.getMessage()
                );
            }

            @Test
            void rejectsMisspelling(){
                MapData map = new MapData(
                    8, 8,
                    List.of(),
                    List.of(
                        new rogueknight.data.dto.MapData.PieceData("pawn-1","PAWNN", 2, 3, 1)
                    )
                );

                MapLoader.Validator validator = new MapLoader.Validator();

                IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> validator.validate(map)
                );

                assertTrue(
                        error.getMessage().contains("type không hợp lệ: PAWNN"),
                        "Thông báo thực tế: " + error.getMessage()
                );
            }

            @Test
            void rejectsPieceWithoutSpawnOrder() {
                MapData map = new MapData(
                        8, 8,
                        List.of(),
                        List.of(new rogueknight.data.dto.MapData.PieceData("knight", "KNIGHT", 3, 0, null))
                );

                MapLoader.Validator validator = new MapLoader.Validator();

                IllegalArgumentException error = assertThrows(
                        IllegalArgumentException.class,
                        () -> validator.validate(map)
                );

                assertTrue(
                        error.getMessage().contains("pieces[0] thiếu spawnOrder"),
                        "Thông báo thực tế: " + error.getMessage()
                );
            }

            @Test
            void rejectsMapWithoutKnight() {
                MapData map = new MapData(
                        8, 8,
                        List.of(),
                        List.of(new rogueknight.data.dto.MapData.PieceData("king-1", "KING", 3, 7, 1))
                );

                IllegalArgumentException error = assertThrows(
                        IllegalArgumentException.class,
                        () -> new MapLoader.Validator().validate(map)
                );

                assertTrue(
                        error.getMessage().contains("thiếu KNIGHT"),
                        "Thông báo thực tế: " + error.getMessage()
                );
            }

            @Test
            void acceptsMapWithoutKingWhenItHasEnemyPieces() {
                MapData map = new MapData(
                    8, 8,
                    List.of(),
                    List.of(
                        new rogueknight.data.dto.MapData.PieceData("knight", "KNIGHT", 3, 0, 0),
                        new rogueknight.data.dto.MapData.PieceData("rook-1", "ROOK", 3, 7, 1),
                        new rogueknight.data.dto.MapData.PieceData("bishop-1", "BISHOP", 4, 7, 2)
                    )
                );

                assertDoesNotThrow(() -> new MapLoader.Validator().validate(map));
            }

            @Test
            void rejectsKnightWithUnexpectedId() {
                MapData map = new MapData(
                    8,
                    8,
                    List.of(),
                    List.of(
                        new rogueknight.data.dto.MapData.PieceData("hero", "KNIGHT", 3, 0, 0),
                        new rogueknight.data.dto.MapData.PieceData("king-1", "KING", 3, 7, 1)
                    )
                );

                assertThrows(
                    IllegalArgumentException.class,
                    () -> new MapLoader.Validator().validate(map)
                );
            }

            @Test
            void rejectsKnightIdUsedByAnotherType() {
                MapData map = new MapData(
                    8,
                    8,
                    List.of(),
                    List.of(
                        new rogueknight.data.dto.MapData.PieceData("knight", "PAWN", 3, 0, 0),
                        new rogueknight.data.dto.MapData.PieceData("king-1", "KING", 3, 7, 1)
                    )
                );

                IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> new MapLoader.Validator().validate(map)
                );

                org.junit.jupiter.api.Assertions.assertTrue(
                    error.getMessage().contains("type phải là KNIGHT")
                );
            }
    }
}
