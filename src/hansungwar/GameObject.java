package hansungwar;

// 유닛과 기지가 위치, 크기, 체력 및 피해 계산 공유
public class GameObject {
    double hp;
    double x;
    double y;
    double width;
    double height;

    // 사거리 계산에 사용할 가로 중심 좌표 반환
    public double center() {
        return x + width / 2;
    }

    // 피해만큼 체력을 줄이고 체력이 0이면 사망 처리 호출
    public void takeDamage(double damage) {
        hp = Math.max(0, hp - damage);
        if (hp <= 0)
            die();
    }

    // 사망 시 추가 동작이 필요한 자식 클래스에서 재정의
    public void die() {
    }
}
