package balancer;

import server.WorkerServer;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class RoundRobinStrategy implements BalancerStrategy {
    private final AtomicInteger index = new AtomicInteger(0);

    @Override
    public WorkerServer selectServer(List<WorkerServer> activeServers) {
        if (activeServers == null || activeServers.isEmpty()) {
            return null;
        }
        int next = Math.floorMod(index.getAndIncrement(), activeServers.size());
        return activeServers.get(next);
    }
}

