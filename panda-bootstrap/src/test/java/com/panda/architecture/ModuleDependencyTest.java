package com.panda.architecture;

import com.panda.log.job.LoginLogCleanJobHandler;
import com.panda.log.job.ApiLogCleanJobHandler;
import com.panda.job.service.job.SystemJobRunner;
import com.panda.job.service.job.SystemJobRegistrar;
import com.panda.job.service.job.JobLogCleanJobHandler;
import com.panda.job.service.impl.SystemJobServiceImpl;
import com.panda.job.service.impl.SystemJobLogServiceImpl;
import com.panda.job.service.SystemJobService;
import com.panda.job.service.SystemJobLogService;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.controller.SystemJobController;
import com.panda.file.storage.StorageProviderRegistry;
import com.panda.file.service.job.OssHealthCheckJobHandler;
import com.panda.file.service.impl.SystemOssConfigServiceImpl;
import com.panda.file.service.impl.ObjectStorageHealthServiceImpl;
import com.panda.file.service.impl.FileUploadServiceImpl;
import com.panda.file.service.impl.FileCenterServiceImpl;
import com.panda.file.service.impl.ActiveStorageServiceImpl;
import com.panda.file.service.SystemOssConfigService;
import com.panda.file.service.ObjectStorageHealthService;
import com.panda.file.service.FileUploadService;
import com.panda.file.service.FileCenterService;
import com.panda.file.service.ActiveStorageService;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.controller.SystemOssConfigController;
import com.panda.file.controller.FileUploadController;
import com.panda.file.controller.FileCenterController;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模块级依赖守卫：以 POM 中声明的 com.panda 内部依赖为准，防止分层被隐式绕过。
 *
 * 架构约定（详见 ARCHITECTURE.md）：
 * - panda-common 是纯类型/工具模块，不依赖任何内部模块；
 * - panda-infrastructure 只承载通用技术基座（Web、认证、缓存、持久化），不依赖业务模块或日志契约；
 * - 业务模块位于 panda-modules：panda-* -api 是模块间契约，-core 是实现；
 * - 可替换实现并入所属业务模块：file 存储与 db-scheduler 均已并入所属业务模块；
 * - panda-bootstrap 负责装配。
 */
class ModuleDependencyTest {

    private static final Path MODULES_ROOT = locateModulesRoot();

