package com.campusbridge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Service;

import static org.assertj.core.api.Assertions.assertThat;

class PackageBoundaryTest {
    private static final Path JAVA_ROOT = Path.of("src/main/java/com/campusbridge");
    private static final Path RESOURCE_ROOT = Path.of("src/main/resources/com/campusbridge");

    private static final Set<String> MODULES = Set.of(
            "account", "community", "task", "review", "chat", "notification",
            "payment", "governance", "discovery", "dashboard", "file", "common");
    private static final Set<String> LAYERS = Set.of(
            "controller", "service", "mapper", "entity", "dto", "enums", "security", "event", "spi",
            "store", "session", "stream", "ws", "channel", "task", "validation", "support");

    private static final Set<String> COMMON_PACKAGES = Set.of(
            "web", "error", "page", "store", "contentcheck", "enums", "event", "spi");

    private static final Pattern CONFIGURATION = Pattern.compile(
            "(?m)^\\s*@(?:org\\.springframework\\.context\\.annotation\\.)?Configuration(?:\\s|\\()");
    private static final Pattern SERVICE_STORAGE_TYPES = Pattern.compile(
            "\\b(?:Wrappers|LambdaQueryWrapper|LambdaUpdateWrapper|StringRedisTemplate)\\b");

    private static final Pattern LAYER_REFERENCE = Pattern.compile(
            "com\\.campusbridge\\.(\\w+)\\.(\\w+)\\.(\\w+|\\*)");

    private static final Pattern MODULE_REFERENCE = Pattern.compile("com\\.campusbridge\\.(\\w+)\\b");
    private static final List<Set<String>> DEPENDENCY_LEVELS = List.of(
            Set.of("common"), Set.of("file"), Set.of("account"),
            Set.of("payment", "chat", "community", "notification", "governance"),
            Set.of("task"), Set.of("review"), Set.of("discovery", "dashboard"));

    @Test
    void servicesImplementPublicContracts() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Service.class));
        var services = scanner.findCandidateComponents("com.campusbridge");
        assertThat(services).isNotEmpty();
        for (var service : services) {
            var type = Class.forName(service.getBeanClassName(), false, getClass().getClassLoader());
            assertThat(type.getPackageName()).endsWith(".service.impl");
            assertThat(type.getInterfaces()).as(type.getName()).anyMatch(contract ->
                    (contract.getPackageName() + ".impl").equals(type.getPackageName()));
        }
    }

    @Test
    void topLevelPackagesAreRegistered() throws Exception {
        try (var paths = Files.list(JAVA_ROOT)) {
            assertThat(paths.toList()).allSatisfy(path -> {
                String name = path.getFileName().toString();
                if (Files.isDirectory(path)) {
                    if (!name.equals("config")) {
                        assertThat(name).isIn(MODULES);
                    }
                } else {
                    assertThat(name).isEqualTo("CampusBridgeApplication.java");
                }
            });
        }
        try (var paths = Files.list(RESOURCE_ROOT)) {
            assertThat(paths.toList()).allSatisfy(path -> {
                assertThat(path).isDirectory();
                assertThat(path.getFileName().toString()).isIn(MODULES);
            });
        }
    }

    @Test
    void modulesFormAStrictlyLayeredAcyclicGraph() throws Exception {
        var dependencies = new TreeMap<String, Set<String>>();
        MODULES.forEach(module -> dependencies.put(module, new TreeSet<>()));
        for (Path root : List.of(JAVA_ROOT, RESOURCE_ROOT)) {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.filter(Files::isRegularFile).toList()) {
                    String owner = root.relativize(path).getName(0).toString();
                    var references = MODULE_REFERENCE.matcher(Files.readString(path));
                    while (references.find()) {
                        String target = references.group(1);
                        if (MODULES.contains(owner) && MODULES.contains(target) && !owner.equals(target)) {
                            dependencies.get(owner).add(target);
                        }
                    }
                }
            }
        }

        var violations = new ArrayList<String>();
        var visited = new HashSet<String>();
        var active = new LinkedHashSet<String>();
        dependencies.keySet().forEach(module -> checkCycles(module, dependencies, visited, active, violations));

        assertThat(dependencies.get("account")).doesNotContain("task", "review");
        assertThat(dependencies.get("task")).doesNotContain("review");
        var levels = new TreeMap<String, Integer>();
        for (int level = 0; level < DEPENDENCY_LEVELS.size(); level++) {
            for (String module : DEPENDENCY_LEVELS.get(level)) {
                levels.put(module, level);
            }
        }
        assertThat(levels.keySet()).isEqualTo(MODULES);
        dependencies.forEach((owner, targets) -> targets.forEach(target -> {
            if (levels.get(owner) <= levels.get(target)) {
                violations.add(owner + " must depend only on a lower layer: " + target);
            }
        }));
        assertThat(violations).isEmpty();
    }

    private void checkCycles(String module, Map<String, Set<String>> graph, Set<String> visited,
                             Set<String> active, List<String> violations) {
        if (active.contains(module)) {
            violations.add("Module dependency cycle: " + String.join(" -> ", active) + " -> " + module);
            return;
        }
        if (!visited.add(module)) {
            return;
        }
        active.add(module);
        for (String dependency : graph.get(module)) {
            checkCycles(dependency, graph, visited, active, violations);
        }
        active.remove(module);
    }

    @Test
    void businessPackagesContainTheirLayersAndControllersUseServices() throws Exception {
        List<String> violations = new ArrayList<>();
        try (var paths = Files.walk(JAVA_ROOT)) {
            for (Path file : paths.filter(path -> path.toString().endsWith(".java")).toList()) {
                Path relative = JAVA_ROOT.relativize(file);
                String module = relative.getName(0).toString();
                String source = Files.readString(file);
                checkModuleReferences(relative, module, source, violations);
                if (!MODULES.contains(module)) {
                    continue;
                }
                String layer = relative.getNameCount() > 2 ? relative.getName(1).toString() : "";
                Set<String> allowedPackages = module.equals("common") ? COMMON_PACKAGES : LAYERS;
                if (!allowedPackages.contains(layer)) {
                    violations.add(relative + " must belong to one of " + new TreeSet<>(allowedPackages));
                }
                checkStorageBoundaries(relative, layer, source, violations);
                for (String line : source.lines().toList()) {
                    if (!line.startsWith("import com.campusbridge.")) {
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
        try (var paths = Files.walk(RESOURCE_ROOT)) {
            for (Path file : paths.filter(path -> path.toString().endsWith(".xml")).toList()) {
                Path relative = RESOURCE_ROOT.relativize(file);
                String module = relative.getName(0).toString();
                if (MODULES.contains(module)) {
                    checkModuleReferences(relative, module, Files.readString(file), violations);
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    private void checkModuleReferences(Path path, String owner, String source, List<String> violations) {
        var references = LAYER_REFERENCE.matcher(source);
        while (references.find()) {
            String module = references.group(1);
            if (owner.equals(module) || !MODULES.contains(module)) {
                continue;
            }
            if (owner.equals("common")) {
                violations.add(path + " must not depend on business module " + module);
            }
            String layer = references.group(2);
            if (layer.equals("mapper") || (layer.equals("service") && references.group(3).equals("impl"))) {
                violations.add(path + " must use the owning module service for " + module);
            }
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
