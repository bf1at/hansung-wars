package hansungwar;

import java.io.*;
import java.net.*;
import java.util.Vector;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class GameServer {
	private GameLogic gameLogic = new GameLogic();
    static final int PORT = 1557;
    private JTextArea log;

    private ServerSocket socket;
    private Vector<UserService> userVec = new Vector<>();
    private String finalState;
    private String gameOverMessage;
    
    private Timer timer;

    private void showWindow() {
        JFrame window = new JFrame("Hansung War Server");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setBounds(100, 100, 338, 386);
        JPanel panel = new JPanel(null);
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        window.setContentPane(panel);

        log = new JTextArea();
        log.setEditable(false);
        JScrollPane scroll = new JScrollPane(log);
        scroll.setBounds(12, 10, 300, 244);
        panel.add(scroll);
        JLabel label = new JLabel("Port Number");
        label.setBounds(12, 264, 87, 26);
        panel.add(label);
        JTextField port = new JTextField(String.valueOf(PORT));
        port.setHorizontalAlignment(SwingConstants.CENTER);
        port.setEditable(false);
        port.setBounds(111, 264, 199, 26);
        panel.add(port);
        JButton start = new JButton("Server Start");
        start.setBounds(12, 300, 300, 35);
        panel.add(start);
        start.addActionListener(e -> {
            try {
                startServer("localhost");
                start.setEnabled(false);
                start.setText("Game Server Running..");
            } catch (IOException ex) {
                append("서버 시작 실패: " + ex.getMessage());
            }
        });
        window.setVisible(true);
    }

    private void startServer(String bindAddress) throws IOException {
        socket = new ServerSocket(PORT, 50, InetAddress.getByName(bindAddress));
        timer = new Timer(10, event -> {
            gameLogic.update();
            sendState();
            if (gameLogic.getWinnerId() != 0) {
                ((Timer) event.getSource()).stop();
                append(gameOverMessage);
            }
        });
        timer.start();
        new AcceptServer().start();
        append("접속 대기 중 (" + bindAddress + ":" + PORT + ")");
    }

    private void sendState() {
        if (userVec.isEmpty() && gameLogic.getWinnerId() == 0) {
            return;
        }
        StringBuilder msg = new StringBuilder("/STATE BASE,");
        msg.append(gameLogic.player1Base.hp).append(',').append(gameLogic.player2Base.hp);
        
        msg.append(" MONEY,")
        	.append(gameLogic.player1Money).append(',').append(gameLogic.player1MaxMoney).append(',')
        	.append(gameLogic.player2Money).append(',').append(gameLogic.player2MaxMoney);
        
        msg.append(" WALLET,")
        	.append(gameLogic.player1WalletLevel).append(',').append(gameLogic.player1UpgradeCost).append(',')
        	.append(gameLogic.player2WalletLevel).append(',').append(gameLogic.player2UpgradeCost);
        
        msg.append(" GAMESTATE,")
        .append(gameLogic.gameState);
        
        appendUnits(msg, 1, gameLogic.getPlayer1Units());
        appendUnits(msg, 2, gameLogic.getPlayer2Units());
        for (Projectile shot : gameLogic.getProjectiles()) {
            msg.append(" P,").append(shot.owner).append(',').append(shot.x)
               .append(',').append(shot.y).append(',').append(shot.targetX).append(',').append(shot.unitType);
        }
        WriteAll(msg.toString());
    }
    
    private void resetGame() {
        gameLogic = new GameLogic();

        finalState = null;
        gameOverMessage = null;

        timer.restart();

        append("게임 초기화 완료");
        append("플레이어 접속 대기 중");
    }

    // 소속, x, y, 체력, 상태, 유닛 번호, 마지막 공격 시각, 종류
    private void appendUnits(StringBuilder msg, int owner, List<Unit> units) {
        for (Unit unit : units) {
            msg.append(' ').append(owner).append(',').append(unit.x).append(',')
               .append(unit.y).append(',').append(unit.hp).append(',').append(unit.state)
               .append(',').append(unit.id).append(',').append(unit.lastAttackTimeMs)
               .append(',').append(unit.type);
        }
    }

    private void WriteAll(String msg) {
        synchronized (userVec) {
            if (gameLogic.getWinnerId() != 0) {
                finalState = msg;
                int winnerId = gameLogic.getWinnerId();
                gameOverMessage = winnerId == GameLogic.DRAW ? "/GAME_OVER DRAW" : "/GAME_OVER " + winnerId;
            }
            for (UserService user : userVec) {
                // 전송이 느린 클라이언트에는 가장 최근 화면만 대기
                user.states.poll();
                user.states.offer(msg);
                if (gameOverMessage != null) {
                    user.states.offer(gameOverMessage);
                }
            }
        }
    }

    // 새 클라이언트의 접속을 기다리는 스레드
    class AcceptServer extends Thread {
        @Override
        public void run() {
            while (true) {
                try {
                    Socket client = socket.accept();
                    UserService user = new UserService(client);
                    // 퇴장한 사람이 있으면 비어 있는 번호부터 배정
                    synchronized (userVec) {
                        int index = 0;
                        while (index < userVec.size() && userVec.get(index).playerId == index + 1) {
                            index++;
                        }
                        user.playerId = index + 1;
                        userVec.add(index, user);
                        if (gameOverMessage != null) {
                            user.states.offer(finalState);
                            user.states.offer(gameOverMessage);
                        }
                    }
                    user.start();
                    SwingUtilities.invokeLater(() -> {
                        if (userVec.size() >= 2
                                && gameLogic.gameState == GameLogic.GameState.WAITING) {

                            gameLogic.startGame();
                            append("게임 시작");
                        }
                    });
                } catch (IOException e) {
                    append("접속 대기 종료: " + e.getMessage());
                    break;
                }
            }
        }
    }

    // 접속한 클라이언트 한 명과 통신하는 스레드
    class UserService extends Thread {
        private Socket clientSocket;
        private int playerId;
        private DataOutputStream dos;
        // 마지막 화면과 승자 알림이 순서대로 들어갈 공간을 둔다.
        private final ArrayBlockingQueue<String> states = new ArrayBlockingQueue<>(2);

        public UserService(Socket clientSocket) {
            this.clientSocket = clientSocket;
        }

        private void sendStates() {
            try (Socket client = clientSocket) {
                while (true) {
                    String msg = states.take();
                    // writeUTF 한 번에 보낼 수 있는 크기를 넘으면 나눠 보낸다.
                    int start = 0;
                    while (msg.length() - start > 60000) {
                        dos.writeUTF("/MORE " + msg.substring(start, start + 60000));
                        start += 60000;
                    }
                    dos.writeUTF(msg.substring(start));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                // 소켓이 닫히면 수신 스레드에서도 퇴장 처리한다.
            }
        }

        @Override
        public void run() {
            Thread sender = new Thread(this::sendStates);
            try (Socket client = clientSocket) {
                DataInputStream dis = new DataInputStream(client.getInputStream());
                dos = new DataOutputStream(client.getOutputStream());
                dos.writeUTF("/JOIN_OK " + playerId);
                sender.start();
                append("플레이어 " + playerId + " 접속");

                while (true) {
                    String msg = dis.readUTF();
                    switch (msg) {
                        case "/SPAWN 1":
                        case "/SPAWN 2":
                        case "/SPAWN 3":
                        case "/SPAWN 4":
                            if (playerId == 1 || playerId == 2) {
                                int type = Integer.parseInt(msg.split(" ")[1]);
                                // 타이머와 같은 스레드에서 유닛 목록을 변경한다.
                                SwingUtilities.invokeLater(() -> {
                                    if (gameLogic.getWinnerId() != 0) return;
                                    if (gameLogic.spawn(playerId, type)) {
                                        append("플레이어 " + playerId + " 유닛 소환");
                                    } else {
                                        append("플레이어 " + playerId + " 소환 실패");
                                    }
                                });
                            }
                            break;
                        case "/UPGRADE":
                            SwingUtilities.invokeLater(() -> {
                                if (gameLogic.upgradeWallet(playerId)) {
                                    append("플레이어 " + playerId + " 지갑 강화 성공");
                                } else {
                                    append("플레이어 " + playerId + " 지갑 강화 실패");
                                }
                            });
                            break;
                        case "/EXIT":
                            return;
                    }
                }
            } catch (IOException e) {
                // 게임 창을 닫아도 readUTF()에서 예외가 발생한다.
            } finally {
                sender.interrupt();

                SwingUtilities.invokeLater(() -> {
                    synchronized (userVec) {
                        userVec.remove(this);
                        append("플레이어 " + playerId + " 퇴장");

                        if (userVec.isEmpty()) {
                            resetGame();
                        } else {
                            gameLogic.forfeit(playerId);
                        }
                    }
                });
            }
        }
    }
    private void append(String message) {
        if (log == null) {
            System.out.println(message);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            log.append(message + "\n");
            log.setCaretPosition(log.getDocument().getLength());
        });
    }

    public static void main(String[] args) throws IOException {
        GameServer server = new GameServer();
        if (args.length == 1 && args[0].equals("--aws")) {
            server.startServer("0.0.0.0");
        } else if (java.awt.GraphicsEnvironment.isHeadless()) {
            server.startServer("localhost");
        } else {
            SwingUtilities.invokeLater(server::showWindow);
        }
    }
}
