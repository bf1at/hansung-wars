package hansungwar;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.LineBorder;
import java.util.List;

public class GamePanel extends JPanel {

    private final GameLogic gameLogic = new GameLogic();
    private final JButton spawnButton = new JButton("1");
    private int playerId;
	

    public GamePanel() {
    	
        setLayout(null);
        setPreferredSize(new Dimension(900, 600));
        
        JPanel panel = new JPanel();
        panel.setBorder(new LineBorder(new Color(0, 0, 0)));
        panel.setBounds(0, 465, 900, 135);
        add(panel);
        panel.setLayout(null);
        
        spawnButton.setBounds(33, 27, 82, 75);
        spawnButton.setEnabled(false);
        panel.add(spawnButton);
        spawnButton.addActionListener(e -> {
            gameLogic.spawn(playerId);
            repaint();
        });
        
        JButton btnNewButton_2 = new JButton("2");
        btnNewButton_2.setBounds(148, 27, 82, 75);
        panel.add(btnNewButton_2);
        btnNewButton_2.setEnabled(false);
        
        JButton btnNewButton_3 = new JButton("3");
        btnNewButton_3.setBounds(266, 27, 82, 75);
        panel.add(btnNewButton_3);
        btnNewButton_3.setEnabled(false);
        
        JButton btnNewButton_4 = new JButton("4");
        btnNewButton_4.setBounds(390, 27, 82, 75);
        panel.add(btnNewButton_4);
        btnNewButton_4.setEnabled(false);
        
        JButton btnNewButton_5 = new JButton("5");
        btnNewButton_5.setBounds(510, 27, 82, 75);
        panel.add(btnNewButton_5);
        btnNewButton_5.setEnabled(false);
        
        Timer timer = new Timer(10, e -> {
            gameLogic.update();
            repaint();
        });
        timer.start();
    }

    void setPlayerId(int playerId) {
        this.playerId = playerId;
        spawnButton.setEnabled(playerId == 1 || playerId == 2);
    }

    // 화면에 요소 그리기
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        
        List<Unit> player1Units = gameLogic.getPlayer1Units();
        List<Unit> player2Units = gameLogic.getPlayer2Units();
        int length1 = player1Units.size();
    	for(int i=0; i<length1; i++) {
    		Unit unit = player1Units.get(i);
    		g.setColor(Color.BLUE);
    		g.fillRect((int)unit.x, (int)unit.y, (int)unit.width, (int)unit.height);
    		drawHealthBar(g, unit);
    	}
        
    	int length2 = player2Units.size();
    	for(int i=0; i<length2; i++) {
    		Unit unit = player2Units.get(i);
    		g.setColor(Color.RED);
    		g.fillRect((int)unit.x, (int)unit.y, (int)unit.width, (int)unit.height);
    		drawHealthBar(g, unit);
    	}
    }
    
    private void drawHealthBar(Graphics g, Unit unit) {
        int width = 35;
        int x = (int) (unit.center() - width / 2.0);
        int y = (int) unit.y - 10;
        int remainingWidth = (int) (width * Math.max(0, unit.hp) / 100.0);

        g.setColor(Color.GRAY);
        g.fillRect(x, y, width, 4);

        g.setColor(Color.GREEN);
        g.fillRect(x, y, remainingWidth, 4);
    }
}
