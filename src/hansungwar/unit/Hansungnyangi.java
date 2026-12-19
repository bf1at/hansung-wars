package hansungwar.unit;

import hansungwar.Unit;

public class Hansungnyangi extends Unit {
    // 털실로 여러 적을 관통하는 한성냥이의 능력치와 비용 설정
    public Hansungnyangi() {
        super(2, "Hansungnyangi", 90);
        moveSpeed = 1;
        attackPower = 24;
        attackSpeed = 2;
        attackRange = 130;
        cost = 300;
    }
}
