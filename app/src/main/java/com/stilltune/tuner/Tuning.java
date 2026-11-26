package com.stilltune.tuner;

public final class Tuning {
    public static final String[] NOTES = {"E", "A", "D", "G", "B", "E"};
    public static final int[] OCTAVES = {2, 2, 3, 3, 3, 4};
    public static final double[] TARGETS = {82.406889, 110, 146.832384, 195.997718, 246.941651, 329.627557};
    public static final double TOLERANCE = 3.0;
    private Tuning() {}
    public static double cents(double hz, double target) { return 1200 * Math.log(hz / target) / Math.log(2); }
    public static int closest(double hz) {
        int best = 0;
        for (int i = 1; i < TARGETS.length; i++)
            if (Math.abs(cents(hz, TARGETS[i])) < Math.abs(cents(hz, TARGETS[best]))) best = i;
        return best;
    }
}
