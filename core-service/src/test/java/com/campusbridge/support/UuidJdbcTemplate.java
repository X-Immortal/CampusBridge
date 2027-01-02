package com.campusbridge.support;

import com.github.f4b6a3.uuid.UuidCreator;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;

final class UuidJdbcTemplate extends JdbcTemplate {
    UuidJdbcTemplate(DataSource dataSource) {
        super(dataSource);
    }

    private static Object[] encode(Object[] values) {
        return Arrays.stream(values).map(value -> value instanceof UUID id ? UuidCreator.toBytes(id) : value)
                .toArray();
    }

    @Override
    protected PreparedStatementSetter newArgPreparedStatementSetter(Object[] args) {
        return super.newArgPreparedStatementSetter(args == null ? null : encode(args));
    }

    @Override
    public int[] batchUpdate(String sql, List<Object[]> rows) {
        return super.batchUpdate(sql, rows.stream().map(UuidJdbcTemplate::encode).toList());
    }

    @Override
    protected <T> RowMapper<T> getSingleColumnRowMapper(Class<T> type) {
        if (type == UUID.class) {
            return (rs, row) -> {
                byte[] bytes = rs.getBytes(1);
                return bytes == null ? null : type.cast(UuidCreator.fromBytes(bytes));
            };
        }
        return super.getSingleColumnRowMapper(type);
    }
}
