package hansungwar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GameLogic {
    private int nextUnitId = 1;
    private final ArrayList<Unit> player1Units = new ArrayList<>();
    private final ArrayList<Unit> player2Units = new ArrayList<>();

    public void spawn(int playerId) {
        Unit unit = new Unit();
        unit.id = nextUnitId++;
        unit.y = 425;

        switch (playerId) {
            case 1:
                unit.x = 50;
                player1Units.add(unit);
                break;
            case 2:
                unit.x = 810;
                player2Units.add(unit);
                break;
            default:
                throw new IllegalArgumentException("Invalid player ID: " + playerId);
        }
    }

    List<Unit> getPlayer1Units() {
        return Collections.unmodifiableList(player1Units);
    }

    List<Unit> getPlayer2Units() {
        return Collections.unmodifiableList(player2Units);
    }

    public void update() {
        long now = System.currentTimeMillis();

        // 양쪽 이동 대상을 먼저 정한 뒤 움직임
        ArrayList<Unit> movers1 = findMovers(player1Units, player2Units, 1);
        ArrayList<Unit> movers2 = findMovers(player2Units, player1Units, -1);

        for (Unit unit : movers1) {
            unit.move(1);
        }
        for (Unit unit : movers2) {
            unit.move(-1);
        }

        // 양쪽 피해를 모두 계산한 뒤 체력에 반영
        double[] damageToP2 = collectDamage(player1Units, player2Units, 1, now);
        double[] damageToP1 = collectDamage(player2Units, player1Units, -1, now);
        applyDamage(player1Units, damageToP1, now);
        applyDamage(player2Units, damageToP2, now);

        player1Units.removeIf(unit -> unit.state == Unit.State.DIE && now >= unit.removeAtMs);
        player2Units.removeIf(unit -> unit.state == Unit.State.DIE && now >= unit.removeAtMs);
    }

    private int findTargetIndex(Unit unit, ArrayList<Unit> enemies, int direction) {
        int targetIndex = -1;
        double closestDistance = Double.POSITIVE_INFINITY;

        for (int i = 0; i < enemies.size(); i++) {
            Unit enemy = enemies.get(i);

            if (enemy.state == Unit.State.DIE) {
                continue;
            }

            double distance = (enemy.center() - unit.center()) * direction;

            if (distance >= 0 && distance <= unit.attackRange
                    && distance < closestDistance) {
                closestDistance = distance;
                targetIndex = i;
            }
        }

        return targetIndex;
    }
    
    private ArrayList<Unit> findMovers(ArrayList<Unit> allies, ArrayList<Unit> enemies, int direction) {
    	ArrayList<Unit> movers = new ArrayList<>();

    	for (Unit unit : allies) {
    		if (unit.state == Unit.State.DIE) {
    			continue;
    		}

    		if (findTargetIndex(unit, enemies, direction) == -1) {
    			movers.add(unit);
    		}
    	}
	
    	return movers;
    }
    
    private double[] collectDamage(ArrayList<Unit> allies, ArrayList<Unit> enemies, int direction, long now) {
    	double[] damage = new double[enemies.size()];

    	for (Unit unit : allies) {
    		if (unit.state == Unit.State.DIE) {
    			continue;
    		}

    		int targetIndex = findTargetIndex(unit, enemies, direction);

    		if (targetIndex != -1 && unit.tryAttack(now)) {
    			damage[targetIndex] += unit.attackPower;
    		}
    	}

    	return damage;
    }
    
    private void applyDamage(ArrayList<Unit> units, double[] damage, long now) {
        for (int i = 0; i < units.size(); i++) {
            if (damage[i] == 0) {
                continue;
            }

            Unit unit = units.get(i);
            unit.takeDamage(damage[i]);

            if (unit.state == Unit.State.DIE) {
                unit.removeAtMs = now + 2000;
            }
        }
    }
}
