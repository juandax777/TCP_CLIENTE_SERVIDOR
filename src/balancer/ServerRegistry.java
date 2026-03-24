package balancer;

import common.Logger;
import server.RestartPolicy;
import server.WorkerServer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class ServerRegistry {
    public enum ServerState {
        ACTIVO,
        CAIDO,
        REINICIANDO,
        MANUAL_APAGADO
    }

    public interface RegistryListener {
        void onServerChanged(ServerInfo info);
    }

    public static class ServerInfo {
        private final WorkerServer worker;
        private final RestartPolicy restartPolicy;
        private final AtomicInteger clientsHandled = new AtomicInteger(0);
        private volatile ServerState state = ServerState.CAIDO;
        private volatile boolean manualDown;

        public ServerInfo(WorkerServer worker, RestartPolicy restartPolicy) {
            this.worker = worker;
            this.restartPolicy = restartPolicy;
        }

        public WorkerServer getWorker() {
            return worker;
        }

        public RestartPolicy getRestartPolicy() {
            return restartPolicy;
        }

        public int getClientsHandled() {
            return clientsHandled.get();
        }

        public int incrementClientsHandled() {
            return clientsHandled.incrementAndGet();
        }

        public ServerState getState() {
            return state;
        }

        public void setState(ServerState state) {
            this.state = state;
        }

        public boolean isManualDown() {
            return manualDown;
        }

        public void setManualDown(boolean manualDown) {
            this.manualDown = manualDown;
        }
    }

    private final Map<Integer, ServerInfo> servers = new ConcurrentHashMap<>();
    private final List<RegistryListener> listeners = new CopyOnWriteArrayList<>();

    public void addListener(RegistryListener listener) {
        listeners.add(listener);
    }

    public void register(WorkerServer worker, RestartPolicy restartPolicy) {
        ServerInfo info = new ServerInfo(worker, restartPolicy);
        info.setState(worker.isRunning() ? ServerState.ACTIVO : ServerState.CAIDO);
        servers.put(worker.getWorkerId(), info);
        notifyListeners(info);
    }

    public void markDown(int workerId) {
        ServerInfo info = servers.get(workerId);
        if (info != null && info.isManualDown()) {
            changeState(workerId, ServerState.MANUAL_APAGADO);
            return;
        }
        changeState(workerId, ServerState.CAIDO);
    }

    public void markUp(int workerId) {
        ServerInfo info = servers.get(workerId);
        if (info != null) {
            info.setManualDown(false);
        }
        changeState(workerId, ServerState.ACTIVO);
    }

    public void markRestarting(int workerId) {
        ServerInfo info = servers.get(workerId);
        if (info != null && info.isManualDown()) {
            return;
        }
        changeState(workerId, ServerState.REINICIANDO);
    }

    public void markManualDown(int workerId) {
        ServerInfo info = servers.get(workerId);
        if (info == null) {
            return;
        }
        info.setManualDown(true);
        changeState(workerId, ServerState.MANUAL_APAGADO);
    }

    public void clearManualDown(int workerId) {
        ServerInfo info = servers.get(workerId);
        if (info == null) {
            return;
        }
        info.setManualDown(false);
        notifyListeners(info);
    }

    public void recordHandled(int workerId) {
        ServerInfo info = servers.get(workerId);
        if (info != null) {
            info.incrementClientsHandled();
            notifyListeners(info);
        }
    }

    public List<WorkerServer> getActiveServers() {
        List<WorkerServer> active = new ArrayList<>();
        for (ServerInfo info : servers.values()) {
            if (info.getState() == ServerState.ACTIVO && info.getWorker().isRunning()) {
                active.add(info.getWorker());
            }
        }
        active.sort(Comparator.comparingInt(WorkerServer::getWorkerId));
        return active;
    }

    public List<ServerInfo> getAll() {
        List<ServerInfo> all = new ArrayList<>(servers.values());
        all.sort(Comparator.comparingInt(info -> info.getWorker().getWorkerId()));
        return all;
    }

    public ServerInfo getByWorkerId(int workerId) {
        return servers.get(workerId);
    }

    public void clear() {
        servers.clear();
    }

    public void setAutoRestart(int workerId, boolean enabled) {
        ServerInfo info = servers.get(workerId);
        if (info != null) {
            info.getRestartPolicy().setAutoRestart(enabled);
            notifyListeners(info);
        }
    }

    private void changeState(int workerId, ServerState newState) {
        ServerInfo info = servers.get(workerId);
        if (info == null) {
            return;
        }
        ServerState previous = info.getState();
        if (previous != newState) {
            Logger.log("[BALANCER]", "Worker-" + workerId + " cambia estado: " + previous + " -> " + newState);
            info.setState(newState);
            notifyListeners(info);
        }
    }

    private void notifyListeners(ServerInfo info) {
        for (RegistryListener listener : listeners) {
            listener.onServerChanged(info);
        }
    }
}

