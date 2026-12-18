package hansungwar.unit;

import hansungwar.Unit;

// 원거리 딜러
public class KokkoKkukkuk extends Unit {
    public KokkoKkukkuk() {
        super(4, "Kokko_Kkukkuk", 75);
        moveSpeed = 0.9;
        attackPower = 7;
        attackSpeed = 0.33;
        attackRange = 220;
        cost = 200;
    }
}
