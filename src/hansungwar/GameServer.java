package hansungwar;

import java.io.*;
import java.net.*;
import java.util.ArrayList;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class GameServer extends JFrame {
    static final String HOST = "localhost";
    static final int PORT = 1557;
    private final JTextArea log = new JTextArea();

    public GameServer() {
        super("Hansung War Server");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(100, 100, 338, 386);
        JPanel panel = new JPanel(null);
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        setContentPane(panel);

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
                ServerSocket server = new ServerSocket(PORT, 50, InetAddress.getByName(HOST));
                start.setEnabled(false);
                start.setText("Game Server Running..");
                append("접속 대기 중 (" + HOST + ":" + PORT + ")");
                new Thread(() -> acceptClients(server)).start();
            } catch (IOException ex) {
                append("서버 시작 실패: " + ex.getMessage());
            }
        });
    }

    private void acceptClients(ServerSocket server) {
        ArrayList<Thread> players = new ArrayList<>();
        try (ServerSocket listener = server) {
            while (true) {
                Socket client = listener.accept();
                // 접속을 담당하는 스레드가 끝나면 그 자리는 다시 쓸 수 있다.
                int index = 0;
                while (index < players.size() && players.get(index).isAlive()) {
                    index++;
                }
                int playerId = index + 1;
                Thread connection = new Thread(() -> handleClient(client, playerId));
                if (index == players.size()) {
                    players.add(connection);
                } else {
                    players.set(index, connection);
                }
                connection.start();
            }
        } catch (IOException e) {
            append("접속 대기 종료: " + e.getMessage());
        }
    }

    private void handleClient(Socket socket, int player) {
        try (Socket client = socket) {
            DataOutputStream out = new DataOutputStream(client.getOutputStream());
            DataInputStream in = new DataInputStream(client.getInputStream());
            out.writeUTF("/JOIN_OK " + player);
            append("플레이어 " + player + " 접속");
            while (!"/EXIT".equals(in.readUTF())) {
                out.writeUTF("/ERROR");
            }
        } catch (EOFException e) {
            // 클라이언트가 창을 닫으면 연결이 끝난다.
        } catch (IOException e) {
            append("연결 종료: " + e.getMessage());
        }
        append("플레이어 " + player + " 퇴장");
    }

    private void append(String message) {
        SwingUtilities.invokeLater(() -> {
            log.append(message + "\n");
            log.setCaretPosition(log.getDocument().getLength());
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GameServer().setVisible(true));
    }
}
