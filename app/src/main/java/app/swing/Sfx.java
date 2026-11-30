package app.swing;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Sound cues generated in code (no audio files). */
public class Sfx {
    public static final int GRAB = 0, STAR = 1, CRASH = 2, WIN = 3, CUB = 4;
    public volatile boolean muted;
    private final short[][] bufs = new short[5][];
    private static final int RATE = 22050;

    public Sfx() {
        bufs[GRAB] = tone(new float[]{520, 700}, 0.07f, 0.35f);
        bufs[STAR] = tone(new float[]{880, 1320}, 0.14f, 0.35f);
        bufs[CRASH] = noiseDrop(0.35f);
        bufs[CUB] = tone(new float[]{659, 784, 988, 1319, 1568}, 0.5f, 0.35f);
        bufs[WIN] = tone(new float[]{523, 659, 784, 1046}, 0.40f, 0.35f);
    }

    static short[] tone(float[] freqs, float dur, float vol) {
        int n = (int) (RATE * dur); short[] b = new short[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) n; int seg = Math.min(freqs.length - 1, (int) (t * freqs.length));
            float env = (float) Math.min(1f, Math.min(i / 200f, (n - i) / 800f));
            b[i] = (short) (Math.sin(2 * Math.PI * freqs[seg] * i / RATE) * 32767 * vol * env);
        }
        return b;
    }

    static short[] noiseDrop(float dur) {
        int n = (int) (RATE * dur); short[] b = new short[n]; java.util.Random r = new java.util.Random(1); double ph = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n; ph += 2 * Math.PI * (300 - 220 * t) / RATE;
            double v = Math.sin(ph) * 0.6 + (r.nextDouble() - 0.5) * 0.8;
            b[i] = (short) (v * 32767 * 0.35 * (1 - t));
        }
        return b;
    }

    public void play(final int id) {
        if (muted) return;
        final short[] d = bufs[id];
        new Thread(new Runnable() { @Override public void run() {
            AudioTrack tr = null;
            try {
                tr = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(d.length * 2).setTransferMode(AudioTrack.MODE_STATIC).build();
                tr.write(d, 0, d.length); tr.play();
                Thread.sleep(d.length * 1000L / RATE + 100);
            } catch (Throwable ignored) {
            } finally { try { if (tr != null) tr.release(); } catch (Throwable ignored) {} }
        } }).start();
    }
}
