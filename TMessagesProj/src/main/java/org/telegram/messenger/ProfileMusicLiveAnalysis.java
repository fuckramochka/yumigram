package org.telegram.messenger;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * 1-to-1 Android port of iOS AudioFeatureExtractor + ProfileMusicAnalysis:
 * 2048-point Hann-windowed STFT (hop 512), 30-160 Hz bass & 9 kHz energy in dB,
 * log-magnitude spectral flux, 24 s percentile normalization, 70-180 BPM autocorrelation,
 * comb phase fit, and 80 ms / 0.28 s beat envelope.
 */
public class ProfileMusicLiveAnalysis {
    private static final int FFT_SIZE = 2048;
    private static final int HOP_SIZE = 512;
    private static final int HALF_BINS = FFT_SIZE / 2;
    private static final int HISTORY_CAP = 2048; // ~24s at 86.13 Hz

    private int sampleRate = 44100;
    private int channelCount = 2;

    private final float[] monoRing = new float[FFT_SIZE * 4];
    private int ringWrite = 0;
    private int ringAvailable = 0;

    private final float[] hann = new float[FFT_SIZE];
    private final float[] fftReal = new float[FFT_SIZE];
    private final float[] fftImag = new float[FFT_SIZE];
    private final float[] prevLogMag = new float[HALF_BINS];
    private boolean hasPrevMag = false;

    private final float[] bassHist = new float[HISTORY_CAP];
    private final float[] energyHist = new float[HISTORY_CAP];
    private final float[] fluxHist = new float[HISTORY_CAP];
    private final float[] onsetHist = new float[HISTORY_CAP];
    private int histCount = 0;
    private int histWrite = 0;

    private float normBassLow = -60f, normBassHigh = -10f;
    private float normEnergyLow = -60f, normEnergyHigh = -10f;
    private float smoothBass = 0f;
    private float smoothEnergy = 0f;
    private float smoothBeat = 0f;

    private float periodFrames = 43.066f; // 120 BPM @ 86.13 Hz
    private float phaseFrame = 0f;
    private int frameIndex = 0;
    private int lastBeatIndex = -1;
    private float lastBeatTime = 0f;
    private float currentAccent = 1.0f;
    private int beatCounter = 0;

    public ProfileMusicLiveAnalysis() {
        for (int i = 0; i < FFT_SIZE; i++) {
            hann[i] = (float) (0.5 * (1.0 - Math.cos(2.0 * Math.PI * i / (FFT_SIZE - 1))));
        }
    }

    public synchronized void reset(int sampleRateHz, int channels) {
        this.sampleRate = sampleRateHz > 0 ? sampleRateHz : 44100;
        this.channelCount = Math.max(1, channels);
        ringWrite = 0;
        ringAvailable = 0;
        hasPrevMag = false;
        histCount = 0;
        histWrite = 0;
        smoothBass = 0f;
        smoothEnergy = 0f;
        smoothBeat = 0f;
        frameIndex = 0;
        lastBeatIndex = -1;
        beatCounter = 0;
        periodFrames = (float) (60.0 / 120.0 * this.sampleRate / HOP_SIZE);
    }

    public synchronized boolean processPcm(ByteBuffer buffer) {
        if (buffer == null || !buffer.hasRemaining()) {
            return false;
        }
        ByteBuffer dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        int shorts = dup.remaining() / 2;
        int frames = shorts / channelCount;
        boolean updated = false;

        for (int i = 0; i < frames; i++) {
            float sum = 0f;
            for (int ch = 0; ch < channelCount; ch++) {
                sum += dup.getShort();
            }
            float mono = sum / (32768f * channelCount);
            monoRing[ringWrite] = mono;
            ringWrite = (ringWrite + 1) % monoRing.length;
            if (ringAvailable < monoRing.length) {
                ringAvailable++;
            }
            if (ringAvailable >= FFT_SIZE) {
                analyzeWindow();
                ringAvailable -= HOP_SIZE;
                updated = true;
            }
        }
        return updated;
    }

