package server;

import common.Config;
import common.Logger;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class WorkerServer {
    private final int workerId;
    private final int port;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger clientsServed = new AtomicInteger(0);

    private ServerSocket serverSocket;
    private ExecutorService clientPool;
    private Thread acceptThread;

    public WorkerServer(int workerId, int port) {
        this.workerId = workerId;
        this.port = port;
        this.clientPool = Executors.newCachedThreadPool();
    }

    public synchronized boolean start() {
        if (running.get()) {
            return true;
        }
        try {
            if (clientPool == null || clientPool.isShutdown()) {
                clientPool = Executors.newCachedThreadPool();
            }
            serverSocket = new ServerSocket(port, Config.WORKER_BACKLOG);
            running.set(true);
            Logger.log(prefix(), "Iniciado en puerto " + port);

            acceptThread = new Thread(this::acceptLoop, "worker-" + workerId + "-accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
            return true;
        } catch (IOException e) {
            Logger.log(prefix(), "No se pudo iniciar: " + e.getMessage());
            running.set(false);
            return false;
        }
    }

    public synchronized void stop() {
        if (!running.get()) {
            return;
        }
        running.set(false);
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            Logger.log(prefix(), "Error cerrando socket: " + e.getMessage());
        }
        if (acceptThread != null) {
            acceptThread.interrupt();
        }
        clientPool.shutdownNow();
        Logger.log(prefix(), "Detenido");
    }

    public int getPort() {
        return port;
    }

    public int getWorkerId() {
        return workerId;
    }

    public boolean isRunning() {
        return running.get();
    }

    public int getClientsServed() {
        return clientsServed.get();
    }

    private void acceptLoop() {
        while (running.get()) {
            try {
                Socket socket = serverSocket.accept();
                clientsServed.incrementAndGet();
                clientPool.submit(() -> handleConnection(socket));
            } catch (IOException e) {
                if (running.get()) {
                    Logger.log(prefix(), "Error aceptando conexion: " + e.getMessage());
                }
            }
        }
    }

    private void handleConnection(Socket socket) {
        String source = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
        try (Socket client = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream()));
             PrintWriter out = new PrintWriter(client.getOutputStream(), true)) {

            String line;
            while (running.get() && (line = in.readLine()) != null) {
                Logger.log(prefix(), "Procesando de " + source + " -> " + line);
                out.println("Respuesta de WorkerServer-" + workerId + " | Puerto " + port + " | msg: " + line);
            }
        } catch (IOException e) {
            if (running.get()) {
                Logger.log(prefix(), "Conexion finalizada con error: " + e.getMessage());
            }
        }
    }

    private String prefix() {
        return "[WORKER-" + workerId + "]";
    }
}

