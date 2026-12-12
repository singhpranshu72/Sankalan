package com.playground.executor;

import com.playground.config.PlaygroundProperties;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Runs an external process with a timeout, optional stdin and bounded output capture.
 */
@Component
public class ProcessExecutor {

    private final int maxOutputBytes;

    public ProcessExecutor(PlaygroundProperties props) {
        this.maxOutputBytes = props.maxOutputBytes();
    }

    public record ProcessResult(int exitCode, String stdout, String stderr, boolean timedOut, long elapsedMs) {
    }

    public ProcessResult run(List<String> command, Path workDir, String stdin, int timeoutSeconds) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(command).directory(workDir.toFile());
        pb.environment().put("PYTHONIOENCODING", "utf-8");
        pb.environment().put("PYTHONDONTWRITEBYTECODE", "1");

        long start = System.nanoTime();
        Process process = pb.start();

        CompletableFuture<String> out = CompletableFuture.supplyAsync(() -> drain(process.getInputStream()));
        CompletableFuture<String> err = CompletableFuture.supplyAsync(() -> drain(process.getErrorStream()));
        CompletableFuture.runAsync(() -> feed(process.getOutputStream(), stdin));

        boolean finished;
        try {
            finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            finished = false;
        }
        if (!finished) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            try {
                process.waitFor(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        String stdout = out.completeOnTimeout("", 2, TimeUnit.SECONDS).join();
        String stderr = err.completeOnTimeout("", 2, TimeUnit.SECONDS).join();
        int exit = finished ? process.exitValue() : -1;
        return new ProcessResult(exit, stdout, stderr, !finished, elapsedMs);
    }

    private void feed(OutputStream os, String stdin) {
        try (os) {
            if (stdin != null && !stdin.isEmpty()) {
                os.write(stdin.getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {
            // process may exit before reading stdin
        }
    }

    /** Reads the whole stream, keeping only the first maxOutputBytes so the child never blocks on a full pipe. */
    private String drain(InputStream in) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        boolean truncated = false;
        try (in) {
            int n;
            while ((n = in.read(chunk)) != -1) {
                int room = maxOutputBytes - buf.size();
                if (room > 0) {
                    buf.write(chunk, 0, Math.min(n, room));
                }
                if (n > room) {
                    truncated = true;
                }
            }
        } catch (IOException ignored) {
            // stream closed when the process was killed
        }
        String text = buf.toString(StandardCharsets.UTF_8);
        return truncated ? text + "\n... [output truncated]" : text;
    }
}
