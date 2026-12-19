package hansungwar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class GameLogic {
    // 털실을 던지는 동작에 맞춰 발사 시점 조정
    private static final long YARN_DELAY_MS = 850;
    final Base player1Base = new Base(2, 150);
    final Base player2Base = new Base(723, 150);
    private int nextUnitId = 1;
    public static final int DRAW = -1;
    private int winnerId;
    
    int player1Money = 600;
    int player2Money = 600;
    int player1MaxMoney = 1200;
    int player2MaxMoney = 1200;
    int player1Income = 50; // 초당 지급할 골드 설정
    int player2Income = 50;
    long lastIncomeTime = 0; // 마지막 골드 지급 시각을 밀리초로 기록
    int player1WalletLevel = 1;
    int player2WalletLevel = 1;
    int player1UpgradeCost = 300;
    int player2UpgradeCost = 300;
    
    enum GameState {
        WAITING,
        PLAYING,
        GAME_OVER
    }
    GameState gameState = GameState.WAITING;

    // 결과가 없으면 0, 무승부면 -1, 그 외에는 승자 번호 반환
    public int getWinnerId() {
        return winnerId;
    }
    private final ArrayList<Unit> player1Units = new ArrayList<>();
    private final ArrayList<Unit> player2Units = new ArrayList<>();
    private final ArrayList<Projectile> projectiles = new ArrayList<>();

    // 서버가 전송할 투사체 목록을 읽기 전용으로 제공
    List<Projectile> getProjectiles() {
        return Collections.unmodifiableList(projectiles);
    }

    // 경기 상태와 잔액을 확인한 뒤 비용을 차감하고 해당 진영에 유닛 배치
    public boolean spawn(int playerId, int type) {
    	if (gameState != GameState.PLAYING)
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

    // 1번 진영의 유닛 목록을 읽기 전용으로 제공
    List<Unit> getPlayer1Units() {
        return Collections.unmodifiableList(player1Units);
    }

    // 2번 진영의 유닛 목록을 읽기 전용으로 제공
    List<Unit> getPlayer2Units() {
        return Collections.unmodifiableList(player2Units);
    }

    // 한 번의 갱신에서 골드 지급, 이동, 전투, 승패 판정 처리
    public void update() {
    	if (gameState != GameState.PLAYING) return;
        long now = System.currentTimeMillis();
        updateMoney(now);

        // 이동 순서가 결과에 영향을 주지 않도록 양쪽 이동 대상을 먼저 결정
        ArrayList<Unit> movers1 = findMovers(player1Units, player2Units, player2Base, 1);
        ArrayList<Unit> movers2 = findMovers(player2Units, player1Units, player1Base, -1);

        for (Unit unit : movers1) {
            unit.move(1);
        }
        for (Unit unit : movers2) {
            unit.move(-1);
        }

        // 동시 공격이 가능하도록 양쪽 피해를 모아 한 번에 적용
        Map<GameObject, Double> damage = new HashMap<>();
        projectiles.removeIf(shot -> moveProjectile(shot, damage));
        collectDamage(player1Units, player2Units, player2Base, 1, now, damage);
        collectDamage(player2Units, player1Units, player1Base, -1, now, damage);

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
            gameState = GameState.GAME_OVER;
            projectiles.clear();
        }
        removeDeadUnits(player1Units, now);
        removeDeadUnits(player2Units, now);
    }

    // 전방 사거리 안에서 가장 가까운 적 유닛을 우선 선택하고 없으면 기지 확인
    private GameObject findTarget(Unit unit, List<Unit> enemies, Base enemyBase, int direction) {
        Unit closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        for (Unit enemy : enemies) {
            if (enemy.state == Unit.State.DIE) {
                continue;
            }

            // 진행 방향을 곱해 뒤쪽의 적은 음수 거리로 구분
            double distance = (enemy.center() - unit.center()) * direction;
            if (distance >= 0 && distance <= unit.attackRange && distance < closestDistance) {
                closest = enemy;
                closestDistance = distance;
            }
        }

        if (closest != null) {
            return closest;
        }
        double wall = enemyBase.front(direction); // 적 기지에서 공격자와 마주 보는 외벽의 x좌표
        double distance = (wall - unit.center()) * direction;
        if (enemyBase.hp > 0 && distance >= 0 && distance <= unit.attackRange) {
            return enemyBase;
        }
        return null;
    }

    // 공격 대상이 없고 발사 준비 중이 아닌 생존 유닛 선별
    private ArrayList<Unit> findMovers(List<Unit> allies, List<Unit> enemies, Base enemyBase, int direction) {
        ArrayList<Unit> movers = new ArrayList<>();
        for (Unit unit : allies) {
            if (unit.state != Unit.State.DIE && unit.projectileReadyAtMs == 0
                    && findTarget(unit, enemies, enemyBase, direction) == null) {
                movers.add(unit);
            }
        }
        return movers;
    }

    // 투사체를 이동시키고 관통 피해를 계산한 뒤 제거 여부 반환
    private boolean moveProjectile(Projectile shot, Map<GameObject, Double> damage) {
        double previousX = shot.x; // 투사체가 한 번에 적을 지나쳐도 충돌을 검사하도록 이동 전 위치 보관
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

    // 투사체가 명중하면 대상별 피해 합계에 추가
    private void collectHit(Projectile shot, GameObject target, double previousX,
                            Map<GameObject, Double> damage) {
        double hit = shot.hitDamage(target, previousX);
        if (hit > 0) {
            damage.merge(target, hit, Double::sum);
        }
    }

    // 공격 간격에 따라 피해를 누적하거나 투사체 발사 처리
    private void collectDamage(List<Unit> allies, List<Unit> enemies, Base enemyBase,
                               int direction, long now, Map<GameObject, Double> damage) {
        int owner = direction == 1 ? 1 : 2;
        for (Unit unit : allies) {
            if (unit.state == Unit.State.DIE) {
                continue;
            }
            // 발사 준비 중 대상이 사라져도 원래 방향으로 털실 발사
            if (unit.projectileReadyAtMs != 0) {
                if (now >= unit.projectileReadyAtMs) {
                    projectiles.add(Projectile.piercingShot(owner, unit));
                    unit.projectileReadyAtMs = 0;
                }
                continue;
            }
            GameObject target = findTarget(unit, enemies, enemyBase, direction);
            if (target != null && unit.tryAttack(now)) {
                if (unit.type == 2) {
                    unit.projectileReadyAtMs = now + YARN_DELAY_MS;
                    continue;
                }
                // 꼬꼬꾸꾸는 즉시 피해를 주고 투사체는 화면 효과로만 사용
                if (unit.type == 4) {
                    double targetX = target == enemyBase ? enemyBase.front(direction) : target.center();
                    projectiles.add(new Projectile(owner, unit.type, unit.center(), unit.y + unit.height - 34, targetX));
                }
                damage.merge(target, unit.attackPower, Double::sum);
            }
        }
    }

    // 사망 애니메이션을 위해 죽은 유닛을 2초 뒤에 제거
    private void removeDeadUnits(List<Unit> units, long now) {
        for (Unit unit : units) {
            if (unit.state == Unit.State.DIE && unit.removeAtMs == 0) {
                unit.removeAtMs = now + 2000;
            }
        }
        units.removeIf(unit -> unit.state == Unit.State.DIE && now >= unit.removeAtMs);
    }
    
    // 1초마다 각 진영의 보유 한도 안에서 골드 지급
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
    
    // 잔액과 레벨을 확인하고 지갑의 보유 한도와 초당 수입을 높인 뒤 다음 비용 설정
    public boolean upgradeWallet(int playerId) {
    	if (gameState != GameState.PLAYING)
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
    
    // 대기 상태에서 경기를 시작하고 첫 골드 지급의 기준 시각 설정
    public void startGame() {
        if (gameState != GameState.WAITING)
            return;

        gameState = GameState.PLAYING;
        lastIncomeTime = System.currentTimeMillis();
    }
    
    // 경기 중 1번 또는 2번 플레이어가 퇴장하면 상대의 승리로 처리
    public void forfeit(int playerId) {
        if (gameState != GameState.PLAYING)
            return;

        if (playerId == 1)
            winnerId = 2;
        else if (playerId == 2)
            winnerId = 1;
        else
            return;

        gameState = GameState.GAME_OVER;
    }
}
