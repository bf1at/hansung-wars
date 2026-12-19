package hansungwar.unit;

import hansungwar.Unit;

public class Sangjji extends Unit {
    // 빠르게 접근하는 근접 딜러 상찌의 능력치와 비용 설정
    public Sangjji() {
        super(3, "Sangjji", 120);
        moveSpeed = 1.4;
        attackPower = 22;
        attackSpeed = 0.7;
        attackRange = 40;
        cost = 100;
    }
}
