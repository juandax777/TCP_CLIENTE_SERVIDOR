package server;

import balancer.ServerRegistry;
import common.Logger;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ServerWatchdog {
    public interface WatchdogListener {
        void onLog(String message);
    }

    private final ServerRegistry registry;
    private final Map<Integer, Long> scheduledRestarts = new ConcurrentHashMap<>();
    private volatile boolean running;
    private Thread watchdogThread;
    private WatchdogListener listener;

    public ServerWatchdog(ServerRegistry registry) {
        this.registry = registry;
    }

    public void setListener(WatchdogListener listener) {
        this.listener = listener;
    }

    public synchronized void startWatchdog() {
        if (running) {
            return;
        }
        running = true;
        watchdogThread = new Thread(this::monitorLoop, "watchdog-thread");
        watchdogThread.setDaemon(true);
        watchdogThread.start();
        log("Watchdog iniciado");
    }

    public synchronized void stopWatchdog() {
        running = false;
        if (watchdogThread != null) {
            watchdogThread.interrupt();
        }
        scheduledRestarts.clear();
        log("Watchdog detenido");
    }

    private void monitorLoop() {
        while (running) {
            long now = System.currentTimeMillis();
            for (ServerRegistry.ServerInfo info : registry.getAll()) {
                WorkerServer worker = info.getWorker();
                RestartPolicy policy = info.getRestartPolicy();
                int workerId = worker.getWorkerId();

                if (info.isManualDown()) {
                    registry.markManualDown(workerId);
                    scheduledRestarts.remove(workerId);
                    continue;
                }

                if (worker.isRunning()) {
                    registry.markUp(workerId);
                    scheduledRestarts.remove(workerId);
                    continue;
                }

                if (info.getState() != ServerRegistry.ServerState.REINICIANDO) {
                    registry.markDown(workerId);
                }

                if (!policy.isAutoRestart()) {
                    continue;
                }

                Long restartAt = scheduledRestarts.get(workerId);
                if (restartAt == null) {
                    if (!policy.registerCrash()) {
                        log("Worker-" + workerId + " supero el maximo de reinicios");
                        continue;
                    }
                    long due = now + policy.getRestartCooldownMs();
                    scheduledRestarts.put(workerId, due);
                    registry.markRestarting(workerId);
                    log("Worker-" + workerId + " caido, reinicio en " + policy.getRestartCooldownMs() + " ms");
                    continue;
                }

                if (now >= restartAt) {
                    boolean started = worker.start();
                    if (started) {
                        registry.markUp(workerId);
                        log("Worker-" + workerId + " reiniciado correctamente");
                    } else {
                        registry.markDown(workerId);
                        log("Fallo reiniciando Worker-" + workerId);
                    }
                    scheduledRestarts.remove(workerId);
                }
            }

            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                running = false;
            }
        }
    }

    private void log(String message) {
        String line = Logger.formatLog("[WATCHDOG]", message);
        Logger.log("[WATCHDOG]", message);
        if (listener != null) {
            listener.onLog(line);
        }
    }
}
