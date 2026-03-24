package client;

public class ReconnectionPolicy {
    public interface ReconnectCallback {
        boolean tryConnect();
    }

    public interface AttemptListener {
        void onAttempt(int attempt, int maxRetries);
    }

    private final int maxRetries;
    private final long retryIntervalMs;
    private final long timeoutMs;

    public ReconnectionPolicy(int maxRetries, long retryIntervalMs, long timeoutMs) {
        this.maxRetries = maxRetries;
        this.retryIntervalMs = retryIntervalMs;
        this.timeoutMs = timeoutMs;
    }

    public boolean attemptReconnect(ReconnectCallback callback, AttemptListener listener) {
        long start = System.currentTimeMillis();
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            if (listener != null) {
                listener.onAttempt(attempt, maxRetries);
            }
            if (callback.tryConnect()) {
                return true;
            }
            long elapsed = System.currentTimeMillis() - start;
            if (elapsed >= timeoutMs) {
                return false;
            }
            if (attempt < maxRetries) {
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
}
