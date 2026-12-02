package hansungwar;

import java.io.*;
import java.net.Socket;
import java.util.function.BiConsumer;

class GameClient {
    void connect(BiConsumer<Integer, String> showStatus) {
        int playerId = 0;
        try (Socket socket = new Socket(GameServer.HOST, GameServer.PORT)) {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            String reply = in.readUTF();
            if (!reply.matches("/JOIN_OK [1-9][0-9]*")) {
                showStatus.accept(0, "서버 응답 오류");
                return;
            }
            playerId = Integer.parseInt(reply.substring("/JOIN_OK ".length()));
            showStatus.accept(playerId, "플레이어 " + playerId);
            while (true) {
                showStatus.accept(playerId, in.readUTF());
            }
        } catch (NumberFormatException e) {
            showStatus.accept(0, "서버 응답 오류");
        } catch (IOException e) {
            showStatus.accept(0, playerId != 0 ? "서버 연결 종료" : "접속 실패 (서버를 먼저 시작하세요)");
        }
    }
}
