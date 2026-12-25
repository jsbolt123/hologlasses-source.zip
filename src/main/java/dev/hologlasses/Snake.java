package dev.hologlasses;

import java.util.ArrayDeque;
import java.util.Random;

public class Snake {
    public static final int W = 24;
    public static final int H = 14;
    public final ArrayDeque<Integer> body = new ArrayDeque<>();
    public int food;
    public boolean dead;
    private int dx = 1, dy = 0, nextDx = 1, nextDy = 0;
    private final Random random = new Random();

    public Snake() {
        body.add(7 * W + 4);
        body.add(7 * W + 3);
        place();
    }

    public void turn(int x, int y) {
        if (x != -dx || y != -dy) {
            nextDx = x;
            nextDy = y;
        }
    }

    public void step() {
        if (dead) return;
        dx = nextDx;
        dy = nextDy;
        int head = body.peekFirst();
        int x = head % W + dx;
        int y = head / W + dy;
        int next = y * W + x;
        if (x < 0 || y < 0 || x >= W || y >= H || body.contains(next)) {
            dead = true;
            return;
        }
        body.addFirst(next);
        if (next == food) place();
        else body.removeLast();
    }

    private void place() {
        do food = random.nextInt(W * H);
        while (body.contains(food) && body.size() < W * H);
    }
}
