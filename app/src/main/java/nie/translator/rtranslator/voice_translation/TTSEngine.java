package nie.translator.rtranslator.voice_translation;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.ArrayDeque;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.TTS;
import nie.translator.rtranslator.tools.gui.messages.GuiMessage;

public class TTSEngine {
    public final static int DELAY_AFTER_TTS_INTERRUPTION_MS = 1500;
    private final ArrayDeque<TTSMessage> messageQueue = new ArrayDeque<>();
    @Nullable
    private TTSMessage executingMessage = null;
    private boolean speaking = false;
    @Nullable
    private final TTS tts;
    private boolean pause = false;
    private Context context;
    @Nullable
    private TTSEngineListener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Set<String> manuallyStoppedIds = ConcurrentHashMap.newKeySet();


    public TTSEngine(Context context, @Nullable TTSEngineListener listener) {
        this.context = context;
        this.tts = new TTS(context, new TTS.InitListener() {  // tts initialization (to be improved, automatic package installation)
            @Override
            public void onInit() {
                if(TTSEngine.this.tts != null) {
                    TTSEngine.this.tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onDone(String utteranceId) {
                            if (listener != null) {
                                boolean isLast = messageQueue.isEmpty();
                                listener.onUtteranceFinished(getExecutingMessageContent(), isLast);
                                executingMessage = null;
                            }
                            speak();
                        }

                        @Override
                        public void onError(String utteranceId) {
                            stop();
                        }

                        @Override
                        public void onStart(String utteranceId) {

                        }

                        @Override
                        public void onStop(String utteranceId, boolean interrupted) {
                            super.onStop(utteranceId, interrupted);

                            if (pause) return; // Ignore if we stopped it manually via the pause() method

                            if (manuallyStoppedIds.remove(utteranceId)) return;  // Ignore if we stopped it manually via the stop() method

                            if (interrupted) {
                                /*
                                 * Usually, this interruption is triggered by TalkBack TTS.
                                 * In this case, we put our stopped message back in the TTS queue, to resume the normal
                                 * execution after TalkBack is done speaking.
                                 * The insertion back in the TTS queue, is done after a delay, because often, TalkBack says multiple things,
                                 * and inserts each phrase in the TTS after it has been spoken (not all at once).
                                 * If we don't do the delay, we risk to put the TTS phrase in the middle of the TTS queue,
                                 * giving a buggy feeling to the user, which will hear TalkBack, then out phrase, then TalkBack again with the second part.
                                 */
                                Log.i("tts_engine", "TTS interrupted by TalkBack/System");

                                // Unstick the queue
                                speaking = false;

                                // Put the interrupted message back at the VERY FRONT of our custom queue
                                if (executingMessage != null) {
                                    messageQueue.addFirst(executingMessage);
                                    executingMessage = null;
                                }

                                // Trigger speak() again after a delay (so TalkBack can queue all its hints).
                                // Because TalkBack is currently speaking, QUEUE_ADD will gracefully
                                // put this message in the TTS engine's queue directly behind TalkBack.
                                handler.removeCallbacksAndMessages(null);  // Clear any pending resumes to avoid duplicates
                                handler.postDelayed(() -> {
                                    tts.stop();
                                    speak();
                                }, DELAY_AFTER_TTS_INTERRUPTION_MS);
                            }/* else {
                                stop();
                            }*/
                        }
                    });
                }
            }

            @Override
            public void onError(int reason) {

            }
        });
        this.listener = listener;

    }


    public boolean speak(GuiMessage message, CustomLocale language){
        messageQueue.addLast(new TTSMessage(message, language, UUID.randomUUID().toString()));
        if (!messageQueue.isEmpty() && !speaking && !pause) {
            return speak();
        }
        return false;
    }

    private boolean speak(){
        return speak(TextToSpeech.QUEUE_ADD);
    }

    private boolean speak(int queueMode){
        if(!pause) {
            boolean wasSpeaking = speaking;
            speaking = true;
            TTSMessage message = messageQueue.pollFirst();
            if (message != null && tts != null) {
                if(listener != null) listener.onUtteranceStarting(message.message, !wasSpeaking);
                executingMessage = message;
                if (tts.getVoice() != null && message.lang.equals(new CustomLocale(context, tts.getVoice().getLocale()))) {
                    tts.speak(message.message.getMessage().getText(), queueMode, null, String.valueOf(message.utteranceId));
                } else {
                    tts.setLanguage(message.lang, context);
                    tts.speak(message.message.getMessage().getText(), queueMode, null, String.valueOf(message.utteranceId));
                }
                return true;
            }else{
                speaking = false;
                executingMessage = null;
            }
        }
        return false;
    }

    public void pause() {
        if(!pause) {
            Log.i("tts_engine", "tts engine paused");
            handler.removeCallbacksAndMessages(null);
            if(tts != null) tts.stop();
            executingMessage = null;
            pause = true;
        }
    }

    public void resume() {
        if(pause){
            Log.i("tts_engine", "tts engine resumed");
            handler.removeCallbacksAndMessages(null);
            pause = false;
            speak();
        }
    }

    public boolean isPaused(){
        return pause;
    }

    public boolean isEmpty(){
        return messageQueue.isEmpty();
    }

    public void stop(){
        stop(false);
    }

    public void stop(boolean silent){
        Log.i("tts_engine", "TTS stop");
        handler.removeCallbacksAndMessages(null);

        TTSMessage oldExecutingMessage = executingMessage;
        GuiMessage oldExecutingMessageContent = getExecutingMessageContent();
        boolean notify = !silent && listener != null && (oldExecutingMessage != null || !messageQueue.isEmpty());  // we notify only if "silent" is false, listener exists, and we were actually speaking.

        executingMessage = null;
        messageQueue.clear();

        if(oldExecutingMessage != null){
            manuallyStoppedIds.add(oldExecutingMessage.utteranceId);
        }

        if(tts != null) tts.stop();

        if(notify){
            listener.onUtteranceFinished(oldExecutingMessageContent, true);
        }
        speaking = false;
    }

    @Nullable
    public GuiMessage getExecutingMessageContent() {
        TTSMessage localExecutingMessage = executingMessage;  //this is to avoid conflicts with other threads
        if(localExecutingMessage != null) {
            return localExecutingMessage.message;
        }
        return null;
    }

    @Nullable
    public TTS getTts() {
        return tts;
    }

    public void shutdown() {
        if(tts != null) tts.shutdown();
    }

    public boolean isActive() {
        if(tts != null) return tts.isActive();
        return false;
    }

    public static abstract class TTSEngineListener {
        abstract void onUtteranceStarting(GuiMessage message, boolean first);
        abstract void onUtteranceFinished(@Nullable GuiMessage message, boolean last);
        abstract void onInitError(int reason);
    }

    public static class TTSMessage {
        public GuiMessage message;
        public CustomLocale lang;
        public String utteranceId;  //this will be a random UUID, this way we can identify different speak run of the same messages (unlike with message.getMessagId())

        public TTSMessage(@Nonnull GuiMessage message, @Nonnull CustomLocale lang, @Nonnull String utteranceId) {
            this.message = message;
            this.lang = lang;
            this.utteranceId = utteranceId;
        }
    }
}
