package hansungwar.unit;

import hansungwar.Unit;

// 근접 딜러
public class Sangjji extends Unit {
    public Sangjji() {
        super(3, "Sangjji", 120);
        moveSpeed = 1.4;
        attackPower = 22;
        attackSpeed = 0.7;
        attackRange = 40;
        cost = 100;
    }
}
