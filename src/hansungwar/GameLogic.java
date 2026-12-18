package hansungwar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class GameLogic {
    final Base player1Base = new Base(2, 150);
    final Base player2Base = new Base(723, 150);
    private int nextUnitId = 1;
    public static final int DRAW = -1;
    private int winnerId;
    
    // 돈 관련 변수
    int player1Money = 600; // 현재 보유 돈
    int player2Money = 600;
    int player1MaxMoney = 1200; // 최대 소유가능 돈
    int player2MaxMoney = 1200;
    int player1Income = 50; // 초당 수입
    int player2Income = 50;
    long lastIncomeTime = 0;
    int player1WalletLevel = 1; // 지갑 레벨
    int player2WalletLevel = 1;
    int player1UpgradeCost = 300; // 지갑 강화 비용
    int player2UpgradeCost = 300;

    public int getWinnerId() {
        return winnerId;
    }
    private final ArrayList<Unit> player1Units = new ArrayList<>();
    private final ArrayList<Unit> player2Units = new ArrayList<>();
    private final ArrayList<Projectile> projectiles = new ArrayList<>();

    // 한성냥이의 ATTACK 시트는 12프레임, 8FPS.
    // 8번째 프레임(0-based index 7)부터 털실이 손을 떠나므로 7 * 125ms 뒤 생성.
    private static final long HANSUNGNYANGI_FIRE_DELAY_MS = 7L * 125L; // 875ms
    private final ArrayList<PendingYarnShot> pendingYarnShots = new ArrayList<>();

    private static final class PendingYarnShot {
        final int owner;
        final Unit attacker;
        final long releaseAtMs;

        PendingYarnShot(int owner, Unit attacker, long releaseAtMs) {
            this.owner = owner;
            this.attacker = attacker;
            this.releaseAtMs = releaseAtMs;
        }
    }


    List<Projectile> getProjectiles() {
        return Collections.unmodifiableList(projectiles);
    }

    public void spawn(int playerId) {
        spawn(playerId, 1);
    }

    public boolean spawn(int playerId, int type) {
        if (winnerId != 0) 
        	return false;
        Unit unit = Unit.create(type);
        unit.y = 425;
        
        switch (playerId) {
            case 1:
                if (player1Money < unit.cost)
                    return false;
                player1Money -= unit.cost;
                unit.x = 50;
                player1Units.add(unit);
                break;
            case 2:
                if (player2Money < unit.cost)
                    return false;
                player2Money -= unit.cost;
                unit.x = 810;
                player2Units.add(unit);
                break;
            default:
                return false;
        }
        unit.id = nextUnitId++;
        return true;
    }

    List<Unit> getPlayer1Units() {
        return Collections.unmodifiableList(player1Units);
    }

    List<Unit> getPlayer2Units() {
        return Collections.unmodifiableList(player2Units);
    }

    public void update() {
        if (winnerId != 0) return;
        long now = System.currentTimeMillis();
        updateMoney(now); // 1초마다 돈 증가

        // 양쪽 이동 대상을 먼저 정한 뒤 움직임
        ArrayList<Unit> movers1 = findMovers(player1Units, player2Units, player2Base, 1);
        ArrayList<Unit> movers2 = findMovers(player2Units, player1Units, player1Base, -1);

        for (Unit unit : movers1) {
            unit.move(1);
        }
        for (Unit unit : movers2) {
            unit.move(-1);
        }

        // 양쪽 피해를 모두 계산한 뒤 체력에 반영
        Map<GameObject, Double> damage = new HashMap<>();
        projectiles.removeIf(shot -> moveProjectile(shot, damage));
        collectDamage(player1Units, player2Units, player2Base, 1, now, damage);
        collectDamage(player2Units, player1Units, player1Base, -1, now, damage);

        // 공격 시작에는 예약만 하고, 실제 발사 프레임에 투사체를 만든다.
        releasePendingYarnShots(now);

        for (GameObject target : damage.keySet()) {
            target.takeDamage(damage.get(target));
        }

        if (player1Base.hp == 0 && player2Base.hp == 0) {
            winnerId = DRAW;
        } else if (player2Base.hp == 0) {
            winnerId = 1;
        } else if (player1Base.hp == 0) {
            winnerId = 2;
        }

        if (winnerId != 0) {
            projectiles.clear();
            pendingYarnShots.clear();
        }
        removeDeadUnits(player1Units, now);
        removeDeadUnits(player2Units, now);
    }

    private GameObject findTarget(Unit unit, List<Unit> enemies, Base enemyBase, int direction) {
        Unit closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        for (Unit enemy : enemies) {
            if (enemy.state == Unit.State.DIE) {
                continue;
            }

            double distance = (enemy.center() - unit.center()) * direction;
            if (distance >= 0 && distance <= unit.attackRange && distance < closestDistance) {
                closest = enemy;
                closestDistance = distance;
            }
        }

        // 사거리 안에 적 유닛이 없으면 기지의 앞쪽 벽까지 거리를 확인한다.
        if (closest != null) {
            return closest;
        }
        double wall = enemyBase.front(direction);
        double distance = (wall - unit.center()) * direction;
        if (enemyBase.hp > 0 && distance >= 0 && distance <= unit.attackRange) {
            return enemyBase;
        }
        return null;
    }

    private ArrayList<Unit> findMovers(List<Unit> allies, List<Unit> enemies, Base enemyBase, int direction) {
        ArrayList<Unit> movers = new ArrayList<>();
        for (Unit unit : allies) {
            if (unit.state != Unit.State.DIE && findTarget(unit, enemies, enemyBase, direction) == null) {
                movers.add(unit);
            }
        }
        return movers;
    }

    private boolean moveProjectile(Projectile shot, Map<GameObject, Double> damage) {
        double previousX = shot.x;
        boolean finished = shot.move();
        if (shot.isPiercing()) {
            List<Unit> enemies = shot.owner == 1 ? player2Units : player1Units;
            Base enemyBase = shot.owner == 1 ? player2Base : player1Base;
            for (Unit enemy : enemies) {
                collectHit(shot, enemy, previousX, damage);
            }
            collectHit(shot, enemyBase, previousX, damage);
        }
        return finished;
    }

    private void collectHit(Projectile shot, GameObject target, double previousX,
                            Map<GameObject, Double> damage) {
        double hit = shot.hitDamage(target, previousX);
        if (hit > 0) {
            damage.merge(target, hit, Double::sum);
        }
    }

    // 공격 도중 죽거나 이동 상태로 바뀌면 발사를 취소한다.
    // GameLogic.update()에서 매 틱 실행하여 양쪽 진영의 발사 시점을 동일하게 처리.
    private void releasePendingYarnShots(long now) {
        for (int i = pendingYarnShots.size() - 1; i >= 0; i--) {
            PendingYarnShot pending = pendingYarnShots.get(i);
            Unit attacker = pending.attacker;
            if (attacker.hp <= 0 || attacker.state != Unit.State.ATTACK) {
                pendingYarnShots.remove(i);
                continue;
            }
            if (now >= pending.releaseAtMs) {
                projectiles.add(Projectile.piercingShot(pending.owner, attacker));
                pendingYarnShots.remove(i);
            }
        }
    }

    private void collectDamage(List<Unit> allies, List<Unit> enemies, Base enemyBase,
                               int direction, long now, Map<GameObject, Double> damage) {
        for (Unit unit : allies) {
            if (unit.state == Unit.State.DIE) {
                continue;
            }
            GameObject target = findTarget(unit, enemies, enemyBase, direction);
            if (target != null && unit.tryAttack(now)) {
                int owner = direction == 1 ? 1 : 2;
                if (unit.type == 2) {
                    // 기존: 공격 시작 즉시 발사. 변경: 8번째 애니메이션 프레임에 발사.
                    pendingYarnShots.add(new PendingYarnShot(
                            owner, unit, now + HANSUNGNYANGI_FIRE_DELAY_MS));
                    continue;
                }
                if (unit.type == 4) {
                    double targetX = target == enemyBase ? enemyBase.front(direction) : target.center();
                    projectiles.add(new Projectile(owner, unit.type, unit.center(), unit.y + unit.height - 34, targetX));
                }
                damage.merge(target, unit.attackPower, Double::sum);
            }
        }
    }

    private void removeDeadUnits(List<Unit> units, long now) {
        for (Unit unit : units) {
            if (unit.state == Unit.State.DIE && unit.removeAtMs == 0) {
                unit.removeAtMs = now + 2000;
            }
        }
        units.removeIf(unit -> unit.state == Unit.State.DIE && now >= unit.removeAtMs);
    }
    
    private void updateMoney(long now) {
        if (now - lastIncomeTime >= 1000) {
            player1Money += player1Income;
            player2Money += player2Income;

            if (player1Money > player1MaxMoney)
                player1Money = player1MaxMoney;
            if (player2Money > player2MaxMoney)
                player2Money = player2MaxMoney;

            lastIncomeTime = now;
        }
    }
    
    public boolean upgradeWallet(int playerId) {
        if (winnerId != 0)
            return false;

        switch (playerId) {
            case 1:
                if (player1WalletLevel >= 5)
                    return false;
                if (player1Money < player1UpgradeCost)
                    return false;
                player1Money -= player1UpgradeCost;
                player1WalletLevel++;
                player1MaxMoney += 300;
                player1Income += 15;
                player1UpgradeCost += 150;
                break;
            case 2:
                if (player2WalletLevel >= 5)
                    return false;
                if (player2Money < player2UpgradeCost)
                    return false;
                player2Money -= player2UpgradeCost;
                player2WalletLevel++;
                player2MaxMoney += 300;
                player2Income += 15;
                player2UpgradeCost += 150;
                break;
            default:
                return false;
        }
        return true;
    }
}
