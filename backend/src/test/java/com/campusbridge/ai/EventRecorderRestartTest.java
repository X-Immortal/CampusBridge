package com.campusbridge.ai;

import com.campusbridge.ai.events.AiEvent;
import com.campusbridge.ai.events.AiSchemaInitializer;
import com.campusbridge.ai.events.EventRecorder;
import com.campusbridge.ai.events.VersionInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证审计事件落盘在进程重启（新实例 seq 重新从 1 开始）时不会触发主键冲突，且持久化失败可观测。
 */
class EventRecorderRestartTest {

    @Test
    void restartingRecorderPersistsEventsWithoutPrimaryKeyConflict() {
        JdbcTemplate jdbcTemplate = newH2JdbcTemplate("ai_event_restart");
        new AiSchemaInitializer(jdbcTemplate).init();

        VersionInfo versionInfo = new VersionInfo(AiFixture.properties("rule"), AiFixture.ontology());
        ObjectMapper objectMapper = new ObjectMapper();

        EventRecorder firstRecorder = new EventRecorder(jdbcTemplate, objectMapper, versionInfo);
        AiEvent firstOne = firstRecorder.record("session.started", "tr-restart-1", "s-1", Map.of("step", 1));
        AiEvent firstTwo = firstRecorder.record("task.created", "tr-restart-1", "s-1", Map.of("step", 2));

        EventRecorder secondRecorder = new EventRecorder(jdbcTemplate, objectMapper, versionInfo);
        AiEvent secondOne = secondRecorder.record("session.started", "tr-restart-2", "s-2", Map.of("step", 1));
        AiEvent secondTwo = secondRecorder.record("task.created", "tr-restart-2", "s-2", Map.of("step", 2));

        assertThat(firstOne.seq()).isEqualTo(1L);
        assertThat(firstTwo.seq()).isEqualTo(2L);
        assertThat(secondOne.seq()).isEqualTo(1L);
        assertThat(secondTwo.seq()).isEqualTo(2L);

        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM ai_event ORDER BY id", Long.class);
        List<Long> seqs = jdbcTemplate.queryForList("SELECT seq FROM ai_event ORDER BY id", Long.class);

        assertThat(ids).hasSize(4).doesNotHaveDuplicates();
        assertThat(seqs).containsExactly(1L, 2L, 1L, 2L);
        assertThat(firstRecorder.persistFailureCount()).isZero();
        assertThat(secondRecorder.persistFailureCount()).isZero();
    }

    @Test
    void persistFailureCountIncrementsWhenTableIsMissing() {
        JdbcTemplate brokenJdbcTemplate = newH2JdbcTemplate("ai_event_missing_table");
        VersionInfo versionInfo = new VersionInfo(AiFixture.properties("rule"), AiFixture.ontology());
        EventRecorder recorder = new EventRecorder(brokenJdbcTemplate, new ObjectMapper(), versionInfo);

        recorder.record("session.started", "tr-fail-1", "s-fail", Map.of("step", 1));
        assertThat(recorder.persistFailureCount()).isEqualTo(1L);

        recorder.record("task.created", "tr-fail-2", "s-fail", Map.of("step", 2));
        assertThat(recorder.persistFailureCount()).isEqualTo(2L);
        assertThat(recorder.recent(10)).hasSize(2);
    }

    private JdbcTemplate newH2JdbcTemplate(String prefix) {
        String dbName = prefix + "_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:h2:mem:" + dbName + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource dataSource = new DriverManagerDataSource(url, "sa", "");
        dataSource.setDriverClassName("org.h2.Driver");
        return new JdbcTemplate(dataSource);
    }
}
