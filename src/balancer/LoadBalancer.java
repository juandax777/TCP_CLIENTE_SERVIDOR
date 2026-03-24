package balancer;

import common.Config;
import common.Logger;
import server.WorkerServer;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class LoadBalancer {
    public interface BalancerListener {
        void onStateChanged(boolean running);

        void onRoutingDecision(String message);

        void onLog(String message);
    }

    private final ServerRegistry registry;
    private final BalancerStrategy strategy;
    private final ExecutorService sessionPool = Executors.newCachedThreadPool();
    private final AtomicLong sessionCounter = new AtomicLong(0);
    private final AtomicLong totalSessions = new AtomicLong(0);
    private final AtomicLong totalRedirections = new AtomicLong(0);
    private final AtomicLong totalRejected = new AtomicLong(0);

    private volatile boolean running;
    private ServerSocket serverSocket;
    private Thread acceptThread;
    private BalancerListener listener;

    public LoadBalancer(ServerRegistry registry, BalancerStrategy strategy) {
        this.registry = registry;
        this.strategy = strategy;
    }

    public void setListener(BalancerListener listener) {
        this.listener = listener;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        try {
            serverSocket = new ServerSocket(Config.BALANCER_PORT, Config.BALANCER_BACKLOG);
            running = true;
            notifyStateChanged();
            log("[BALANCER]", "LoadBalancer activo en puerto " + Config.BALANCER_PORT);
            acceptThread = new Thread(this::acceptLoop, "lb-accept-thread");
            acceptThread.setDaemon(true);
            acceptThread.start();
        } catch (IOException e) {
            log("[BALANCER]", "No se pudo iniciar: " + e.getMessage());
        }
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            log("[BALANCER]", "Error al cerrar socket del balanceador: " + e.getMessage());
        }
        if (acceptThread != null) {
            acceptThread.interrupt();
        }
        notifyStateChanged();
        log("[BALANCER]", "LoadBalancer detenido");
    }

    public List<WorkerServer> getActiveServers() {
        return registry.getActiveServers();
    }

    public Map<String, Long> getStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("sessions", totalSessions.get());
        stats.put("redirections", totalRedirections.get());
        stats.put("rejected", totalRejected.get());
        return stats;
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                clientSocket.setKeepAlive(true);
                clientSocket.setTcpNoDelay(true);
                String clientId = "ClientSession-" + sessionCounter.incrementAndGet();
                totalSessions.incrementAndGet();
                sessionPool.submit(() -> handleSession(clientSocket, clientId));
            } catch (IOException e) {
                if (running) {
                    log("[BALANCER]", "Error aceptando cliente: " + e.getMessage());
                }
            }
        }
    }

    private void handleSession(Socket clientSocket, String clientId) {
        AtomicBoolean sessionAlive = new AtomicBoolean(true);
        int[] lastFailedWorker = new int[]{-1};
        Object backendLock = new Object();
        BackendConnection[] backendHolder = new BackendConnection[1];

        try (Socket socket = clientSocket;
             BufferedReader clientIn = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter clientOut = new PrintWriter(socket.getOutputStream(), true)) {

            BackendConnection initial = connectToAnyWorker(clientId, null, true);
            if (initial == null) {
                totalRejected.incrementAndGet();
                clientOut.println("ERROR: No hay WorkerServers activos");
                return;
            }
            backendHolder[0] = initial;

            Thread upstream = new Thread(() -> {
                try {
                    String line;
                    while (sessionAlive.get() && (line = clientIn.readLine()) != null) {
                        boolean delivered = false;
                        while (sessionAlive.get() && !delivered) {
                            BackendConnection backend;
                            synchronized (backendLock) {
                                backend = backendHolder[0];
                                if (backend == null) {
                                    Integer previous = lastFailedWorker[0] > 0 ? lastFailedWorker[0] : null;
                                    backend = connectToAnyWorker(clientId, previous, false);
                                    if (backend != null) {
                                        lastFailedWorker[0] = -1;
                                    }
                                    backendHolder[0] = backend;
                                }
                            }

                            if (backend == null) {
                                sessionAlive.set(false);
                                break;
                            }

                            try {
                                backend.out.println(line);
                                if (backend.out.checkError()) {
                                    throw new IOException("Fallo escribiendo a Worker-" + backend.worker.getWorkerId());
                                }
                                delivered = true;
                            } catch (IOException ioException) {
                                lastFailedWorker[0] = backend.worker.getWorkerId();
                                registry.markDown(backend.worker.getWorkerId());
                                closeBackend(backend);
                                synchronized (backendLock) {
                                    if (backendHolder[0] == backend) {
                                        backendHolder[0] = null;
                                    }
                                }
                            }
                        }
                    }
                } catch (IOException ignore) {
                    // La conexión del cliente se cerró.
                } finally {
                    sessionAlive.set(false);
                }
            }, clientId + "-upstream");

            Thread downstream = new Thread(() -> {
                while (sessionAlive.get()) {
                    BackendConnection backend;
                    synchronized (backendLock) {
                        backend = backendHolder[0];
                        if (backend == null) {
                            Integer previous = lastFailedWorker[0] > 0 ? lastFailedWorker[0] : null;
                            backend = connectToAnyWorker(clientId, previous, false);
                            if (backend != null) {
                                lastFailedWorker[0] = -1;
                            }
                            backendHolder[0] = backend;
                        }
                    }

                    if (backend == null) {
                        sessionAlive.set(false);
                        break;
                    }

                    try {
                        String response = backend.in.readLine();
                        if (response == null) {
                            throw new SocketTimeoutException("Worker cerró la sesión");
                        }
                        clientOut.println(response);
                    } catch (IOException ex) {
                        lastFailedWorker[0] = backend.worker.getWorkerId();
                        registry.markDown(backend.worker.getWorkerId());
                        closeBackend(backend);
                        synchronized (backendLock) {
                            if (backendHolder[0] == backend) {
                                backendHolder[0] = null;
                            }
                        }
                    }
                }
            }, clientId + "-downstream");

            upstream.start();
            downstream.start();
            upstream.join();
            downstream.join();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log("[BALANCER]", clientId + " terminó con error: " + e.getMessage());
        } finally {
            synchronized (backendLock) {
                closeBackend(backendHolder[0]);
            }
        }
    }

    private BackendConnection connectToAnyWorker(String clientId, Integer previousWorkerId, boolean initial) {
        List<WorkerServer> candidates = registry.getActiveServers();
        if (candidates.isEmpty()) {
            log("[BALANCER]", "Sin workers activos para " + clientId);
            return null;
        }

        Set<Integer> tried = new HashSet<>();
        while (tried.size() < candidates.size()) {
            WorkerServer selected = strategy.selectServer(candidates);
            if (selected == null || tried.contains(selected.getWorkerId())) {
                selected = nextUntested(candidates, tried);
            }
            if (selected == null) {
                return null;
            }
            tried.add(selected.getWorkerId());

            try {
                Socket workerSocket = new Socket(Config.HOST, selected.getPort());
                workerSocket.setKeepAlive(true);
                workerSocket.setTcpNoDelay(true);
                BackendConnection backend = new BackendConnection(
                    selected,
                    workerSocket,
                    new BufferedReader(new InputStreamReader(workerSocket.getInputStream())),
                    new PrintWriter(workerSocket.getOutputStream(), true)
                );
                registry.markUp(selected.getWorkerId());
                registry.recordHandled(selected.getWorkerId());

                String routeMsg = clientId + " -> Worker-" + selected.getWorkerId() + " (puerto " + selected.getPort() + ")";
                if (!initial) {
                    totalRedirections.incrementAndGet();
                    if (previousWorkerId != null) {
                        routeMsg = "Worker-" + previousWorkerId + " caido, redirigiendo a Worker-" + selected.getWorkerId();
                    }
                }
                route(routeMsg);
                return backend;
            } catch (IOException ex) {
                registry.markDown(selected.getWorkerId());
                log("[BALANCER]", "No se pudo conectar a Worker-" + selected.getWorkerId() + ": " + ex.getMessage());
            }
        }
        return null;
    }

    private WorkerServer nextUntested(List<WorkerServer> candidates, Set<Integer> tried) {
        for (WorkerServer candidate : candidates) {
            if (!tried.contains(candidate.getWorkerId())) {
                return candidate;
            }
        }
        return null;
    }

    private void closeBackend(BackendConnection backend) {
        if (backend == null) {
            return;
        }
        try {
            backend.socket.close();
        } catch (IOException ignored) {
        }
    }

    private void notifyStateChanged() {
        if (listener != null) {
            listener.onStateChanged(running);
        }
    }

    private void route(String message) {
        String log = Logger.formatLog("[BALANCER]", message);
        Logger.log("[BALANCER]", message);
        if (listener != null) {
            listener.onRoutingDecision(log);
        }
    }

    private void log(String prefix, String message) {
        String logLine = Logger.formatLog(prefix, message);
        Logger.log(prefix, message);
        if (listener != null) {
            listener.onLog(logLine);
        }
    }

    private static class BackendConnection {
        private final WorkerServer worker;
        private final Socket socket;
        private final BufferedReader in;
        private final PrintWriter out;

        private BackendConnection(WorkerServer worker, Socket socket, BufferedReader in, PrintWriter out) {
            this.worker = worker;
            this.socket = socket;
            this.in = in;
            this.out = out;
        }
    }
}

