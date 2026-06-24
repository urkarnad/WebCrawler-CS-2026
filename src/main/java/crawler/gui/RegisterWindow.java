package crawler.gui;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;


public class RegisterWindow extends JFrame {

    private final String host;
    private final int port;
    private final String encryptionKey;

    private JTextField usernameField;
    private JPasswordField passwordField;
    private JPasswordField confirmPasswordField;
    private JLabel statusLabel;
    private JButton registerButton;

    public RegisterWindow(String host, int port, String encryptionKey) {
        super("Distributed Meowler - Registration");
        this.host = host;
        this.port = port;
        this.encryptionKey = encryptionKey;
        buildUi();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(420, 520);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(BorderFactory.createEmptyBorder(40, 40, 40, 40));
        Theme.styleWindowBackground(root);

        root.add(buildHeader());
        root.add(Box.createVerticalStrut(30));
        root.add(buildField("Username", usernameField = new JTextField()));
        root.add(Box.createVerticalStrut(14));
        root.add(buildField("Password", passwordField = new JPasswordField()));
        root.add(Box.createVerticalStrut(14));
        root.add(buildField("Repeat password", confirmPasswordField = new JPasswordField()));
        root.add(Box.createVerticalStrut(20));
        root.add(buildRegisterButton());
        root.add(Box.createVerticalStrut(10));
        root.add(buildStatusLabel());
        root.add(Box.createVerticalStrut(14));
        root.add(buildLoginLink());

        setContentPane(root);
    }

    private JComponent buildHeader() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("Registration");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.ACCENT_DARK);

        JLabel subtitle = new JLabel("Create an account to add crawl tasks");
        subtitle.setFont(Theme.FONT_SUBTITLE);
        subtitle.setForeground(Theme.TEXT_SECONDARY);

        panel.add(title);
        panel.add(Box.createVerticalStrut(6));
        panel.add(subtitle);
        return panel;
    }

    private JComponent buildField(String labelText, JTextField field) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel label = new JLabel(labelText);
        label.setFont(Theme.FONT_LABEL);
        label.setForeground(Theme.TEXT_SECONDARY);

        Theme.applyFieldStyle(field);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.addActionListener(e -> onRegister());

        panel.add(label);
        panel.add(Box.createVerticalStrut(4));
        panel.add(field);
        return panel;
    }

    private JComponent buildRegisterButton() {
        registerButton = Theme.createPrimaryButton("Sign Up");
        registerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        registerButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        registerButton.addActionListener(e -> onRegister());

        JPanel wrapper = new JPanel(new BorderLayout());
        Theme.styleWindowBackground(wrapper);
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrapper.add(registerButton, BorderLayout.CENTER);
        return wrapper;
    }

    private JComponent buildStatusLabel() {
        statusLabel = new JLabel(" ");
        statusLabel.setFont(Theme.FONT_LABEL);
        statusLabel.setForeground(Theme.ERROR);
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return statusLabel;
    }

    private JComponent buildLoginLink() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel prefix = new JLabel("Already have an account? ");
        prefix.setFont(Theme.FONT_LINK);
        prefix.setForeground(Theme.TEXT_SECONDARY);

        JButton loginLink = Theme.createLinkButton("Login");
        loginLink.addActionListener(e -> onOpenLogin());

        panel.add(prefix);
        panel.add(loginLink);
        return panel;
    }

    private void onRegister() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        String confirmPassword = new String(confirmPasswordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            showError("Fill in all fields");
            return;
        }
        if (!password.equals(confirmPassword)) {
            showError("Passwords do not match");
            return;
        }

        registerButton.setEnabled(false);
        statusLabel.setForeground(Theme.TEXT_SECONDARY);
        statusLabel.setText("Wait...");

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws IOException {
                try (UserConnection connection = new UserConnection(host, port, encryptionKey)) {
                    return connection.register(username, password);
                }
            }

            @Override
            protected void done() {
                registerButton.setEnabled(true);
                try {
                    String result = get();
                    if (result.equals("REGISTERED")) {
                        JOptionPane.showMessageDialog(RegisterWindow.this,
                                "Account created! Now log in with your details.",
                                "Registration successful", JOptionPane.INFORMATION_MESSAGE);
                        onOpenLogin();
                    } else {
                        showError(result);
                    }
                } catch (Exception e) {
                    showError("Connection error: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void showError(String message) {
        statusLabel.setForeground(Theme.ERROR);
        statusLabel.setText(message);
    }

    private void onOpenLogin() {
        LoginWindow loginWindow = new LoginWindow(host, port, encryptionKey);
        loginWindow.setVisible(true);
        dispose();
    }
}
