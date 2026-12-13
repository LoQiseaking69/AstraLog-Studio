package com.hermitech.astralog;

import android.content.Context;

import com.hermitech.astralog.core.PhrasePlan;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Lines spoken by a server voice, kept on the phone so an agent keeps its voice with no connection.
 * Oldest files go first once the cache passes its size limit.
 */
public final class PhraseCache {
    private static final long LIMIT = 300L * 1024 * 1024;
    private final File dir;

    PhraseCache(Context c) {
        dir = new File(c.getFilesDir(), "phrases");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
    }

    public File file(String voiceId, String language, String line) {
        return new File(dir, PhrasePlan.key(voiceId, language, line) + ".wav");
    }

    public File get(String voiceId, String language, String line) {
        File f = file(voiceId, language, line);
        if (f.isFile() && f.length() > 44) {
            //noinspection ResultOfMethodCallIgnored
            f.setLastModified(System.currentTimeMillis());
            return f;
        }
        return null;
    }

    public File put(String voiceId, String language, String line, byte[] wav) throws IOException {
        File f = file(voiceId, language, line);
        File tmp = new File(f.getPath() + ".tmp");
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            out.write(wav);
        } finally {
            out.close();
        }
        if (!tmp.renameTo(f)) throw new IOException("could not save the phrase");
        trim();
        return f;
    }

    public long bytes() {
        long total = 0;
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) total += f.length();
        return total;
    }

    public int count() {
        File[] files = dir.listFiles();
        return files == null ? 0 : files.length;
    }

    public void clear() {
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }

    private void trim() {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= LIMIT) return;
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (File f : files) {
            if (total <= LIMIT * 8 / 10) break;
            total -= f.length();
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }
}
