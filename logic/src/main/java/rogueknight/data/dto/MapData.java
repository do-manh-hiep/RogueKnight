package rogueknight.data.dto;

import java.util.List;

/** JSON map definition; coordinate and piece rows belong to this document schema. */
public record MapData(Integer width, Integer height, List<PositionData> rocks, List<PieceData> pieces) {
    public record PositionData(Integer column, Integer row) { }
    public record PieceData(String id, String type, Integer column, Integer row, Integer spawnOrder) { }
}
