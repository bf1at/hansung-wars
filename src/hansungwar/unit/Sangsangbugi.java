package hansungwar.unit;

import hansungwar.Unit;

public class Sangsangbugi extends Unit {
    // 체력이 높은 근접 탱커 상상부기의 능력치와 비용 설정
    public Sangsangbugi() {
        super(1, "Sangsangbugi", 220);
        moveSpeed = 0.7;
        attackPower = 12;
        attackSpeed = 1.2;
        attackRange = 30;
        cost = 150;
    }
}
