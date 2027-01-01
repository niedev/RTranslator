package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import java.util.Arrays;

/** Software fallback for 16 kHz mono utterances. No state survives between speakers. */
final class SpeechDenoiser {
    private static final int N = 256;
    private static final int HOP = N / 2;
    private static final int SNAPSHOTS = 48;
    private static final double[] WINDOW = new double[N];
    private static final double[] COS = new double[HOP];
    private static final double[] SIN = new double[HOP];

    static {
        for (int i = 0; i < N; i++) WINDOW[i] = Math.sin(Math.PI * (i + 0.5) / N);
        for (int i = 0; i < HOP; i++) {
            COS[i] = Math.cos(2 * Math.PI * i / N);
            SIN[i] = Math.sin(2 * Math.PI * i / N);
        }
    }

    private final double[] real = new double[N];
    private final double[] imag = new double[N];
    private final double[] gain = new double[HOP + 1];
    private final double[] noise = new double[HOP + 1];

    static void clean(float[] audio) {
        // Short replies have too few frames for a reliable estimate.
        if (audio.length < 6400) return;
        new SpeechDenoiser().process(audio);
    }

    private void process(float[] audio) {
        // Use the quieter frames in each band so speech peaks do not set the noise floor.
        double[][] powers = new double[HOP + 1][SNAPSHOTS];
        for (int i = 0; i < SNAPSHOTS; i++) {
            analyze(audio, i * (audio.length - N) / (SNAPSHOTS - 1));
            for (int k = 0; k <= HOP; k++) powers[k][i] = power(k);
        }
        double total = 0;
        int stableBands = 0;
        for (int k = 0; k <= HOP; k++) {
            Arrays.sort(powers[k]);
            // Speech pauses make the lower quartile collapse relative to the median.
            // Count bands equally so one loud tone cannot mask that variation.
            if (powers[k][SNAPSHOTS / 4] > 0.25 * powers[k][SNAPSHOTS / 2]) {
                stableBands++;
            }
            noise[k] = powers[k][SNAPSHOTS / 3] * 4;
            total += noise[k];
        }
        // Only suppress persistent broadband noise. A changing background (e.g.
        // other voices) can otherwise be mistaken for part of the target voice.
        if (total < 0.001 || stableBands * 3 < powers.length * 2) return;

        Arrays.fill(gain, 1);
        // A sine window applied twice with 50% overlap reconstructs unity gain.
        double[] overlap = new double[HOP];
        for (int start = -HOP; start < audio.length; start += HOP) {
            analyze(audio, start);
            for (int k = 0; k <= HOP; k++) {
                double p = power(k);
                // Keep a floor to avoid clipping quiet consonants. Recover quickly on speech.
                double target = Math.max(0.30, p / (p + noise[k] + 1e-12));
                gain[k] += (target - gain[k]) * (target > gain[k] ? 0.85 : 0.45);
                scale(k, gain[k]);
                if (k > 0 && k < HOP) scale(N - k, gain[k]);
            }
            transform(true);
            for (int j = 0; j < HOP; j++) {
                int pos = start + j;
                if (pos >= 0 && pos < audio.length) {
                    double y = overlap[j] + real[j] * WINDOW[j] / N;
                    audio[pos] = (float) Math.max(-1, Math.min(1, y));
                }
                overlap[j] = real[j + HOP] * WINDOW[j + HOP] / N;
            }
        }
    }

    private void analyze(float[] audio, int start) {
        Arrays.fill(imag, 0);
        for (int j = 0; j < N; j++) {
            int pos = start + j;
            real[j] = pos >= 0 && pos < audio.length ? audio[pos] * WINDOW[j] : 0;
        }
        transform(false);
    }

    private double power(int k) {
        return real[k] * real[k] + imag[k] * imag[k];
    }

    private void scale(int k, double value) {
        real[k] *= value;
        imag[k] *= value;
    }

    // In-place radix-2 FFT. Inverse scaling is folded into overlap-add.
    private void transform(boolean inverse) {
        for (int i = 0; i < N; i++) {
            int j = Integer.reverse(i) >>> (32 - Integer.numberOfTrailingZeros(N));
            if (i < j) {
                double r = real[i], im = imag[i];
                real[i] = real[j];
                imag[i] = imag[j];
                real[j] = r;
                imag[j] = im;
            }
        }
        for (int half = 1; half < N; half *= 2) {
            for (int start = 0; start < N; start += 2 * half) {
                for (int j = 0; j < half; j++) {
                    int i = start + j, b = i + half, k = j * HOP / half;
                    double c = COS[k], s = inverse ? SIN[k] : -SIN[k];
                    double r = c * real[b] - s * imag[b];
                    double im = s * real[b] + c * imag[b];
                    real[b] = real[i] - r;
                    imag[b] = imag[i] - im;
                    real[i] += r;
                    imag[i] += im;
                }
            }
        }
    }
}
