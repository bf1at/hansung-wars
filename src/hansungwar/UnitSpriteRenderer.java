package hansungwar;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import javax.imageio.ImageIO;

public final class UnitSpriteRenderer {
    private static final long FRAME_MS = 125L;
    private final Map<String, EnumMap<Unit.State, Sheet>> sprites = new HashMap<>();
    // 매번 유닛 객체가 새로 생성되므로 진영과 유닛 ID로 애니메이션을 이어서 재생
    private final Map<String, Track> tracks = new HashMap<>();

    // 캐릭터별로 각 동작의 스프라이트 시트 등록
    public UnitSpriteRenderer() {
        register("Sangsangbugi", "IDLE", 4, 2);
        register("Sangsangbugi", "MOVE", 4, 2);
        register("Sangsangbugi", "ATTACK", 4, 2);
        register("Sangsangbugi", "DIE", 4, 2);
        register("Hansungnyangi", "IDLE", 4, 2);
        register("Hansungnyangi", "MOVE", 4, 2);
        register("Hansungnyangi", "ATTACK", 4, 3);
        register("Hansungnyangi", "DIE", 4, 2);
        register("Sangjji", "IDLE", 4, 2);
        register("Sangjji", "MOVE", 4, 2);
        register("Sangjji", "ATTACK", 4, 2);
        register("Sangjji", "DIE", 4, 2);
        register("Kokko_Kkukkuk", "IDLE", 4, 2);
        register("Kokko_Kkukkuk", "MOVE", 4, 2);
        register("Kokko_Kkukkuk", "ATTACK", 4, 2);
        register("Kokko_Kkukkuk", "DIE", 4, 2);
    }

    // 이미지 크기를 검사하고 캐릭터와 동작별로 프레임 배치 저장
    private void register(String character, String stateName, int cols, int rows) {
        String path = "/hansungwar/sprites/" + character + "_" + stateName + ".png";
        URL url = getClass().getResource(path);
        if (url == null) {
            System.err.println("Missing optional sprite: " + path);
            return;
        }
        try {
            BufferedImage image = ImageIO.read(url);
            if (image == null || image.getWidth() % cols != 0 || image.getHeight() % rows != 0) {
                System.err.println("Invalid sprite sheet dimensions: " + path);
                return;
            }
            sprites.computeIfAbsent(character, k -> new EnumMap<>(Unit.State.class))
                   .put(Unit.State.valueOf(stateName), new Sheet(image, cols, rows));
        } catch (IOException ex) {
            System.err.println("Cannot read sprite: " + path + " (" + ex.getMessage() + ")");
        }
    }

    // 좌우 반전 없이 기본 방향으로 유닛 표시
    public boolean draw(Graphics2D g, Unit unit, String character, long nowMs) {
        return draw(g, unit, character, nowMs, false, 0);
    }

    // 좌우 반전 여부를 지정해 유닛 표시
    public boolean draw(Graphics2D g, Unit unit, String character, long nowMs, boolean flip) {
        return draw(g, unit, character, nowMs, flip, 0);
    }

    // 진영과 유닛별로 현재 프레임을 계산해 화면에 표시하고 성공 여부 반환
    public boolean draw(Graphics2D g, Unit unit, String character, long nowMs,
                        boolean flip, int playerId) {
        EnumMap<Unit.State, Sheet> versions = sprites.get(character);
        if (versions == null) return false;

        Unit.State state = unit.state == null ? Unit.State.IDLE : unit.state;
        Sheet sheet = versions.get(state);
        if (sheet == null) sheet = versions.get(Unit.State.IDLE);
        if (sheet == null) sheet = versions.get(Unit.State.MOVE);
        if (sheet == null) return false;

        String key = playerId + ":" + unit.id;
        Track track = tracks.get(key);
        if (track == null) {
            track = new Track(state, nowMs, unit.lastAttackTimeMs);
            tracks.put(key, track);
        }
        // 연속 공격 중에는 상태가 같아도 공격 시각이 바뀌면 동작을 다시 시작
        boolean newAttack = state == Unit.State.ATTACK
                && unit.lastAttackTimeMs != track.lastAttackTimeMs;
        if (track.previousState != state || newAttack) {
            track.previousState = state;
            track.startTimeMs = nowMs;
        }
        track.lastAttackTimeMs = unit.lastAttackTimeMs;

        long elapsed = Math.max(0L, nowMs - track.startTimeMs);
        int index = (int) Math.min(Integer.MAX_VALUE, elapsed / FRAME_MS);
        // 대기와 이동은 반복하고 공격과 사망은 마지막 프레임 유지
        if (state == Unit.State.IDLE || state == Unit.State.MOVE) {
            index %= sheet.count();
        } else {
            index = Math.min(index, sheet.count() - 1);
        }

        int frameW = sheet.image.getWidth() / sheet.cols;
        int frameH = sheet.image.getHeight() / sheet.rows;
        int srcX = (index % sheet.cols) * frameW; // 원본 시트에서 프레임의 왼쪽 위 좌표
        int srcY = (index / sheet.cols) * frameH;

        // 충돌 영역은 유지하고 그림의 발 위치만 지면에 맞춰 조정
        int drawW = displayHeight(character);
        int drawH = displayHeight(character);
        // 화면에서 그림의 왼쪽 위 좌표
        int destX = (int) Math.round(unit.center() - drawW / 2.0);
        int destY = (int) Math.round(unit.y + unit.height - drawH);
        if (flip) {
            g.drawImage(sheet.image, destX + drawW, destY, destX, destY + drawH,
                    srcX, srcY, srcX + frameW, srcY + frameH, null);
        } else {
            g.drawImage(sheet.image, destX, destY, destX + drawW, destY + drawH,
                    srcX, srcY, srcX + frameW, srcY + frameH, null);
        }
        return true;
    }

    // 체력 막대 위치를 계산할 때 사용할 캐릭터의 표시 높이 반환
    public int displayHeight(String character) {
        return "Kokko_Kkukkuk".equals(character) ? 80 : 68;
    }

    // 양쪽 유닛 목록에 남아 있는 유닛의 애니메이션 기록만 유지
    public void retainUnits(List<Unit> team1, List<Unit> team2) {
        Set<String> alive = new HashSet<>(); // 서버 목록에서 제거되기 전까지 사망 동작 중인 유닛도 유지
        for (Unit unit : team1) alive.add("1:" + unit.id);
        for (Unit unit : team2) alive.add("2:" + unit.id);
        tracks.keySet().retainAll(alive);
    }

    // 해당 유닛 ID의 애니메이션 기록을 양쪽 진영에서 삭제
    public void forget(Unit unit) {
        tracks.remove("1:" + unit.id);
        tracks.remove("2:" + unit.id);
    }

    private static final class Track {
        Unit.State previousState;
        long startTimeMs;
        long lastAttackTimeMs;
        // 애니메이션 시작 시각과 이전 상태 및 공격 시각 기록
        Track(Unit.State state, long startMs, long lastAttack) {
            previousState = state;
            startTimeMs = startMs;
            lastAttackTimeMs = lastAttack;
        }
    }

    private static final class Sheet {
        final BufferedImage image;
        final int cols, rows;
        // 스프라이트 이미지와 프레임의 열 및 행 수 저장
        Sheet(BufferedImage image, int cols, int rows) {
            this.image = image;
            this.cols = cols;
            this.rows = rows;
        }

        // 이미지 한 장에 포함된 전체 프레임 수 계산
        int count() { return cols * rows; }
    }
}
