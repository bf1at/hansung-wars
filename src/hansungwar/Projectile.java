package hansungwar;

import java.util.HashSet;

public class Projectile {
    static final int HALF_SIZE = 4;
    private final double speed;
    private double attackPower;
    private HashSet<GameObject> hitTargets;
    final int owner;
    final int unitType;
    double x;
    final double y;
    final double targetX;

    Projectile(int owner, int unitType, double x, double y, double targetX) {
        this.owner = owner;
        this.unitType = unitType;
        this.x = x;
        this.y = y;
        this.targetX = targetX;
        speed = unitType == 4 ? 15 : 5;
    }

    static Projectile piercingShot(int owner, Unit attacker) {
        double end = owner == 1 ? 900 + HALF_SIZE : -HALF_SIZE;
        Projectile shot = new Projectile(owner, attacker.type, attacker.center(),
                attacker.y + attacker.height - 34, end);
        shot.attackPower = attacker.attackPower;
        shot.hitTargets = new HashSet<>();
        return shot;
    }

    boolean isPiercing() {
        return hitTargets != null;
    }

    // 이번 이동 구간과 겹치는 대상마다 한 발당 한 번만 피해를 준다.
    double hitDamage(GameObject target, double previousX) {
        double left = Math.min(previousX, x) - HALF_SIZE;
        double right = Math.max(previousX, x) + HALF_SIZE;
        if (target.hp <= 0 || target.x > right || target.x + target.width < left
                || target.y > y + HALF_SIZE || target.y + target.height < y - HALF_SIZE) {
            return 0;
        }
        return hitTargets.add(target) ? attackPower : 0;
    }

    // 목표에 도착하면 true를 반환한다.
    boolean move() {
        double distance = targetX - x;
        if (Math.abs(distance) <= speed) {
            x = targetX;
            return true;
        }
        x += distance > 0 ? speed : -speed;
        return false;
    }
}
