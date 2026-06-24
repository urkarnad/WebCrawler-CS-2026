package crawler.gui;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;


public class LoginWindow extends JFrame {

    private final String host;
    private final int port;
    private final String encryptionKey;

    private JTextField usernameField;
    private JPasswordField passwordField;
    private JLabel statusLabel;
    private JButton loginButton;

    public LoginWindow(String host, int port, String encryptionKey) {
        super("Distributed Meowler - Login");
        this.host = host;
        this.port = port;
        this.encryptionKey = encryptionKey;
        buildUi();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(420, 460);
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
        root.add(buildPasswordField());
        root.add(Box.createVerticalStrut(20));
        root.add(buildLoginButton());
        root.add(Box.createVerticalStrut(10));
        root.add(buildStatusLabel());
        root.add(Box.createVerticalStrut(14));
        root.add(buildRegisterLink());

        setContentPane(root);
    }

    private JComponent buildHeader() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("Meowler");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.ACCENT_DARK);

        JLabel subtitle = new JLabel("Sign in to manage crawling");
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
        field.addActionListener(e -> onLogin());

        panel.add(label);
        panel.add(Box.createVerticalStrut(4));
        panel.add(field);
        return panel;
    }

    private JComponent buildPasswordField() {
        passwordField = new JPasswordField();
        passwordField.addActionListener(e -> onLogin());
        return buildField("Password", passwordField);
    }

    private JComponent buildLoginButton() {
        loginButton = Theme.createPrimaryButton("Login");
        loginButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        loginButton.addActionListener(e -> onLogin());

        JPanel wrapper = new JPanel(new BorderLayout());
        Theme.styleWindowBackground(wrapper);
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrapper.add(loginButton, BorderLayout.CENTER);
        return wrapper;
    }

    private JComponent buildStatusLabel() {
        statusLabel = new JLabel(" ");
        statusLabel.setFont(Theme.FONT_LABEL);
        statusLabel.setForeground(Theme.ERROR);
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return statusLabel;
    }

    private JComponent buildRegisterLink() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        Theme.styleWindowBackground(panel);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel prefix = new JLabel("Don't have an account yet? ");
        prefix.setFont(Theme.FONT_LINK);
        prefix.setForeground(Theme.TEXT_SECONDARY);

        JButton registerLink = Theme.createLinkButton("Sign Up");
        registerLink.addActionListener(e -> onOpenRegister());

        panel.add(prefix);
        panel.add(registerLink);
        return panel;
    }

    private void onLogin() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Fill in both fields!");
            return;
        }

        loginButton.setEnabled(false);
        statusLabel.setText("Wait...");
        statusLabel.setForeground(Theme.TEXT_SECONDARY);

        new SwingWorker<UserConnection, Void>() {
            private UserConnection.LoginResult loginResult;

            @Override
            protected UserConnection doInBackground() throws IOException {
                UserConnection connection = new UserConnection(host, port, encryptionKey);
                loginResult = connection.login(username, password);
                return connection;
            }

            @Override
            protected void done() {
                loginButton.setEnabled(true);
                try {
                    UserConnection connection = get();
                    if (loginResult.success()) {
                        openMainWindow(connection);
                    } else {
                        statusLabel.setForeground(Theme.ERROR);
                        statusLabel.setText(loginResult.message());
                        connection.close();
                    }
                } catch (Exception e) {
                    statusLabel.setForeground(Theme.ERROR);
                    statusLabel.setText("Could not connect to the server: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void openMainWindow(UserConnection connection) {
        if (connection.getCurrentRole() == crawler.auth.Role.ADMIN) {
            AdminPanel adminPanel = new AdminPanel(connection);
            adminPanel.setVisible(true);
        } else {
            ClientApp app = new ClientApp(connection);
            app.setVisible(true);
        }
        dispose();
    }

    private void onOpenRegister() {
        RegisterWindow registerWindow = new RegisterWindow(host, port, encryptionKey);
        registerWindow.setVisible(true);
        dispose();
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9876;
        String key = args.length > 2 ? args[2] : "meowmeowmeowmeow";

        SwingUtilities.invokeLater(() -> new LoginWindow(host, port, key).setVisible(true));
    }
}
