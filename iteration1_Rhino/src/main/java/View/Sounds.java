package View;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Short sound effects for the game, made in code (no audio files to ship or license).
 * Playing never blocks the Swing thread, and a computer without sound simply stays silent.
 */
public final class Sounds {

    public enum Effect { DICE, MOVE, CAPTURE, SURPRISE, QUESTION, RIGHT, WRONG, FINISH, WIN }

    public static final float RATE = 44_100f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);

    private final Map<Effect, byte[]> cache = new EnumMap<>(Effect.class);
    private final ExecutorService player;
    private volatile boolean muted;
    private volatile boolean broken;

    private Sounds(boolean silent) {
        broken = silent;
        player = silent ? null : Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "game-sounds"); t.setDaemon(true); return t;
        });
    }

    /** Sounds through the computer's speakers. */
    public static Sounds system() { return new Sounds(false); }
    /** No sound at all (tests). */
    public static Sounds silent() { return new Sounds(true); }

    public boolean muted() { return muted; }
    public void setMuted(boolean muted) { this.muted = muted; }

    public void play(Effect effect) {
        if (muted || broken || effect == null) return;
        byte[] pcm = cache.computeIfAbsent(effect, Sounds::render);
        player.execute(() -> {
            try {
                Clip clip = AudioSystem.getClip();
                clip.open(FORMAT, pcm, 0, pcm.length);
                clip.addLineListener(e -> { if (e.getType() == javax.sound.sampled.LineEvent.Type.STOP) clip.close(); });
                clip.start();
            } catch (Exception | LinkageError noAudio) {
                broken = true;   // no sound device: stay quiet from now on
            }
        });
    }

    // ------------------------------------------------------------------ synthesis

    /** 16-bit little-endian mono PCM for an effect. */
    public static byte[] render(Effect effect) {
        float[] s = switch (effect) {
            case DICE -> dice();
            case MOVE -> seq(new double[][]{{660, 0.045}, {880, 0.06}}, 0.35, Wave.TRIANGLE);
            case CAPTURE -> sweep(520, 140, 0.32, 0.45);
            case SURPRISE -> seq(new double[][]{{784, .07}, {988, .07}, {1175, .07}, {1568, .16}}, 0.3, Wave.SINE);
            case QUESTION -> seq(new double[][]{{740, .12}, {988, .22}}, 0.3, Wave.SINE);
            case RIGHT -> seq(new double[][]{{659, .09}, {784, .09}, {1047, .22}}, 0.32, Wave.TRIANGLE);
            case WRONG -> seq(new double[][]{{311, .16}, {233, .3}}, 0.3, Wave.SQUARE_SOFT);
            case FINISH -> seq(new double[][]{{523, .1}, {659, .1}, {784, .1}, {1047, .28}}, 0.3, Wave.TRIANGLE);
            case WIN -> mix(seq(new double[][]{{523, .12}, {523, .12}, {523, .12}, {698, .3}, {880, .12}, {784, .12}, {1047, .6}}, 0.32, Wave.TRIANGLE),
                            applause(2.6), 1.1);   // fanfare, then applause
        };
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = Math.round(Math.max(-1f, Math.min(1f, s[i])) * 32_000);
            out[2 * i] = (byte) v; out[2 * i + 1] = (byte) (v >> 8);
        }
        return out;
    }

    private enum Wave { SINE, TRIANGLE, SQUARE_SOFT }

    private static double wave(Wave w, double phase) {
        double x = phase - Math.floor(phase);
        return switch (w) {
            case SINE -> Math.sin(2 * Math.PI * x);
            case TRIANGLE -> 1 - 4 * Math.abs(x - 0.5);
            case SQUARE_SOFT -> Math.tanh(4 * Math.sin(2 * Math.PI * x)) * 0.8;
        };
    }

    /** Notes one after another, each with a short attack and a smooth decay. */
    private static float[] seq(double[][] notes, double volume, Wave w) {
        int total = 0;
        for (double[] n : notes) total += (int) (n[1] * RATE);
        int tail = (int) (0.08 * RATE);
        float[] s = new float[total + tail];
        int at = 0;
        for (double[] n : notes) {
            int len = (int) (n[1] * RATE), ring = len + tail;
            double phase = 0;
            for (int i = 0; i < ring && at + i < s.length; i++) {
                double t = i / RATE;
                double env = Math.min(1, t / 0.006) * Math.exp(-3.2 * t / (n[1] + 0.08));
                phase += n[0] / RATE;
                s[at + i] += (float) (volume * env * (wave(w, phase) + 0.25 * wave(Wave.SINE, phase * 2)));
            }
            at += len;
        }
        return s;
    }

    /** Adds {@code b} on top of {@code a}, starting {@code at} seconds in. */
    private static float[] mix(float[] a, float[] b, double at) {
        int start = (int) (at * RATE);
        float[] s = java.util.Arrays.copyOf(a, Math.max(a.length, start + b.length));
        for (int i = 0; i < b.length; i++) s[start + i] += b[i];
        return s;
    }

    /** A crowd clapping: many short bursts of noise, swelling and then fading out. */
    private static float[] applause(double seconds) {
        int n = (int) (seconds * RATE);
        float[] s = new float[n];
        java.util.Random r = new java.util.Random(3);
        int claps = (int) (seconds * 38);
        for (int c = 0; c < claps; c++) {
            int start = (int) (r.nextDouble() * (n - 0.03 * RATE));
            double where = start / (double) n;
            double amp = 0.22 * Math.min(1, where * 5) * (1 - where) * (0.6 + 0.4 * r.nextDouble());
            double last = 0;
            for (int i = 0; i < (int) (0.025 * RATE); i++) {
                double t = i / RATE;
                double white = r.nextDouble() * 2 - 1;
                last = last * 0.55 + white * 0.45;              // soften the hiss a little
                s[start + i] += (float) (amp * last * Math.exp(-t * 180));
            }
        }
        return s;
    }

    /** A falling tone: a piece knocked back to its castle. */
    private static float[] sweep(double from, double to, double seconds, double volume) {
        int n = (int) (seconds * RATE);
        float[] s = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            double f = from * Math.pow(to / from, t);
            phase += f / RATE;
            double env = Math.min(1, i / (0.005 * RATE)) * (1 - t) * (1 - t);
            s[i] = (float) (volume * env * (wave(Wave.TRIANGLE, phase) * 0.8 + 0.2 * wave(Wave.SQUARE_SOFT, phase)));
        }
        return s;
    }

    /** A die rattling on the table: a few short wooden clicks, closer together at the end. */
    private static float[] dice() {
        double[] hits = {0.0, 0.07, 0.13, 0.18, 0.215, 0.245};
        int n = (int) (0.33 * RATE);
        float[] s = new float[n];
        java.util.Random noise = new java.util.Random(7);
        for (int h = 0; h < hits.length; h++) {
            int start = (int) (hits[h] * RATE);
            double amp = 0.55 * (1 - h * 0.1);
            double body = 1400 + 260 * (h % 3);
            for (int i = 0; i < (int) (0.035 * RATE) && start + i < n; i++) {
                double t = i / RATE;
                double env = Math.exp(-t * 140);
                double click = (noise.nextDouble() * 2 - 1) * Math.exp(-t * 600);
                s[start + i] += (float) (amp * env * (0.6 * Math.sin(2 * Math.PI * body * t) + 0.5 * click));
            }
        }
        return s;
    }
}
