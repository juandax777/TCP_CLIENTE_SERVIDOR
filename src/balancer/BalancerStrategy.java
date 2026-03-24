package balancer;

import server.WorkerServer;

import java.util.List;

public interface BalancerStrategy {
    WorkerServer selectServer(List<WorkerServer> activeServers);
}

