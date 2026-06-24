package crawler.gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;


public class ClientApp extends JFrame {

    private static final int COLUMN_TASK_ID = 0;
    private static final int COLUMN_URL = 1;
    private static final int COLUMN_DEPTH = 2;
    private static final int COLUMN_STATUS = 3;

    private final UserConnection connection;

    private JTextField urlField;
    private JSpinner depthSpinner;
    private DefaultTableModel tableModel;
    private JTable table;

    public ClientApp(UserConnection connection) {
        super("Distributed Meowler - Client");
        this.connection = connection;
        buildUi();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(760, 460);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        Theme.styleWindowBackground(root);

        root.add(buildHeader(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 14));
        Theme.styleWindowBackground(center);
        center.add(buildInputPanel(), BorderLayout.NORTH);
        center.add(buildTablePanel(), BorderLayout.CENTER);
        center.add(buildHintLabel(), BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);

        setContentPane(root);
    }

    private JComponent buildHeader() {
        JPanel panel = new JPanel(new BorderLayout());
        Theme.styleWindowBackground(panel);

        JPanel titleBox = new JPanel();
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(titleBox);

        JLabel title = new JLabel("Meowler");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.ACCENT_DARK);

        String username = connection.getCurrentUsername();
        String roleText = connection.getCurrentRole() != null ? connection.getCurrentRole().name() : "";
        JLabel subtitle = new JLabel((username != null ? username : "Guest") + " · " + roleText);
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


    private void onLogout() {
        try {
            connection.close();
        } catch (IOException ignored) {
        }
        LoginWindow loginWindow = new LoginWindow(connection.getHost(), connection.getPort(), connection.getEncryptionKey());
        loginWindow.setVisible(true);
        dispose();
    }

    private JPanel buildInputPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        Theme.styleWindowBackground(panel);

        urlField = new JTextField();
        Theme.applyFieldStyle(urlField);
        urlField.addActionListener(e -> onAddTask());

        JLabel urlLabel = new JLabel("URL");
        urlLabel.setFont(Theme.FONT_LABEL);
        urlLabel.setForeground(Theme.TEXT_SECONDARY);
        urlLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 10));

        JPanel depthPanel = buildDepthPanel();

        JButton addButton = Theme.createPrimaryButton("Add to queue");
        addButton.addActionListener(e -> onAddTask());

        JPanel rightPanel = new JPanel(new BorderLayout(10, 0));
        Theme.styleWindowBackground(rightPanel);
        rightPanel.add(depthPanel, BorderLayout.WEST);
        rightPanel.add(addButton, BorderLayout.EAST);

        panel.add(urlLabel, BorderLayout.WEST);
        panel.add(urlField, BorderLayout.CENTER);
        panel.add(rightPanel, BorderLayout.EAST);

        return panel;
    }

    private JPanel buildDepthPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        Theme.styleWindowBackground(panel);

        JLabel depthLabel = new JLabel("Depth");
        depthLabel.setFont(Theme.FONT_LABEL);
        depthLabel.setForeground(Theme.TEXT_SECONDARY);

        depthSpinner = new JSpinner(new SpinnerNumberModel(0, 0, UserConnection.MAX_DEPTH_CHOICE, 1));
        depthSpinner.setFont(Theme.FONT_BODY);
        depthSpinner.setPreferredSize(new Dimension(60, 36));

        panel.add(depthLabel, BorderLayout.WEST);
        panel.add(depthSpinner, BorderLayout.CENTER);
        return panel;
    }

    private JScrollPane buildTablePanel() {
        tableModel = new DefaultTableModel(new Object[]{"Task ID", "URL", "Depth", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.setFont(Theme.FONT_BODY);
        table.setRowHeight(28);
        table.setBackground(Theme.WHITE);
        table.setForeground(Theme.TEXT_PRIMARY);
        table.setGridColor(Theme.BORDER);
        table.setSelectionBackground(Theme.CARD);
        table.setSelectionForeground(Theme.ACCENT_DARK);

        JTableHeader header = table.getTableHeader();
        header.setFont(Theme.FONT_LABEL);
        header.setBackground(Theme.ACCENT);
        header.setForeground(Theme.WHITE);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    onViewResult();
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(new Theme.RoundedBorder(14, Theme.BORDER));
        scrollPane.getViewport().setBackground(Theme.WHITE);
        return scrollPane;
    }

    private JLabel buildHintLabel() {
        JLabel hint = new JLabel("Tip: Double-click a row to view the meowl result");
        hint.setFont(Theme.FONT_LABEL);
        hint.setForeground(Theme.TEXT_SECONDARY);
        return hint;
    }

    private void onAddTask() {
        String url = urlField.getText().trim();
        if (url.isEmpty()) {
            return;
        }
        int depth = (Integer) depthSpinner.getValue();
        urlField.setEnabled(false);

        new SwingWorker<UserConnection.TaskSubmission, Void>() {
            @Override
            protected UserConnection.TaskSubmission doInBackground() throws IOException {
                return connection.addTask(url, depth);
            }

            @Override
            protected void done() {
                int taskId;
                String status;
                try {
                    UserConnection.TaskSubmission submission = get();
                    taskId = submission.taskId();
                    status = submission.status();
                } catch (Exception e) {
                    taskId = 0;
                    status = "Error: " + e.getMessage();
                }
                tableModel.addRow(new Object[]{taskId, url, depth, status});
                urlField.setText("");
                urlField.setEnabled(true);
                urlField.requestFocus();
            }
        }.execute();
    }


    private void onViewResult() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        int taskId = (Integer) tableModel.getValueAt(row, COLUMN_TASK_ID);
        String url = (String) tableModel.getValueAt(row, COLUMN_URL);

        if (taskId == 0) {
            JOptionPane.showMessageDialog(this,
                    "There is no id for this task (the request was rejected by the server).",
                    "Result is unable :(", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws IOException {
                return connection.getResult(taskId);
            }

            @Override
            protected void done() {
                String rawResult;
                try {
                    rawResult = get();
                } catch (Exception e) {
                    rawResult = "Query error: " + e.getMessage();
                }
                showResultDialog(url, rawResult);
            }
        }.execute();
    }

    private void showResultDialog(String url, String rawResult) {
        String message;
        if (rawResult.equals("NOT_FOUND")) {
            message = "The result is not yet ready (the task is in processing or not completed).";
        } else if (rawResult.startsWith("ERROR")) {
            message = rawResult;
        } else {
            String[] parts = rawResult.split("\\|\\|\\|", 2);
            String title = parts.length > 0 ? parts[0] : "";
            String links = (parts.length > 1 && !parts[1].isEmpty())
                    ? parts[1].replace(",", "\n")
                    : "(no links found)";
            message = "Title: " + title + "\n\nFound links:\n" + links;
        }

        JTextArea textArea = new JTextArea(message, 12, 50);
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        textArea.setFont(Theme.FONT_BODY);
        textArea.setBackground(Theme.WHITE);
        textArea.setForeground(Theme.TEXT_PRIMARY);
        JOptionPane.showMessageDialog(this, new JScrollPane(textArea),
                "Result: " + url, JOptionPane.PLAIN_MESSAGE);
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9876;
        String key = args.length > 2 ? args[2] : "meowmeowmeowmeow";

        SwingUtilities.invokeLater(() -> new LoginWindow(host, port, key).setVisible(true));
    }
}
