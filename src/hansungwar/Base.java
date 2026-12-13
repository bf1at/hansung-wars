package hansungwar;

public class Base extends GameObject {
    static final int MAX_HP = 1000;

    public Base() {
        hp = MAX_HP;
    }

    public Base(double x, double width) {
        this();
        this.x = x;
        this.width = width;
        y = 257;
        height = 196;
    }
}
