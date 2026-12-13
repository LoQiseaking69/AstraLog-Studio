package com.hermitech.astralog;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Holds the app-wide store, settings and background thread. */
public final class App extends Application {
    private static App instance;

    private Store store;
    private Settings settings;
    private PhraseCache phrases;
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
        settings = new Settings(this);
        store = new Store(this);
        phrases = new PhraseCache(this);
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
        if (e instanceof java.net.ConnectException) return "Couldn't connect. Is the voice server running on that address?";
        if (e instanceof java.net.SocketTimeoutException) return "The voice server didn't answer in time.";
        if (e instanceof java.net.UnknownHostException) return "That host name isn't known on this network.";
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }
}
