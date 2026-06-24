package crawler.gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;


public class ClientApp extends JFrame {

    private static final int COLUMN_TASK_ID = 0;
    private static final int COLUMN_URL = 1;
    private static final int COLUMN_DEPTH = 2;
    private static final int COLUMN_STATUS = 3;

    private final UserConnection connection;

    private JTextField urlField;
    private JSpinner depthSpinner;
    private JCheckBox sameDomainCheckbox;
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
        center.add(buildBottomPanel(), BorderLayout.SOUTH);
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
        JPanel container = new JPanel();
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(container);

        JPanel mainRow = new JPanel(new BorderLayout(10, 0));
        Theme.styleWindowBackground(mainRow);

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

        mainRow.add(urlLabel, BorderLayout.WEST);
        mainRow.add(urlField, BorderLayout.CENTER);
        mainRow.add(rightPanel, BorderLayout.EAST);

        JPanel optionsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        Theme.styleWindowBackground(optionsRow);

        sameDomainCheckbox = new JCheckBox("Same domain only (limit recursive crawl to the root domain)");
        sameDomainCheckbox.setFont(Theme.FONT_LABEL);
        sameDomainCheckbox.setForeground(Theme.TEXT_SECONDARY);
        sameDomainCheckbox.setOpaque(false);
        optionsRow.add(sameDomainCheckbox);

        container.add(mainRow);
        container.add(Box.createVerticalStrut(8));
        container.add(optionsRow);

        return container;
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

    private JComponent buildBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        Theme.styleWindowBackground(panel);

        JLabel hint = new JLabel("Tip: Double-click a row to view the meowl result");
        hint.setFont(Theme.FONT_LABEL);
        hint.setForeground(Theme.TEXT_SECONDARY);

        JButton cancelButton = Theme.createPrimaryButton("Cancel selected");
        cancelButton.addActionListener(e -> onCancelTask());

        panel.add(hint, BorderLayout.WEST);
        panel.add(cancelButton, BorderLayout.EAST);
        return panel;
    }

    private void onAddTask() {
        String url = urlField.getText().trim();
        if (url.isEmpty()) {
            return;
        }
        int depth = (Integer) depthSpinner.getValue();
        boolean sameDomainOnly = sameDomainCheckbox.isSelected();
        urlField.setEnabled(false);

        new SwingWorker<UserConnection.TaskSubmission, Void>() {
            @Override
            protected UserConnection.TaskSubmission doInBackground() throws IOException {
                return connection.addTask(url, depth, sameDomainOnly);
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


    private void onCancelTask() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "First, select a task in the table.",
                    "Nothing chosen", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int taskId = (Integer) tableModel.getValueAt(row, COLUMN_TASK_ID);
        if (taskId == 0) {
            JOptionPane.showMessageDialog(this,
                    "There is no id for this task (the request was rejected by the server).",
                    "Cannot cancel", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws IOException {
                return connection.cancelTask(taskId);
            }

            @Override
            protected void done() {
                String result;
                try {
                    result = get();
                } catch (Exception e) {
                    result = "ERROR: " + e.getMessage();
                }
                if (result.equals("CANCELLED")) {
                    tableModel.setValueAt("CANCELLED", row, COLUMN_STATUS);
                } else {
                    JOptionPane.showMessageDialog(ClientApp.this, result,
                            "Cannot cancel", JOptionPane.WARNING_MESSAGE);
                }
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

        new SwingWorker<UserConnection.TaskTreeResult, Void>() {
            @Override
            protected UserConnection.TaskTreeResult doInBackground() throws IOException {
                return connection.getResult(taskId);
            }

            @Override
            protected void done() {
                UserConnection.TaskTreeResult result;
                try {
                    result = get();
                } catch (Exception e) {
                    result = new UserConnection.TaskTreeResult(false, "Query error: " + e.getMessage(), null, java.util.List.of());
                }
                showResultDialog(url, result);
            }
        }.execute();
    }

    private void showResultDialog(String url, UserConnection.TaskTreeResult result) {
        String message = buildResultText(url, result);

        JTextArea textArea = new JTextArea(message, 16, 60);
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        textArea.setFont(Theme.FONT_BODY);
        textArea.setBackground(Theme.WHITE);
        textArea.setForeground(Theme.TEXT_PRIMARY);

        JDialog dialog = new JDialog(this, "Result: " + url, true);
        dialog.setLayout(new BorderLayout(0, 12));
        ((JPanel) dialog.getContentPane()).setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        Theme.styleWindowBackground((JPanel) dialog.getContentPane());

        dialog.add(new JScrollPane(textArea), BorderLayout.CENTER);

        JButton saveButton = Theme.createLinkButton("Save as .txt");
        saveButton.addActionListener(e -> onSaveResultToFile(url, message));

        JButton okButton = Theme.createPrimaryButton("OK");
        okButton.addActionListener(e -> dialog.dispose());

        JPanel buttonRow = new JPanel(new BorderLayout());
        Theme.styleWindowBackground(buttonRow);
        buttonRow.add(saveButton, BorderLayout.WEST);
        buttonRow.add(okButton, BorderLayout.EAST);
        dialog.add(buttonRow, BorderLayout.SOUTH);

        dialog.setSize(640, 480);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private String buildResultText(String url, UserConnection.TaskTreeResult result) {
        if (!result.found()) {
            return result.errorMessage();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Root URL: ").append(url).append("\n");
        sb.append("Title: ").append(result.title()).append("\n\n");

        java.util.Map<String, Long> counts = result.countByStatus();
        sb.append("Crawl tree status (").append(result.tree().size()).append(" pages total):\n");
        for (String status : java.util.List.of("PENDING", "RUNNING", "DONE", "FAILED", "CANCELLED")) {
            sb.append("  ").append(status).append(": ").append(counts.getOrDefault(status, 0L)).append("\n");
        }

        sb.append("\nAll pages in this crawl tree:\n");
        if (result.tree().isEmpty()) {
            sb.append("(empty)\n");
        } else {
            for (UserConnection.TaskTreeNode node : result.tree()) {
                sb.append(node.status()).append("\t").append(decodeUrlForDisplay(node.url())).append("\n");
            }
        }
        return sb.toString();
    }

    private String decodeUrlForDisplay(String url) {
        try {
            return java.net.URLDecoder.decode(url, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return url;
        }
    }

    private void onSaveResultToFile(String url, String content) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File(buildDefaultFileName(url)));
        int choice = chooser.showSaveDialog(this);
        if (choice != JFileChooser.APPROVE_OPTION) {
            return;
        }

        java.io.File file = chooser.getSelectedFile();
        try {
            java.nio.file.Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(this, "Saved to: " + file.getAbsolutePath(),
                    "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not save file: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String buildDefaultFileName(String url) {
        String slug = url.replaceAll("^https?://", "").replaceAll("[^a-zA-Z0-9]+", "_");
        if (slug.length() > 50) {
            slug = slug.substring(0, 50);
        }
        return "crawl_result_" + slug + ".txt";
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9876;
        String key = args.length > 2 ? args[2] : "meowmeowmeowmeow";

        SwingUtilities.invokeLater(() -> new LoginWindow(host, port, key).setVisible(true));
    }
}
