package server;

import common.Config;
import common.Logger;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;

public class TCPServer {
    private ServerSocket serverSocket;
    private ExecutorService threadPool;
    private volatile boolean running = false;
    private List<ClientHandler> connectedClients = Collections.synchronizedList(new ArrayList<>());
    private ServerStateListener stateListener;
    private int port;

    public interface ServerStateListener {
        void onStateChanged(boolean isRunning);
        void onClientConnected(String clientId, String ip, String timestamp);
        void onClientDisconnected(String clientId);
        void onLogMessage(String message);
    }

    public TCPServer(int port) {
        this.port = port;
        this.threadPool = Executors.newFixedThreadPool(10);
    }

    public void setStateListener(ServerStateListener listener) {
        this.stateListener = listener;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        try {
            serverSocket = new ServerSocket(port);
            running = true;
            Logger.log("[SERVER]", "Server started on port " + port);
            notifyStateChanged();
            
            new Thread(() -> acceptConnections()).start();
        } catch (IOException e) {
            Logger.log("[SERVER]", "Error starting server: " + e.getMessage());
            notifyLogMessage("Error starting server: " + e.getMessage());
        }
    }

    private void acceptConnections() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                if (running) {
                    ClientHandler handler = new ClientHandler(clientSocket, this);
                    threadPool.execute(handler);
                }
            } catch (IOException e) {
                if (running) {
                    Logger.log("[SERVER]", "Error accepting connection: " + e.getMessage());
                }
            }
        }
    }

    public synchronized void shutdown() {
        if (!running) {
            return;
        }
        running = false;
        Logger.log("[SERVER]", "Server shutting down");
        notifyLogMessage("Server shutting down");
        
        synchronized (connectedClients) {
            for (ClientHandler client : new ArrayList<>(connectedClients)) {
                client.close();
            }
            connectedClients.clear();
        }
        
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            Logger.log("[SERVER]", "Error closing server socket: " + e.getMessage());
        }
        
        threadPool.shutdown();
        try {
            if (!threadPool.awaitTermination(5, TimeUnit.SECONDS)) {
                threadPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            threadPool.shutdownNow();
        }
        
        notifyStateChanged();
    }

    public boolean isRunning() {
        return running;
    }

    protected void registerClient(ClientHandler handler) {
        connectedClients.add(handler);
        notifyLogMessage(handler.getClientId() + " connected from " + handler.getClientIp());
        if (stateListener != null) {
            stateListener.onClientConnected(handler.getClientId(), handler.getClientIp(), Logger.getTimestamp());
        }
    }

    protected void unregisterClient(ClientHandler handler) {
        connectedClients.remove(handler);
        notifyLogMessage(handler.getClientId() + " disconnected");
        if (stateListener != null) {
            stateListener.onClientDisconnected(handler.getClientId());
        }
    }

    public List<ClientHandler> getConnectedClients() {
        return new ArrayList<>(connectedClients);
    }

    private void notifyStateChanged() {
        if (stateListener != null) {
            stateListener.onStateChanged(running);
        }
    }

    private void notifyLogMessage(String message) {
        if (stateListener != null) {
            String logMessage = Logger.formatLog("[SERVER]", message);
            stateListener.onLogMessage(logMessage);
        }
    }

    // Inner class to handle individual client connections
    public static class ClientHandler implements Runnable {
        private Socket socket;
        private TCPServer server;
        private String clientId;
        private String clientIp;
        private PrintWriter out;
        private BufferedReader in;
        private volatile boolean connected = true;

        public ClientHandler(Socket socket, TCPServer server) {
            this.socket = socket;
            this.server = server;
            this.clientIp = socket.getInetAddress().getHostAddress();
            this.clientId = "Client-" + System.nanoTime();
            
            try {
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            } catch (IOException e) {
                Logger.log("[SERVER]", "Error creating streams for client: " + e.getMessage());
                connected = false;
            }
        }

        @Override
        public void run() {
            try {
                server.registerClient(this);
                out.println("Welcome " + clientId);
                
                String inputLine;
                while (connected && (inputLine = in.readLine()) != null) {
                    Logger.log("[SERVER]", "Received from " + clientId + ": " + inputLine);
                    out.println("ACK: " + inputLine);
                }
            } catch (IOException e) {
                if (connected) {
                    Logger.log("[SERVER]", "Error reading from client: " + e.getMessage());
                }
            } finally {
                close();
            }
        }

        public void close() {
            if (!connected) {
                return;
            }
            connected = false;
            server.unregisterClient(this);
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                Logger.log("[SERVER]", "Error closing client socket: " + e.getMessage());
            }
        }

        public String getClientId() {
            return clientId;
        }

        public String getClientIp() {
            return clientIp;
        }

        public boolean isConnected() {
            return connected;
        }
    }
}

