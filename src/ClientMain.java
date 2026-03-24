import client.TCPClient;
import common.Config;
import common.Logger;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class ClientMain extends JFrame {
    private final JSpinner clientCountSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 100, 1));
    private final JTextArea logArea = new JTextArea();

    private final DefaultTableModel tableModel = new DefaultTableModel(
        new Object[]{"ID", "Estado", "Worker que lo atendio", "Mensajes enviados", "Mensajes recibidos", "Ultimo ping", "Reintentos"},
        0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable clientTable = new JTable(tableModel);
    private final Map<String, TCPClient> clients = new LinkedHashMap<>();
    private final Map<String, Integer> rowIndexByClient = new LinkedHashMap<>();

    public ClientMain() {
        setTitle("TCP Clients");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 760);
        setLocationRelativeTo(null);
        initUi();
    }

    private void initUi() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        root.add(createTopPanel(), BorderLayout.NORTH);
        root.add(createCenterPanel(), BorderLayout.CENTER);
        root.add(createBottomPanel(), BorderLayout.SOUTH);

        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 12));

        clientTable.setRowHeight(24);
        clientTable.setDefaultRenderer(Object.class, new ClientStateRenderer());

        setContentPane(root);
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
        JButton connectButton = new JButton("Conectar Clientes");
        JButton disconnectButton = new JButton("Desconectar Todos");
        JButton clearHistoryButton = new JButton("Limpiar historial");

        connectButton.addActionListener(e -> connectClients());
        disconnectButton.addActionListener(e -> disconnectAll());
        clearHistoryButton.addActionListener(e -> clearHistory());

        panel.add(new JLabel("Numero de clientes:"));
        panel.add(clientCountSpinner);
        panel.add(new JLabel("Conectando a Balanceador: " + Config.HOST + ":" + Config.BALANCER_PORT));
        panel.add(connectButton);
        panel.add(disconnectButton);
        panel.add(clearHistoryButton);
        return panel;
    }

    private JPanel createCenterPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Tabla de clientes"));
        panel.add(new JScrollPane(clientTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Log general"));
        panel.add(new JScrollPane(logArea), BorderLayout.CENTER);
        panel.setPreferredSize(new Dimension(100, 260));
        return panel;
    }

    private void connectClients() {
        int amount = (Integer) clientCountSpinner.getValue();
        for (int i = 0; i < amount; i++) {
            TCPClient client = new TCPClient();
            String id = client.getClientId();
            clients.put(id, client);

            int row = tableModel.getRowCount();
            rowIndexByClient.put(id, row);
            tableModel.addRow(new Object[]{id, "DESCONECTADO", "-", 0, 0, "-", 0});

            client.setStateListener(new TCPClient.ClientStateListener() {
                @Override
                public void onStateChanged(String clientId, String state) {
                    updateCell(clientId, 1, state);
                }

                @Override
                public void onWorkerChanged(String clientId, String workerName) {
                    updateCell(clientId, 2, workerName);
                }

                @Override
                public void onCountersUpdated(String clientId, int sent, int received, String lastPing, int retries) {
                    updateCell(clientId, 3, sent);
                    updateCell(clientId, 4, received);
                    updateCell(clientId, 5, lastPing);
                    updateCell(clientId, 6, retries);
                }

                @Override
                public void onLogMessage(String message) {
                    Logger.appendToTextArea(logArea, message);
                }
            });

            new Thread(() -> {
                try {
                    Thread.sleep(120L * row);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                client.start();
            }, "client-launch-" + id).start();
        }
    }

    private void disconnectAll() {
        for (TCPClient client : clients.values()) {
            client.stop();
            updateCell(client.getClientId(), 1, "APAGADO");
        }
        clients.clear();
    }

    private void clearHistory() {
        disconnectAll();
        rowIndexByClient.clear();
        SwingUtilities.invokeLater(() -> tableModel.setRowCount(0));
    }

    private void updateCell(String clientId, int column, Object value) {
        Integer row = rowIndexByClient.get(clientId);
        if (row == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (row < tableModel.getRowCount()) {
                tableModel.setValueAt(value, row, column);
            }
        });
    }

    private static class ClientStateRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (isSelected) {
                return component;
            }
            String state = String.valueOf(table.getModel().getValueAt(table.convertRowIndexToModel(row), 1));
            switch (state) {
                case "CONECTADO":
                    component.setBackground(new Color(204, 255, 204));
                    break;
                case "REINTENTANDO":
                    component.setBackground(new Color(255, 244, 184));
                    break;
                case "TIMEOUT":
                    component.setBackground(new Color(255, 204, 204));
                    break;
                case "DESCONECTADO":
                    component.setBackground(new Color(230, 230, 230));
                    break;
                case "APAGADO":
                    component.setBackground(new Color(210, 210, 210));
                    break;
                default:
                    component.setBackground(Color.WHITE);
            }
            return component;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ClientMain frame = new ClientMain();
            frame.setVisible(true);
        });
    }
}
