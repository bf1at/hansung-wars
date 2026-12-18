package hansungwar;

import hansungwar.unit.*;

public class Unit extends GameObject{
    int id;
    final int type;
    final String spriteName;
    final double maxHp;
    protected int cost; // 소환 비용
	enum State {
		IDLE,
	    MOVE,
	    ATTACK,
	    DIE
	}
	
	State state;
	long removeAtMs;
	
	protected double moveSpeed = 1.0;
	protected double attackPower = 20.0;
	protected double attackSpeed = 1.0; // 공격 간격(초)
	long lastAttackTimeMs = 0; // 밀리초 단위
	long projectileReadyAtMs;
	protected double attackRange = 40.0;
	
	public Unit() {
		this(0, null, 100);
	}

	protected Unit(int type, String spriteName, double maxHp) {
		this.type = type;
		this.spriteName = spriteName;
		this.maxHp = maxHp;
		hp = maxHp;
		width = 40;
		height = 40;
		this.state = State.MOVE;
	}
	
	static Unit create(int type) {
		switch (type) {
			case 1: return new Sangsangbugi();
			case 2: return new Hansungnyangi();
			case 3: return new Sangjji();
			case 4: return new KokkoKkukkuk();
			default: throw new IllegalArgumentException("잘못된 유닛 종류: " + type);
		}
	}

	public void move(int direction) {
		if(this.state != State.MOVE)
			this.state = State.MOVE;
		x += moveSpeed * direction;
	}
	
	public boolean tryAttack(long now) {
	    long intervalMs = (long) (attackSpeed * 1000);

	    if (now - lastAttackTimeMs < intervalMs) {
	        return false;
	    }

	    state = State.ATTACK;
	    lastAttackTimeMs = now;
	    return true;
	}
	
	@Override
	public void die() {
		projectileReadyAtMs = 0;
		if(this.state != State.DIE)
			this.state = State.DIE;
	}
}
