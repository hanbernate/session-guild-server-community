package io.github.hanbernate.guild.server.application.orchestrator;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs a composed write {@code Mono} inside one JDBC transaction.
 *
 * <p>The write ports wrap blocking JDBC in deferred Monos; subscribing them
 * inside this boundary keeps node and workspace writes in the same transaction
 * without calling {@code block()} in the orchestrator. Commit, rollback on
 * error and rollback on downstream cancellation are mutually exclusive.</p>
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
            AtomicBoolean finished = new AtomicBoolean();
            return work.doOnError(failure -> {
                        if (finished.compareAndSet(false, true)) {
                            transactionManager.rollback(status);
                        }
                    })
                    .doOnSuccess(ignored -> {
                        if (finished.compareAndSet(false, true)) {
                            transactionManager.commit(status);
                        }
                    })
                    .doOnCancel(() -> {
                        if (finished.compareAndSet(false, true)) {
                            transactionManager.rollback(status);
                        }
                    });
        });
    }
}
