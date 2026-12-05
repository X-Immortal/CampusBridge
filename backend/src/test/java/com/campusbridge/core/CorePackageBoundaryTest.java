package com.campusbridge.core;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class CorePackageBoundaryTest {
    private static final Set<String> MODULES = Set.of(
            "account", "community", "task", "credit", "review", "chat", "notification",
            "payment", "governance", "discovery", "dashboard", "file", "common");
    private static final Set<String> LAYERS = Set.of(
            "controller", "service", "mapper", "entity", "dto", "enums", "security", "event", "spi",
            "store", "session", "stream", "ws", "channel", "task", "validation", "support");

    private static final Pattern CONFIGURATION = Pattern.compile(
            "(?m)^\\s*@(?:org\\.springframework\\.context\\.annotation\\.)?Configuration(?:\\s|\\()");
    private static final Pattern SERVICE_STORAGE_TYPES = Pattern.compile(
            "\\b(?:Wrappers|LambdaQueryWrapper|LambdaUpdateWrapper|StringRedisTemplate)\\b");

    private static final Pattern CORE_REFERENCE = Pattern.compile(
            "com\\.campusbridge\\.core\\.(\\w+)\\.(\\w+)\\.(\\w+|\\*)");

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
                String source = Files.readString(file);
                checkModuleReferences(relative, module, source, violations);
                checkStorageBoundaries(relative, layer, source, violations);
                for (String line : source.lines().toList()) {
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

    private void checkModuleReferences(Path path, String owner, String source, List<String> violations) {
        var references = CORE_REFERENCE.matcher(source);
        while (references.find()) {
            String module = references.group(1);
            if (owner.equals(module) || !MODULES.contains(module)) {
                continue;
            }
            if (owner.equals("common")) {
                violations.add(path + " must not depend on business module " + module);
            }
            if (!references.group(2).equals("mapper")) {
                continue;
            }
            violations.add(path + " must use the owning module service for " + references.group(3));
        }
    }

    private void checkStorageBoundaries(Path path, String layer, String source, List<String> violations) {
        if (CONFIGURATION.matcher(source).find()) {
            violations.add(path + " must declare application configuration in the config package");
        }
        if (layer.equals("mapper") && source.contains("<script>")) {
            violations.add(path + " must declare dynamic SQL in Mapper XML");
        }
        if (layer.equals("service") && SERVICE_STORAGE_TYPES.matcher(source).find()) {
            violations.add(path + " must use Mapper or Store methods for storage operations");
        }
    }
}
