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

    private static final Set<String> AGGREGATORS = Set.of("discovery", "dashboard");
    private static final Pattern CORE_REFERENCE = Pattern.compile(
            "com\\.campusbridge\\.core\\.(\\w+)\\.(\\w+)\\.(\\w+|\\*)");
    private static final Set<String> CROSS_MODULE_READS = Set.of("selectHotPosts",
            "selectRecommendedTasks", "selectPreferredPostCategories", "selectRecentPublishedPosts",
            "selectPreferredCategories", "selectPreferredRewardTypes", "selectPreferredCampuses");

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
            if (!AGGREGATORS.contains(owner)) {
                violations.add(path + " must use the owning module service for " + references.group(3));
                continue;
            }
            checkReadOnlyMapperCalls(path, source, references.group(3), violations);
        }
    }

    private void checkReadOnlyMapperCalls(Path path, String source, String mapper, List<String> violations) {
        var variables = Pattern.compile("\\b" + Pattern.quote(mapper) + "\\s+(\\w+)").matcher(source);
        while (variables.find()) {
            var calls = Pattern.compile("\\b" + variables.group(1) + "\\s*\\.\\s*(\\w+)\\s*\\(").matcher(source);
            while (calls.find()) {
                if (!CROSS_MODULE_READS.contains(calls.group(1))) {
                    violations.add(path + " must use the owning module service for " + calls.group());
                }
            }
        }
    }
}
