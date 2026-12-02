package hansungwar;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class Game {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("Hansung War");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setResizable(false);

            Runnable startGame = () -> {
                GamePanel panel = new GamePanel();
                window.setContentPane(panel);
                window.setTitle("Hansung War - 서버 연결 중");
                GameClient client = new GameClient();
                new Thread(() -> client.connect((playerId, status) ->
                        SwingUtilities.invokeLater(() -> {
                            panel.setPlayerId(playerId);
                            window.setTitle("Hansung War - " + status);
                        }))).start();
                window.pack();
                window.setLocationRelativeTo(null);
                window.revalidate();
                window.repaint();
            };

            window.setContentPane(new MainMenuPanel(startGame));
            window.pack();
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
