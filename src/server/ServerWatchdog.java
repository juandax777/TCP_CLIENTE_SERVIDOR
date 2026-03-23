package server;

import common.Logger;

public class ServerWatchdog extends Thread {
    private TCPServer server;
    private RestartPolicy restartPolicy;
    private volatile boolean running = true;
    private WatchdogListener listener;

    public interface WatchdogListener {
        void onRestartAttempt(int attempt, int maxAttempts);
        void onRestartSuccess();
        void onRestartFailed();
        void onWatchdogLog(String message);
    }

    public ServerWatchdog(TCPServer server, RestartPolicy restartPolicy) {
        this.server = server;
        this.restartPolicy = restartPolicy;
        this.setDaemon(true);
        this.setName("ServerWatchdog");
    }

    public void setListener(WatchdogListener listener) {
        this.listener = listener;
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(1000); // Check every second
                
                if (!server.isRunning() && restartPolicy.shouldRestart()) {
                    int crashCount = restartPolicy.getCrashCount();
                    notifyLog("Server is down. Attempting restart " + crashCount + "/" + restartPolicy.getMaxRestarts());
                    
                    if (listener != null) {
                        listener.onRestartAttempt(crashCount, restartPolicy.getMaxRestarts());
                    }
                    
                    restartPolicy.registerCrash();
                    
                    // Wait for cooldown
                    try {
                        Thread.sleep(restartPolicy.getRestartCooldownMs());
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    
                    server.start();
                    notifyLog("Server restarted successfully");
                    
                    if (listener != null) {
                        listener.onRestartSuccess();
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                running = false;
            }
        }
    }

    public void stopWatchdog() {
        running = false;
    }

    private void notifyLog(String message) {
        Logger.log("[WATCHDOG]", message);
        if (listener != null) {
            listener.onWatchdogLog(Logger.formatLog("[WATCHDOG]", message));
        }
    }
}

