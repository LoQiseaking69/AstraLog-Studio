package com.hermitech.astralog;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Holds the app-wide store, settings, local engine and background thread. */
public final class App extends Application {
    private static App instance;

    private Store store;
    private Settings settings;
    private PhraseCache phrases;
    private EmbeddedVoiceEngine embeddedVoice;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2, new ThreadFactory() {
        private int n;

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "astralog-io-" + (++n));
            t.setDaemon(true);
            return t;
        }
    });

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        installCrashLog();
        settings = new Settings(this);
        store = new Store(this);
        phrases = new PhraseCache(this);
        embeddedVoice = new EmbeddedVoiceEngine(this);
    }

    /** Keeps the last crash's stack trace so the next launch can show it and offer to share it. */
    private void installCrashLog() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    java.io.StringWriter w = new java.io.StringWriter();
                    e.printStackTrace(new java.io.PrintWriter(w));
                    String text = "AstraLog Studio " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
                            + ", Android " + android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT
                            + ")\nThread: " + t.getName() + "\n\n" + w;
                    java.io.FileOutputStream out = new java.io.FileOutputStream(crashFile());
                    out.write(text.getBytes("UTF-8"));
                    out.close();
                } catch (Throwable ignored) {
                    // nothing more to do while crashing
                }
                if (previous != null) previous.uncaughtException(t, e);
            }
        });
    }

    public java.io.File crashFile() {
        return new java.io.File(getFilesDir(), "last-crash.txt");
    }

    public static App get() {
        return instance;
    }

    public Store store() {
        return store;
    }

    public Settings settings() {
        return settings;
    }

    public PhraseCache phrases() {
        return phrases;
    }

    public EmbeddedVoiceEngine embeddedVoice() {
        return embeddedVoice;
    }

    public ServerClient server() {
        return new ServerClient(settings.serverUrl(), settings.serverToken());
    }

    public void io(Runnable r) {
        io.execute(r);
    }

    public void main(Runnable r) {
        main.post(r);
    }

    public void mainDelayed(Runnable r, long ms) {
        main.postDelayed(r, ms);
    }

    public void cancelMain(Runnable r) {
        main.removeCallbacks(r);
    }

    /** Runs work on the background thread and hands its result or error to the main thread. */
    public <T> void async(final Task<T> task, final Callback<T> done) {
        io.execute(new Runnable() {
            @Override
            public void run() {
                T value = null;
                Exception error = null;
                try {
                    value = task.run();
                } catch (Exception e) {
                    error = e;
                }
                final T v = value;
                final Exception err = error;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (err != null) done.failed(err);
                        else done.done(v);
                    }
                });
            }
        });
    }

    public interface Task<T> {
        T run() throws Exception;
    }

    public interface Callback<T> {
        void done(T value);

        void failed(Exception e);
    }

    /** A short sentence for an error, for the screen. */
    public static String explain(Exception e) {
        String m = e.getMessage();
        if (e instanceof java.net.ConnectException) return "Couldn't connect to the voice server.";
        if (e instanceof java.net.SocketTimeoutException) return "The voice server didn't answer in time.";
        if (e instanceof java.net.UnknownHostException) return "That host name isn't known on this network.";
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }
}
