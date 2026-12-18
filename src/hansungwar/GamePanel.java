package hansungwar;

import java.awt.*;
import java.net.URL;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.LineBorder;
import java.util.ArrayList;
import java.util.List;


public class GamePanel extends JPanel {
	
    private final JButton[] spawnButtons = new JButton[4];
    private GameClient client;
    private int winnerId;
    private int localPlayerId;
    // 서버 판정 결과는 GameClient가 onGameOver()로 전달한다.
    private boolean gameFinished = false;
    private Runnable returnToMenuAction;
    private JPanel gameOverOverlay;
    private JPanel inGameMenuOverlay;
    private JPanel waitingOverlay;
    private JButton pauseButton;
    private JLabel gameOverTitle;
    private JLabel gameOverSubtitle;
    private JPanel bottomTrayPanel;
    private List<Unit> player1Units = new ArrayList<>();
    private List<Unit> player2Units = new ArrayList<>();
    private List<Projectile> projectiles = new ArrayList<>();
    private double player1BaseHp = Base.MAX_HP;
    private double player2BaseHp = Base.MAX_HP;
    private final UnitSpriteRenderer spriteRenderer = new UnitSpriteRenderer();
    private JButton btnWallet;

    // 한성냥이(유닛 타입 2) 털실 투사체: 4열 x 1행 시트
    private final BufferedImage catYarnSheet = loadProjectileSprite("Hansungnyangi_PROJECTILE.png");
    private static final int YARN_FRAME_COUNT = 4;
    private static final int YARN_FRAME_MS = 125; // 8FPS
    private static final int YARN_DRAW_SIZE = 34;

    // 꼬꾸(유닛 타입 4) 계란 투사체: 4열 x 1행, 8FPS
    private final BufferedImage kokkoEggSheet = loadProjectileSprite("Kokko_Kkukkuk_PROJECTILE.png");
    private static final int EGG_FRAME_COUNT = 4;
    private static final int EGG_FRAME_MS = 125;
    private static final int EGG_DRAW_SIZE = 42;

    // UI 버튼 배치 (기존 UI 버전 설정)
    private static final int BUTTON_SIZE = 90;
    private static final int BUTTON_Y = 20;

    // HUD 임시 표시값 (실제 재화/성 HP 시스템을 연동할 때 교체)
    private int currentMoney = 600;
    private int maxMoney = 1200;
    private int walletUpgradeCost = 300;
    private int walletLevel = 1;

    // 건물 스프라이트: 이미지가 아직 없어도 실행되도록 선택적 로딩
    private final Image sangsangHallImage = loadSceneImage("SangsangHall.png");
    private final Image futureHallImage = loadSceneImage("FutureHall.png");

    private boolean isPlaying = false;

