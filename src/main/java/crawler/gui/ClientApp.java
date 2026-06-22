package crawler.gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;


public class ClientApp extends JFrame {

    private static final int COLUMN_TASK_ID = 0;
    private static final int COLUMN_URL = 1;
    private static final int COLUMN_STATUS = 2;

    private final UserConnection connection;

    private JTextField urlField;
    private DefaultTableModel tableModel;
    private JTable table;

    public ClientApp(UserConnection connection) {
        super("Розподілений краулер — Клієнт");
        this.connection = connection;
        buildUi();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(720, 420);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        root.add(buildInputPanel(), BorderLayout.NORTH);
        root.add(buildTablePanel(), BorderLayout.CENTER);
        root.add(new JLabel("Підказка: двічі клацніть по рядку, щоб переглянути результат краулінгу"),
                BorderLayout.SOUTH);

        setContentPane(root);
    }

    private JPanel buildInputPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 0));

        urlField = new JTextField();
        urlField.addActionListener(e -> onAddTask());

        JButton addButton = new JButton("Додати в чергу");
        addButton.addActionListener(e -> onAddTask());

        panel.add(new JLabel("URL:"), BorderLayout.WEST);
        panel.add(urlField, BorderLayout.CENTER);
        panel.add(addButton, BorderLayout.EAST);

        return panel;
    }

    private JScrollPane buildTablePanel() {
        tableModel = new DefaultTableModel(new Object[]{"Task ID", "URL", "Статус"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    onViewResult();
                }
            }
        });
        return new JScrollPane(table);
    }

    private void onAddTask() {
        String url = urlField.getText().trim();
        if (url.isEmpty()) {
            return;
        }
        urlField.setEnabled(false);


        new SwingWorker<UserConnection.TaskSubmission, Void>() {
            @Override
            protected UserConnection.TaskSubmission doInBackground() throws IOException {
                return connection.addTask(url);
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
                    status = "Помилка: " + e.getMessage();
                }
                tableModel.addRow(new Object[]{taskId, url, status});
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
                    "Для цієї задачі немає id (запит був відхилений сервером).",
                    "Результат недоступний", JOptionPane.INFORMATION_MESSAGE);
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
                    rawResult = "Помилка запиту: " + e.getMessage();
                }
                showResultDialog(url, rawResult);
            }
        }.execute();
    }

    private void showResultDialog(String url, String rawResult) {
        String message;
        if (rawResult.equals("NOT_FOUND")) {
            message = "Результат ще не готовий (задача в обробці або не виконана).";
        } else if (rawResult.startsWith("ERROR")) {
            message = rawResult;
        } else {
            String[] parts = rawResult.split("\\|\\|\\|", 2);
            String title = parts.length > 0 ? parts[0] : "";
            String links = (parts.length > 1 && !parts[1].isEmpty())
                    ? parts[1].replace(",", "\n")
                    : "(посилань не знайдено)";
            message = "Title: " + title + "\n\nЗнайдені посилання:\n" + links;
        }

        JTextArea textArea = new JTextArea(message, 12, 50);
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        JOptionPane.showMessageDialog(this, new JScrollPane(textArea),
                "Результат: " + url, JOptionPane.PLAIN_MESSAGE);
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9876;
        String key = args.length > 2 ? args[2] : "meowmeowmeowmeow";

        UserConnection connection = new UserConnection(host, port, key);

        SwingUtilities.invokeLater(() -> {
            ClientApp app = new ClientApp(connection);
            app.setVisible(true);
        });
    }
}
