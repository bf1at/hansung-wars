package hansungwar;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.net.URL;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;

/**
 * Main menu based on the supplied 1536 x 1024 prototype image.
 * The background already contains the title and all button graphics.
 * Transparent Swing buttons are placed over those graphics for interaction.
 * This class owns no game rules or network logic.
 */
public class MainMenuPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 900;
    private static final int HEIGHT = 600;

    private final Image background;

    public MainMenuPanel(Runnable onStartGame) {
        setLayout(null);
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setOpaque(true);

        URL url = getClass().getResource("/hansungwar/images/MainMenu.png");
        if (url == null) {
            throw new IllegalArgumentException(
                    "메인 메뉴 이미지 파일을 찾을 수 없습니다: /hansungwar/images/MainMenu.png");
        }
        background = new ImageIcon(url).getImage();

        // The positions are mapped from the user's 1536x1024 prototype onto 900x600.
        // '게임 시작' -> opens the existing local GamePanel (temporary single-player test).
        addHotspot(299, 265, 306, 60, onStartGame);

        // '멀티플레이' -> visual placeholder; team will connect the server later.
        addHotspot(299, 335, 306, 60, null);

        // '설정' -> visual placeholder by design.
        addHotspot(299, 405, 306, 60, null);

        // '게임 종료' -> closes the program.
        addHotspot(299, 474, 306, 60, () -> System.exit(0));
    }

    private void addHotspot(int x, int y, int width, int height, Runnable action) {
        JButton button = new JButton() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics graphics) {
                // The art is already on the background. Draw only a subtle highlight.
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isPressed()) {
                    g.setColor(new Color(25, 64, 126, 55));
                    g.fillRoundRect(4, 4, getWidth() - 8, getHeight() - 8, 24, 24);
                } else if (getModel().isRollover()) {
                    g.setColor(new Color(41, 94, 167, 24));
                    g.fillRoundRect(4, 4, getWidth() - 8, getHeight() - 8, 24, 24);
                }
                g.dispose();
            }
        };
        button.setBounds(x, y, width, height);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (action != null) {
            button.addActionListener(event -> action.run());
        }
        add(button);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(background, 0, 0, getWidth(), getHeight(), this);
        g.dispose();
    }
}
