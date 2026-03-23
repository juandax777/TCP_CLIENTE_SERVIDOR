package server;

public class RestartPolicy {
    private final int maxRestarts;
    private final long restartCooldownMs;
    private boolean autoRestart;
    private int crashCount = 0;
    private long lastRestartTime = 0;

    public RestartPolicy(int maxRestarts, long restartCooldownMs, boolean autoRestart) {
        this.maxRestarts = maxRestarts;
        this.restartCooldownMs = restartCooldownMs;
        this.autoRestart = autoRestart;
    }

    public synchronized boolean shouldRestart() {
        if (!autoRestart) {
            return false;
        }
        if (crashCount >= maxRestarts) {
            return false;
        }
        long timeSinceLastRestart = System.currentTimeMillis() - lastRestartTime;
        return timeSinceLastRestart >= restartCooldownMs;
    }

    public synchronized void registerCrash() {
        crashCount++;
        lastRestartTime = System.currentTimeMillis();
    }

    public synchronized int getCrashCount() {
        return crashCount;
    }

    public synchronized void reset() {
        crashCount = 0;
        lastRestartTime = 0;
    }

    public int getMaxRestarts() {
        return maxRestarts;
    }

    public long getRestartCooldownMs() {
        return restartCooldownMs;
    }

    public synchronized boolean isAutoRestart() {
        return autoRestart;
    }

    public synchronized void setAutoRestart(boolean autoRestart) {
        this.autoRestart = autoRestart;
    }
}