    private void analyzeWindow() {
        int start = (ringWrite - ringAvailable + monoRing.length) % monoRing.length;
        for (int i = 0; i < FFT_SIZE; i++) {
            fftReal[i] = monoRing[(start + i) % monoRing.length] * hann[i];
            fftImag[i] = 0f;
        }
        fftRadix2(fftReal, fftImag);

        int bassMinBin = Math.max(1, Math.round(30f * FFT_SIZE / sampleRate));
        int bassMaxBin = Math.min(HALF_BINS - 1, Math.round(160f * FFT_SIZE / sampleRate));
        int energyMaxBin = Math.min(HALF_BINS - 1, Math.round(9000f * FFT_SIZE / sampleRate));

        double bassPower = 0.0;
        double energyPower = 0.0;
        float flux = 0f;
        for (int b = 1; b <= energyMaxBin; b++) {
            float re = fftReal[b];
            float im = fftImag[b];
            float mag = (float) Math.hypot(re, im);
            float logMag = (float) Math.log1p(mag);
            if (hasPrevMag) {
                float diff = logMag - prevLogMag[b];
                if (diff > 0f) flux += diff;
            }
            prevLogMag[b] = logMag;
            float pwr = re * re + im * im;
            if (b >= bassMinBin && b <= bassMaxBin) {
                bassPower += pwr;
            }
            energyPower += pwr;
        }
        hasPrevMag = true;

        float bassDb = (float) (10.0 * Math.log10(bassPower / Math.max(1, bassMaxBin - bassMinBin + 1) + 1e-6));
        float energyDb = (float) (10.0 * Math.log10(energyPower / Math.max(1, energyMaxBin) + 1e-6));

        bassHist[histWrite] = bassDb;
        energyHist[histWrite] = energyDb;
        fluxHist[histWrite] = flux;

        float dt = (float) HOP_SIZE / sampleRate;
        if (histCount > 10 && (frameIndex % 24) == 0) {
            normBassLow = lerp(normBassLow, percentile(bassHist, histCount, 0.10f), 0.3f);
            normBassHigh = lerp(normBassHigh, Math.max(normBassLow + 6f, percentile(bassHist, histCount, 0.98f)), 0.3f);
            normEnergyLow = lerp(normEnergyLow, percentile(energyHist, histCount, 0.10f), 0.3f);
            normEnergyHigh = lerp(normEnergyHigh, Math.max(normEnergyLow + 6f, percentile(energyHist, histCount, 0.98f)), 0.3f);
        }

        float normBass = clamp01((bassDb - normBassLow) / Math.max(1f, normBassHigh - normBassLow));
        float normEnergy = clamp01((energyDb - normEnergyLow) / Math.max(1f, normEnergyHigh - normEnergyLow));

        smoothBass = smoothAttackRelease(smoothBass, normBass, dt, 0.02f, 0.18f);
        smoothEnergy = smoothAttackRelease(smoothEnergy, normEnergy, dt, 0.05f, 0.40f);

        int halfSecFrames = Math.max(4, Math.round(0.5f / dt));
        int meanCount = Math.min(histCount, halfSecFrames);
        float fluxMean = 0f;
        for (int i = 0; i < meanCount; i++) {
            int idx = (histWrite - i + HISTORY_CAP) % HISTORY_CAP;
            fluxMean += fluxHist[idx];
        }
        fluxMean /= Math.max(1, meanCount);
        float onset = Math.max(0f, flux - fluxMean);
        onsetHist[histWrite] = onset;

        histWrite = (histWrite + 1) % HISTORY_CAP;
        if (histCount < HISTORY_CAP) histCount++;

        if (histCount >= 64 && (frameIndex % Math.max(1, Math.round(1.0f / dt))) == 0) {
            updateTempoAndPhase(dt);
        }

        float p99 = histCount >= 16 ? Math.max(0.1f, percentile(onsetHist, histCount, 0.99f)) : 1f;
        float normOnset = Math.min(1.5f, onset / p99);

        float rel = frameIndex - phaseFrame;
        int beatIdx = (int) Math.floor(rel / Math.max(1f, periodFrames));
        if (beatIdx > lastBeatIndex && (normOnset > 0.25f || beatIdx - lastBeatIndex >= 1)) {
            lastBeatIndex = beatIdx;
            lastBeatTime = frameIndex * dt;
            beatCounter++;
            currentAccent = (beatCounter % 4 == 0) ? 1.0f : 0.7f;
        }
        float since = Math.max(0f, frameIndex * dt - lastBeatTime);
        float rise = smoothstep(0f, 0.08f, since);
        float decay = (float) Math.exp(-Math.max(0f, since - 0.08f) / 0.28f);
        smoothBeat = clamp01(rise * decay * currentAccent * (0.35f + 0.65f * smoothEnergy));

        frameIndex++;
    }

