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
    // 접속자 목록을 플레이어 번호순으로 유지
    private Vector<UserService> userVec = new Vector<>();
    private String finalState; // 경기 종료 후 접속한 사용자에게 보낼 마지막 상태 저장
    private String gameOverMessage;
    
    private Timer timer;

    // 로컬 서버를 시작하고 접속 기록을 확인할 관리 창 표시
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

    // 지정한 주소에서 접속 대기 스레드와 게임 타이머 시작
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

    // 현재 경기 정보를 하나의 /STATE 메시지로 구성해 전송 요청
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
    
    // 다음 경기를 위해 게임 상태와 종료 기록을 초기화하고 타이머 재시작
    private void resetGame() {
        gameLogic = new GameLogic();

        finalState = null;
        gameOverMessage = null;

        timer.restart();

        append("게임 초기화 완료");
        append("플레이어 접속 대기 중");
    }

    // GameClient가 읽는 필드 순서에 맞춰 유닛 정보를 메시지에 추가
    private void appendUnits(StringBuilder msg, int owner, List<Unit> units) {
        for (Unit unit : units) {
            msg.append(' ').append(owner).append(',').append(unit.x).append(',')
               .append(unit.y).append(',').append(unit.hp).append(',').append(unit.state)
               .append(',').append(unit.id).append(',').append(unit.lastAttackTimeMs)
               .append(',').append(unit.type);
        }
    }

    // 각 접속자의 전송 대기열에 최신 상태를 넣고 경기 종료 시 결과도 추가
    private void WriteAll(String msg) {
        synchronized (userVec) {
            if (gameLogic.getWinnerId() != 0) {
                finalState = msg;
                int winnerId = gameLogic.getWinnerId();
                gameOverMessage = winnerId == GameLogic.DRAW ? "/GAME_OVER DRAW" : "/GAME_OVER " + winnerId;
            }
            for (UserService user : userVec) {
                // 전송이 밀리면 이전 상태를 최신 상태로 교체
                user.states.poll();
                user.states.offer(msg);
                if (gameOverMessage != null) {
                    user.states.offer(gameOverMessage);
                }
            }
        }
    }

    class AcceptServer extends Thread {
        // 새 접속자에게 번호를 배정하고 두 명이 모이면 경기 시작
        @Override
        public void run() {
            while (true) {
                try {
                    Socket client = socket.accept();
                    UserService user = new UserService(client);
                    // 번호를 배정하는 동안 다른 스레드가 접속자 목록을 변경하지 못하도록 보호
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

    // 접속자마다 요청 수신과 상태 전송을 별도 스레드에서 처리
    class UserService extends Thread {
        private Socket clientSocket;
        private int playerId;
        private DataOutputStream dos; // 해당 접속자에게 서버 메시지 전송
        // 마지막 경기 상태와 종료 알림을 순서대로 담을 두 칸 확보
        private final ArrayBlockingQueue<String> states = new ArrayBlockingQueue<>(2);

        // 접속자와 통신할 소켓 저장
        public UserService(Socket clientSocket) {
            this.clientSocket = clientSocket;
        }

        // 대기열에서 메시지를 순서대로 꺼내 해당 접속자에게 전송
        private void sendStates() {
            try (Socket client = clientSocket) {
                while (true) {
                    String msg = states.take();
                    // writeUTF의 크기 제한을 피하려고 긴 메시지를 분할하고 마지막 조각 전까지만 /MORE 표시
                    int start = 0; // 분할 전송에서 다음 조각의 시작 위치 기록
                    while (msg.length() - start > 60000) {
                        dos.writeUTF("/MORE " + msg.substring(start, start + 60000));
                        start += 60000;
                    }
                    dos.writeUTF(msg.substring(start));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                // 소켓이 닫히면 수신 스레드에서 퇴장 처리
            }
        }

        // 플레이어 번호를 알리고 소환 및 강화 요청을 처리한 뒤 연결 종료 시 퇴장 처리
        @Override
        public void run() {
            Thread sender = new Thread(this::sendStates);
            try (Socket client = clientSocket) {
                // 해당 접속자의 요청 수신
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
                                // 이동 중에 유닛 목록이 바뀌지 않도록 게임 타이머와 같은 스레드에서 소환 처리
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
                // 게임 창을 닫아도 readUTF()에서 예외가 발생하므로 퇴장 절차로 이동
            } finally {
                sender.interrupt();

                SwingUtilities.invokeLater(() -> {
                    synchronized (userVec) {
                        userVec.remove(this);
                        append("플레이어 " + playerId + " 퇴장");

                        // 접속자가 없으면 초기화하고 경기 중 플레이어가 나가면 기권으로 처리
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

    // 실행 환경에 따라 서버 창이나 콘솔에 로그 출력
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

    // 실행 옵션과 화면 사용 가능 여부에 따라 서버 실행 방식 결정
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
