package hansungwar;

public class Unit extends GameObject{
    int id;
	enum State {
		IDLE,
	    MOVE,
	    ATTACK,
	    DIE
	}
	
	State state;
	long removeAtMs;
	
	double moveSpeed = 1.0;
	double attackPower = 20.0;
	double attackSpeed = 1.0;
	long lastAttackTimeMs = 0; // 밀리초 단위
	double attackRange = 40.0;
	
	public Unit() {
		hp = 100;
		width = 40;
		height = 40;
		this.state = State.MOVE;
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
		if(this.state != State.DIE)
			this.state = State.DIE;
	}
}
