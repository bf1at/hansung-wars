package hansungwar;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class Game {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("Hansung War");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setResizable(false);
            showMainMenu(window);
            window.setVisible(true);
        });
    }

    /** 시작 화면을 매번 새로 열어 재경기를 선택할 수 있도록 한다. */
    private static void showMainMenu(JFrame window) {
        window.setTitle("Hansung War");
        window.setContentPane(new MainMenuPanel(() -> startGame(window)));
        refreshWindow(window);
    }

    /** 기존 시작 방식과 서버 연결 코드를 유지한다. */
    private static void startGame(JFrame window) {
        GamePanel panel = new GamePanel();
        GameClient client = new GameClient(window, panel);
        panel.setClient(client);
        panel.setReturnToMenuAction(() -> {
            // 메뉴로 돌아가기 전에 기존 서버 연결을 종료해야
            // 서버에서 이전 플레이어가 남아 있는 문제를 줄일 수 있다.
            client.disconnect();
            showMainMenu(window);
        });

        window.setContentPane(panel);
        window.setTitle("Hansung War - 서버 연결 중");
        refreshWindow(window);
        client.start();
    }

    private static void refreshWindow(JFrame window) {
        window.pack();
        window.setLocationRelativeTo(null);
        window.revalidate();
        window.repaint();
    }
}
