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

/**
 * UI-only sprite player. Reads Unit.State; never modifies Unit or combat logic.
 * Sprite sheets: 4 columns, 2 rows (8 frames); Hansungnyangi ATTACK 4x3 (12 frames).
 */
public final class UnitSpriteRenderer {
    private static final long FRAME_MS = 125L; // 8 FPS
    private final Map<String, EnumMap<Unit.State, Sheet>> sprites = new HashMap<>();
    // GameClient rebuilds Unit instances from /STATE: key tracks by server unit id, not Java object identity.
    private final Map<String, Track> tracks = new HashMap<>();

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
        // Missing animations deliberately use an existing sprite as a placeholder.
    }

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

    /** Draws animation fitted to a rectangle whose bottom touches the unit's feet. */
    public boolean draw(Graphics2D g, Unit unit, String character, long nowMs) {
        return draw(g, unit, character, nowMs, false, 0);
    }

    public boolean draw(Graphics2D g, Unit unit, String character, long nowMs, boolean flip) {
        return draw(g, unit, character, nowMs, flip, 0);
    }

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
        // A new ATTACK is detected even if Unit.state remains ATTACK between hits.
        boolean newAttack = state == Unit.State.ATTACK
                && unit.lastAttackTimeMs != track.lastAttackTimeMs;
        if (track.previousState != state || newAttack) {
            track.previousState = state;
            track.startTimeMs = nowMs;
        }
        track.lastAttackTimeMs = unit.lastAttackTimeMs;

        long elapsed = Math.max(0L, nowMs - track.startTimeMs);
        int index = (int) Math.min(Integer.MAX_VALUE, elapsed / FRAME_MS);
        if (state == Unit.State.IDLE || state == Unit.State.MOVE) {
            index %= sheet.count(); // continuously repeat
        } else {
            index = Math.min(index, sheet.count() - 1); // ATTACK / DIE: play once, hold last
        }

        int frameW = sheet.image.getWidth() / sheet.cols;
        int frameH = sheet.image.getHeight() / sheet.rows;
        int srcX = (index % sheet.cols) * frameW;
        int srcY = (index / sheet.cols) * frameH;

        // Unit logical hitbox stays 40x40, only artwork is larger.
        int drawW = displayHeight(character);
        int drawH = displayHeight(character);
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

    /** Visual sprite height; used by the UI health bar to sit above the artwork. */
    public int displayHeight(String character) {
        return "Kokko_Kkukkuk".equals(character) ? 80 : 68;
    }

    /** Keep animation progress for reconstructed /STATE snapshots, and discard units no longer present. */
    public void retainUnits(List<Unit> team1, List<Unit> team2) {
        Set<String> alive = new HashSet<>();
        for (Unit unit : team1) alive.add("1:" + unit.id);
        for (Unit unit : team2) alive.add("2:" + unit.id);
        tracks.keySet().retainAll(alive);
    }

    public void forget(Unit unit) {
        tracks.remove("1:" + unit.id);
        tracks.remove("2:" + unit.id);
    }

    private static final class Track {
        Unit.State previousState;
        long startTimeMs;
        long lastAttackTimeMs;
        Track(Unit.State state, long startMs, long lastAttack) {
            previousState = state;
            startTimeMs = startMs;
            lastAttackTimeMs = lastAttack;
        }
    }

    private static final class Sheet {
        final BufferedImage image;
        final int cols, rows;
        Sheet(BufferedImage image, int cols, int rows) {
            this.image = image;
            this.cols = cols;
            this.rows = rows;
        }
        int count() { return cols * rows; }
    }
}
