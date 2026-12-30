package dev.mysoft.quiet;

/** All positions are in continuous timer steps. No dependence on refresh rate. */
final class Motion {
    static final int MAX = Logic.MIN.length - 1;
    private static final float BAND = .06f;
    static float position(float y, float top, float bottom) {
        return Math.max(0f, Math.min(MAX, (bottom - y) * MAX / (bottom - top)));
    }
    static int step(float pos, int current) {
        if (Math.abs(pos - current) < .5f + BAND) return current;
        return Math.max(0, Math.min(MAX, Math.round(pos)));
    }
    static float follow(float value, float target, float rate, float seconds) {
        return target + (value - target) * (float)Math.exp(-rate * seconds);
    }

    float position, velocity;
    // Exact solution for a critically damped spring with a constant target per frame.
    boolean advance(float goal, boolean dragging, float seconds) {
        float rate = dragging ? 85f : 37f;
        float dx = position - goal;
        float k = velocity + rate * dx;
        float decay = (float)Math.exp(-rate * seconds);
        float next = goal + (dx + k * seconds) * decay;
        velocity = (velocity - rate * k * seconds) * decay;
        if ((next-goal)*dx <= 0 || Math.abs(next-goal) < .002f) {
            position = goal;
            velocity = 0;
            return false;
        }
        position = Math.max(0, Math.min(MAX, next));
        return true;
    }
}
