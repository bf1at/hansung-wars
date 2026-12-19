package hansungwar;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class Game {
    // 게임 창을 생성하고 메인 메뉴 표시
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("Hansung War");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setResizable(false);
            showMainMenu(window);
            window.pack();
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }

    // 게임 시작 버튼을 새 경기와 연결하고 메인 메뉴 표시
    private static void showMainMenu(JFrame window) {
        window.setTitle("Hansung War");
        window.setContentPane(new MainMenuPanel(() -> startGame(window)));
        refreshWindow(window);
    }

    // 전투 화면과 통신 객체를 연결하고 서버 접속 시작
    private static void startGame(JFrame window) {
        GamePanel panel = new GamePanel();
        GameClient client = new GameClient(window, panel);
        panel.setClient(client);
        panel.setReturnToMenuAction(() -> {
            // 서버가 퇴장을 처리할 수 있도록 메뉴 복귀 전에 연결 종료
            client.disconnect();
            showMainMenu(window);
        });

        window.setContentPane(panel);
        window.setTitle("Hansung War - 서버 연결 중");
        refreshWindow(window);
        client.start();
    }

    // 화면 전환 시 창 위치를 유지하고 패널만 갱신
    private static void refreshWindow(JFrame window) {
        window.revalidate();
        window.repaint();
    }
}
