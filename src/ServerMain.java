import server.RestartPolicy;
import server.TCPServer;
import server.ServerWatchdog;
import common.Config;
import common.Logger;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public class ServerMain extends JFrame {
    private TCPServer server;
    private ServerWatchdog watchdog;
    private RestartPolicy restartPolicy;
    
    private JLabel statusIndicator;
    private JCheckBox autoRestartCheckbox;
    private JLabel restartCounterLabel;
    private DefaultTableModel clientTableModel;
    private JTextArea logTextArea;
    private boolean watchdogStarted = false;

    public ServerMain() {
        setTitle("TCP Server");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 700);
        setLocationRelativeTo(null);
        
        initializeUI();
        setupServerComponents();
    }

    private void initializeUI() {
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        mainPanel.add(createTopPanel(), BorderLayout.NORTH);

        JPanel centerPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        centerPanel.add(createClientsPanel());
        centerPanel.add(createLogsPanel());
        mainPanel.add(centerPanel, BorderLayout.CENTER);

        mainPanel.add(createBottomPanel(), BorderLayout.SOUTH);

        this.setContentPane(mainPanel);
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 0));
        
        statusIndicator = new JLabel("●");
        statusIndicator.setFont(new Font("Arial", Font.BOLD, 20));
        statusIndicator.setForeground(Color.RED);
        panel.add(statusIndicator);
        
        panel.add(new JLabel("Puerto: " + Config.PORT));
        
        autoRestartCheckbox = new JCheckBox("Auto Restart");
        autoRestartCheckbox.setSelected(false);
        panel.add(autoRestartCheckbox);
        
        restartCounterLabel = new JLabel("Reinicios: 0 / " + Config.MAX_SERVER_RESTARTS);
        panel.add(restartCounterLabel);
        
        return panel;
    }

    private JPanel createClientsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Clientes Conectados"));
        
        String[] columnNames = {"ID Cliente", "IP", "Hora de conexión", "Estado"};
        clientTableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        
        JTable clientTable = new JTable(clientTableModel);
        clientTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        
        JScrollPane scrollPane = new JScrollPane(clientTable);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }

    private JPanel createLogsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Log del Servidor"));
        
        logTextArea = new JTextArea();
        logTextArea.setEditable(false);
        logTextArea.setFont(new Font("Courier New", Font.PLAIN, 11));
        
        JScrollPane scrollPane = new JScrollPane(logTextArea);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        
        JButton startButton = new JButton("Iniciar Servidor");
        startButton.addActionListener(e -> startServer());
        panel.add(startButton);
        
        JButton stopButton = new JButton("Apagar Servidor");
        stopButton.addActionListener(e -> stopServer());
        panel.add(stopButton);
        
        JButton clearLogButton = new JButton("Limpiar Log");
        clearLogButton.addActionListener(e -> logTextArea.setText(""));
        panel.add(clearLogButton);
        
        return panel;
    }

    private void setupServerComponents() {
        restartPolicy = new RestartPolicy(
            Config.MAX_SERVER_RESTARTS,
            Config.RESTART_COOLDOWN_MS,
            false
        );
        
        server = new TCPServer(Config.PORT);
        server.setStateListener(new TCPServer.ServerStateListener() {
            @Override
            public void onStateChanged(boolean isRunning) {
                updateStatusIndicator(isRunning);
            }

            @Override
            public void onClientConnected(String clientId, String ip, String timestamp) {
                SwingUtilities.invokeLater(() -> {
                    clientTableModel.addRow(new Object[]{clientId, ip, timestamp, "Activo"});
                });
            }

            @Override
            public void onClientDisconnected(String clientId) {
                SwingUtilities.invokeLater(() -> {
                    for (int i = 0; i < clientTableModel.getRowCount(); i++) {
                        if (clientTableModel.getValueAt(i, 0).equals(clientId)) {
                            clientTableModel.removeRow(i);
                            break;
                        }
                    }
                });
            }

            @Override
            public void onLogMessage(String message) {
                Logger.appendToTextArea(logTextArea, message);
            }
        });
    }

    private void createWatchdog() {
        watchdog = new ServerWatchdog(server, restartPolicy);
        watchdog.setListener(new ServerWatchdog.WatchdogListener() {
            @Override
            public void onRestartAttempt(int attempt, int maxAttempts) {
                String msg = "Intento de reinicio " + attempt + "/" + maxAttempts;
                Logger.appendToTextArea(logTextArea, Logger.formatLog("[WATCHDOG]", msg));
            }

            @Override
            public void onRestartSuccess() {
                updateRestartCounter();
                String msg = "Servidor reiniciado exitosamente";
                Logger.appendToTextArea(logTextArea, Logger.formatLog("[WATCHDOG]", msg));
            }

            @Override
            public void onRestartFailed() {
                String msg = "Fallo en el reinicio del servidor";
                Logger.appendToTextArea(logTextArea, Logger.formatLog("[WATCHDOG]", msg));
            }

            @Override
            public void onWatchdogLog(String message) {
                Logger.appendToTextArea(logTextArea, message);
            }
        });
    }

    private void startServer() {
        boolean autoRestart = autoRestartCheckbox.isSelected();
        restartPolicy.setAutoRestart(autoRestart);
        restartPolicy.reset();
        updateRestartCounter();
        
        server.start();
        
        if (!watchdogStarted) {
            createWatchdog();
            watchdog.start();
            watchdogStarted = true;
        }
    }

    private void stopServer() {
        server.shutdown();
    }

    private void updateStatusIndicator(boolean isRunning) {
        SwingUtilities.invokeLater(() -> {
            if (isRunning) {
                statusIndicator.setText("●");
                statusIndicator.setForeground(Color.GREEN);
            } else {
                statusIndicator.setText("●");
                statusIndicator.setForeground(Color.RED);
            }
        });
    }

    private void updateRestartCounter() {
        SwingUtilities.invokeLater(() -> {
            int count = restartPolicy.getCrashCount();
            restartCounterLabel.setText("Reinicios: " + count + " / " + Config.MAX_SERVER_RESTARTS);
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ServerMain frame = new ServerMain();
            frame.setVisible(true);
        });
    }
}

