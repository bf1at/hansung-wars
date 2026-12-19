package hansungwar;

import hansungwar.unit.*;

public class Unit extends GameObject{
    int id; // 같은 종류의 유닛도 개별적으로 구분하는 고유 번호
    final int type; // 소환 버튼에 대응하는 유닛 종류 번호
    final String spriteName;
    final double maxHp;
    protected int cost;
	enum State {
		IDLE,
	    MOVE,
	    ATTACK,
	    DIE
	}
	
	State state;
	long removeAtMs; // 사망 유닛 제거 예정 시각(ms), 0이면 예약 전
	
	protected double moveSpeed = 1.0; // 한 번의 이동으로 전진하는 픽셀 수
	protected double attackPower = 20.0;
	protected double attackSpeed = 1.0; // 공격 간격(초), 값이 작을수록 자주 공격
	long lastAttackTimeMs = 0;
	long projectileReadyAtMs; // 발사 예정 시각(ms), 0이면 대기 중인 발사 없음
	protected double attackRange = 40.0;
	
	// 종류 정보가 없는 유닛을 기본 능력치로 초기화
	public Unit() {
		this(0, null, 100);
	}

	// 유닛의 종류, 이미지 이름, 체력과 초기 이동 상태 설정
	protected Unit(int type, String spriteName, double maxHp) {
		this.type = type;
		this.spriteName = spriteName;
		this.maxHp = maxHp;
		hp = maxHp;
		width = 40;
		height = 40;
		this.state = State.MOVE;
	}
	
	// 소환 버튼과 서버가 공유하는 종류 번호로 유닛 생성
	static Unit create(int type) {
		switch (type) {
			case 1: return new Sangsangbugi();
			case 2: return new Hansungnyangi();
			case 3: return new Sangjji();
			case 4: return new KokkoKkukkuk();
			default: throw new IllegalArgumentException("잘못된 유닛 종류: " + type);
		}
	}

	// 이동 상태로 전환하고 진행 방향과 속도에 따라 위치 갱신
	public void move(int direction) {
		if(this.state != State.MOVE)
			this.state = State.MOVE;
		x += moveSpeed * direction;
	}
	
	// 공격 간격이 지나면 공격 상태와 시각을 갱신하고 성공 여부 반환
	public boolean tryAttack(long now) {
	    long intervalMs = (long) (attackSpeed * 1000);

	    if (now - lastAttackTimeMs < intervalMs) {
	        return false;
	    }

	    state = State.ATTACK;
	    lastAttackTimeMs = now;
	    return true;
	}
	
	// 준비 중인 발사를 취소하고 사망 상태로 전환
	@Override
	public void die() {
		projectileReadyAtMs = 0;
		if(this.state != State.DIE)
			this.state = State.DIE;
	}
}