    private static Path locateModulesRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.exists(current.resolve("panda-common/pom.xml"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("无法定位 panda-boot 模块根目录（包含 panda-common/pom.xml 的目录）");
    }

    /**
     * 模块 -> POM 中声明的内部依赖（artifactId）。
     * 该表是"允许的依赖方向"的唯一事实来源，新增模块或依赖时必须先更新此处。
     */
    private static final Map<String, Set<String>> INTERNAL_DEPENDENCIES = new LinkedHashMap<>();

    static {
        INTERNAL_DEPENDENCIES.put("panda-common", Set.of());
        INTERNAL_DEPENDENCIES.put("panda-infrastructure", Set.of(
                "panda-common"
        ));
        INTERNAL_DEPENDENCIES.put("panda-modules/panda-job", Set.of(
                "panda-infrastructure",
                "panda-log-api"
        ));
        // 契约中的查询条件参数复用 panda-common 的纯值类型 AdvancedQuery，不引入具体实现
        INTERNAL_DEPENDENCIES.put("panda-modules/panda-log-api", Set.of(
                "panda-common"
        ));
        INTERNAL_DEPENDENCIES.put("panda-modules/panda-log-core", Set.of(
                "panda-infrastructure",
                "panda-job",
                "panda-log-api"
        ));
        INTERNAL_DEPENDENCIES.put("panda-modules/panda-file", Set.of(
                "panda-common",
                "panda-infrastructure",
                "panda-job",
                "panda-log-api"
        ));
        INTERNAL_DEPENDENCIES.put("panda-modules/panda-system-core", Set.of(
                "panda-infrastructure",
                "panda-job",
                "panda-log-api"
        ));
        INTERNAL_DEPENDENCIES.put("panda-bootstrap", Set.of(
                "panda-infrastructure",
                "panda-file",
                "panda-job",
                "panda-log-core",
                "panda-system-core"
        ));
    }

    private static final Pattern INTERNAL_DEPENDENCY_PATTERN = Pattern.compile(
            "<dependency>\\s*<groupId>com\\.panda</groupId>\\s*<artifactId>panda-([a-z0-9-]+)</artifactId>",
            Pattern.DOTALL);

    @Test
    void declaredInternalDependenciesMatchArchitecture() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, Set<String>> module : INTERNAL_DEPENDENCIES.entrySet()) {
            Path pom = MODULES_ROOT.resolve(module.getKey()).resolve("pom.xml");
            assertTrue(Files.exists(pom), "模块 POM 不存在: " + pom);
            Set<String> actual = internalDependenciesOf(pom);
            Set<String> expected = module.getValue();
            assertEquals(expected, actual,
                    () -> "模块 " + module.getKey() + " 的内部依赖与架构约定不一致，"
                            + "修改 POM 依赖后需同步更新 ModuleDependencyTest 与 ARCHITECTURE.md。");
        }
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
    }

    @Test
    void extractedCoreOwnersMustNotReappearInSystemCore() {
        Path systemCoreSources = MODULES_ROOT.resolve(
                "panda-modules/panda-system-core/src/main/java");
        List<String> violations = new ArrayList<>();
        for (String extractedPath : List.of(
                "com/panda/controller/system/FileCenterController.java",
                "com/panda/controller/system/FileUploadController.java",
                "com/panda/controller/system/SystemOssConfigController.java",
                "com/panda/controller/system/SystemJobController.java",
                "com/panda/service/system/ActiveStorageService.java",
                "com/panda/service/system/FileCenterService.java",
                "com/panda/service/system/FileUploadService.java",
                "com/panda/service/system/ObjectStorageHealthService.java",
                "com/panda/service/system/SystemJobLogService.java",
                "com/panda/service/system/SystemJobService.java",
                "com/panda/service/system/SystemOssConfigService.java",
                "com/panda/service/system/impl/ActiveStorageServiceImpl.java",
                "com/panda/service/system/impl/FileCenterServiceImpl.java",
                "com/panda/service/system/impl/FileUploadServiceImpl.java",
                "com/panda/service/system/impl/ObjectStorageHealthServiceImpl.java",
                "com/panda/service/system/impl/SystemJobLogServiceImpl.java",
                "com/panda/service/system/impl/SystemJobServiceImpl.java",
                "com/panda/service/system/impl/SystemOssConfigServiceImpl.java",
                "com/panda/service/system/job/JobLogCleanJobHandler.java",
                "com/panda/service/system/job/SystemJobRegistrar.java",
                "com/panda/service/system/job/SystemJobRunner.java",
                "com/panda/dal/entity/system/SystemJob.java",
                "com/panda/dal/entity/system/SystemJobLog.java",
                "com/panda/dal/entity/system/SystemOssConfig.java",
                "com/panda/service/system/job/OssHealthCheckJobHandler.java",
                "com/panda/service/system/storage/StorageProviderRegistry.java")) {
            if (Files.exists(systemCoreSources.resolve(extractedPath))) {
                violations.add("panda-system-core 中重新出现了已拆分文件: " + extractedPath);
            }
        }
        for (String relativeDirectory : List.of(
                "com/panda/dal/dto/system/file",
                "com/panda/dal/dto/system/filecenter",
                "com/panda/dal/dto/system/oss",
                "com/panda/dal/dto/system/job",
                "com/panda/dal/vo/system/file",
                "com/panda/dal/vo/system/filecenter",
                "com/panda/dal/vo/system/oss",
                "com/panda/dal/vo/system/job")) {
            Path directory = systemCoreSources.resolve(relativeDirectory);
            if (Files.exists(directory)) {
                try (Stream<Path> files = Files.walk(directory)) {
                    files.filter(path -> path.toString().endsWith(".java"))
                            .forEach(path -> violations.add(
                                    "panda-system-core 中重新出现了已拆分领域类型: "
                                            + systemCoreSources.relativize(path)));
                } catch (IOException e) {
                    throw new IllegalStateException("读取已拆分目录失败: " + directory, e);
                }
            }
        }
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
    }

    @Test
    void extractedModulesOwnTheirJavaNamespacesAndSourcePaths() throws IOException {
        Map<String, String> roots = Map.of(
                "panda-log-core", "com.panda",
                "panda-file", "com.panda");
        for (var module : roots.entrySet()) {
            Path sourceRoot = MODULES_ROOT.resolve("panda-modules/")
                    .resolve(module.getKey()).resolve("src/main/java");
            try (Stream<Path> sources = Files.walk(sourceRoot)) {
                List<Path> javaFiles = sources.filter(path -> path.toString().endsWith(".java")).toList();
                assertFalse(javaFiles.isEmpty(), module.getKey());
                for (Path source : javaFiles) {
                    String declaration = Files.readAllLines(source).stream()
                            .filter(line -> line.startsWith("package ")).findFirst().orElseThrow();
                    String packageName = declaration.substring(8, declaration.indexOf(';'));
                    assertTrue(packageName.equals(module.getValue())
                                    || packageName.startsWith(module.getValue() + "."),
                            () -> "拆分模块必须使用自己的包命名空间: " + source);
                    assertEquals(sourceRoot.resolve(packageName.replace('.', '/')).resolve(source.getFileName()),
                            source, "Java 包声明与文件路径必须一致");
                }
            }
        }
    }

    @Test
    void logCleanupHandlersMustLiveOnlyInLogCore() {
        Path jobCore = MODULES_ROOT.resolve("panda-modules/panda-job/src/main/java");
        Path logCore = MODULES_ROOT.resolve("panda-modules/panda-log-core/src/main/java");
        for (String handler : List.of("ApiLogCleanJobHandler.java", "LoginLogCleanJobHandler.java")) {
            Path oldOwner = jobCore.resolve("com/panda/job/handler/" + handler);
            Path newOwner = logCore.resolve("com/panda/log/job/" + handler);
            assertFalse(Files.exists(oldOwner), "清理任务处理器仍留在 job-core: " + oldOwner);
            assertTrue(Files.exists(newOwner), "清理任务处理器未归属 log-core: " + newOwner);
        }
    }

    /**
     * 纯模块允许的第三方纯工具库前缀（无容器/组件扫描副作用），按模块声明。
     */
    private static final Map<String, Set<String>> ALLOWED_LIBRARY_IMPORT_PREFIXES = Map.of();

    /**
     * 纯契约模块不得引入运行时框架。panda-common 已承载 com.panda.common.* 公共类型
     * （含 MyBatis/Spring/Jackson 绑定类型），其框架依赖以 optional 声明、不向契约模块
     * 传递，因此不参与导入白名单检查；panda-common「零内部依赖」仍由依赖矩阵断言保证。
     */
    @Test
    void apiContractsMustNotImportRuntimeFrameworks() throws IOException {
        Set<String> pureModules = Set.of(
                "panda-modules/panda-log-api"
        );
        List<String> violations = new ArrayList<>();
        for (String module : pureModules) {
            Path sourceRoot = MODULES_ROOT.resolve(module).resolve("src/main/java");
            if (!Files.exists(sourceRoot)) {
                continue;
            }
            try (Stream<Path> paths = Files.walk(sourceRoot)) {
                paths.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                    List<String> imports;
                    try {
                        imports = Files.readAllLines(path).stream()
                                .filter(line -> line.startsWith("import "))
                                .toList();
                    } catch (IOException e) {
                        throw new IllegalStateException("读取文件失败: " + path, e);
                    }
                    // 契约模块内部允许互相引用自身命名空间；禁止 Spring / MyBatis / 第三方运行时框架
                    for (String importLine : imports) {
                        if (importLine.startsWith("import java.")
                                || importLine.startsWith("import jakarta.annotation.")
                                || importLine.startsWith("import jakarta.validation.")
                                || importLine.startsWith("import lombok.")
                                || importLine.startsWith("import com.panda.common.")
                                || importLine.startsWith("import com.panda.api.")
                                || importLine.startsWith("import com.panda.log.api.")
                                || importLine.startsWith("import com.panda.service.")) {
                            continue;
                        }
                        if (ALLOWED_LIBRARY_IMPORT_PREFIXES
                                .getOrDefault(module, Set.of())
                                .stream()
                                .anyMatch(importLine::startsWith)) {
                            continue;
                        }
                        violations.add(module + " 中的 " + MODULES_ROOT.relativize(path)
                                + " 引入了运行时框架: " + importLine);
                    }
                });
            }
        }
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
    }

    private Set<String> internalDependenciesOf(Path pom) throws IOException {
        String content = Files.readString(pom);
        Matcher matcher = INTERNAL_DEPENDENCY_PATTERN.matcher(content);
        Set<String> dependencies = new LinkedHashSet<>();
        while (matcher.find()) {
            String artifactId = "panda-" + matcher.group(1);
            if (artifactId.equals(pom.getParent().getFileName().toString())) {
                continue;
            }
            dependencies.add(artifactId);
        }
        return dependencies;
    }
}
