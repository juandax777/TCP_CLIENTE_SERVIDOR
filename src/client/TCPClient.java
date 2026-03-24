package client;

import common.Config;
import common.Logger;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TCPClient {
    public interface ClientStateListener {
        void onStateChanged(String clientId, String state);

        void onWorkerChanged(String clientId, String workerName);

        void onCountersUpdated(String clientId, int sent, int received, String lastPing, int retries);

        void onLogMessage(String message);
    }

    private static int counter = 0;
    private static final Pattern WORKER_PATTERN = Pattern.compile("WorkerServer-\\d+");

    private final String clientId;
    private final ReconnectionPolicy reconnectionPolicy;

    private volatile boolean running;
    private volatile boolean connected;

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private Thread workerThread;
    private ClientStateListener listener;

    private int sent;
    private int received;
    private int retries;
    private String lastPing = "-";

    public TCPClient() {
        synchronized (TCPClient.class) {
            counter++;
            clientId = "Client-" + counter;
        }
        reconnectionPolicy = new ReconnectionPolicy(
            Config.MAX_RETRIES,
            Config.RETRY_INTERVAL_MS,
            Config.TIMEOUT_MS
        );
    }

    public void setStateListener(ClientStateListener listener) {
        this.listener = listener;
    }

    public String getClientId() {
        return clientId;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        workerThread = new Thread(this::runLoop, "tcp-client-" + clientId);
        workerThread.setDaemon(true);
        workerThread.start();
    }

    public synchronized void stop() {
        running = false;
        closeConnection();
        setState("DESCONECTADO");
        notifyCounters();
    }

    private void runLoop() {
        while (running) {
            if (!connected) {
                setState("REINTENTANDO");
                boolean reconnected = reconnectionPolicy.attemptReconnect(this::openConnection, (attempt, max) -> {
                    retries = attempt;
                    notifyCounters();
                    log("[" + clientId.toUpperCase() + "]", "Intento de reconexion " + attempt + "/" + max);
                });

                if (!reconnected) {
                    setState("TIMEOUT");
                    log("[" + clientId.toUpperCase() + "]", "Timeout alcanzado, cliente abandonando");
                    running = false;
                    break;
                }

                retries = 0;
                setState("CONECTADO");
                notifyCounters();
            }

            try {
                sent++;
                String payload = "Mensaje de " + clientId + ": ping #" + sent;
                lastPing = "ping #" + sent;
                out.println(payload);
                if (out.checkError()) {
                    throw new IOException("No se pudo escribir al balanceador");
                }

                String response = in.readLine();
                if (response == null) {
                    throw new IOException("Balanceador cerro la conexion");
                }

                received++;
                String worker = extractWorker(response);
                if (worker != null && listener != null) {
                    listener.onWorkerChanged(clientId, worker);
                }

                log("[" + clientId.toUpperCase() + "]", "-> " + lastPing + " | " + response);
                notifyCounters();
                Thread.sleep(Config.CLIENT_PING_INTERVAL_MS);
            } catch (IOException e) {
                closeConnection();
                setState("REINTENTANDO");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                running = false;
            }
        }

        closeConnection();
        if (!"TIMEOUT".equals(lastKnownState)) {
            setState("DESCONECTADO");
        }
    }

    private String lastKnownState = "DESCONECTADO";

    private synchronized boolean openConnection() {
        if (!running) {
            return false;
        }
        closeConnection();
        try {
            Socket newSocket = new Socket();
            newSocket.connect(new InetSocketAddress(Config.HOST, Config.BALANCER_PORT), Config.SOCKET_CONNECT_TIMEOUT_MS);
            newSocket.setKeepAlive(true);
            newSocket.setTcpNoDelay(true);
            socket = newSocket;
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);
            connected = true;
            log("[" + clientId.toUpperCase() + "]", "Conectado a balanceador " + Config.HOST + ":" + Config.BALANCER_PORT);
            return true;
        } catch (IOException e) {
            connected = false;
            return false;
        }
    }

    private synchronized void closeConnection() {
        connected = false;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
        socket = null;
        in = null;
        out = null;
    }

    private String extractWorker(String response) {
        Matcher matcher = WORKER_PATTERN.matcher(response);
        if (matcher.find()) {
            return matcher.group();
        }
        return null;
    }

    private void setState(String state) {
        lastKnownState = state;
        if (listener != null) {
            listener.onStateChanged(clientId, state);
        }
    }

    private void notifyCounters() {
        if (listener != null) {
            listener.onCountersUpdated(clientId, sent, received, lastPing, retries);
        }
    }

    private void log(String prefix, String msg) {
        String line = Logger.formatLog(prefix, msg);
        Logger.log(prefix, msg);
        if (listener != null) {
            listener.onLogMessage(line);
        }
    }
}
