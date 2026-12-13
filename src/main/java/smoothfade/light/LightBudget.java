package smoothfade.light;

public final class LightBudget {

    static final int MAX_VISITS = 512;

    static final int DEEP_QUEUE = 2048;

    static final int DEEP_VISITS = 4096;

    public static final int BLOCK_VISITS = 64;

    public static final int SINGLE_VISITS = 32;

    static final long MIN_NANOS = 500000L;

    static final long MAX_NANOS = 2000000L;

    private static final long DIVISOR = 8L;

    private static long lastFrame = System.nanoTime();

    private static long allowance = MAX_NANOS;

    private static long spent;

    private LightBudget() {
    }

    public static void startFrame() {
        long now = System.nanoTime();
        allowance = allowanceFor(now - lastFrame);
        lastFrame = now;
        spent = 0L;
    }

    static long allowanceFor(long frameNanos) {
        long share = frameNanos / DIVISOR;
        if (share < MIN_NANOS) {
            return MIN_NANOS;
        }
        return share > MAX_NANOS ? MAX_NANOS : share;
    }

    static long remaining() {
        long left = allowance - spent;
        return left > 0L ? left : 0L;
    }

    public static long spent() {
        return spent;
    }

    public static long allowance() {
        return allowance;
    }

    public static void spend(long nanos) {
        spent += nanos;
    }

    public static int visitsFor(int queueDepth) {
        return queueDepth >= DEEP_QUEUE ? DEEP_VISITS : MAX_VISITS;
    }

    public static boolean shouldStop(int visited, int maxVisits, long elapsed, long budget) {
        if (visited >= maxVisits) {
            return true;
        }
        return visited > 0 && elapsed > budget;
    }

    public static long boxCells(int x1, int y1, int z1, int x2, int y2, int z2) {
        long spanX = axisLength(x1, x2);
        long spanY = axisLength(y1, y2);
        long spanZ = axisLength(z1, z2);
        long areaLimit = Long.MAX_VALUE / spanX;
        if (spanY > areaLimit) {
            return Long.MAX_VALUE;
        }
        long area = spanX * spanY;
        return spanZ > Long.MAX_VALUE / area ? Long.MAX_VALUE : area * spanZ;
    }

    private static long axisLength(int from, int to) {
        return Math.abs((long) to - (long) from) + 1L;
    }
}
