package hansungwar;

import javax.swing.*;

public class Game {
    private void start() {
        JFrame window = new JFrame("Hansung War");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        GamePanel panel = new GamePanel();
        window.add(panel);
        window.pack();
        window.setLocationRelativeTo(null);	// 화면 가운데 띄우기

        window.setVisible(true);
        window.setTitle("Hansung War - 서버 연결 중");
        GameClient client = new GameClient();
        new Thread(() -> client.connect((playerId, status) ->
                SwingUtilities.invokeLater(() -> {
                    panel.setPlayerId(playerId);
                    window.setTitle("Hansung War - " + status);
                }))).start();
    }

    public static void main(String[] args) {
    	Game game = new Game();
        game.start();
    }
}