    public GamePanel() {
    	
        setLayout(null);
        setPreferredSize(new Dimension(900, 600));
        
        // 하단 UI 패널
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawBottomTray((Graphics2D) g);
            }
        };
        bottomTrayPanel = panel;
        panel.setLayout(null);
        panel.setBorder(new LineBorder(new Color(9, 48, 90), 2));
        panel.setBounds(0, 465, 900, 135);
        add(panel);

        // 1. 지갑 강화 버튼
        btnWallet = createImageButton(
                "MoneyUP",
                38, 7, 100
        );
        btnWallet.setEnabled(false);
        panel.add(btnWallet);

        // 2. 상상부기 버튼
        JButton btnSangsang = createImageButton(
                "Sangsangbugi",
                248, BUTTON_Y, BUTTON_SIZE
        );
        panel.add(btnSangsang);

        // 3. 한성냥이 버튼
        JButton btnCat = createImageButton(
                "Hansungnyangi",
                363, BUTTON_Y, BUTTON_SIZE
        );
        panel.add(btnCat);

        // 4. 상찌 버튼
        JButton btnFrog = createImageButton(
                "Sangjji",
                478, BUTTON_Y, BUTTON_SIZE
        );
        panel.add(btnFrog);

        // 5. 꼬꼬&꾸꾸 버튼
        JButton btnChicken = createImageButton(
                "Kokko_Kkukkuk",
                593, BUTTON_Y, BUTTON_SIZE
        );
        panel.add(btnChicken);

        // 멀티플레이 게임 메뉴: 서버 게임을 멈추지 않고 메뉴 UI만 표시한다.
        pauseButton = createPauseButton();
        pauseButton.setBounds(827, 12, 60, 60);
        pauseButton.setToolTipText("게임 메뉴 열기");
        pauseButton.addActionListener(e -> toggleInGameMenu());
        add(pauseButton);

        btnWallet.addActionListener(e -> {
            client.SendMessage("/UPGRADE");
        });
        
        spawnButtons[0] = btnSangsang;
        spawnButtons[1] = btnCat;
        spawnButtons[2] = btnFrog;
        spawnButtons[3] = btnChicken;
        for (int i = 0; i < spawnButtons.length; i++) {
            int type = i + 1;
            spawnButtons[i].setEnabled(false);
            spawnButtons[i].addActionListener(e -> client.SendMessage("/SPAWN " + type));

            JLabel price = new JLabel(Unit.create(type).cost + "원", SwingConstants.CENTER);
            price.setForeground(Color.WHITE);
            price.setFont(new Font("Dialog", Font.BOLD, 12));
            // 한성냥이 이미지의 가격 칸이 다른 버튼보다 2px 높다.
            int priceY = spawnButtons[i] == btnCat ? 59 : 61;
            price.setBounds(0, priceY, BUTTON_SIZE, 18);
            spawnButtons[i].setLayout(null);
            spawnButtons[i].add(price);
        }

        // 메뉴 오버레이보다 승패 결과 오버레이를 위에 배치한다.
        createInGameMenuOverlay();
        createWaitingOverlay();
        createGameOverOverlay();
    }

    void setPlayerId(int playerId) {
        localPlayerId = playerId;
        if (playerId == 0) {
            showWaiting(false);
        }
        btnWallet.setEnabled(false);
        repaint();
        for (JButton button : spawnButtons) {
        	button.setEnabled(isPlaying && !gameFinished && (playerId == 1 || playerId == 2));
        }
    }

    void onGameOver(int playerId, int winnerId) {
        if (gameFinished) {
            return; // 서버가 종료 메시지를 중복 전송해도 결과 화면은 한 번만 표시
        }
        this.winnerId = winnerId;
        gameFinished = true;
        showWaiting(false);
        // 게임 종료 메시지가 오면 열려 있던 메뉴를 닫고 결과 화면을 최우선 표시.
        inGameMenuOverlay.setVisible(false);
        pauseButton.setEnabled(false);
        setPlayerId(playerId); // 게임 종료 후 소환 버튼 비활성화

        final String title;
        final String subtitle;
        final Color titleColor;
        if (winnerId == GameLogic.DRAW) {
            title = "DRAW";
            subtitle = "무승부입니다.";
            titleColor = new Color(212, 234, 255);
        } else if (playerId == 1 || playerId == 2) {
            if (winnerId == playerId) {
                title = "WIN";
                subtitle = "승리했습니다!";
                titleColor = new Color(255, 221, 108);
            } else {
                title = "LOSE";
                subtitle = "패배했습니다.";
                titleColor = new Color(255, 160, 160);
            }
        } else { // 3번 이후는 관전자
            title = "GAME OVER";
            subtitle = "플레이어 " + winnerId + " 승리";
            titleColor = new Color(212, 234, 255);
        }

        gameOverTitle.setText(title);
        gameOverTitle.setForeground(titleColor);
        gameOverSubtitle.setText(subtitle);
        gameOverOverlay.setVisible(true);
        gameOverOverlay.repaint();
    }

    /** Game.java에서 메인 메뉴로 돌아갈 동작을 전달한다. */
    void setReturnToMenuAction(Runnable action) {
        returnToMenuAction = action;
    }

    /** 메뉴 버튼을 눌러도 서버·유닛 상태는 계속 갱신한다. 로컬 메뉴 UI만 켜고 끈다. */
    private void toggleInGameMenu() {
        if (gameFinished || inGameMenuOverlay == null) {
            return;
        }
        inGameMenuOverlay.setVisible(!inGameMenuOverlay.isVisible());
        inGameMenuOverlay.repaint();
    }

    /** 기존 게임을 가리는 반투명 메뉴. 일시정지 기능을 서버에 전송하지 않는다. */
    private JPanel createMenuBackground() {
        JPanel overlay = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(new Color(4, 22, 47, 166));
                    g.fillRect(0, 0, getWidth(), getHeight());
                    g.setPaint(new GradientPaint(252, 124, new Color(37, 108, 166),
                            648, 469, new Color(7, 40, 86)));
                    g.fillRoundRect(252, 134, 396, 334, 28, 28);
                    g.setColor(new Color(136, 213, 255));
                    g.setStroke(new BasicStroke(3));
                    g.drawRoundRect(254, 136, 392, 330, 27, 27);
                    g.setColor(new Color(255, 255, 255, 45));
                    g.fillRoundRect(269, 152, 362, 9, 8, 8);
                } finally {
                    g.dispose();
                }
            }
        };
        overlay.setOpaque(false);
        overlay.setBounds(0, 0, 900, 600);
        overlay.setVisible(false);
        // 메뉴 밖을 클릭해도 아래 소환 버튼이 눌리지 않도록 마우스 입력을 차단한다.
        overlay.addMouseListener(new java.awt.event.MouseAdapter() {});
        return overlay;
    }

    private void createWaitingOverlay() {
        waitingOverlay = createMenuBackground();

        JLabel count = new JLabel("접속 인원   1 / 2", SwingConstants.CENTER);
        count.setFont(new Font("Dialog", Font.BOLD, 17));
        count.setForeground(new Color(151, 232, 255));
        count.setBounds(265, 192, 370, 30);
        waitingOverlay.add(count);

        JLabel title = new JLabel("상대방을 기다리는 중", SwingConstants.CENTER);
        title.setFont(new Font("Dialog", Font.BOLD, 30));
        title.setForeground(Color.WHITE);
        title.setBounds(265, 235, 370, 46);
        waitingOverlay.add(title);

        JLabel hint = new JLabel("상대방이 접속하면 자동으로 게임이 시작됩니다.", SwingConstants.CENTER);
        hint.setFont(new Font("Dialog", Font.PLAIN, 15));
        hint.setForeground(new Color(214, 234, 253));
        hint.setBounds(265, 290, 370, 30);
        waitingOverlay.add(hint);

        JButton back = createMenuActionButton("메인 메뉴로 돌아가기", 365);
        back.addActionListener(e -> {
            if (returnToMenuAction != null) {
                returnToMenuAction.run();
            }
        });
        waitingOverlay.add(back);
        add(waitingOverlay);
        setComponentZOrder(waitingOverlay, 0);
    }

    private void showWaiting(boolean waiting) {
        if (waitingOverlay.isVisible() == waiting) {
            return;
        }
        inGameMenuOverlay.setVisible(false);
        pauseButton.setEnabled(!waiting && !gameFinished);
        waitingOverlay.setVisible(waiting);
    }

    private void createInGameMenuOverlay() {
        inGameMenuOverlay = createMenuBackground();

        JLabel title = new JLabel("게임 메뉴", SwingConstants.CENTER);
        title.setFont(new Font("Dialog", Font.BOLD, 30));
        title.setForeground(Color.WHITE);
        title.setBounds(290, 166, 320, 44);
        inGameMenuOverlay.add(title);

        JLabel subtitle = new JLabel("메뉴를 열어도 멀티플레이 전투는 계속 진행됩니다.", SwingConstants.CENTER);
        subtitle.setFont(new Font("Dialog", Font.PLAIN, 13));
        subtitle.setForeground(new Color(214, 234, 253));
        subtitle.setBounds(265, 214, 370, 26);
        inGameMenuOverlay.add(subtitle);

        JButton resume = createMenuActionButton("게임으로 돌아가기", 263);
        resume.addActionListener(e -> inGameMenuOverlay.setVisible(false));
        inGameMenuOverlay.add(resume);

        JButton returnToMenu = createMenuActionButton("메인 메뉴로 돌아가기", 325);
        returnToMenu.addActionListener(e -> {
            inGameMenuOverlay.setVisible(false);
            if (returnToMenuAction != null) {
                // Game.java에서 GameClient.disconnect() 후 메인 메뉴 화면으로 전환한다.
                returnToMenuAction.run();
            }
        });
        inGameMenuOverlay.add(returnToMenu);

        JButton settings = createMenuActionButton("설정 (준비 중)", 387);
        settings.setEnabled(false); // 실제 설정 기능은 아직 구현하지 않음
        inGameMenuOverlay.add(settings);

        add(inGameMenuOverlay);
        setComponentZOrder(inGameMenuOverlay, 0);
    }

    private JButton createMenuActionButton(String label, int y) {
        JButton button = new JButton(label);
        button.setFont(new Font("Dialog", Font.BOLD, 17));
        button.setForeground(new Color(12, 53, 100));
        button.setBackground(new Color(219, 241, 255));
        button.setBorder(BorderFactory.createLineBorder(new Color(121, 204, 253), 2));
        button.setFocusPainted(false);
        button.setBounds(321, y, 258, 49);
        return button;
    }

    /** 게임 화면 위에 나타나는 결과창. 기존 전투, HUD, 스프라이트는 수정하지 않는다. */
    private void createGameOverOverlay() {
        gameOverOverlay = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    // 게임 화면을 희미하게 가려 결과를 강조한다.
                    g.setColor(new Color(4, 22, 47, 178));
                    g.fillRect(0, 0, getWidth(), getHeight());
                    g.setPaint(new GradientPaint(250, 162, new Color(36, 104, 165),
                            650, 436, new Color(7, 41, 89)));
                    g.fillRoundRect(250, 164, 400, 272, 28, 28);
                    g.setStroke(new BasicStroke(3));
                    g.setColor(new Color(136, 213, 255));
                    g.drawRoundRect(252, 166, 396, 268, 27, 27);
                    g.setColor(new Color(255, 255, 255, 40));
                    g.fillRoundRect(269, 183, 362, 9, 9, 9);
                } finally {
                    g.dispose();
                }
            }
        };
        gameOverOverlay.setOpaque(false);
        gameOverOverlay.setBounds(0, 0, 900, 600);
        gameOverOverlay.setLayout(null);
        gameOverOverlay.setVisible(false);

        JLabel header = new JLabel("한성대전쟁 · 경기 결과", SwingConstants.CENTER);
        header.setFont(new Font("Dialog", Font.BOLD, 16));
        header.setForeground(new Color(214, 234, 253));
        header.setBounds(275, 194, 350, 30);
        gameOverOverlay.add(header);

        gameOverTitle = new JLabel("", SwingConstants.CENTER);
        gameOverTitle.setFont(new Font("Dialog", Font.BOLD, 58));
        gameOverTitle.setBounds(275, 220, 350, 84);
        gameOverOverlay.add(gameOverTitle);

        gameOverSubtitle = new JLabel("", SwingConstants.CENTER);
        gameOverSubtitle.setFont(new Font("Dialog", Font.BOLD, 16));
        gameOverSubtitle.setForeground(Color.WHITE);
        gameOverSubtitle.setBounds(280, 307, 340, 26);
        gameOverOverlay.add(gameOverSubtitle);

        JButton backButton = new JButton("메인 메뉴로 돌아가기");
        backButton.setFont(new Font("Dialog", Font.BOLD, 17));
        backButton.setForeground(new Color(12, 53, 100));
        backButton.setBackground(new Color(219, 241, 255));
        backButton.setFocusPainted(false);
        backButton.setBorder(BorderFactory.createLineBorder(new Color(121, 204, 253), 2));
        backButton.setBounds(323, 354, 254, 48);
        backButton.addActionListener(e -> {
            if (returnToMenuAction != null) {
                returnToMenuAction.run();
            }
        });
        gameOverOverlay.add(backButton);

        add(gameOverOverlay);
        setComponentZOrder(gameOverOverlay, 0); // HUD와 소환 버튼 위에 표시
    }

    void setClient(GameClient client) {
        this.client = client;
    }

    void setState(List<Unit> team1, List<Unit> team2, double base1Hp, double base2Hp,
                  List<Projectile> shots) {
        projectiles = shots;
        player1BaseHp = base1Hp;
        player2BaseHp = base2Hp;
        player1Units = team1;
        player2Units = team2;
        spriteRenderer.retainUnits(team1, team2);
        repaint();
    }
    // 이미지 버튼 생성
    private JButton createImageButton(
            String name, int x, int y, int size) {

        String normal = name + "_Enabled.png";
        String disabled = name + "_Disabled.png";

        // 모든 버튼 공통 이름 규칙
        String pressed = name + "_Pressed.png";

        ImageIcon normalIcon = loadIcon(normal, size);
        ImageIcon pressedIcon = loadIcon(pressed, size);
        ImageIcon disabledIcon = loadIcon(disabled, size);

        JButton button = new JButton(normalIcon);

        button.setBounds(x, y, size, size);

        button.setPressedIcon(pressedIcon);
        button.setDisabledIcon(disabledIcon);

        // 기본 Swing 버튼 테두리 제거
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setOpaque(false);

        return button;
    }

    // PNG 불러오기 + 크기 조절
    private ImageIcon loadIcon(String fileName, int size) {

        String path = "/hansungwar/images/" + fileName;

        URL url = getClass().getResource(path);

        if (url == null) {
            throw new IllegalArgumentException(
                    "이미지 파일을 찾을 수 없습니다: " + path
            );
        }

        ImageIcon original = new ImageIcon(url);

        Image scaled = original.getImage()
                .getScaledInstance(
                        size,
                        size,
                        Image.SCALE_SMOOTH
                );

        return new ImageIcon(scaled);
    }

    // 추후 GameLogic 등 실제 재화 관리 코드에서 HUD를 갱신할 때 호출
    public void setMoneyInfo(int current, int max) {
        maxMoney = Math.max(1, max);
        currentMoney = Math.max(0, Math.min(current, maxMoney));
        repaint();
    }

    public void setWalletUpgradeCost(int cost) {
        walletUpgradeCost = Math.max(0, cost);
        repaint();
        // 하단 패널은 별도의 Swing 컴포넌트이므로 따로 갱신
        if (bottomTrayPanel != null) {
            bottomTrayPanel.repaint();
        }
    }

    // 이미지 없이 직접 그리는 일시정지 버튼 (현재는 UI만)
    private JButton createPauseButton() {
        JButton button = new JButton() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(new Color(255, 194, 0));
                    g.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 17, 17);
                    g.setColor(new Color(255, 230, 40));
                    g.fillRoundRect(6, 5, getWidth() - 12, getHeight() - 11, 12, 12);
                    g.setColor(new Color(255, 177, 0));
                    g.fillRoundRect(18, 13, 8, 32, 4, 4);
                    g.fillRoundRect(34, 13, 8, 32, 4, 4);
                } finally {
                    g.dispose();
                }
            }
        };
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        return button;
    }

    // 화면에 요소 그리기
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // 배경/성은 유닛보다 먼저 그려야 유닛이 앞쪽에 표시됨
        Graphics2D scene = (Graphics2D) g.create();
        try {
            drawBattlefield(scene);
        } finally {
            scene.dispose();
        }

        Graphics2D actorGraphics = (Graphics2D) g.create();
        try {
            long nowMs = System.currentTimeMillis();
            for (Unit unit : player1Units) {
                drawActor(actorGraphics, unit, 1, nowMs);
            }
            for (Unit unit : player2Units) {
                drawActor(actorGraphics, unit, 2, nowMs);
            }
            for (Projectile shot : projectiles) {
                drawProjectile(actorGraphics, shot, nowMs);
            }
        } finally {
            actorGraphics.dispose();
        }
    }

    // 그래픽 리소스가 없어도 게임이 실행되도록 선택적으로 불러온다.
    private BufferedImage loadProjectileSprite(String fileName) {
        URL url = getClass().getResource("/hansungwar/sprites/" + fileName);
        if (url == null) {
            System.err.println("투사체 이미지 없음: " + fileName + " (기존 사각형으로 표시)");
            return null;
        }
        try {
            return ImageIO.read(url);
        } catch (IOException ex) {
            System.err.println("투사체 이미지 로딩 실패: " + fileName + " - " + ex.getMessage());
            return null;
        }
    }

    // Projectile의 충돌/속도/피해량은 수정하지 않고 위치와 타입만 사용한다.
    private void drawProjectile(Graphics2D g, Projectile shot, long nowMs) {
        // 네트워크가 전달한 투사체의 타입 4는 꼬꾸의 계란으로 표시.
        // 이동 / 피해 / 관통 판정은 서버 데이터를 그대로 사용한다.
        if (shot.unitType == 4 && kokkoEggSheet != null
                && kokkoEggSheet.getWidth() % EGG_FRAME_COUNT == 0) {
            int frameWidth = kokkoEggSheet.getWidth() / EGG_FRAME_COUNT;
            int frameHeight = kokkoEggSheet.getHeight();
            int index = (int) ((nowMs / EGG_FRAME_MS) % EGG_FRAME_COUNT);
            int sx = index * frameWidth;
            int cx = (int) Math.round(shot.x);
            int cy = (int) Math.round(shot.y);

            Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(kokkoEggSheet,
                    cx - EGG_DRAW_SIZE / 2, cy - EGG_DRAW_SIZE / 2,
                    cx + EGG_DRAW_SIZE / 2, cy + EGG_DRAW_SIZE / 2,
                    sx, 0, sx + frameWidth, frameHeight, null);
            if (previousHint != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, previousHint);
            } else {
                g.getRenderingHints().remove(RenderingHints.KEY_INTERPOLATION);
            }
            return;
        }

        if (shot.unitType == 2 && catYarnSheet != null
                && catYarnSheet.getWidth() % YARN_FRAME_COUNT == 0) {
            int frameWidth = catYarnSheet.getWidth() / YARN_FRAME_COUNT;
            int frameHeight = catYarnSheet.getHeight();
            int index = (int) ((nowMs / YARN_FRAME_MS) % YARN_FRAME_COUNT);
            int sx = index * frameWidth;
            int cx = (int) Math.round(shot.x);
            int cy = (int) Math.round(shot.y);

            Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(catYarnSheet,
                    cx - YARN_DRAW_SIZE / 2, cy - YARN_DRAW_SIZE / 2,
                    cx + YARN_DRAW_SIZE / 2, cy + YARN_DRAW_SIZE / 2,
                    sx, 0, sx + frameWidth, frameHeight, null);
            if (previousHint != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, previousHint);
            } else {
                g.getRenderingHints().remove(RenderingHints.KEY_INTERPOLATION);
            }
            return;
        }

        // 그 외 투사체는 기존 임시 사각형을 유지한다.
        g.setColor(shot.unitType == 2 ? Color.RED : Color.BLUE);
        g.fillRect((int) shot.x - 4, (int) shot.y - 4, 8, 8);
    }

    // 게임 이동/공격 판정은 수정하지 않고 시각적 표현만 스프라이트로 변경
    private void drawActor(Graphics2D g, Unit unit, int playerId, long nowMs) {
        Color teamColor = playerId == 1 ? Color.BLUE : Color.RED;
        String character = unit.spriteName;
        if (character == null) {
            character = playerId == 1 ? "Hansungnyangi" : "Sangsangbugi";
        }
        // 1팀은 상상부기만 반전하고 2팀은 그 반대로 그린다.
        boolean flip = character.equals("Sangsangbugi");
        if (playerId == 2) {
            flip = !flip;
        }
        boolean spriteVisible = spriteRenderer.draw(g, unit, character, nowMs, flip, playerId);
        if (!spriteVisible) {
            // 자산이 없거나 서버가 만든 미지정 유닛은 기존 테스트 사각형 유지
            g.setColor(teamColor);
            g.fillRect((int)unit.x, (int)unit.y, (int)unit.width, (int)unit.height);
        }
        // 스프라이트를 실제로 표시한 경우 그 크기에 맞춰 체력바를 띄운다.
        int visualHeight = spriteVisible ? spriteRenderer.displayHeight(character)
                : (int) Math.ceil(unit.height);
        Color barColor = teamColor;
        if (localPlayerId == 1 || localPlayerId == 2) {
            barColor = playerId == localPlayerId ? Color.GREEN : Color.RED;
        }
        drawHealthBar(g, unit, visualHeight, barColor);
    }

    // 화면용 이미지. 성 스프라이트가 없으면 기본 도형으로 대신 표시
    private Image loadSceneImage(String fileName) {
        URL url = getClass().getResource("/hansungwar/images/" + fileName);
        return url == null ? null : new ImageIcon(url).getImage();
    }

    // 900 x 465 전투 구역의 임시 배경과 성
    private void drawBattlefield(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        // 하늘
        g.setPaint(new GradientPaint(0, 0, new Color(166, 216, 252),
                0, 455, new Color(236, 245, 255)));
        g.fillRect(0, 0, 900, 465);

        // 구름
        g.setColor(new Color(255, 255, 255, 196));
        cloud(g, 148, 98, 1.0);
        cloud(g, 475, 127, 0.75);
        cloud(g, 743, 81, 1.1);

        // 멀리 있는 대학 건물 실루엣
        g.setColor(new Color(148, 190, 218, 100));
        for (int x = 0; x < 900; x += 85) {
            int y = 304 + (x % 3) * 10;
            g.fillRoundRect(x, y, 92, 110, 10, 10);
        }
        g.setColor(new Color(140, 192, 200, 140));
        g.fillOval(-110, 345, 500, 130);
        g.fillOval(290, 358, 420, 115);
        g.fillOval(610, 340, 400, 135);

        // 지면: 유닛의 발(y=465)에 맞춤
        g.setColor(new Color(94, 178, 113));
        g.fillRect(0, 435, 900, 30);
        g.setColor(new Color(65, 145, 92));
        g.fillRect(0, 458, 900, 7);
        g.setColor(new Color(234, 217, 169));
        g.fillRoundRect(0, 441, 900, 19, 8, 8);
        g.setColor(new Color(202, 175, 124));
        g.drawLine(0, 458, 900, 458);

        // 좌측 상상관, 우측 미래관 (미래관 그림이 없으면 임시 건물)
        if (sangsangHallImage != null) {
            g.drawImage(sangsangHallImage, 2, 257, 190, 196, null);
        } else {
            placeholderBase(g, 3, 319, new Color(63, 119, 193), "상상관");
        }
        if (futureHallImage != null) {
            g.drawImage(futureHallImage, 710, 257, 188, 196, null);
        } else {
            placeholderBase(g, 777, 319, new Color(167, 105, 128), "미래관");
        }

        healthHud(g, 16, 220, new Color(49, 130, 217), "상상관", player1BaseHp);
        healthHud(g, 707, 260, new Color(224, 101, 112), "미래관", player2BaseHp);

        // 좌상단 보유 재화 HUD (실제 재화 시스템 연결 전 임시 값)
        drawMoneyHud(g);

        g.setColor(new Color(8, 42, 84, 220));
        g.fillRoundRect(354, 17, 192, 37, 25, 25);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.BOLD, 17));
        g.drawString("한성대전쟁", 400, 42);
    }

    // 좌상단 돈 표시: 버튼 트레이와 어울리는 남색 배경 및 금색 코인 장식
    private void drawMoneyHud(Graphics2D g) {
        int x = 16;
        int y = 17;
        int w = 266;
        int h = 52;

        // 패널 바탕과 파란 테두리
        g.setPaint(new GradientPaint(x, y, new Color(36, 99, 155),
                x, y + h, new Color(9, 47, 95)));
        g.fillRoundRect(x, y, w, h, 18, 18);
        g.setColor(new Color(102, 189, 245));
        g.setStroke(new BasicStroke(2));
        g.drawRoundRect(x + 1, y + 1, w - 3, h - 3, 18, 18);

        // 작은 코인 장식
        g.setColor(new Color(255, 186, 12));
        g.fillOval(x + 13, y + 12, 29, 29);
        g.setColor(new Color(255, 230, 105));
        g.fillOval(x + 17, y + 15, 21, 21);
        g.setColor(new Color(231, 150, 8));
        g.setStroke(new BasicStroke(2));
        g.drawOval(x + 17, y + 15, 21, 21);

        String moneyText = "돈 " + currentMoney + "/" + maxMoney + "원";
        int fontSize = 20;
        g.setFont(new Font("Dialog", Font.BOLD, fontSize));
        // 숫자가 커져도 패널 바깥으로 벗어나지 않도록 글씨 크기 자동 조정
        while (g.getFontMetrics().stringWidth(moneyText) > w - 62 && fontSize > 13) {
            fontSize--;
            g.setFont(new Font("Dialog", Font.BOLD, fontSize));
        }
        FontMetrics metrics = g.getFontMetrics();
        int textY = y + (h - metrics.getHeight()) / 2 + metrics.getAscent();
        g.setColor(new Color(6, 29, 62));
        g.drawString(moneyText, x + 52 + 1, textY + 1);
        g.setColor(new Color(255, 220, 64));
        g.drawString(moneyText, x + 52, textY);
    }

    private void cloud(Graphics2D g, int x, int y, double scale) {
        int w = (int) (100 * scale);
        int h = (int) (36 * scale);
        g.fillOval(x, y, w, h);
        g.fillOval(x + w / 5, y - h / 2, w / 2, h * 2);
    }

    private void healthHud(Graphics2D g, int x, int y, Color barColor, String label, double hp) {
        g.setColor(new Color(7, 40, 77, 215));
        g.fillRoundRect(x, y, 178, 45, 18, 18);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.BOLD, 12));
        g.drawString(label, x + 12, y + 16);
        g.setColor(new Color(31, 62, 91));
        g.fillRoundRect(x + 11, y + 23, 156, 13, 12, 12);
        g.setColor(barColor);
        int remainingWidth = (int) (150 * hp / Base.MAX_HP);
        g.fillRoundRect(x + 14, y + 26, remainingWidth, 7, 7, 7);
    }

    private void placeholderBase(Graphics2D g, int x, int y, Color main, String label) {
        g.setColor(new Color(13, 49, 91));
        g.fillRoundRect(x, y, 122, 128, 13, 13);
        g.setColor(main);
        g.fillRoundRect(x + 5, y + 6, 112, 117, 10, 10);
        g.setColor(new Color(218, 236, 251));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 5; col++) {
                g.fillRect(x + 15 + col * 20, y + 18 + row * 22, 10, 14);
            }
        }
        g.setColor(new Color(240, 247, 255));
        g.fillRoundRect(x + 13, y + 87, 96, 26, 8, 8);
        g.setColor(new Color(13, 49, 91));
        g.setFont(new Font("Dialog", Font.BOLD, 13));
        g.drawString(label, x + 35, y + 106);
    }

    // 기존 버튼의 좌표와 클릭 동작은 유지하고, 뒤쪽 장식 틀만 그린다.
    private void drawBottomTray(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(28, 91, 150),
                0, 135, new Color(5, 42, 91)));
        g.fillRect(0, 0, 900, 135);

        g.setColor(new Color(159, 223, 255));
        g.fillRect(0, 0, 900, 5);

        g.setColor(new Color(8, 51, 96));
        g.fillRoundRect(22, 8, 124, 120, 20, 20);
        g.fillRoundRect(235, 8, 471, 120, 20, 20);
        g.setColor(new Color(81, 162, 221));
        g.setStroke(new BasicStroke(2));
        g.drawRoundRect(22, 8, 124, 120, 20, 20);
        g.drawRoundRect(235, 8, 471, 120, 20, 20);

        // 지갑 강화 버튼 설명은 하단 UI 틀 안에 충분히 들어오도록 배치
        g.setFont(new Font("Dialog", Font.BOLD, 11));
        String walletText = walletLevel >= 5
                ? "Lv.5 / MAX"
                : "Lv." + walletLevel + " / UP " + walletUpgradeCost + "원";
        FontMetrics fm = g.getFontMetrics();
        int textX = 84 - fm.stringWidth(walletText) / 2;
        g.setColor(new Color(255, 90, 80));
        g.drawString(walletText, textX, 125);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.BOLD, 11));
        g.drawString("유닛 소환", 439, 124);
    }

    private void drawHealthBar(Graphics g, Unit unit, int visualHeight, Color teamColor) {
        int width = 35;
        int x = (int) (unit.center() - width / 2.0);
        // 유닛 발 위치를 기준으로 이미지 상단보다 12px 위에 체력바를 배치.
        int spriteTop = (int) Math.round(unit.y + unit.height - visualHeight);
        int y = spriteTop - 12;
        int remainingWidth = (int) (width * Math.max(0, unit.hp) / unit.maxHp);

        g.setColor(Color.GRAY);
        g.fillRect(x, y, width, 4);

        g.setColor(teamColor);
        g.fillRect(x, y, remainingWidth, 4);
    }
    
    void setMoney(int money1, int max1, int money2, int max2) {
        if (localPlayerId == 1) {
            setMoneyInfo(money1, max1);
        } else if (localPlayerId == 2) {
            setMoneyInfo(money2, max2);
        }
    }
    
    void setWallet(int level1, int cost1, int level2, int cost2) {
        if (localPlayerId == 1) {
            walletLevel = level1;
            setWalletUpgradeCost(cost1);
        } else if (localPlayerId == 2) {
            walletLevel = level2;
            setWalletUpgradeCost(cost2);
        } else {
            return;
        }
        btnWallet.setEnabled(isPlaying && walletLevel < 5 && winnerId == 0);
    }
    
    void setGameState(String state) {
        isPlaying = state.equals("PLAYING");
        showWaiting(state.equals("WAITING") && localPlayerId > 0 && !gameFinished);

        boolean canPlay = isPlaying && !gameFinished
                && (localPlayerId == 1 || localPlayerId == 2);

        for (JButton button : spawnButtons) {
            button.setEnabled(canPlay);
        }

        btnWallet.setEnabled(canPlay && walletLevel < 5);
    }
}
