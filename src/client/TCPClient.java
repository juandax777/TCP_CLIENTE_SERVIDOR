package client;

import common.Config;
import common.Logger;

import java.io.*;
import java.net.Socket;

public class TCPClient {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private String clientId;
    private volatile boolean connected = false;
    private volatile boolean running = false;
    private ClientStateListener stateListener;
    private static int clientCounter = 0;

    public interface ClientStateListener {
        void onStateChanged(String state); // CONECTADO, REINTENTANDO, TIMEOUT, DESCONECTADO
        void onLogMessage(String message);
        void onRetryAttempt(int attempt, int maxAttempts);
        void onConnectionStateChanged(boolean isConnected);
    }

    public TCPClient() {
        synchronized (TCPClient.class) {
            clientCounter++;
            this.clientId = "Client-" + clientCounter;
        }
    }

    public void setStateListener(ClientStateListener listener) {
        this.stateListener = listener;
    }

    public boolean connect() {
        try {
            socket = new Socket(Config.HOST, Config.PORT);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            connected = true;
            running = true;
            
            Logger.log("[" + clientId + "]", "Connected to server");
            notifyStateChanged("CONECTADO");
            notifyConnectionStateChanged(true);
            
            return true;
        } catch (IOException e) {
            Logger.log("[" + clientId + "]", "Failed to connect: " + e.getMessage());
            connected = false;
            return false;
        }
    }

    public void reconnect() {
        if (connected) {
            disconnect();
        }
        
        notifyStateChanged("REINTENTANDO");
        ReconnectionPolicy policy = new ReconnectionPolicy(
            Config.MAX_RETRIES,
            Config.RETRY_INTERVAL_MS,
            Config.TIMEOUT_MS
        );
        
        boolean success = policy.attemptReconnect(() -> {
            if (!running) {
                return false;
            }
            notifyRetryAttempt();
            return connect();
        });
        
        if (!success) {
            Logger.log("[" + clientId + "]", "Timeout alcanzado, cliente abandonando");
            notifyStateChanged("TIMEOUT");
            notifyLogMessage("Timeout alcanzado, cliente abandonando");
            running = false;
        }
    }

    public void start() {
        if (!running) {
            running = true;
            new Thread(() -> heartbeat()).start();
        }
    }

    private void heartbeat() {
        int retryAttempts = 0;
        
        while (running) {
            try {
                if (connected) {
                    retryAttempts = 0;
                    out.println("PING");
                    String response = in.readLine();
                    
                    if (response == null) {
                        Logger.log("[" + clientId + "]", "Connection closed by server");
                        connected = false;
                        notifyStateChanged("DESCONECTADO");
                        notifyConnectionStateChanged(false);
                    } else {
                        Logger.log("[" + clientId + "]", "Received: " + response);
                        notifyLogMessage("Received: " + response);
                    }
                } else if (running) {
                    if (retryAttempts == 0) {
                        Logger.log("[" + clientId + "]", "Attempting to reconnect...");
                        reconnect();
                    }
                    retryAttempts++;
                }
                
                Thread.sleep(2000); // Ping every 2 seconds
            } catch (IOException e) {
                if (running && connected) {
                    Logger.log("[" + clientId + "]", "Connection error: " + e.getMessage());
                    connected = false;
                    notifyStateChanged("DESCONECTADO");
                    notifyConnectionStateChanged(false);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                running = false;
            }
        }
    }

    public void disconnect() {
        running = false;
        if (connected) {
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                Logger.log("[" + clientId + "]", "Error closing connection: " + e.getMessage());
            }
            connected = false;
            notifyStateChanged("DESCONECTADO");
            notifyConnectionStateChanged(false);
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public String getClientId() {
        return clientId;
    }

    private void notifyStateChanged(String state) {
        if (stateListener != null) {
            stateListener.onStateChanged(state);
        }
        notifyLogMessage("Estado: " + state);
    }

    private void notifyConnectionStateChanged(boolean isConnected) {
        if (stateListener != null) {
            stateListener.onConnectionStateChanged(isConnected);
        }
    }

    private void notifyLogMessage(String message) {
        if (stateListener != null) {
            String logMessage = Logger.formatLog("[" + clientId + "]", message);
            stateListener.onLogMessage(logMessage);
        }
    }

    private void notifyRetryAttempt() {
        if (stateListener != null) {
            stateListener.onRetryAttempt(0, Config.MAX_RETRIES);
        }
    }
}

