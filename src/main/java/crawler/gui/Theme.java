package crawler.gui;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;


public final class Theme {

    public static final Color BACKGROUND = new Color(0xFF, 0xF5, 0xF7);
    public static final Color CARD = new Color(0xFF, 0xE3, 0xEC);
    public static final Color ACCENT = new Color(0xFF, 0x6B, 0x9D);
    public static final Color ACCENT_HOVER = new Color(0xFF, 0x4F, 0x8C);
    public static final Color ACCENT_DARK = new Color(0xC2, 0x18, 0x5B);
    public static final Color TEXT_PRIMARY = new Color(0x4A, 0x44, 0x58);
    public static final Color TEXT_SECONDARY = new Color(0x8B, 0x7D, 0x96);
    public static final Color BORDER = new Color(0xF2, 0xC2, 0xD6);
    public static final Color ERROR = new Color(0xD6, 0x33, 0x6C);
    public static final Color WHITE = Color.WHITE;

    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 26);
    public static final Font FONT_SUBTITLE = new Font("SansSerif", Font.PLAIN, 14);
    public static final Font FONT_LABEL = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 14);
    public static final Font FONT_BUTTON = new Font("SansSerif", Font.BOLD, 14);
    public static final Font FONT_LINK = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_MONO_SMALL = new Font("Monospaced", Font.PLAIN, 12);

    private Theme() {
    }

    public static class RoundedBorder extends AbstractBorder {
        private final int radius;
        private final Color color;

        public RoundedBorder(int radius, Color color) {
            this.radius = radius;
            this.color = color;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.draw(new RoundRectangle2D.Float(x, y, width - 1, height - 1, radius, radius));
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(10, 14, 10, 14);
        }
    }

    public static JButton createPrimaryButton(String text) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getModel().isRollover() ? ACCENT_HOVER : ACCENT;
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        button.setFont(FONT_BUTTON);
        button.setForeground(WHITE);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createEmptyBorder(10, 24, 10, 24));
        return button;
    }


    public static JButton createLinkButton(String text) {
        JButton button = new JButton("<html><u>" + text + "</u></html>");
        button.setFont(FONT_LINK);
        button.setForeground(ACCENT_DARK);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    public static void applyFieldStyle(JTextField field) {
        field.setFont(FONT_BODY);
        field.setBorder(new RoundedBorder(12, BORDER));
        field.setBackground(WHITE);
        field.setForeground(TEXT_PRIMARY);
        field.setCaretColor(ACCENT_DARK);
    }

    public static void styleWindowBackground(Container container) {
        container.setBackground(BACKGROUND);
    }
}
