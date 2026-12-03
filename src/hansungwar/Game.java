package hansungwar;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * UI-only launcher. Does not modify GamePanel, Unit, GameLogic or server code.
 * Team's multiplayer/server integration can replace the menu callbacks later.
 */
public class Game {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("Hansung War");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setResizable(false);

            Runnable startLocalGame = () -> {
                // Temporary local preview: show the existing combat UI.
                // This is not the server-connected start-game implementation.
                window.setContentPane(new GamePanel());
                window.pack();
                window.setLocationRelativeTo(null);
                window.revalidate();
                window.repaint();
            };

            window.setContentPane(new MainMenuPanel(startLocalGame));
            window.pack();
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
