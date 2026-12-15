package com.hermitech.astralog;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import com.hermitech.astralog.core.Agent;

import java.io.File;
import java.util.Locale;

/**
 * Speaks an agent's lines from the local engine, phrase cache, optional LAN server, or phone TTS.
 * Use from the main thread.
 */
public final class SpeechOut {
    public interface Listener {
        void onSpeaking();

        void onDone();

        /** Something worth showing, such as "spoke with the phone's voice: server offline". */
        void onNote(String note);
    }

    private final Context context;
    private TextToSpeech tts;
    private boolean ttsReady;
    private MediaPlayer player;
    private Listener current;
    private int generation;

    public SpeechOut(Context context) {
        this.context = context.getApplicationContext();
        tts = new TextToSpeech(this.context, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                ttsReady = status == TextToSpeech.SUCCESS;
            }
        });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String id) {
            }

            @Override
            public void onDone(final String id) {
                finish(id);
            }

            @Override
            public void onError(String id) {
                finish(id);
            }
        });
    }

    private void finish(final String id) {
        App.get().main(new Runnable() {
            @Override
            public void run() {
                if (current != null && ("u" + generation).equals(id)) {
                    Listener l = current;
                    current = null;
                    l.onDone();
                }
            }
        });
    }

    public void speak(final Agent agent, final String text, final Listener l) {
        stop();
        final int gen = ++generation;
        current = l;
        if (agent.voiceMode == Agent.VoiceMode.EMBEDDED) {
            if (App.get().embeddedVoice().speak(agent.serverVoiceId, agent.language, text,
                    agent.speechRate, agent.pitch, l)) return;
            l.onNote("Embedded voice engine is not installed; used the phone's voice.");
            device(agent, text, gen, l);
            return;
        }
        if (agent.voiceMode == Agent.VoiceMode.SERVER && !agent.serverVoiceId.isEmpty()) {
            File cached = App.get().phrases().get(agent.serverVoiceId, agent.language, text);
            if (cached != null) {
                play(cached, gen, l);
                return;
            }
            final ServerClient server = App.get().server();
            if (server.configured()) {
                App.get().async(new App.Task<File>() {
                    @Override
                    public File run() throws Exception {
                        byte[] wav = server.speech(text, agent.serverVoiceId, agent.language, agent.speechRate);
                        return App.get().phrases().put(agent.serverVoiceId, agent.language, text, wav);
                    }
                }, new App.Callback<File>() {
                    @Override
                    public void done(File f) {
                        if (gen == generation) play(f, gen, l);
                    }

                    @Override
                    public void failed(Exception e) {
                        if (gen != generation) return;
                        l.onNote("Used the phone's voice: " + App.explain(e));
                        device(agent, text, gen, l);
                    }
                });
                return;
            }
            l.onNote("Used the phone's voice: no voice server set and this line isn't in the phrase pack.");
        }
        device(agent, text, gen, l);
    }

    private void device(Agent agent, String text, int gen, Listener l) {
        if (!ttsReady) {
            l.onNote("The phone's text-to-speech isn't ready.");
            current = null;
            l.onDone();
            return;
        }
        Locale locale = Locale.forLanguageTag(agent.language == null || agent.language.isEmpty() ? "en" : agent.language);
        if (tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) tts.setLanguage(locale);
        tts.setSpeechRate(agent.speechRate);
        tts.setPitch(agent.pitch);
        l.onSpeaking();
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u" + gen);
    }

    private void play(File f, final int gen, final Listener l) {
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            player.setDataSource(f.getPath());
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    release();
                    if (gen == generation && current == l) {
                        current = null;
                        l.onDone();
                    }
                }
            });
            player.prepare();
            l.onSpeaking();
            player.start();
        } catch (Exception e) {
            release();
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            l.onNote("That cached line was unreadable; removed it.");
            current = null;
            l.onDone();
        }
    }

    /** Plays any WAV file (voice lab samples, recorded takes). */
    public void playFile(File f, Listener l) {
        stop();
        int gen = ++generation;
        current = l;
        play(f, gen, l);
    }

    public boolean speaking() {
        return current != null;
    }

    public void stop() {
        generation++;
        current = null;
        if (tts != null) tts.stop();
        release();
    }

    private void release() {
        if (player != null) {
            try {
                player.stop();
            } catch (IllegalStateException ignored) {
                // not started
            }
            player.release();
            player = null;
        }
    }

    public void shutdown() {
        stop();
        if (tts != null) {
            tts.shutdown();
            tts = null;
        }
    }
}
