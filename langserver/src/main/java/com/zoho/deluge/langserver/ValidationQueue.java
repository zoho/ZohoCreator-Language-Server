package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.document.DocumentStore;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

final class ValidationQueue {

    private static final Logger LOGGER = Logger.getLogger(ValidationQueue.class.getName());

    private volatile Thread worker;

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "deluge-workspace-scanner");
                t.setDaemon(true);
                worker = t;
                return t;
            });

    private final DocumentStore documents;

    private final Consumer<URI> openFileValidator;

    private final Consumer<URI> closedFileValidator;

    private final Set<URI> pending = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean drainScheduled = new AtomicBoolean();

    ValidationQueue(DocumentStore documents,
                    Consumer<URI> openFileValidator,
                    Consumer<URI> closedFileValidator) {
        this.documents           = documents;
        this.openFileValidator   = openFileValidator;
        this.closedFileValidator = closedFileValidator;
    }

    void enqueue(Collection<URI> uris) {
        if (uris == null || uris.isEmpty()) {
            return;
        }
        pending.addAll(uris);
        if (drainScheduled.compareAndSet(false, true)) {
            scheduler.execute(this::drain);
        }
    }

    void drain() {

        drainScheduled.set(false);
        List<URI> wave = new ArrayList<>(pending);
        pending.removeAll(wave);
        for (URI uri : wave) {
            try {
                if (documents.isOpen(uri)) {
                    openFileValidator.accept(uri);
                } else {
                    closedFileValidator.accept(uri);
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Re-validation failed for: " + uri, e);
            }
        }
    }

    void execute(Runnable task) {
        scheduler.execute(task);
    }

    <T> T call(java.util.concurrent.Callable<T> task) throws Exception {
        if (Thread.currentThread() == worker) {
            return task.call();
        }
        java.util.concurrent.Future<T> f = scheduler.submit(task);
        try {
            return f.get();
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof Exception ex ? ex : e;
        }
    }

    ScheduledFuture<?> schedule(Runnable task, long delayMs) {
        return scheduler.schedule(task, delayMs, TimeUnit.MILLISECONDS);
    }

    void shutdown() {
        scheduler.shutdown();
    }
}
