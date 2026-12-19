package hansungwar;

import java.util.HashSet;

public class Projectile {
    static final int HALF_SIZE = 4; // 충돌 판정에 사용할 투사체 한 변의 절반
    private final double speed;
    private double attackPower;
    private HashSet<GameObject> hitTargets; // 관통탄이 이미 맞힌 대상을 기록하며 일반탄은 null 사용
    final int owner; // 발사한 유닛의 진영 번호
    final int unitType;
    double x;
    final double y;
    final double targetX;

    // 투사체의 출발 위치, 목표 지점과 종류별 속도 설정
    Projectile(int owner, int unitType, double x, double y, double targetX) {
        this.owner = owner;
        this.unitType = unitType;
        this.x = x;
        this.y = y;
        this.targetX = targetX;
        speed = unitType == 4 ? 15 : 5;
    }

    // 화면 밖까지 진행하며 여러 적을 공격하는 털실 생성
    static Projectile piercingShot(int owner, Unit attacker) {
        double end = owner == 1 ? 900 + HALF_SIZE : -HALF_SIZE;
        Projectile shot = new Projectile(owner, attacker.type, attacker.center(),
                attacker.y + attacker.height - 34, end);
        shot.attackPower = attacker.attackPower;
        shot.hitTargets = new HashSet<>();
        return shot;
    }

    // 여러 대상을 관통하는 투사체인지 확인
    boolean isPiercing() {
        return hitTargets != null;
    }

    // 이동 구간 전체에서 충돌을 검사하고 같은 대상에는 한 발당 한 번만 피해 적용
    double hitDamage(GameObject target, double previousX) {
        double left = Math.min(previousX, x) - HALF_SIZE;
        double right = Math.max(previousX, x) + HALF_SIZE;
        if (target.hp <= 0 || target.x > right || target.x + target.width < left
                || target.y > y + HALF_SIZE || target.y + target.height < y - HALF_SIZE) {
            return 0;
        }
        return hitTargets.add(target) ? attackPower : 0;
    }

    // 목표까지 이동하고 도착하면 제거할 수 있도록 true 반환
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
