package rogueknight.data;

import java.io.IOException;
import java.io.InputStream;
import rogueknight.data.dto.MapData;

public final class MapLoader {
    private final Validator validator = new Validator();

    public MapData loadMap01() throws IOException {
        return loadMap("map01");
    }

    public MapData loadMap(String mapId) throws IOException {
        if (mapId == null || !mapId.matches("map\\d{2}")) {
            throw new IllegalArgumentException("Map ID không hợp lệ: " + mapId);
        }
        String resourceName = "/data/" + mapId + ".json";
        InputStream input = MapLoader.class.getResourceAsStream(resourceName);
        if (input == null) throw new IOException("Không tìm thấy resource: " + resourceName);
        return loadMap(input, resourceName);
    }

    MapData loadMap(InputStream input, String resourceName) throws IOException {
        return BalanceLoader.readJson(input, resourceName, MapData.class, validator::validate);
    }
    static final class Validator {
        void validate(MapData map) {
            if (map == null) throw new IllegalArgumentException("MapData is null");
            if (map.width() == null || map.height() == null) throw new IllegalArgumentException("width/height is null");
            if (map.width() != rogueknight.board.Position.BOARD_SIZE || map.height() != rogueknight.board.Position.BOARD_SIZE)
                throw new IllegalArgumentException("Sai kich thuoc: " + map.width() + "x" + map.height());
            if (map.rocks() == null || map.pieces() == null) throw new IllegalArgumentException("Map phai co danh sach rocks, pieces");
            java.util.Set<rogueknight.board.Position> occupied = new java.util.HashSet<>();
            for (int i = 0; i < map.rocks().size(); i++) {
                rogueknight.data.dto.MapData.PositionData rock = map.rocks().get(i);
                String location = "rocks[" + i + "]";
                if (rock == null) throw new IllegalArgumentException(location + " is null");
                register(occupied, rock.column(), rock.row(), location);
            }
            java.util.Set<String> ids = new java.util.HashSet<>();
            boolean hasKnight = false, hasEnemy = false;
            for (int i = 0; i < map.pieces().size(); i++) {
                rogueknight.data.dto.MapData.PieceData piece = map.pieces().get(i);
                String location = "pieces[" + i + "]";
                if (piece == null) throw new IllegalArgumentException(location + " is null");
                register(occupied, piece.column(), piece.row(), location);
                if (piece.id() == null || piece.id().isBlank()) throw new IllegalArgumentException(location + " phải có id không rỗng.");
                if (!ids.add(piece.id())) throw new IllegalArgumentException(location + " có id bị trùng: " + piece.id() + ".");
                rogueknight.battle.PieceState.PieceType type;
                try {
                    if (piece.type() == null) throw new IllegalArgumentException();
                    type = rogueknight.battle.PieceState.PieceType.valueOf(piece.type());
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException(location + " có type không hợp lệ: " + piece.type() + ".");
                }
                if (type == rogueknight.battle.PieceState.PieceType.KNIGHT && !"knight".equals(piece.id()))
                    throw new IllegalArgumentException(location + " có type KNIGHT nhưng id phải là knight.");
                if ("knight".equals(piece.id()) && type != rogueknight.battle.PieceState.PieceType.KNIGHT)
                    throw new IllegalArgumentException(location + " dùng id knight nhưng type phải là KNIGHT.");
                hasKnight |= type == rogueknight.battle.PieceState.PieceType.KNIGHT;
                hasEnemy |= type != rogueknight.battle.PieceState.PieceType.KNIGHT;
                if (piece.spawnOrder() == null) throw new IllegalArgumentException(location + " thiếu spawnOrder.");
            }
            if (!hasKnight) throw new IllegalArgumentException("Map thiếu KNIGHT");
            if (!hasEnemy) throw new IllegalArgumentException("Map phải có ít nhất một Enemy");
        }
        private void register(java.util.Set<rogueknight.board.Position> occupied, Integer column, Integer row, String location) {
            if (column == null || row == null) throw new IllegalArgumentException(location + " thieu column, row");
            if (!rogueknight.board.Position.isInBounds(column, row))
                throw new IllegalArgumentException(location + " co row hoac column khong nam trong board: " + column + " " + row);
            var position = new rogueknight.board.Position(column, row);
            if (!occupied.add(position)) throw new IllegalArgumentException(location + " chồng ô tại (" + column + ", " + row + ").");
        }
    }
}
