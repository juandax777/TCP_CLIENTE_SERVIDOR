import balancer.*;
import common.Config;
import common.Logger;
import server.RestartPolicy;
import server.ServerWatchdog;
import server.WorkerServer;

import javax.swing.*;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

public class ServerMain extends JFrame {
    private final JLabel balancerStatus = new JLabel("\uD83D\uDD34 Detenido");
    private final JLabel balancerPortInfo = new JLabel("Balanceador escuchando en puerto " + Config.BALANCER_PORT);
    private final JComboBox<String> strategyCombo = new JComboBox<>(new String[]{"Round Robin"});
    private final JSpinner workerCountSpinner = new JSpinner(new SpinnerNumberModel(Config.DEFAULT_NUM_WORKERS, 1, 100, 1));
    private final JTextArea balancerLogArea = new JTextArea();
    private final JTextArea watchdogLogArea = new JTextArea();
    private final JComboBox<String> workerSelector = new JComboBox<>();

    private final DefaultTableModel workerTableModel = new DefaultTableModel(
        new Object[]{"ID", "Puerto", "Estado", "Clientes atendidos", "Reinicios", "Auto Restart"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return column == 5;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 5) {
                return Boolean.class;
            }
            return Object.class;
        }
    };

    private final JTable workerTable = new JTable(workerTableModel);

    private final ServerRegistry registry = new ServerRegistry();
    private final LoadBalancer loadBalancer = new LoadBalancer(registry, new RoundRobinStrategy());
    private final ServerWatchdog watchdog = new ServerWatchdog(registry);
    private final List<WorkerServer> workers = new ArrayList<>();

    private boolean systemRunning;

    public ServerMain() {
        setTitle("TCP Load Balancer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 780);
        setLocationRelativeTo(null);

        setupListeners();
        initUi();
        initializeInfrastructure((Integer) workerCountSpinner.getValue());
        hookEvents();
    }

    private void setupListeners() {
        registry.addListener(info -> SwingUtilities.invokeLater(() -> upsertWorkerRow(info)));

        loadBalancer.setListener(new LoadBalancer.BalancerListener() {
            @Override
            public void onStateChanged(boolean running) {
                SwingUtilities.invokeLater(() -> setBalancerState(running));
            }

            @Override
            public void onRoutingDecision(String message) {
                Logger.appendToTextArea(balancerLogArea, message);
            }

            @Override
            public void onLog(String message) {
                Logger.appendToTextArea(balancerLogArea, message);
            }
        });

        watchdog.setListener(message -> Logger.appendToTextArea(watchdogLogArea, message));
    }

    private void initializeInfrastructure(int requestedWorkers) {
        workers.clear();
        registry.clear();

        int[] ports = Config.buildWorkerPorts(requestedWorkers);
        for (int i = 0; i < ports.length; i++) {
            int workerId = i + 1;
            WorkerServer worker = new WorkerServer(workerId, ports[i]);
            RestartPolicy policy = new RestartPolicy(Config.MAX_SERVER_RESTARTS, Config.RESTART_COOLDOWN_MS, true);
            workers.add(worker);
            registry.register(worker, policy);
        }
        refreshWorkerTable();
    }

    private void initUi() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        root.add(createTopPanel(), BorderLayout.NORTH);
        root.add(createCenterPanel(), BorderLayout.CENTER);
        root.add(createBottomPanel(), BorderLayout.SOUTH);

        balancerLogArea.setEditable(false);
        watchdogLogArea.setEditable(false);
        balancerLogArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        watchdogLogArea.setFont(new Font("Consolas", Font.PLAIN, 12));

        workerTable.setRowHeight(25);
        workerTable.setDefaultRenderer(Object.class, new WorkerStateRenderer());

        refreshWorkerTable();
        setContentPane(root);
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
        JButton startBtn = new JButton("Iniciar Sistema");
        JButton stopBtn = new JButton("Detener Sistema");

        startBtn.addActionListener(e -> startSystem());
        stopBtn.addActionListener(e -> stopSystem());

        panel.add(balancerStatus);
        panel.add(balancerPortInfo);
        panel.add(startBtn);
        panel.add(stopBtn);
        panel.add(new JLabel("Estrategia:"));
        strategyCombo.setEnabled(false);
        panel.add(strategyCombo);
        panel.add(new JLabel("Workers:"));
        workerCountSpinner.setPreferredSize(new Dimension(70, 26));
        panel.add(workerCountSpinner);
        return panel;
    }

    private JPanel createCenterPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        JScrollPane tableScroll = new JScrollPane(workerTable);

        JPanel sideButtons = new JPanel(new GridLayout(2, 1, 0, 8));
        JButton shutdownBtn = new JButton("Apagar Worker seleccionado");
        JButton restartBtn = new JButton("Reiniciar Worker seleccionado");
        shutdownBtn.addActionListener(e -> shutdownSelectedWorker());
        restartBtn.addActionListener(e -> restartSelectedWorker());
        sideButtons.add(shutdownBtn);
        sideButtons.add(restartBtn);

        JPanel right = new JPanel(new BorderLayout(0, 8));
        JPanel selectorPanel = new JPanel(new BorderLayout());
        selectorPanel.add(new JLabel("Worker:"), BorderLayout.NORTH);
        selectorPanel.add(workerSelector, BorderLayout.CENTER);
        right.add(selectorPanel, BorderLayout.NORTH);
        right.add(sideButtons, BorderLayout.CENTER);

        panel.add(tableScroll, BorderLayout.CENTER);
        panel.add(right, BorderLayout.EAST);
        return panel;
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 2, 10, 10));

        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(BorderFactory.createTitledBorder("Log del Balanceador"));
        left.add(new JScrollPane(balancerLogArea), BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout());
        right.setBorder(BorderFactory.createTitledBorder("Log del Watchdog"));
        right.add(new JScrollPane(watchdogLogArea), BorderLayout.CENTER);

        panel.add(left);
        panel.add(right);
        panel.setPreferredSize(new Dimension(100, 280));
        return panel;
    }

    private void hookEvents() {
        workerTableModel.addTableModelListener(e -> {
            if (e.getType() != TableModelEvent.UPDATE || e.getColumn() != 5) {
                return;
            }
            int row = e.getFirstRow();
            Object idValue = workerTableModel.getValueAt(row, 0);
            Object autoValue = workerTableModel.getValueAt(row, 5);
            if (idValue == null || autoValue == null) {
                return;
            }
            int workerId = Integer.parseInt(idValue.toString().replace("Worker-", ""));
            registry.setAutoRestart(workerId, (Boolean) autoValue);
        });
    }

    private void startSystem() {
        if (systemRunning) {
            return;
        }

        int workerCount = (Integer) workerCountSpinner.getValue();
        initializeInfrastructure(workerCount);

        for (WorkerServer worker : workers) {
            registry.clearManualDown(worker.getWorkerId());
            boolean started = worker.start();
            if (started) {
                registry.markUp(worker.getWorkerId());
            } else {
                registry.markDown(worker.getWorkerId());
            }
        }
        watchdog.startWatchdog();
        loadBalancer.start();
        workerCountSpinner.setEnabled(false);
        systemRunning = true;
    }

    private void stopSystem() {
        if (!systemRunning) {
            return;
        }
        loadBalancer.stop();
        watchdog.stopWatchdog();
        for (WorkerServer worker : workers) {
            worker.stop();
            registry.markDown(worker.getWorkerId());
        }
        setBalancerState(false);
        workerCountSpinner.setEnabled(true);
        systemRunning = false;
    }

    private void shutdownSelectedWorker() {
        int workerId = resolveSelectedWorkerId();
        if (workerId < 0) {
            return;
        }
        WorkerServer worker = findWorker(workerId);
        if (worker != null) {
            worker.stop();
            registry.markManualDown(workerId);
            Logger.appendToTextArea(watchdogLogArea, Logger.formatLog("[WATCHDOG]", "Apagado manual Worker-" + workerId));
        }
    }

    private void restartSelectedWorker() {
        int workerId = resolveSelectedWorkerId();
        if (workerId < 0) {
            return;
        }
        WorkerServer worker = findWorker(workerId);
        if (worker != null) {
            worker.stop();
            registry.clearManualDown(workerId);
            registry.markRestarting(workerId);
            new Thread(() -> {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                boolean started = worker.start();
                if (started) {
                    registry.markUp(workerId);
                } else {
                    registry.markDown(workerId);
                }
            }, "manual-restart-worker-" + workerId).start();
        }
    }

    private int parseWorkerId(Object value) {
        return Integer.parseInt(value.toString().replace("Worker-", ""));
    }

    private int resolveSelectedWorkerId() {
        String selected = (String) workerSelector.getSelectedItem();
        if (selected != null && selected.startsWith("Worker-")) {
            return parseWorkerId(selected);
        }
        int row = workerTable.getSelectedRow();
        if (row < 0) {
            return -1;
        }
        int modelRow = workerTable.convertRowIndexToModel(row);
        return parseWorkerId(workerTableModel.getValueAt(modelRow, 0));
    }

    private WorkerServer findWorker(int workerId) {
        for (WorkerServer worker : workers) {
            if (worker.getWorkerId() == workerId) {
                return worker;
            }
        }
        return null;
    }

    private void setBalancerState(boolean running) {
        balancerStatus.setText(running ? "\uD83D\uDFE2 Activo" : "\uD83D\uDD34 Detenido");
    }

    private void refreshWorkerTable() {
        SwingUtilities.invokeLater(() -> {
            workerTableModel.setRowCount(0);
            workerSelector.removeAllItems();
            for (ServerRegistry.ServerInfo info : registry.getAll()) {
                workerTableModel.addRow(buildRow(info));
                workerSelector.addItem("Worker-" + info.getWorker().getWorkerId());
            }
        });
    }

    private Object[] buildRow(ServerRegistry.ServerInfo info) {
        return new Object[]{
            "Worker-" + info.getWorker().getWorkerId(),
            info.getWorker().getPort(),
            info.getState().name(),
            info.getClientsHandled(),
            info.getRestartPolicy().getRestartCount(),
            info.getRestartPolicy().isAutoRestart()
        };
    }

    private void upsertWorkerRow(ServerRegistry.ServerInfo info) {
        String id = "Worker-" + info.getWorker().getWorkerId();
        ensureWorkerInSelector(id);
        for (int row = 0; row < workerTableModel.getRowCount(); row++) {
            if (id.equals(workerTableModel.getValueAt(row, 0))) {
                Object[] values = buildRow(info);
                for (int c = 0; c < values.length; c++) {
                    workerTableModel.setValueAt(values[c], row, c);
                }
                return;
            }
        }
        workerTableModel.addRow(buildRow(info));
    }

    private void ensureWorkerInSelector(String workerId) {
        for (int i = 0; i < workerSelector.getItemCount(); i++) {
            if (workerId.equals(workerSelector.getItemAt(i))) {
                return;
            }
        }
        workerSelector.addItem(workerId);
    }

    private static class WorkerStateRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (isSelected) {
                return component;
            }
            String state = String.valueOf(table.getModel().getValueAt(table.convertRowIndexToModel(row), 2));
            switch (state) {
                case "ACTIVO":
                    component.setBackground(new Color(204, 255, 204));
                    break;
                case "CAIDO":
                    component.setBackground(new Color(255, 204, 204));
                    break;
                case "REINICIANDO":
                    component.setBackground(new Color(255, 244, 184));
                    break;
                case "MANUAL_APAGADO":
                    component.setBackground(new Color(215, 215, 215));
                    break;
                default:
                    component.setBackground(Color.WHITE);
            }
            return component;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ServerMain frame = new ServerMain();
            frame.setVisible(true);
        });
    }
}
