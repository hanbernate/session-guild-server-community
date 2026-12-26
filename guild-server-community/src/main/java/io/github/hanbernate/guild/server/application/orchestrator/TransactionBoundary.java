package io.github.hanbernate.guild.server.application.orchestrator;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import reactor.core.publisher.Mono;

/**
 * Runs a composed write {@code Mono} inside one JDBC transaction.
 *
 * <p>The write ports wrap blocking JDBC in deferred Monos; subscribing them
 * inside this boundary keeps node and workspace writes in the same transaction
 * without calling {@code block()} in the orchestrator.</p>
 */
public final class TransactionBoundary {

    private final PlatformTransactionManager transactionManager;

    public TransactionBoundary(PlatformTransactionManager transactionManager) {
        this.transactionManager = transactionManager;
    }

    public <T> Mono<T> run(Mono<T> work) {
        return Mono.defer(() -> {
            TransactionStatus status =
                    transactionManager.getTransaction(new DefaultTransactionDefinition());
            return work.doOnError(failure -> transactionManager.rollback(status))
                    .doOnSuccess(ignored -> transactionManager.commit(status));
        });
    }
}
