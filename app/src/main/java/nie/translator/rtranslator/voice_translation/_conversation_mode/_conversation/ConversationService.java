/*
 * Copyright 2016 Luca Martino.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copyFile of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package nie.translator.rtranslator.voice_translation._conversation_mode._conversation;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;

import nie.translator.rtranslator.Global;
import nie.translator.rtranslator.bluetooth.Message;
import nie.translator.rtranslator.bluetooth.Peer;
import nie.translator.rtranslator.tools.BluetoothHeadsetUtils;
import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.ErrorCodes;
import nie.translator.rtranslator.tools.Tools;
import nie.translator.rtranslator.tools.gui.messages.GuiMessage;
import nie.translator.rtranslator.tools.gui.peers.GuiPeer;
import nie.translator.rtranslator.voice_translation.VoiceTranslationService;
import nie.translator.rtranslator.voice_translation._conversation_mode.communication.ConversationBluetoothCommunicator;
import nie.translator.rtranslator.voice_translation.neural_networks.NeuralNetworkApiText;
import nie.translator.rtranslator.voice_translation.neural_networks.translation.Translator;
import nie.translator.rtranslator.voice_translation.neural_networks.voice.Recognizer;
import nie.translator.rtranslator.voice_translation.neural_networks.voice.RecognizerListener;
import nie.translator.rtranslator.voice_translation.neural_networks.voice.Recorder;


public class ConversationService extends VoiceTranslationService {
    //properties
    public static final int SPEECH_BEAM_SIZE = 4;
    public static final int TRANSLATOR_BEAM_SIZE = 1;

    //commands
    public static final int CHANGE_LANGUAGE = 15;

    //others
    @Nullable
    private Translator translator;
    private String myPeerName;
    @Nullable
    private Recognizer voiceRecognizer;
    private RecognizerListener voiceRecognizerCallback;
    //private BluetoothHelper mBluetoothHelper;
    private ConversationBluetoothCommunicator.Callback communicationCallback;
    private static Handler mHandler = new Handler();
    private Handler mainHandler;
    public static boolean isRunning = false;


    @Override
    public void onCreate() {
        super.onCreate();
        isRunning = true;
        mainHandler = new Handler(Looper.getMainLooper());
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        isAudioMute = !sharedPreferences.getBoolean("conversationAutoTTS", true);
        //startBluetoothSco
        //mBluetoothHelper = new BluetoothHelper(this);
        mVoiceCallback = new Recorder.Callback() {
            @Override
            public void onVoiceStart() {
                if (voiceRecognizer != null) {
                    super.onVoiceStart();
                    Log.e("recorder","onVoiceStart");
                    //we notify the client
                    ConversationService.super.notifyVoiceStart();
                }
            }

            @Override
            public void onVoice(@NonNull float[] data, int size) {
                if (voiceRecognizer != null && global.isSpeechRecognizerInitialized()) {
                    super.onVoice(data,size);
                    CustomLocale language = global.getLanguage(true);
                    int sampleRate = getVoiceRecorderSampleRate();
                    if (sampleRate != 0) {
                        voiceRecognizer.recognize(data, SPEECH_BEAM_SIZE, language);
                    }
                }
            }

            @Override
            public void onVoiceEnd() {
                if (voiceRecognizer != null) {
                    super.onVoiceEnd();
                    // the client is notified
                    ConversationService.super.notifyVoiceEnd();
                }
            }

            @Override
            public void onVolumeLevel(float volumeLevel) {
                super.onVolumeLevel(volumeLevel);
                // we notify the client
                ConversationService.super.notifyVolumeLevel(volumeLevel);
            }
        };
        clientHandler = new Handler(new Handler.Callback() {
            @Override
            public boolean handleMessage(final android.os.Message message) {
                int command = message.getData().getInt("command", -1);
                final String text = message.getData().getString("text");
                if (command != -1) {
                    if (!ConversationService.super.executeCommand(command, message.getData())) {
                        switch (command) {
                            case START_SOUND: {
                                isAudioMute = false;
                                SharedPreferences sharedPreferences = ConversationService.this.getSharedPreferences("default", Context.MODE_PRIVATE);
                                SharedPreferences.Editor editor = sharedPreferences.edit();
                                editor.putBoolean("conversationAutoTTS", true);
                                editor.apply();
                                break;
                            }
                            case STOP_SOUND: {
                                isAudioMute = true;
                                SharedPreferences sharedPreferences = ConversationService.this.getSharedPreferences("default", Context.MODE_PRIVATE);
                                SharedPreferences.Editor editor = sharedPreferences.edit();
                                editor.putBoolean("conversationAutoTTS", false);
                                editor.apply();
                                if(ttsEngine != null) {
                                    ttsEngine.stop();
                                }
                                break;
                            }
                            case RECEIVE_TEXT:
                                CustomLocale language = global.getLanguage(true);
                                if (text != null && global.getTranslator() != null && global.isTranslatorInitialized()) {
                                    GuiMessage guiMessage = new GuiMessage(new Message(global, text), language, language, global.getTranslator().incrementCurrentResultID(), true, true);
                                    // send the message
                                    sendMessage(new ConversationMessage(new NeuralNetworkApiText(text, language)));

                                    notifyMessage(guiMessage);
                                    // we save every new message in the exchanged messages so that the fragment can restore them
                                    addOrUpdateMessage(guiMessage);
                                }
                                break;
                        }
                    }
                }
                return false;
            }
        });
        communicationCallback = new ConversationBluetoothCommunicator.Callback() {
            @Override
            public void onMessageReceived(final Message message) {
                super.onMessageReceived(message);
                CustomLocale language = global.getLanguage(false);
                String completeText = message.getText();
                int languageCodeSize = Integer.valueOf(completeText.substring(completeText.length() - 1));
                String text = completeText.substring(0, completeText.length() - (languageCodeSize + 1));
                String languageCode = completeText.substring(completeText.length() - (languageCodeSize + 1), completeText.length() - 1);
                ConversationMessage conversationMessage = new ConversationMessage(message.getSender(), new NeuralNetworkApiText(text, CustomLocale.getInstance(ConversationService.this, languageCode)));
                if(translator != null && global.isTranslatorInitialized()) {
                    translator.translateMessageQueued(conversationMessage, language, TRANSLATOR_BEAM_SIZE, new Translator.TranslateListener() {
                        @Override
                        public void onTranslatedText(String textToTranslate, String translatedText, @Nullable String[] synonyms, long resultID, boolean isFinal, ResultType resultType, CustomLocale inputLanguage, CustomLocale outputLanguage) {
                            global.getTTSLanguages(true, true, new Global.GetLocalesListListener() {
                                @Override
                                public void onSuccess(ArrayList<CustomLocale> ttsLanguages) {
                                    // updating the text with the new translated and the new transcribed text (and without the language code)
                                    message.setTextToTranslate(text);
                                    message.setText(translatedText);
                                    GuiMessage guiMessage = new GuiMessage(message, inputLanguage, outputLanguage, resultID, false, isFinal);
                                    if (isFinal && CustomLocale.containsLanguage(ttsLanguages, outputLanguage) && !isAudioMute) { // check if the language can be spoken
                                        speak(guiMessage, outputLanguage);
                                    }
                                    notifyMessage(guiMessage);
                                    // we save every new message in the exchanged messages so that the fragment can restore them
                                    addOrUpdateMessage(guiMessage);
                                }

                                @Override
                                public void onFailure(int[] reasons, long value) {
                                    //never called in this case
                                }
                            });
                        }

                        @Override
                        public void onFailure(int[] reasons, long value) {
                            //todo: improve the error handling for missing languages, if the error is ERROR_LANGUAGE_NOT_SUPPORTED, create a GuiMessage like above (onTranslatedMessage)
                            // but with an indication of the error. Update the Adapter of the messages to show the error (something like "Language not supported" as the content of the message, shown in red)
                            //ConversationService.super.notifyError(reasons, value);
                            if(reasons.length >= 1 && reasons[0] == ErrorCodes.ERROR_LANGUAGE_NOT_SUPPORTED){
                                // updating the text with the new translated and the new transcribed text (and without the language code)
                                message.setTextToTranslate(text);
                                message.setText(text);
                                GuiMessage guiMessage = new GuiMessage(message, conversationMessage.getPayload().getLanguage(), language, value, false, true, true);
                                notifyMessage(guiMessage);
                                // we save every new message in the exchanged messages so that the fragment can restore them
                                addOrUpdateMessage(guiMessage);
                            }
                        }
                    });
                }
            }

            @Override
            public void onPeerUpdated(GuiPeer peer, GuiPeer newPeer) {
                super.onPeerUpdated(peer, newPeer);
                if(translator != null && global.isTranslatorInitialized()) {
                    translator.updatePeer(peer, newPeer);
                }
            }

            @Override
            public void onDisconnected(GuiPeer peer, int peersLeft) {
                super.onDisconnected(peer, peersLeft);
                if(translator != null && global.isTranslatorInitialized()) {
                    translator.unloadSrcLangResourcesForPeer(peer, null);
                }
                if (peersLeft == 0) {
                    stopSelf();
                }
            }
        };
        if(global.getBluetoothCommunicator() != null) {
            global.getBluetoothCommunicator().addCallback(communicationCallback);
        }

        // speech recognition and translation initialization
        boolean isSpeechRecognizerInitialized = !global.registerInitEngineListenerIfRecognizerNotInitialized(new Global.InitEngineListener() {
            @Override
            public void onSpeechRecognizerInitialized() {
                initSpeechRecognitionAndTranslation();
            }

            @Override
            public void onTranslatorError(int[] reasons, long value) {
                manageTranslatorError();
            }

            @Override
            public void onSpeechRecognizerError(int[] reasons, long value) {
                manageSpeechRecognizerError();
            }
        });

        if(isSpeechRecognizerInitialized) {
            initSpeechRecognitionAndTranslation();
        }else{
            if(global.getTranslatorError() != null){
                manageTranslatorError();
            } else if(global.getSpeechRecognizerError() != null){
                manageSpeechRecognizerError();
            }
        }
    }

    private void initSpeechRecognitionAndTranslation(){
        // speech recognition and translation initialization
        translator = global.getTranslator();
        voiceRecognizer = global.getSpeechRecognizer();
        voiceRecognizerCallback = new VoiceTranslationServiceRecognizerListener() {
            @Override
            public void onSpeechRecognizedResult(String text, CustomLocale language, double confidenceScore, boolean isFinal) {
                if (text != null && language != null && !text.equals("") && !isMetaText(text)) {
                    GuiMessage guiMessage = new GuiMessage(new Message(global, text), language, language, global.getTranslator().incrementCurrentResultID(), true, isFinal);
                    if (isFinal) {
                        // send the message
                        sendMessage(new ConversationMessage(new NeuralNetworkApiText(text, language)));

                        notifyMessage(guiMessage);
                        // we save every new message in the exchanged messages so that the fragment can restore them
                        addOrUpdateMessage(guiMessage);
                    } else {
                        notifyMessage(guiMessage);
                    }
                }
            }

            @Override
            public void onError(int[] reasons, long value) {
                if (mVoiceRecorder != null) {
                    mVoiceRecorder.end();
                }
                ConversationService.super.notifyError(reasons, value);
            }
        };

        voiceRecognizer.addCallback(voiceRecognizerCallback);
        //mBluetoothHelper.start();

        translator.loadTgtLangResourcesForConversation(global.getLanguage(true), new Translator.GeneralListener() {
            @Override
            public void onSuccess() {
                //voice recorder initialization
                initializeVoiceRecorder();
            }
        });
    }

    private void sendMessage(ConversationMessage conversationMessage) {
        if(global.getBluetoothCommunicator() != null) {
            String languageCode = conversationMessage.getPayload().getLanguage().getCompleteCode();
            global.getBluetoothCommunicator().sendMessage(new Message(global, conversationMessage.getPayload().getText() + languageCode + languageCode.length()));
        }
    }

    public void initializeVoiceRecorder() {
        if (mVoiceRecorder != null) return;   // already created lazily by startVoiceRecorder()
        if (Tools.hasPermissions(this, Global.REQUIRED_PERMISSIONS_VOICE)) {
            //voice recorder initialization
            super.mVoiceRecorder = new Recorder((Global) getApplication(), true, mVoiceCallback, new BluetoothHeadsetCallback(), global.getVad());
        }
    }

    public String getMyPeerName() {
        return myPeerName;
    }

    public void setMyPeerName(String myPeerName) {
        this.myPeerName = myPeerName;
    }

    @Override
    protected boolean shouldDeactivateMicDuringTTS() {
        return !isBluetoothHeadsetConnected();
    }

    @Override
    protected boolean isBluetoothHeadsetConnected() {
        if(mVoiceRecorder != null) {
            return mVoiceRecorder.isOnHeadsetSco();
        }else {
            return false;
        }
    }

    @Override
    public void onDestroy() {
        // Stop SpeechRecognizer
        //mVoiceRecognizer.destroy();
        if(voiceRecognizer != null && global.isSpeechRecognizerInitialized()) {
            voiceRecognizer.removeCallback(voiceRecognizerCallback);
            voiceRecognizer.stop();
        }
        voiceRecognizer = null;
        //stop Bluetooth helper
        //mBluetoothHelper.stop();
        if(global.getBluetoothCommunicator() != null) {
            global.getBluetoothCommunicator().removeCallback(communicationCallback);
        }
        if(translator != null && global.isTranslatorInitialized()) {
            translator.unloadAllLangResourcesForConversation(null);
        }
        isRunning = false;
        super.onDestroy();
    }

    private class BluetoothHelper extends BluetoothHeadsetUtils {
        private BluetoothHelper(Context context) {
            super(context);
        }

        @Override
        public void onHeadsetConnected() {
        }

        @Override
        public void onScoAudioConnected() {
            Bundle bundle = new Bundle();
            bundle.putInt("callback", ON_CONNECTED_BLUETOOTH_HEADSET);
            notifyToClient(bundle);
        }

        @Override
        public void onScoAudioDisconnected() {
            Bundle bundle = new Bundle();
            bundle.putInt("callback", ON_DISCONNECTED_BLUETOOTH_HEADSET);
            notifyToClient(bundle);
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    stop();
                    start();
                }
            }, 1000);
        }

        @Override
        public void onHeadsetDisconnected() {
        }
    }

    public class BluetoothHeadsetCallback {

        public void onHeadsetConnected() {
        }

        public void onScoAudioConnected() {
            Bundle bundle = new Bundle();
            bundle.putInt("callback", ON_CONNECTED_BLUETOOTH_HEADSET);
            notifyToClient(bundle);
        }

        public void onScoAudioDisconnected() {
            Bundle bundle = new Bundle();
            bundle.putInt("callback", ON_DISCONNECTED_BLUETOOTH_HEADSET);
            notifyToClient(bundle);
        }

        public void onHeadsetDisconnected() {
        }
    }

    public static class ConversationServiceCommunicator extends VoiceTranslationServiceCommunicator {
        public ConversationServiceCommunicator(int id) {
            super(id);
            super.serviceHandler = new Handler(new Handler.Callback() {
                @Override
                public boolean handleMessage(android.os.Message msg) {
                    msg.getData().setClassLoader(Peer.class.getClassLoader());
                    int callbackMessage = msg.getData().getInt("callback", -1);
                    Bundle data = msg.getData();
                    executeCallback(callbackMessage, data);
                    return true;
                }
            });
        }
    }
}