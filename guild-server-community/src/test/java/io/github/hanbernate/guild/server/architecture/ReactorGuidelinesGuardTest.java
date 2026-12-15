package io.github.hanbernate.guild.server.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces the Reactor split for the query slice:
 * service = pure, non-Mono; repository = IO, Mono in/out; orchestrator = order
 * plus the jsonbom mapping step, with no block and at most one flatMap.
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
    void orchestratorDoesNotBlockAndAvoidsFlatMapForMapping() throws IOException {
        String orchestrator = read("application/orchestrator/CommissionQueryOrchestrator.java");

        assertFalse(orchestrator.contains(".block("), orchestrator);
        assertTrue(orchestrator.contains("jsonBomMapper.map"), orchestrator);
        assertFalse(orchestrator.contains(".flatMap("), orchestrator);
    }

    private static String read(String relative) throws IOException {
        return Files.readString(ROOT.resolve(relative));
    }

    private static int count(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
