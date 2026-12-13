package com.hermitech.astralog;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import com.hermitech.astralog.core.Wav;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/** Records the microphone to a 48 kHz mono 16-bit WAV, reporting the level as it goes. */
public final class WavRecorder {
    public interface Listener {
        /** Called on the recording thread, about 20 times a second; level is 0..1. */
        void onLevel(double level, double seconds);
    }

    public static final int RATE = 48000;
    private volatile boolean running;
    private Thread thread;
    private File file;
    private IOException failure;

    /** Starts recording into {@code target}. Needs the RECORD_AUDIO permission. */
    public void start(File target, final Listener listener) throws IOException {
        if (running) throw new IllegalStateException("already recording");
        file = target;
        failure = null;
        final int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) throw new IOException("This phone can't record 48 kHz audio.");
        final AudioRecord rec;
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, RATE / 5 * 2));
        } catch (SecurityException e) {
            throw new IOException("Microphone permission is off.");
        }
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            throw new IOException("The microphone is busy or unavailable.");
        }
        final RandomAccessFile out = new RandomAccessFile(target, "rw");
        out.setLength(0);
        out.write(Wav.header(RATE, 1, 0));
        running = true;
        rec.startRecording();
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                short[] buf = new short[RATE / 20];
                byte[] bytes = new byte[buf.length * 2];
                long frames = 0;
                try {
                    while (running) {
                        int n = rec.read(buf, 0, buf.length);
                        if (n <= 0) continue;
                        for (int i = 0; i < n; i++) {
                            bytes[2 * i] = (byte) buf[i];
                            bytes[2 * i + 1] = (byte) (buf[i] >> 8);
                        }
                        out.write(bytes, 0, n * 2);
                        frames += n;
                        if (listener != null) listener.onLevel(Wav.rms(buf, n), frames / (double) RATE);
                    }
                } catch (IOException e) {
                    failure = e;
                } finally {
                    try {
                        rec.stop();
                    } catch (IllegalStateException ignored) {
                        // already stopped
                    }
                    rec.release();
                    try {
                        Wav.patchSizes(out);
                        out.close();
                    } catch (IOException e) {
                        if (failure == null) failure = e;
                    }
                }
            }
        }, "astralog-recorder");
        thread.start();
    }

    public boolean recording() {
        return running;
    }

    /** Stops and waits for the file to be complete; returns it. */
    public File stop() throws IOException {
        running = false;
        if (thread != null) {
            try {
                thread.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            thread = null;
        }
        if (failure != null) throw failure;
        return file;
    }
}