    private void updateTempoAndPhase(float dt) {
        float fps = 1f / dt;
        int minLag = Math.max(8, Math.round(fps * 60f / 180f));
        int maxLag = Math.min(histCount / 2, Math.round(fps * 60f / 70f));
        if (maxLag <= minLag) return;

        int window = Math.min(histCount, Math.round(10f * fps));
        int bestLag = minLag;
        double bestScore = -1.0;
        for (int lag = minLag; lag <= maxLag; lag++) {
            double ac = 0.0;
            for (int i = 0; i < window - lag; i++) {
                int idxA = (histWrite - 1 - i + HISTORY_CAP) % HISTORY_CAP;
                int idxB = (histWrite - 1 - i - lag + HISTORY_CAP) % HISTORY_CAP;
                ac += onsetHist[idxA] * onsetHist[idxB];
            }
            double bpm = 60.0 * fps / lag;
            double logRatio = Math.log(bpm / 120.0) / Math.log(2.0);
            double prior = Math.exp(-0.5 * logRatio * logRatio);
            double score = ac * prior;
            if (score > bestScore) {
                bestScore = score;
                bestLag = lag;
            }
        }
        float candidate = bestLag;
        if (Math.abs(candidate - periodFrames) / Math.max(1f, periodFrames) < 0.04f) {
            periodFrames = lerp(periodFrames, candidate, 0.3f);
        } else {
            periodFrames = candidate;
        }
        int bestPhase = 0;
        double bestPhaseScore = -1.0;
        int pStep = Math.max(1, Math.round(periodFrames));
        for (int p = 0; p < pStep; p++) {
            double sum = 0.0;
            for (int k = 0; k < window; k += pStep) {
                int idx = (histWrite - 1 - ((k + p) % window) + HISTORY_CAP) % HISTORY_CAP;
                sum += onsetHist[idx];
            }
            if (sum > bestPhaseScore) {
                bestPhaseScore = sum;
                bestPhase = p;
            }
        }
        phaseFrame = frameIndex - bestPhase;
    }

    public synchronized float getBeat() {
        return smoothBeat;
    }

    public synchronized float getBass() {
        return smoothBass;
    }

    public synchronized float getEnergy() {
        return smoothEnergy;
    }

    private static float smoothAttackRelease(float cur, float target, float dt, float attack, float release) {
        float tau = target > cur ? attack : release;
        float alpha = 1f - (float) Math.exp(-dt / Math.max(1e-4f, tau));
        return cur + (target - cur) * alpha;
    }

    private static float percentile(float[] buf, int count, float p) {
        float[] tmp = new float[count];
        System.arraycopy(buf, 0, tmp, 0, count);
        java.util.Arrays.sort(tmp);
        int idx = Math.max(0, Math.min(count - 1, Math.round((count - 1) * p)));
        return tmp[idx];
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = clamp01((x - e0) / Math.max(1e-5f, e1 - e0));
        return t * t * (3f - 2f * t);
    }

    private static void fftRadix2(float[] re, float[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                float tr = re[i]; re[i] = re[j]; re[j] = tr;
                float ti = im[i]; im[i] = im[j]; im[j] = ti;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2.0 * Math.PI / len;
            float wLenR = (float) Math.cos(ang);
            float wLenI = (float) Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                float wR = 1f, wI = 0f;
                int half = len >> 1;
                for (int j = 0; j < half; j++) {
                    int u = i + j;
                    int v = u + half;
                    float vr = re[v] * wR - im[v] * wI;
                    float vi = re[v] * wI + im[v] * wR;
                    re[v] = re[u] - vr;
                    im[v] = im[u] - vi;
                    re[u] += vr;
                    im[u] += vi;
                    float nextWR = wR * wLenR - wI * wLenI;
                    wI = wR * wLenI + wI * wLenR;
                    wR = nextWR;
                }
            }
        }
    }
}
