package hansungwar;

import java.io.*;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import javax.swing.*;

class GameClient extends Thread {
    private static final String HOST = System.getProperty("hansungwar.host", "3.104.118.77");
    private JFrame window;
    private GamePanel panel;
    private DataOutputStream dos; // 서버 요청 전송용 출력 스트림
    private volatile Socket connectedSocket;
    private volatile boolean closing = false; // 메뉴 복귀로 인한 연결 종료와 접속 오류 구분

    // 서버 응답을 표시할 창과 게임 패널 지정
    public GameClient(JFrame window, GamePanel panel) {
        this.window = window;
        this.panel = panel;
    }

    // 서버에 접속한 뒤 수신한 메시지를 명령어별로 처리
    @Override
    public void run() {
        int playerId = 0; // 번호를 배정받기 전에는 0 사용
        try (Socket socket = new Socket()) {
            connectedSocket = socket;
            if (closing) {
                return;
            }
            socket.connect(new InetSocketAddress(HOST, GameServer.PORT), 5000);
            // 서버 응답 수신용 입력 스트림
            DataInputStream dis = new DataInputStream(socket.getInputStream());
            dos = new DataOutputStream(socket.getOutputStream());

            while (!closing) {
                String msg = dis.readUTF();
                if (closing) {
                    break;
                }
                // /MORE가 없는 마지막 조각까지 합쳐 원본 메시지 복원
                if (msg.startsWith("/MORE ")) {
                    StringBuilder parts = new StringBuilder();
                    while (msg.startsWith("/MORE ")) {
                        parts.append(msg.substring(6));
                        msg = dis.readUTF();
                    }
                    msg = parts.append(msg).toString();
                }
                String[] args = msg.split(" "); // 첫 항목은 명령어, 나머지는 전달할 값
                if (args[0].equals("/JOIN_OK") && args.length == 2) {
                    playerId = Integer.parseInt(args[1]);
                    showStatus(playerId, "플레이어 " + playerId);
                } else if (args[0].equals("/STATE")) {
                    receiveState(args);
                } else if (args[0].equals("/GAME_OVER") && args.length == 2) {
                    int winnerId = args[1].equals("DRAW") ? GameLogic.DRAW : Integer.parseInt(args[1]);
                    int myId = playerId;
                    SwingUtilities.invokeLater(() -> panel.onGameOver(myId, winnerId));
                } else {
                    showStatus(playerId, msg);
                }
            }
        } catch (IllegalArgumentException e) {
            if (!closing) {
                showStatus(0, "서버 응답 오류");
            }
        } catch (IOException e) {
            if (!closing) {
                if (playerId == 0) {
                    showStatus(0, "접속 실패 (서버를 먼저 시작하세요)");
                } else {
                    showStatus(0, "서버 연결 종료");
                }
            }
        } finally {
            connectedSocket = null;
        }
    }

    // 소켓을 닫아 readUTF()에서 대기 중인 수신 스레드 종료
    public void disconnect() {
        closing = true;
        Socket socket = connectedSocket;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                // 연결 종료 중 발생한 예외는 무시
            }
        }
    }

    // /STATE에서 기지, 골드, 지갑, 유닛과 투사체 정보를 읽어 화면에 반영
    private void receiveState(String[] args) {
        // 서버가 매번 전체 상태를 보내므로 기존 목록을 새 목록으로 교체
        ArrayList<Unit> team1 = new ArrayList<>();
        ArrayList<Unit> team2 = new ArrayList<>();
        ArrayList<Projectile> shots = new ArrayList<>();

        boolean hasBases = args.length > 1 && args[1].startsWith("BASE,");
        String[] bases = hasBases ? args[1].split(",") : null;
        if (hasBases && bases.length != 3) {
            throw new IllegalArgumentException("잘못된 기지 정보");
        }
        double base1Hp = hasBases ? Double.parseDouble(bases[1]) : Base.MAX_HP;
        double base2Hp = hasBases ? Double.parseDouble(bases[2]) : Base.MAX_HP;

        for (int i = hasBases ? 2 : 1; i < args.length; i++) {
            String[] data = args[i].split(",");
            if (data[0].equals("MONEY")) {
                int money1 = Integer.parseInt(data[1]);
                int max1 = Integer.parseInt(data[2]);
                int money2 = Integer.parseInt(data[3]);
                int max2 = Integer.parseInt(data[4]);

                SwingUtilities.invokeLater(() ->
                    panel.setMoney(money1, max1, money2, max2)
                );

                continue;
            }
            if (data[0].equals("WALLET")) {
                int level1 = Integer.parseInt(data[1]);
                int cost1 = Integer.parseInt(data[2]);
                int level2 = Integer.parseInt(data[3]);
                int cost2 = Integer.parseInt(data[4]);

                SwingUtilities.invokeLater(() ->
                    panel.setWallet(level1, cost1, level2, cost2)
                );

                continue;
            }
            if (data[0].equals("GAMESTATE")) {
                String state = data[1];

                SwingUtilities.invokeLater(() ->
                    panel.setGameState(state)
                );

                continue;
            }
            if ((data.length == 5 || data.length == 6) && data[0].equals("P")) {
                int owner = Integer.parseInt(data[1]);
                double x = Double.parseDouble(data[2]);
                double y = Double.parseDouble(data[3]);
                int unitType = data.length == 6 ? Integer.parseInt(data[5]) : 0;
                shots.add(new Projectile(owner, unitType, x, y, Double.parseDouble(data[4])));
                continue;
            }
            if (data.length != 7 && data.length != 8) {
                throw new IllegalArgumentException("잘못된 유닛 정보");
            }
            Unit unit = data.length == 8 ? Unit.create(Integer.parseInt(data[7])) : new Unit();
            unit.x = Double.parseDouble(data[1]);
            unit.y = Double.parseDouble(data[2]);
            unit.hp = Double.parseDouble(data[3]);
            unit.state = Unit.State.valueOf(data[4]);
            unit.id = Integer.parseInt(data[5]);
            unit.lastAttackTimeMs = Long.parseLong(data[6]);
            if (data[0].equals("1")) {
                team1.add(unit);
            } else if (data[0].equals("2")) {
                team2.add(unit);
            }
        }
        SwingUtilities.invokeLater(() -> panel.setState(team1, team2, base1Hp, base2Hp, shots));
    }

    // 플레이어 번호를 패널에 전달하고 창 제목에 접속 상태 표시
    private void showStatus(int playerId, String message) {
        if (closing) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (!closing) {
                panel.setPlayerId(playerId);
                window.setTitle("Hansung War - " + message);
            }
        });
    }

    // 소환이나 지갑 강화 요청을 서버에 전송
    public void SendMessage(String msg) {
        if (closing || dos == null) {
            return;
        }
        try {
            dos.writeUTF(msg);
        } catch (IOException e) {
            if (!closing) {
                e.printStackTrace();
            }
        }
    }
}
