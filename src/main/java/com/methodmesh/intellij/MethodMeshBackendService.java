package com.methodmesh.intellij;

import com.intellij.ide.plugins.IdeaPluginDescriptor;
import com.intellij.ide.plugins.PluginManagerCore;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.extensions.PluginId;
import com.intellij.openapi.project.Project;
import com.intellij.util.concurrency.AppExecutorUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class MethodMeshBackendService implements Disposable {

    private static final Logger LOG = Logger.getInstance(MethodMeshBackendService.class);
    private static final String PLUGIN_ID = "com.methodmesh.intellij";
    private static final int STARTUP_TIMEOUT_MS = 35_000;

    private final Project project;
    private final Object lock = new Object();

    private Process backendProcess;
    private int currentPort = -1;
    private CompletableFuture<String> startupFuture;

    public MethodMeshBackendService(@NotNull Project project) {
        this.project = project;
    }

    public static MethodMeshBackendService getInstance(@NotNull Project project) {
        return project.getService(MethodMeshBackendService.class);
    }

    public CompletableFuture<String> ensureStarted() {
        synchronized (lock) {
            if (startupFuture != null && !startupFuture.isCompletedExceptionally()) {
                if (backendProcess != null && backendProcess.isAlive()) {
                    return startupFuture;
                }
            }
            CompletableFuture<String> future = new CompletableFuture<>();
            this.startupFuture = future;
            AppExecutorUtil.getAppExecutorService().execute(() -> startProcess(future));
            return future;
        }
    }

    public CompletableFuture<String> restart() {
        stopProcess();
        return ensureStarted();
    }

    public @Nullable String getBaseUrlIfRunning() {
        synchronized (lock) {
            if (backendProcess != null && backendProcess.isAlive() && currentPort > 0) {
                return "http://localhost:" + currentPort;
            }
            return null;
        }
    }

    private void startProcess(CompletableFuture<String> future) {
        try {
            Path jarPath = resolveStandaloneJarPath(project.getBasePath()).orElseThrow(() ->
                    new IllegalStateException(
                            "methodmesh-standalone.jar not found. Build it with methodmesh-api/scripts/build-standalone or configure its path in Settings -> Tools -> MethodMesh."
                    )
            );

            int port = findFreePort();
            String javaExec = resolveJavaExecutable();
            List<String> command = new ArrayList<>();
            command.add(javaExec);
            command.add("-jar");
            command.add(jarPath.toAbsolutePath().normalize().toString());
            command.add("--server.port=" + port);
            command.add("--methodmesh.open-browser=false");

            String basePath = project.getBasePath();
            if (basePath != null && !basePath.isBlank()) {
                command.add("--methodmesh.project=" + Path.of(basePath).toAbsolutePath().normalize());
            }

            LOG.info("Starting MethodMesh backend on port " + port + " using " + jarPath);
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process proc = pb.start();

            synchronized (lock) {
                this.backendProcess = proc;
                this.currentPort = port;
            }

            // Drain process stdout/stderr on a background thread to prevent buffer blocking
            AppExecutorUtil.getAppExecutorService().execute(() -> drainLogs(proc));

            waitForHealth(port, proc);
            future.complete("http://localhost:" + port);
        } catch (Exception e) {
            LOG.warn("Failed to start MethodMesh backend", e);
            stopProcess();
            future.completeExceptionally(e);
        }
    }

    private void waitForHealth(int port, Process proc) throws InterruptedException, IOException {
        long deadline = System.currentTimeMillis() + STARTUP_TIMEOUT_MS;
        URI healthUri = URI.create("http://127.0.0.1:" + port + "/api/health");

        while (System.currentTimeMillis() < deadline) {
            if (!proc.isAlive()) {
                throw new IOException("MethodMesh backend exited prematurely with code " + proc.exitValue());
            }
            if (isHealthy(healthUri)) {
                return;
            }
            Thread.sleep(250L);
        }
        throw new IOException("Timed out waiting for MethodMesh backend on port " + port);
    }

    private boolean isHealthy(URI uri) {
        try {
            HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
            conn.setConnectTimeout(400);
            conn.setReadTimeout(600);
            conn.setRequestMethod("GET");
            return conn.getResponseCode() == 200;
        } catch (IOException e) {
            return false;
        }
    }

    private void drainLogs(Process proc) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                LOG.debug("[methodmesh-api] " + line);
            }
        } catch (IOException ignored) {
            // Stream closed on shutdown
        }
    }

    private int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        }
    }

    private String resolveJavaExecutable() {
        String javaHome = System.getProperty("java.home");
        if (javaHome != null && !javaHome.isBlank()) {
            boolean isWindows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
            Path bin = Path.of(javaHome, "bin", isWindows ? "java.exe" : "java");
            if (Files.isRegularFile(bin)) {
                return bin.toAbsolutePath().toString();
            }
        }
        return "java";
    }

    public static Optional<Path> resolveStandaloneJarPath(@Nullable String projectBasePath) {
        // 1. User-configured override in Settings -> Tools -> MethodMesh
        String configured = MethodMeshSettings.getInstance().getStandaloneJarPath();
        if (!configured.isBlank()) {
            Path p = Path.of(configured);
            if (Files.isRegularFile(p)) {
                return Optional.of(p);
            }
        }

        // 2. METHODMESH_JAR environment variable
        String envJar = System.getenv("METHODMESH_JAR");
        if (envJar != null && !envJar.isBlank()) {
            Path p = Path.of(envJar.trim());
            if (Files.isRegularFile(p)) {
                return Optional.of(p);
            }
        }

        // 3. Bundled JAR inside the installed plugin directory
        IdeaPluginDescriptor descriptor = PluginManagerCore.getPlugin(PluginId.getId(PLUGIN_ID));
        if (descriptor != null && descriptor.getPluginPath() != null) {
            Path bundled = descriptor.getPluginPath().resolve("backend").resolve("methodmesh-standalone.jar");
            if (Files.isRegularFile(bundled)) {
                return Optional.of(bundled);
            }
        }

        // 4. Local workspace fallback for development
        if (projectBasePath != null && !projectBasePath.isBlank()) {
            Path sibling = Path.of(projectBasePath).resolve("../methodmesh-api/target/methodmesh-standalone.jar").normalize();
            if (Files.isRegularFile(sibling)) {
                return Optional.of(sibling);
            }
        }

        String userHome = System.getProperty("user.home", "");
        if (!userHome.isBlank()) {
            Path localDefault = Path.of(userHome, "Projects", "MethodMesh", "methodmesh-api", "target", "methodmesh-standalone.jar");
            if (Files.isRegularFile(localDefault)) {
                return Optional.of(localDefault);
            }
        }

        return Optional.empty();
    }

    private void stopProcess() {
        synchronized (lock) {
            if (backendProcess != null) {
                backendProcess.destroy();
                try {
                    if (!backendProcess.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                        backendProcess.destroyForcibly();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    backendProcess.destroyForcibly();
                }
                backendProcess = null;
            }
            currentPort = -1;
            startupFuture = null;
        }
    }

    @Override
    public void dispose() {
        stopProcess();
    }
}
