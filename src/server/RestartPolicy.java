package server;

public class RestartPolicy {
    private final int maxRestarts;
    private final long restartCooldownMs;
    private boolean autoRestart;
    private int restartCount;
    private long lastCrashAt;

    public RestartPolicy(int maxRestarts, long restartCooldownMs, boolean autoRestart) {
        this.maxRestarts = maxRestarts;
        this.restartCooldownMs = restartCooldownMs;
        this.autoRestart = autoRestart;
    }

    public synchronized boolean shouldRestart() {
        if (!autoRestart) {
            return false;
        }
        return restartCount < maxRestarts;
    }

    public synchronized boolean registerCrash() {
        lastCrashAt = System.currentTimeMillis();
        if (!shouldRestart()) {
            return false;
        }
        restartCount++;
        return true;
    }

    public synchronized int getRestartCount() {
        return restartCount;
    }

    public synchronized long getLastCrashAt() {
        return lastCrashAt;
    }

    public synchronized boolean isAutoRestart() {
        return autoRestart;
    }

    public synchronized void setAutoRestart(boolean autoRestart) {
        this.autoRestart = autoRestart;
    }

    public int getMaxRestarts() {
        return maxRestarts;
    }

    public long getRestartCooldownMs() {
        return restartCooldownMs;
    }
}
