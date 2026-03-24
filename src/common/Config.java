package common;

public final class Config {
    public static final String HOST = "localhost";

    public static final int BALANCER_PORT = 9090;
    public static final int PORT = BALANCER_PORT;
    public static final int WORKER_BASE_PORT = 9091;
    public static final int DEFAULT_NUM_WORKERS = 3;

    public static final int MAX_RETRIES = 8;
    public static final long RETRY_INTERVAL_MS = 1000;
    public static final long TIMEOUT_MS = 12000;
    public static final long CLIENT_PING_INTERVAL_MS = 1000;

    public static final int MAX_SERVER_RESTARTS = 3;
    public static final long RESTART_COOLDOWN_MS = 3000;

    public static final int WORKER_BACKLOG = 50;
    public static final int BALANCER_BACKLOG = 100;
    public static final int SOCKET_CONNECT_TIMEOUT_MS = 1500;

    public static int[] buildWorkerPorts(int numWorkers) {
        int safeCount = Math.max(1, numWorkers);
        int[] ports = new int[safeCount];
        for (int i = 0; i < safeCount; i++) {
            ports[i] = WORKER_BASE_PORT + i;
        }
        return ports;
    }

    private Config() {
    }
}
