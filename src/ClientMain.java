import client.TCPClient;
import common.Config;
import common.Logger;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

public class ClientMain extends JFrame {
    private Map<String, TCPClient> clients = new HashMap<>();
    private Map<String, String> clientStates = new HashMap<>();
    private Map<String, Integer> clientRetries = new HashMap<>();
    
    private JSpinner clientCountSpinner;
    private DefaultTableModel clientTableModel;
    private JTextArea logTextArea;

    public ClientMain() {
        setTitle("TCP Clients");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 700);
        setLocationRelativeTo(null);
        
        initializeUI();
    }

    private void initializeUI() {
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Top Panel - Configuration
        JPanel topPanel = createTopPanel();
        mainPanel.add(topPanel, BorderLayout.NORTH);

        // Center Panel - Client Table
        JPanel clientPanel = createClientPanel();
        mainPanel.add(clientPanel, BorderLayout.CENTER);

        // Bottom Panel - Logs and Buttons
        JPanel bottomPanel = createBottomPanel();
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);

        this.setContentPane(mainPanel);
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 0));
        
        panel.add(new JLabel("Número de clientes:"));
        
        clientCountSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 50, 1));
        clientCountSpinner.setPreferredSize(new Dimension(50, 25));
        panel.add(clientCountSpinner);
        
        panel.add(new JLabel("Host: localhost  Puerto: " + Config.PORT));
        
        return panel;
    }

    private JPanel createClientPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Estado de Clientes"));
        
        String[] columnNames = {"ID", "Estado", "Intentos", "Último Intento", "Mensaje"};
        clientTableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        
        JTable clientTable = new JTable(clientTableModel);
        clientTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        clientTable.setDefaultRenderer(Object.class, new ClientTableCellRenderer());
        clientTable.setRowHeight(25);
        
        JScrollPane scrollPane = new JScrollPane(clientTable);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }

    private JPanel createBottomPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout(10, 0));
        
        // Logs panel
        JPanel logsPanel = new JPanel(new BorderLayout());
        logsPanel.setBorder(BorderFactory.createTitledBorder("Log General"));
        logTextArea = new JTextArea();
        logTextArea.setEditable(false);
        logTextArea.setFont(new Font("Courier New", Font.PLAIN, 11));
        JScrollPane scrollPane = new JScrollPane(logTextArea);
        logsPanel.add(scrollPane, BorderLayout.CENTER);
        mainPanel.add(logsPanel, BorderLayout.CENTER);
        
        // Buttons panel
        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        
        JButton connectButton = new JButton("Conectar Clientes");
        connectButton.addActionListener(e -> connectClients());
        buttonsPanel.add(connectButton);
        
        JButton disconnectButton = new JButton("Desconectar Todos");
        disconnectButton.addActionListener(e -> disconnectAll());
        buttonsPanel.add(disconnectButton);
        
        JButton clearLogButton = new JButton("Limpiar Log");
        clearLogButton.addActionListener(e -> logTextArea.setText(""));
        buttonsPanel.add(clearLogButton);
        
        mainPanel.add(buttonsPanel, BorderLayout.SOUTH);
        
        return mainPanel;
    }

    private void connectClients() {
        // Clear previous clients
        disconnectAll();
        
        int numClients = (Integer) clientCountSpinner.getValue();
        clientTableModel.setRowCount(0);
        clients.clear();
        clientStates.clear();
        clientRetries.clear();
        
        for (int i = 0; i < numClients; i++) {
            TCPClient client = new TCPClient();
            String clientId = client.getClientId();
            clients.put(clientId, client);
            clientStates.put(clientId, "DESCONECTADO");
            clientRetries.put(clientId, 0);
            
            // Add row to table
            SwingUtilities.invokeLater(() -> {
                clientTableModel.addRow(new Object[]{clientId, "DESCONECTADO", 0, Logger.getTimestamp(), ""});
            });
            
            // Set up listener
            client.setStateListener(new TCPClient.ClientStateListener() {
                @Override
                public void onStateChanged(String state) {
                    clientStates.put(clientId, state);
                    updateTableRow(clientId);
                }

                @Override
                public void onLogMessage(String message) {
                    Logger.appendToTextArea(logTextArea, message);
                }

                @Override
                public void onRetryAttempt(int attempt, int maxAttempts) {
                    clientRetries.put(clientId, clientRetries.getOrDefault(clientId, 0) + 1);
                    updateTableRow(clientId);
                }

                @Override
                public void onConnectionStateChanged(boolean isConnected) {
                    updateTableRow(clientId);
                }
            });
            
            // Start connection in a separate thread
            final int index = i;
            new Thread(() -> {
                try {
                    Thread.sleep(100 * index); // Stagger connections
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                client.connect();
                client.start();
            }).start();
        }
    }

    private void updateTableRow(String clientId) {
        SwingUtilities.invokeLater(() -> {
            for (int i = 0; i < clientTableModel.getRowCount(); i++) {
                if (clientTableModel.getValueAt(i, 0).equals(clientId)) {
                    String state = clientStates.getOrDefault(clientId, "DESCONECTADO");
                    int retries = clientRetries.getOrDefault(clientId, 0);
                    clientTableModel.setValueAt(state, i, 1);
                    clientTableModel.setValueAt(retries, i, 2);
                    clientTableModel.setValueAt(Logger.getTimestamp(), i, 3);
                    break;
                }
            }
        });
    }

    private void disconnectAll() {
        for (TCPClient client : clients.values()) {
            client.disconnect();
        }
        clients.clear();
        clientTableModel.setRowCount(0);
    }

    // Custom cell renderer for row colors
    private class ClientTableCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, 
                boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            
            if (!isSelected) {
                String state = (String) table.getValueAt(row, 1);
                switch (state) {
                    case "CONECTADO":
                        c.setBackground(new Color(200, 255, 200));
                        break;
                    case "REINTENTANDO":
                        c.setBackground(new Color(255, 255, 200));
                        break;
                    case "TIMEOUT":
                        c.setBackground(new Color(255, 200, 200));
                        break;
                    case "DESCONECTADO":
                        c.setBackground(new Color(220, 220, 220));
                        break;
                    default:
                        c.setBackground(Color.WHITE);
                }
            } else {
                c.setBackground(table.getSelectionBackground());
            }
            
            return c;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ClientMain frame = new ClientMain();
            frame.setVisible(true);
        });
    }
}

