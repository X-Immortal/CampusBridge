package com.campusbridge.task;

import com.campusbridge.config.UuidTypeHandler;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.enums.TaskSort;
import com.campusbridge.task.mapper.TaskMapper;
import java.util.Map;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class TaskMapperTest {
    @ParameterizedTest
    @EnumSource(TaskSort.class)
    void mapperUsesEachTypedSort(TaskSort sort) {
        var configuration = new Configuration();
        configuration.getTypeHandlerRegistry().register(UuidTypeHandler.class);
        configuration.addMapper(TaskMapper.class);
        var statement = configuration.getMappedStatement(
                "com.campusbridge.task.mapper.TaskMapper.selectRecruiting");
        var query = new TaskQuery();
        query.setSortBy(sort);
        String sql = statement.getBoundSql(Map.of("query", query)).getSql().replaceAll("\\s+", " ");
        String expected = switch (sort) {
            case OLDEST -> "ORDER BY t.created_at, t.id";
            case NEWEST, CREATED_AT_DESC -> "ORDER BY t.created_at DESC";
            case DEADLINE_ASC -> "ORDER BY t.deadline ASC";
            case DEADLINE_DESC -> "ORDER BY t.deadline DESC";
        };
        assertThat(sql).contains(expected);
    }
}
