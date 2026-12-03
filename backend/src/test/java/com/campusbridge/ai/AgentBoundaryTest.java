package com.campusbridge.ai;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 守护 1.0 业务底座与 2.0 Agent 层之间的包依赖边界，防止重构期间产生未授权的耦合回流。
 */
class AgentBoundaryTest {

    @Test
    void enforcesStrictPackageBoundaryBetweenCoreAndAgent() throws IOException {
        Path sourceRoot = resolveSourceRoot();
        assertThat(sourceRoot.resolve("core")).isDirectory();
        assertThat(sourceRoot.resolve("ai")).isDirectory();
        List<String> violations = new ArrayList<>();

        try (Stream<Path> walk = Files.walk(sourceRoot)) {
            List<Path> javaFiles = walk.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
            for (Path file : javaFiles) {
                String relative = sourceRoot.relativize(file).toString().replace('\\', '/');
                List<String> imports = readImports(file);
                if (relative.startsWith("ai/")) {
                    checkAgentImports(relative, imports, violations);
                } else if (relative.startsWith("core/")) {
                    checkCoreImports(relative, imports, violations);
                } else if (!relative.startsWith("config/") && !relative.startsWith("filter/")
                        && !relative.equals("CampusBridgeApplication.java")) {
                    violations.add(relative + " must belong to core, ai or application infrastructure");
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
            boolean identityAdapter = relative.equals("ai/agent/CurrentUserAgentIdentityAdapter.java")
                    && target.equals("com.campusbridge.core.account.security.UserPrincipal");
            if (target.startsWith("com.campusbridge.core.") && !identityAdapter) {
                violations.add(relative + " must not import core type " + target);
            }
            if (target.startsWith("com.campusbridge.config.")
                    || target.startsWith("com.campusbridge.filter.")) {
                violations.add(relative + " must not import application infrastructure " + target);
            }
        }
    }

    private static void checkCoreImports(
            String relative, List<String> imports, List<String> violations) {
        for (String target : imports) {
            if (target.startsWith("com.campusbridge.ai.")) {
                violations.add(relative + " (1.0) must not import 2.0 type " + target);
            }
        }
    }
}
