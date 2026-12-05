package com.campusbridge.core;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CorePackageBoundaryTest {
    private static final Set<String> MODULES = Set.of(
            "account", "community", "task", "credit", "review", "chat", "notification",
            "payment", "governance", "report", "moderation", "discovery", "dashboard", "file", "common");
    private static final Set<String> LAYERS = Set.of(
            "controller", "service", "mapper", "entity", "dto", "enums", "security", "event", "spi",
            "store", "session", "stream", "ws", "channel", "task");

    @Test
    void businessPackagesContainTheirLayersAndControllersUseServices() throws Exception {
        Path root = Path.of("src/main/java/com/campusbridge/core");
        assertThat(root).isDirectory();
        List<String> violations = new ArrayList<>();
        try (var paths = Files.walk(root)) {
            for (Path file : paths.filter(path -> path.toString().endsWith(".java")).toList()) {
                Path relative = root.relativize(file);
                String module = relative.getName(0).toString();
                if (!MODULES.contains(module)) {
                    violations.add(relative + " must belong to a business module");
                }
                if (!module.equals("common") && (relative.getNameCount() < 3
                        || !LAYERS.contains(relative.getName(1).toString()))) {
                    violations.add(relative + " must belong to a layer inside its module");
                }
                String layer = relative.getName(1).toString();
                for (String line : Files.readAllLines(file)) {
                    if (!line.startsWith("import com.campusbridge.core.")) {
                        continue;
                    }
                    if (layer.equals("controller")
                            && (line.contains(".mapper.") || line.contains(".service.impl."))) {
                        violations.add(relative + " must call services instead of persistence or implementations");
                    }
                    if (Set.of("mapper", "entity", "dto", "enums").contains(layer)
                            && (line.contains(".controller.") || line.contains(".service."))) {
                        violations.add(relative + " must not depend on upper layers");
                    }
                }
            }
        }
        assertThat(violations).isEmpty();
    }
}
