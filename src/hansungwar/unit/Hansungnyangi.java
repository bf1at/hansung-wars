package hansungwar.unit;

import hansungwar.Unit;

// 중거리 마법사
public class Hansungnyangi extends Unit {
    public Hansungnyangi() {
        super(2, "Hansungnyangi", 90);
        moveSpeed = 1;
        attackPower = 24;
        attackSpeed = 2;
        attackRange = 130;
        cost = 300;
    }
}
