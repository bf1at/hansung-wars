package hansungwar;

public class GameObject {
    double hp;
    double x;
    double y;
    double width;
    double height;

    // 중심 좌표
    public double center() {
        return x + width / 2;
    }

    public void takeDamage(double damage) {
        hp = Math.max(0, hp - damage);
        if (hp <= 0)
            die();
    }

    public void die() {
    }
}
