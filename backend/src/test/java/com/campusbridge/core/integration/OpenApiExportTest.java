package com.campusbridge.core.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.util.Yaml31;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "exportOpenApi", matches = "true")
class OpenApiExportTest {
    private static final Path CONTRACT = Path.of("../docs/openapi.yaml");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    void exportMatchesTheRunningContract() throws Exception {
        byte[] liveJson = load("/v3/api-docs");
        byte[] liveYaml = load("/v3/api-docs.yaml");
        assertEquals(json.readTree(liveJson), Yaml31.mapper().readTree(liveYaml));

        if (Boolean.getBoolean("updateOpenApi")) {
            Files.write(CONTRACT, liveYaml);
        }
        assertArrayEquals(Files.readAllBytes(CONTRACT), liveYaml,
                "Run OpenApiExportTest with -DupdateOpenApi=true to regenerate docs/openapi.yaml");
    }

    private byte[] load(String path) throws Exception {
        return mvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }
}
