package io.github.hanbernate.guild.server.architecture;

import io.github.hanbernate.guild.server.domain.port.out.CommissionQueryRepository;
import io.github.hanbernate.guild.server.domain.port.out.NodeRepository;
import io.github.hanbernate.guild.server.domain.port.out.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces the Reactor split for the query slice:
 * service = pure, non-Mono; repository = IO, Mono in/out; orchestrator = order
 * plus the interface-BOM → upstream-BOM transform, with no block, no flatMap
 * and no response mapping; response projection belongs to the HTTP adapter.
 */
class ReactorGuidelinesGuardTest {

    private static final Path ROOT = Path.of("src/main/java/io/github/hanbernate/guild/server");

    @Test
    void serviceHasNoIoNoMonoNoMapping() throws IOException {
        String service = read("application/service/CommissionQueryService.java");

        assertFalse(service.contains(".flatMap("), service);
        assertFalse(service.contains(".block("), service);
        assertFalse(service.contains("JdbcTemplate"), service);
        assertFalse(service.contains("JsonBomMapper"), service);
        assertFalse(service.contains("Mono<"), service);
    }

    @Test
    void discoveryAndReportServicesStayPure() throws IOException {
        for (String service : new String[]{
                "application/service/NodeDiscoveryService.java",
                "application/service/NodeReportService.java"}) {
            String source = read(service);

            assertFalse(source.contains("Mono<"), service);
            assertFalse(source.contains("Flux<"), service);
            assertFalse(source.contains("JdbcTemplate"), service);
            assertFalse(source.contains("JsonBomMapper"), service);
            assertFalse(source.contains("WebClient"), service);
        }
    }

    @Test
    void repositoryTakesAndReturnsMono() throws IOException {
        String port = read("domain/port/out/CommissionQueryRepository.java");

        assertTrue(port.contains("Mono<String> originNodeId"), port);
        assertTrue(port.contains("Mono<List<String>> commissionIds"), port);
        assertTrue(port.contains("Mono<Bom> bom"), port);
        assertTrue(port.contains("Mono<List<CommissionProjection>>"), port);
    }

    @Test
    void jdbcRepositoryUsesMapNotFlatMap() throws IOException {
        String repository = read("adapter/out/persistence/JdbcCommissionQueryRepository.java");

        assertFalse(repository.contains(".flatMap("), repository);
        assertTrue(repository.contains(".map("), repository);
    }

    @Test
    void orchestratorDoesNotBlockMapOrAvoidTheBomTransform() throws IOException {
        String orchestrator = read("application/orchestrator/CommissionQueryOrchestrator.java");

        assertFalse(orchestrator.contains(".block("), orchestrator);
        assertFalse(orchestrator.contains(".flatMap("), orchestrator);
        // Response projection moved to the HTTP adapter; the orchestrator only
        // transforms the interface BOM into the upstream selection.
        assertFalse(orchestrator.contains("jsonBomMapper.map"), orchestrator);
        assertTrue(orchestrator.contains("bomAdapter.transformBom"), orchestrator);
    }

    @Test
    void controllerProjectsQueryResultsWithJsonBom() throws IOException {
        String controller = read("adapter/in/web/GuildControlController.java");

        assertTrue(controller.contains("jsonBomMapper.map"), controller);
        assertFalse(controller.contains(".block("), controller);
    }

    @Test
    void everyRepositoryPortMethodIsMonoInAndOut() {
        Set<Class<?>> ports = portInterfaces();

        // The guard must actually discover the known ports, otherwise it
        // would pass vacuously.
        assertTrue(ports.contains(NodeRepository.class), "discovered: " + ports);
        assertTrue(ports.contains(WorkspaceRepository.class), "discovered: " + ports);
        assertTrue(ports.contains(CommissionQueryRepository.class), "discovered: " + ports);

        for (Class<?> port : ports) {
            for (Method method : port.getDeclaredMethods()) {
                assertEquals(Mono.class, method.getReturnType(),
                        port.getSimpleName() + "#" + method.getName()
                                + " must return Mono: repository ports are reactive boundaries");
                for (Parameter parameter : method.getParameters()) {
                    assertEquals(Mono.class, parameter.getType(),
                            port.getSimpleName() + "#" + method.getName()
                                    + " parameter " + parameter.getName()
                                    + " must be Mono: repository ports are reactive boundaries");
                }
            }
        }
    }

    /** Every interface under {@code domain/port/out}, discovered from the classpath. */
    private static Set<Class<?>> portInterfaces() {
        String packageName = "io.github.hanbernate.guild.server.domain.port.out";
        String packagePath = packageName.replace('.', '/');
        Set<Class<?>> ports = new HashSet<>();
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:" + packagePath + "/*.class");
            assertTrue(resources.length > 0, "no port classes found on the classpath");
            for (Resource resource : resources) {
                String fileName = resource.getFilename();
                if (fileName == null || !fileName.endsWith(".class")) {
                    continue;
                }
                String className = packageName + "."
                        + fileName.substring(0, fileName.length() - ".class".length());
                Class<?> candidate = Class.forName(className, false,
                        ReactorGuidelinesGuardTest.class.getClassLoader());
                if (candidate.isInterface()) {
                    ports.add(candidate);
                }
            }
        } catch (IOException | ClassNotFoundException failure) {
            throw new AssertionError("cannot discover repository ports", failure);
        }
        return ports;
    }

    private static String read(String relative) throws IOException {
        return Files.readString(ROOT.resolve(relative));
    }
}
