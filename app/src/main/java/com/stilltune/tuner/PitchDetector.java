package com.stilltune.tuner;

/** YIN-style normalized difference detector. Reuse one instance per audio thread. */
public final class PitchDetector {
    public static final int FRAME = 4096;
    private static final float MIN_HZ = 55f, MAX_HZ = 420f;
    private final int sampleRate, maxLag, minLag, window;
    private final float[] difference, samples;

    public PitchDetector(int sampleRate) {
        this.sampleRate = sampleRate;
        maxLag = (int) Math.ceil(sampleRate / MIN_HZ);
        minLag = (int) Math.floor(sampleRate / MAX_HZ);
        window = FRAME - maxLag - 1;
        if (window < 1024) throw new IllegalArgumentException("Unsupported sample rate");
        difference = new float[maxLag + 2];
        samples = new float[FRAME];
    }

    public double detect(short[] pcm) {
        if (pcm.length < FRAME) return Double.NaN;
        double mean = 0, energy = 0;
        for (int i = 0; i < FRAME; i++) mean += pcm[i];
        mean /= FRAME;
        for (int i = 0; i < FRAME; i++) {
            float v = (float)((pcm[i] - mean) / 32768.0);
            samples[i] = v; energy += v * v;
        }
        if (Math.sqrt(energy / FRAME) < 0.006) return Double.NaN;
        float running = 0;
        difference[0] = 1;
        for (int lag = 1; lag <= maxLag + 1; lag++) {
            float sum = 0;
            for (int j = 0; j < window; j++) {
                float d = samples[j] - samples[j + lag];
                sum += d * d;
            }
            running += sum;
            difference[lag] = running > 0 ? sum * lag / running : 1;
        }
        int chosen = -1;
        for (int lag = minLag; lag <= maxLag; lag++) {
            if (difference[lag] < 0.15f) {
                while (lag < maxLag && difference[lag + 1] < difference[lag]) lag++;
                chosen = lag; break;
            }
        }
        if (chosen == -1) return Double.NaN;
        double left = difference[chosen - 1], mid = difference[chosen], right = difference[chosen + 1];
        double denominator = 2 * (2 * mid - right - left);
        double delta = Math.abs(denominator) < 1e-9 ? 0 : (right - left) / denominator;
        double hz = sampleRate / (chosen + Math.max(-0.5, Math.min(0.5, delta)));
        return hz >= MIN_HZ && hz <= MAX_HZ ? hz : Double.NaN;
    }
}
