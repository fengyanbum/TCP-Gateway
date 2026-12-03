package repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;

/**
 * ResultSet 列值读取辅助（无反射）。
 * <p>
 * 所有时间列统一为毫秒时间戳（SQLite INTEGER / DM8 BIGINT），由 DAO 显式写入。
 * 日期字符串解析分支仅用于兼容历史库中遗留的 TEXT/TIMESTAMP 值。
 */
public final class JdbcValues {

    private static final String[] DATE_PATTERNS = {
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
    };

    private JdbcValues() {
    }

    public static long readLong(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return toLong(value);
    }

    public static Long readNullableLong(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value == null) return null;
        return toLong(value);
    }

    public static int readInt(ResultSet rs, String column) throws SQLException {
        return (int) readLong(rs, column);
    }

    public static boolean readBoolean(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value instanceof Boolean) return (Boolean) value;
        return toLong(value) != 0;
    }

    public static String readString(ResultSet rs, String column) throws SQLException {
        return rs.getString(column);
    }

    private static long toLong(Object value) {
        if (value == null) return 0;
        if (value instanceof Number) return ((Number) value).longValue();
        if (value instanceof Date) return ((Date) value).getTime();
        if (value instanceof Timestamp) return ((Timestamp) value).getTime();
        String text = value.toString().trim();
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            // 继续按日期时间解析
        }
        for (String pattern : DATE_PATTERNS) {
            try {
                return new SimpleDateFormat(pattern).parse(text).getTime();
            } catch (ParseException ignored) {
                // 尝试下一个格式
            }
        }
        return 0;
    }
}
