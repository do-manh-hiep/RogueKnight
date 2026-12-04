package rogueknight.data;

import java.io.IOException;
import java.io.InputStream;
import rogueknight.data.dto.BalanceData;

public final class BalanceLoader {
    private final Validator validator = new Validator();

    public BalanceData load() throws IOException {
        InputStream input = BalanceLoader.class.getResourceAsStream("/data/balance.json");
        if (input == null) throw new IOException("Không tìm thấy resource: /data/balance.json");
        return load(input, "/data/balance.json");
    }

    BalanceData load(InputStream input, String resourceName) throws IOException {
        return readJson(input, resourceName, BalanceData.class, validator::validate);
    }
    static final class Validator {
        private static final java.util.List<String> REQUIRED_TYPES = java.util.List.of("KNIGHT", "PAWN", "ROOK", "BISHOP", "KING", "QUEEN");
        void validate(BalanceData balance) {
            if (balance == null || balance.pieces() == null) throw new IllegalArgumentException("balance.json phải có bảng pieces.");
            if (balance.difficulties() == null) throw new IllegalArgumentException("balance.json phải có bảng difficulties.");
            for (String difficulty : java.util.List.of("EASY", "NORMAL", "HARD")) {
                BalanceData.DifficultyData profile = balance.difficulties().get(difficulty);
                if (profile == null) throw new IllegalArgumentException("Thiếu cấu hình độ khó " + difficulty + ".");
                requirePositive(profile.knightHp(), difficulty + ".knightHp");
                if (profile.enemyCycleModifier() == null || profile.enemyCycleModifier() > 0) {
                    throw new IllegalArgumentException(difficulty + ".enemyCycleModifier phải <= 0.");
                }
            }
            for (String type : REQUIRED_TYPES) {
                rogueknight.data.dto.BalanceData.PieceStatsData stats = balance.pieces().get(type);
                if (stats == null) throw new IllegalArgumentException("Thiếu thông số " + type + ".");
                requirePositive(stats.hp(), type + ".hp");
                if ("KNIGHT".equals(type)) {
                    requireNonNegative(stats.swordDamage(), type + ".swordDamage");
                    requireNonNegative(stats.captureDamage(), type + ".captureDamage");
                } else {
                    requirePositive(stats.cycle(), type + ".cycle");
                    requireNonNegative(stats.damage(), type + ".damage");
                }
            }
        }
        private void requirePositive(Integer value, String field) {
            if (value == null || value <= 0) throw new IllegalArgumentException(field + " phải lớn hơn 0, nhận được: " + value + ".");
        }
        private void requireNonNegative(Integer value, String field) {
            if (value == null || value < 0) throw new IllegalArgumentException(field + " phải có giá trị >= 0, nhận được: " + value + ".");
        }
    }

    static <T> T readJson(InputStream input, String resourceName, Class<T> type, java.util.function.Consumer<T> validate)
            throws IOException {
        try (java.io.Reader reader = new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8)) {
            T value;
            try { value = new com.google.gson.Gson().fromJson(reader, type); }
            catch (com.google.gson.JsonParseException exception) {
                throw new IOException("JSON " + resourceName + " không hợp lệ", exception);
            }
            try { validate.accept(value); }
            catch (IllegalArgumentException exception) {
                throw new IOException("Dữ liệu " + resourceName + " không hợp lệ: " + exception.getMessage(), exception);
            }
            return value;
        }
    }
}
