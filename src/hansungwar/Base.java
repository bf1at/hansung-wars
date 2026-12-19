package hansungwar;

public class Base extends GameObject {
    static final int MAX_HP = 1000;

    // 공격 방향에 따라 유닛과 마주 보는 기지 외벽의 x좌표 반환
    double front(int attackDirection) {
        return attackDirection == 1 ? x : x + width;
    }

    // 기지 체력을 최댓값으로 설정
    public Base() {
        hp = MAX_HP;
    }

    // 기지의 위치와 공격 판정 영역 설정
    public Base(double x, double width) {
        this();
        this.x = x;
        this.width = width;
        y = 257;
        height = 196;
    }
}
