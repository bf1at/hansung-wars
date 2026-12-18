package hansungwar.unit;

import hansungwar.Unit;

// 근접 탱커
public class Sangsangbugi extends Unit {
    public Sangsangbugi() {
        super(1, "Sangsangbugi", 220);
        moveSpeed = 0.7;
        attackPower = 12;
        attackSpeed = 1.2;
        attackRange = 30;
        cost = 150;
    }
}
