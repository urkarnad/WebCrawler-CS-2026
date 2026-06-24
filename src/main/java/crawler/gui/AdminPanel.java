package crawler.gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;


public class AdminPanel extends JFrame {

    private final UserConnection connection;

    private DefaultTableModel workersTableModel;
    private JTable workersTable;
    private JTextField blacklistField;
    private JLabel blacklistStatusLabel;
    private JLabel statsLabel;

    public AdminPanel(UserConnection connection) {
        super("Distributed Meowler - Admin Panel");
        this.connection = connection;
        buildUi();
        refreshWorkers();
        refreshStats();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(820, 600);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        Theme.styleWindowBackground(root);

        root.add(buildHeader(), BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(center);
        center.add(buildStatsSection());
        center.add(Box.createVerticalStrut(16));
        center.add(buildWorkersSection());
        center.add(Box.createVerticalStrut(16));
        center.add(buildBlacklistSection());

        root.add(center, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JComponent buildHeader() {
        JPanel panel = new JPanel(new BorderLayout());
        Theme.styleWindowBackground(panel);

        JPanel titleBox = new JPanel();
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(titleBox);

        JLabel title = new JLabel("Admin Panel");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.ACCENT_DARK);

        JLabel subtitle = new JLabel(connection.getCurrentUsername() + " · ADMIN");
        subtitle.setFont(Theme.FONT_SUBTITLE);
        subtitle.setForeground(Theme.TEXT_SECONDARY);

        titleBox.add(title);
        titleBox.add(Box.createVerticalStrut(4));
        titleBox.add(subtitle);

        JButton logoutButton = Theme.createLinkButton("Logout");
        logoutButton.addActionListener(e -> onLogout());

        panel.add(titleBox, BorderLayout.WEST);
        panel.add(logoutButton, BorderLayout.EAST);
        return panel;
    }

    private JComponent buildStatsSection() {
        JPanel panel = new JPanel(new BorderLayout(10, 8));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        JLabel sectionTitle = new JLabel("Statistics");
        sectionTitle.setFont(Theme.FONT_LABEL);
        sectionTitle.setForeground(Theme.TEXT_SECONDARY);

        statsLabel = new JLabel("Loading...");
        statsLabel.setFont(Theme.FONT_BODY);
        statsLabel.setForeground(Theme.TEXT_PRIMARY);

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        card.add(statsLabel, BorderLayout.CENTER);

        JButton refreshButton = Theme.createLinkButton("Refresh");
        refreshButton.addActionListener(e -> refreshStats());
        card.add(refreshButton, BorderLayout.EAST);

        panel.add(sectionTitle, BorderLayout.NORTH);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildWorkersSection() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel headerRow = new JPanel(new BorderLayout());
        Theme.styleWindowBackground(headerRow);

        JLabel sectionTitle = new JLabel("Active Workers");
        sectionTitle.setFont(Theme.FONT_LABEL);
        sectionTitle.setForeground(Theme.TEXT_SECONDARY);

        JButton refreshButton = Theme.createLinkButton("Refresh");
        refreshButton.addActionListener(e -> refreshWorkers());

        headerRow.add(sectionTitle, BorderLayout.WEST);
        headerRow.add(refreshButton, BorderLayout.EAST);

        workersTableModel = new DefaultTableModel(new Object[]{"Worker ID"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        workersTable = new JTable(workersTableModel);
        workersTable.setFont(Theme.FONT_BODY);
        workersTable.setRowHeight(26);
        workersTable.setBackground(Theme.WHITE);
        workersTable.setForeground(Theme.TEXT_PRIMARY);
        workersTable.setGridColor(Theme.BORDER);
        workersTable.setSelectionBackground(Theme.CARD);
        workersTable.setSelectionForeground(Theme.ACCENT_DARK);
        workersTable.getTableHeader().setFont(Theme.FONT_LABEL);
        workersTable.getTableHeader().setBackground(Theme.ACCENT);
        workersTable.getTableHeader().setForeground(Theme.WHITE);

        JScrollPane scrollPane = new JScrollPane(workersTable);
        scrollPane.setBorder(new Theme.RoundedBorder(14, Theme.BORDER));
        scrollPane.setPreferredSize(new Dimension(0, 160));

        JButton kickButton = Theme.createPrimaryButton("Disable selected");
        kickButton.addActionListener(e -> onKickSelectedWorker());

        JPanel bottomRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        Theme.styleWindowBackground(bottomRow);
        bottomRow.add(kickButton);

        panel.add(headerRow, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(bottomRow, BorderLayout.SOUTH);
        return panel;
    }

    private JComponent buildBlacklistSection() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sectionTitle = new JLabel("Domain blacklist");
        sectionTitle.setFont(Theme.FONT_LABEL);
        sectionTitle.setForeground(Theme.TEXT_SECONDARY);
        sectionTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel inputRow = new JPanel(new BorderLayout(10, 0));
        Theme.styleWindowBackground(inputRow);
        inputRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        inputRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        blacklistField = new JTextField();
        Theme.applyFieldStyle(blacklistField);
        blacklistField.addActionListener(e -> onAddToBlacklist());

        JButton addButton = Theme.createPrimaryButton("Add to blacklist");
        addButton.addActionListener(e -> onAddToBlacklist());

        inputRow.add(blacklistField, BorderLayout.CENTER);
        inputRow.add(addButton, BorderLayout.EAST);

        blacklistStatusLabel = new JLabel(" ");
        blacklistStatusLabel.setFont(Theme.FONT_LABEL);
        blacklistStatusLabel.setForeground(Theme.TEXT_SECONDARY);
        blacklistStatusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(sectionTitle);
        panel.add(Box.createVerticalStrut(8));
        panel.add(inputRow);
        panel.add(Box.createVerticalStrut(6));
        panel.add(blacklistStatusLabel);
        return panel;
    }

    private void refreshWorkers() {
        new SwingWorker<java.util.List<String>, Void>() {
            @Override
            protected java.util.List<String> doInBackground() throws IOException {
                return connection.getWorkers();
            }

            @Override
            protected void done() {
                try {
                    java.util.List<String> workers = get();
                    workersTableModel.setRowCount(0);
                    for (String workerId : workers) {
                        workersTableModel.addRow(new Object[]{workerId});
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(AdminPanel.this,
                            "Failed to get list of workers: " + e.getMessage(),
                            "Error ", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void onKickSelectedWorker() {
        int row = workersTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "First, select a worker in the table.",
                    "Nothing chosen", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String workerId = (String) workersTableModel.getValueAt(row, 0);

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws IOException {
                return connection.kickWorker(workerId);
            }

            @Override
            protected void done() {
                try {
                    String result = get();
                    JOptionPane.showMessageDialog(AdminPanel.this,
                            result.equals("KICKED") ? "The worker is disabled." : "The worker was not found (perhaps he has already disconnected himself).",
                            "Result", JOptionPane.INFORMATION_MESSAGE);
                    refreshWorkers();
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(AdminPanel.this,
                            "Error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void onAddToBlacklist() {
        String domain = blacklistField.getText().trim();
        if (domain.isEmpty()) {
            return;
        }
        blacklistField.setEnabled(false);

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws IOException {
                return connection.addToBlacklist(domain);
            }

            @Override
            protected void done() {
                blacklistField.setEnabled(true);
                try {
                    String result = get();
                    blacklistStatusLabel.setForeground(result.equals("ADDED") ? Theme.TEXT_SECONDARY : Theme.ERROR);
                    blacklistStatusLabel.setText(result.equals("ADDED")
                            ? "Added to the blacklist: " + domain
                            : result);
                    if (result.equals("ADDED")) {
                        blacklistField.setText("");
                    }
                } catch (Exception e) {
                    blacklistStatusLabel.setForeground(Theme.ERROR);
                    blacklistStatusLabel.setText("Error: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void refreshStats() {
        new SwingWorker<UserConnection.Stats, Void>() {
            @Override
            protected UserConnection.Stats doInBackground() throws IOException {
                return connection.getStats();
            }

            @Override
            protected void done() {
                try {
                    UserConnection.Stats stats = get();
                    statsLabel.setText(String.format(
                            "<html>Tasks are waiting: <b>%d</b>, are performed: <b>%d</b>, finished: <b>%d</b>, failed: <b>%d</b>"
                                    + "<br>Active workers: <b>%d</b> · Domain in the blacklist: <b>%d</b></html>",
                            stats.pending(), stats.running(), stats.done(), stats.failed(),
                            stats.activeWorkers(), stats.blacklistSize()));
                } catch (Exception e) {
                    statsLabel.setText("Error loading statistics: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void onLogout() {
        try {
            connection.close();
        } catch (IOException ignored) {
        }
        LoginWindow loginWindow = new LoginWindow(connection.getHost(), connection.getPort(), connection.getEncryptionKey());
        loginWindow.setVisible(true);
        dispose();
    }
}
