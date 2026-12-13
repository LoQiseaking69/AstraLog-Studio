package com.hermitech.astralog.core;

import java.io.IOException;
import java.io.RandomAccessFile;

/** 16-bit PCM WAV headers: written up front with zero sizes, patched when the recording stops. */
public final class Wav {
    private Wav() {}

    public static byte[] header(int sampleRate, int channels, long dataBytes) {
        byte[] h = new byte[44];
        int byteRate = sampleRate * channels * 2;
        put(h, 0, "RIFF");
        le32(h, 4, 36 + dataBytes);
        put(h, 8, "WAVE");
        put(h, 12, "fmt ");
        le32(h, 16, 16);
        le16(h, 20, 1);
        le16(h, 22, channels);
        le32(h, 24, sampleRate);
        le32(h, 28, byteRate);
        le16(h, 32, channels * 2);
        le16(h, 34, 16);
        put(h, 36, "data");
        le32(h, 40, dataBytes);
        return h;
    }

    /** Writes the final sizes into a file that starts with {@link #header}. */
    public static void patchSizes(RandomAccessFile f) throws IOException {
        long data = f.length() - 44;
        byte[] four = new byte[4];
        le32(four, 0, 36 + data);
        f.seek(4);
        f.write(four);
        le32(four, 0, data);
        f.seek(40);
        f.write(four);
    }

    /** Duration of a 16-bit PCM WAV from its header and length; -1 when it is not one. */
    public static double seconds(byte[] header, long fileLength) {
        if (header.length < 44 || header[0] != 'R' || header[1] != 'I' || header[8] != 'W') return -1;
        int channels = (header[22] & 0xFF) | (header[23] & 0xFF) << 8;
        int rate = (header[24] & 0xFF) | (header[25] & 0xFF) << 8 | (header[26] & 0xFF) << 16 | (header[27] & 0xFF) << 24;
        if (channels <= 0 || rate <= 0) return -1;
        return (fileLength - 44) / (double) (rate * channels * 2);
    }

    /** Root mean square level of 16-bit little-endian samples, 0..1. */
    public static double rms(short[] samples, int count) {
        if (count <= 0) return 0;
        double sum = 0;
        for (int i = 0; i < count; i++) {
            double s = samples[i] / 32768.0;
            sum += s * s;
        }
        return Math.sqrt(sum / count);
    }

    private static void put(byte[] b, int at, String s) {
        for (int i = 0; i < 4; i++) b[at + i] = (byte) s.charAt(i);
    }

    private static void le16(byte[] b, int at, int v) {
        b[at] = (byte) v;
        b[at + 1] = (byte) (v >> 8);
    }

    private static void le32(byte[] b, int at, long v) {
        b[at] = (byte) v;
        b[at + 1] = (byte) (v >> 8);
        b[at + 2] = (byte) (v >> 16);
        b[at + 3] = (byte) (v >> 24);
    }
}
