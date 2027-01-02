package com.campusbridge.config;

import com.github.f4b6a3.uuid.UuidCreator;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.springframework.stereotype.Component;

@Component
public final class UuidTypeHandler extends BaseTypeHandler<UUID> {
    @Override
    public void setNonNullParameter(PreparedStatement statement, int index, UUID value, JdbcType jdbcType)
            throws SQLException {
        statement.setBytes(index, UuidCreator.toBytes(value));
    }

    @Override
    public UUID getNullableResult(ResultSet result, String column) throws SQLException {
        return decode(result.getBytes(column));
    }

    @Override
    public UUID getNullableResult(ResultSet result, int index) throws SQLException {
        return decode(result.getBytes(index));
    }

    @Override
    public UUID getNullableResult(CallableStatement statement, int index) throws SQLException {
        return decode(statement.getBytes(index));
    }

    private UUID decode(byte[] bytes) {
        return bytes == null ? null : UuidCreator.fromBytes(bytes);
    }
}
