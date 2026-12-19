package hansungwar.unit;

import hansungwar.Unit;

public class KokkoKkukkuk extends Unit {
    // 원거리에서 빠르게 공격하는 꼬꼬꾸꾸의 능력치와 비용 설정
    public KokkoKkukkuk() {
        super(4, "Kokko_Kkukkuk", 75);
        moveSpeed = 0.9;
        attackPower = 7;
        attackSpeed = 0.33;
        attackRange = 220;
        cost = 200;
    }
}
