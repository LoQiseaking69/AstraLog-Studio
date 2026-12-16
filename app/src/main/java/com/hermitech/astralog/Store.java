package com.hermitech.astralog;

import android.content.Context;

import com.hermitech.astralog.core.Agent;
import com.hermitech.astralog.core.Codec;
import com.hermitech.astralog.core.Defaults;
import com.hermitech.astralog.core.LogBook;

import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/** Agents and the log, saved as JSON in the app's private files. Writes go to a temp file, then a rename. */
public final class Store {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final File dir;
    private final List<Agent> agents = new ArrayList<Agent>();
    private LogBook log = new LogBook();

    Store(Context c) {
        dir = c.getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        load();
    }

    private void load() {
        try {
            File f = new File(dir, "agents.json");
            if (f.exists() || new File(f.getPath() + ".bak").exists()) {
                agents.addAll(Codec.agents(new JSONArray(readBest(f))));
            }
        } catch (Exception e) {
            android.util.Log.w("AstraLog", "agents.json unreadable, starting fresh", e);
        }
        if (agents.isEmpty()) {
            agents.addAll(Defaults.starterAgents());
            saveAgents();
        }
        try {
            File f = new File(dir, "log.json");
            if (f.exists() || new File(f.getPath() + ".bak").exists()) {
                log = Codec.log(new JSONArray(readBest(f)));
            }
        } catch (Exception e) {
            android.util.Log.w("AstraLog", "log.json unreadable", e);
        }
    }

    public synchronized List<Agent> agents() {
        return agents;
    }

    public synchronized Agent agent(String id) {
        for (Agent a : agents) if (a.id.equals(id)) return a;
        return agents.isEmpty() ? null : agents.get(0);
    }

    public synchronized void put(Agent a) {
        a.updatedAt = System.currentTimeMillis();
        for (int i = 0; i < agents.size(); i++) {
            if (agents.get(i).id.equals(a.id)) {
                agents.set(i, a);
                saveAgents();
                return;
            }
        }
        agents.add(a);
        saveAgents();
    }

    public synchronized void remove(Agent a) {
        for (int i = agents.size() - 1; i >= 0; i--) if (agents.get(i).id.equals(a.id)) agents.remove(i);
        if (agents.isEmpty()) agents.addAll(Defaults.starterAgents());
        saveAgents();
    }

    public synchronized LogBook log() {
        return log;
    }

    public synchronized void saveAgents() {
        try {
            write(new File(dir, "agents.json"), Codec.agents(agents).toString(1));
        } catch (Exception e) {
            android.util.Log.e("AstraLog", "saving agents failed", e);
        }
    }

    public synchronized void saveLog() {
        try {
            write(new File(dir, "log.json"), Codec.log(log).toString(1));
        } catch (Exception e) {
            android.util.Log.e("AstraLog", "saving log failed", e);
        }
    }

    static String read(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            return readAll(in);
        } finally {
            in.close();
        }
    }

    private static String readBest(File f) throws IOException {
        IOException primary = null;
        if (f.exists()) {
            try {
                return read(f);
            } catch (IOException e) {
                primary = e;
            }
        }
        File backup = new File(f.getPath() + ".bak");
        if (backup.exists()) return read(backup);
        if (primary != null) throw primary;
        throw new IOException("missing " + f.getName());
    }

    static String readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return new String(out.toByteArray(), UTF8);
    }

    static void write(File f, String text) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        OutputStream out = new FileOutputStream(tmp);
        try {
            out.write(text.getBytes(UTF8));
            ((FileOutputStream) out).getFD().sync();
        } finally {
            out.close();
        }
        File backup = new File(f.getPath() + ".bak");
        if (f.exists() && !f.renameTo(backup)) throw new IOException("backup rename failed for " + f);
        if (!tmp.renameTo(f)) {
            if (backup.exists() && !f.exists()) backup.renameTo(f);
            throw new IOException("rename failed for " + f);
        }
    }
}
