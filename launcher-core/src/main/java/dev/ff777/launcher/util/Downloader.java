package dev.ff777.launcher.util;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

/** Downloads many files in parallel, skipping files that are already present and valid. */
public final class Downloader {
    public record Task(String url, Path target, Hashing.Checksum checksum, long size) {
    }

    private final Http http;
    private final int threads;

    public Downloader(Http http, int threads) {
        this.http = http;
        this.threads = Math.max(1, threads);
    }

    /** True when {@code file} exists and matches what we know about it (checksum if given, else size if given). */
    public static boolean isValid(Path file, Hashing.Checksum checksum, long size) throws IOException {
        if (!Files.isRegularFile(file)) return false;
        if (size >= 0 && Files.size(file) != size) return false;
        return checksum == null || checksum.matches(file);
    }

    public void run(List<Task> tasks, ProgressListener progress) throws IOException {
        Map<Path, Task> unique = new LinkedHashMap<>();
        for (Task task : tasks) unique.putIfAbsent(task.target().toAbsolutePath().normalize(), task);

        List<Task> pending = new ArrayList<>();
        for (Task task : unique.values()) {
            if (!isValid(task.target(), task.checksum(), task.size())) {
                if (task.url() == null || task.url().isEmpty()) {
                    throw new IOException("Missing file with no download location: " + task.target());
                }
                pending.add(task);
            }
        }
        long total = pending.size();
        progress.progress(0, total);
        if (pending.isEmpty()) return;

        ExecutorService pool = Executors.newFixedThreadPool(Math.min(threads, pending.size()), r -> {
            Thread t = new Thread(r, "ff777-download");
            t.setDaemon(true);
            return t;
        });
        AtomicLong done = new AtomicLong();
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (Task task : pending) {
                futures.add(pool.submit(() -> {
                    http.download(task.url(), task.target(), task.checksum(), task.size());
                    progress.progress(done.incrementAndGet(), total);
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                try {
                    future.get();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof IOException io) throw io;
                    throw new IOException(cause);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Download interrupted");
        } finally {
            pool.shutdownNow();
        }
    }
}
