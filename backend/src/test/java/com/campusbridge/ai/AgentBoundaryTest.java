package com.campusbridge.ai;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 守护 1.0 业务底座与 2.0 Agent 层之间的包依赖边界，防止重构期间产生未授权的耦合回流。
 */
class AgentBoundaryTest {

    private static final Set<String> AGENT_PACKAGES = Set.of(
            "agent", "domain", "events", "gateway", "memory", "ontology", "policy", "schema", "tool"
    );

    private static final Set<String> AGENT_CONTROLLER_FILES = Set.of(
            "controller/AssistantController.java",
            "controller/StreamController.java",
            "controller/AssistantExceptionHandler.java"
    );

    private static final Set<String> ALLOWED_AGENT_TO_CORE_ADAPTERS = Set.of(
            "agent/CurrentUserAgentIdentityAdapter.java"
    );

    private static final List<String> CORE_PACKAGE_PREFIXES = List.of(
            "com.campusbridge.service.",
            "com.campusbridge.mapper.",
            "com.campusbridge.entity.",
            "com.campusbridge.enums.",
            "com.campusbridge.security.",
            "com.campusbridge.dto.",
            "com.campusbridge.common.",
            "com.campusbridge.filter.",
            "com.campusbridge.utils."
    );

    @Test
    void enforcesStrictPackageBoundaryBetweenCoreAndAgent() throws IOException {
        Path sourceRoot = resolveSourceRoot();
        List<String> violations = new ArrayList<>();

        try (Stream<Path> walk = Files.walk(sourceRoot)) {
            List<Path> javaFiles = walk.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
            for (Path file : javaFiles) {
                String relative = sourceRoot.relativize(file).toString().replace('\\', '/');
                List<String> imports = readImports(file);
                if (isAgentSource(relative)) {
                    if (!ALLOWED_AGENT_TO_CORE_ADAPTERS.contains(relative)) {
                        checkAgentImports(relative, imports, violations);
                    }
                } else {
                    checkCoreImports(relative, imports, violations);
                }
            }
        }

        assertThat(violations).isEmpty();
    }

    private static Path resolveSourceRoot() {
        Path direct = Path.of("src/main/java/com/campusbridge");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path nested = Path.of("backend/src/main/java/com/campusbridge");
        if (Files.isDirectory(nested)) {
            return nested;
        }
        throw new IllegalStateException("Cannot locate main source root com/campusbridge");
    }

    private static boolean isAgentSource(String relativePath) {
        if (AGENT_CONTROLLER_FILES.contains(relativePath)) {
            return true;
        }
        int slash = relativePath.indexOf('/');
        if (slash < 0) {
            return false;
        }
        return AGENT_PACKAGES.contains(relativePath.substring(0, slash));
    }

    private static List<String> readImports(Path file) throws IOException {
        List<String> imports = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("import ") && trimmed.endsWith(";")) {
                String target = trimmed.substring("import ".length(), trimmed.length() - 1).trim();
                if (target.startsWith("static ")) {
                    target = target.substring("static ".length()).trim();
                }
                imports.add(target);
            }
        }
        return imports;
    }

    private static void checkAgentImports(
            String relative, List<String> imports, List<String> violations) {
        for (String target : imports) {
            for (String corePrefix : CORE_PACKAGE_PREFIXES) {
                if (target.startsWith(corePrefix)) {
                    violations.add(relative + " must not import core type " + target);
                }
            }
            if (target.startsWith("com.campusbridge.config.")
                    && !"com.campusbridge.config.AiProperties".equals(target)) {
                violations.add(relative + " must not import core config " + target);
            }
        }
    }

    private static void checkCoreImports(
            String relative, List<String> imports, List<String> violations) {
        for (String target : imports) {
            for (String agentPkg : AGENT_PACKAGES) {
                if (target.startsWith("com.campusbridge." + agentPkg + ".")) {
                    violations.add(relative + " (1.0) must not import 2.0 type " + target);
                }
            }
        }
    }
}
