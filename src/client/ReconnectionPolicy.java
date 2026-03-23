package client;

import common.Logger;

public class ReconnectionPolicy {
    private final int maxRetries;
    private final long retryIntervalMs;
    private final long timeoutMs;

    public ReconnectionPolicy(int maxRetries, long retryIntervalMs, long timeoutMs) {
        this.maxRetries = maxRetries;
        this.retryIntervalMs = retryIntervalMs;
        this.timeoutMs = timeoutMs;
    }

    public boolean attemptReconnect(ReconnectCallback callback) {
        long startTime = System.currentTimeMillis();
        int retryCount = 0;

        while (retryCount < maxRetries) {
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed > timeoutMs) {
                return false;
            }

            if (callback.tryConnect()) {
                return true;
            }

            retryCount++;
            if (retryCount < maxRetries) {
                try {
                    Thread.sleep(retryIntervalMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }

        return false;
    }

    public interface ReconnectCallback {
        boolean tryConnect();
    }
}

