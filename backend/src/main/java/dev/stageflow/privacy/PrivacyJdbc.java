package dev.stageflow.privacy;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;

/** Small helper: rows as maps, with DATETIME columns rendered as ISO-8601 UTC strings (all StageFlow timestamps are UTC). */
final class PrivacyJdbc {

    private PrivacyJdbc() { }

    private static final ColumnMapRowMapper UTC_MAPPER = new ColumnMapRowMapper() {
        @Override
        protected Object getColumnValue(ResultSet rs, int index) throws SQLException {
            Object v = rs.getObject(index);
            if (v instanceof LocalDate d) return d.toString();
            if (v instanceof java.sql.Date d) return d.toLocalDate().toString();
            if (v instanceof LocalDateTime ldt) return ldt.toInstant(ZoneOffset.UTC).toString();
            if (v instanceof Timestamp ts) return ts.toLocalDateTime().toInstant(ZoneOffset.UTC).toString();
            return v;
        }
    };

    static List<Map<String, Object>> rows(JdbcTemplate jdbc, String sql, Object... args) {
        return jdbc.query(sql, UTC_MAPPER, args);
    }
}
