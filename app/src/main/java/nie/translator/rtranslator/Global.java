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

package nie.translator.rtranslator;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.konovalov.vad.silero.Vad;
import com.konovalov.vad.silero.VadSilero;
import com.konovalov.vad.silero.config.FrameSize;
import com.konovalov.vad.silero.config.Mode;
import com.konovalov.vad.silero.config.SampleRate;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import nie.translator.rtranslator.access.AccessActivity;
import nie.translator.rtranslator.bluetooth.BluetoothCommunicator;
import nie.translator.rtranslator.bluetooth.Peer;
import nie.translator.rtranslator.downloader.DownloadGroupInfo;
import nie.translator.rtranslator.downloader.DownloadInfo;
import nie.translator.rtranslator.downloader.DownloadManager;
import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.ErrorCodes;
import nie.translator.rtranslator.tools.TTS;
import nie.translator.rtranslator.tools.gui.ThemeManager;
import nie.translator.rtranslator.voice_translation._conversation_mode._conversation.ConversationService;
import nie.translator.rtranslator.voice_translation._conversation_mode.communication.ConversationBluetoothCommunicator;
import nie.translator.rtranslator.voice_translation._conversation_mode.communication.recent_peer.RecentPeersDataManager;
import nie.translator.rtranslator.voice_translation._text_translation.TranslationFragment;
import nie.translator.rtranslator.voice_translation.neural_networks.NeuralNetworkApi;
import nie.translator.rtranslator.voice_translation.neural_networks.translation.Translator;
import nie.translator.rtranslator.voice_translation.neural_networks.voice.Recognizer;
import nie.translator.rtranslator.voice_translation.neural_networks.voice.Recorder;


public class Global extends Application implements DefaultLifecycleObserver {
    public enum RTranslatorMode {
        TEXT_TRANSLATION_MODE,
        WALKIE_TALKIE_MODE,
        CONVERSATION_MODE
    }

    public enum LanguageNumber {
        FIRST,
        SECOND
    }
    public static boolean ONLY_TEXT_TRANSLATION_MODE = false;
    public static final boolean USE_EXTERNAL_MEMORY_FOR_RESOURCES = false;

    public static final int REQUEST_CODE_PERMISSIONS_NOTIFICATIONS = 5;
    public static String[] REQUIRED_PERMISSIONS_NOTIFICATIONS;
    public static final int REQUEST_CODE_PERMISSIONS_PAIRING = 2;
    public static String[] REQUIRED_PERMISSIONS_PAIRING;
    public static final int REQUEST_CODE_PERMISSIONS_CONVERSATION = 3;
    public static final int REQUEST_CODE_PERMISSIONS_WALKIETALKIE = 4;
    public static final String[] REQUIRED_PERMISSIONS_VOICE = new String[]{
            Manifest.permission.RECORD_AUDIO,
    };
    private ArrayList<CustomLocale> languages = new ArrayList<>();
    private ArrayList<CustomLocale> translatorLanguages = new ArrayList<>();
    private ArrayList<Translator.MozillaLanguageInfo> mozillaLanguages = new ArrayList<>();
    private ArrayList<CustomLocale> mozillaInstalledLanguages = new ArrayList<>();
    private ArrayList<CustomLocale> ttsLanguages = new ArrayList<>();
    private CustomLocale language;
    private CustomLocale firstLanguage;
    private CustomLocale secondLanguage;
    private CustomLocale firstTextLanguage;
    private CustomLocale secondTextLanguage;
    private RecentPeersDataManager recentPeersDataManager;
    private ConversationBluetoothCommunicator bluetoothCommunicator;
    @Nullable
    private Translator translator;
    @Nullable
    private Recognizer speechRecognizer;
    private volatile boolean translatorInitializing = false;
    private volatile boolean speechRecognizerInitializing = false;
    private volatile boolean translatorInitialized = false;
    private volatile boolean speechRecognizerInitialized = false;
    private volatile boolean modelsInitializing = false;
    @Nullable
    private ErrorInfo translatorError = null;
    @Nullable
    private ErrorInfo speechRecognizerError = null;
    @Nullable
    private InitEngineListener initEngineListener = null;
    private final Object initEngineListenerLock = new Object();
    private String name = "";
    private int micSensitivity = -1;
    private int speechTimeout = -1;
    private int prevVoiceDuration = -1;
    private int beamSize = -1;
    private int amplitudeThreshold = Recorder.DEFAULT_AMPLITUDE_THRESHOLD;
    private boolean isForeground = false;
    @Nullable
    private AccessActivity accessActivity;
    private Handler mainHandler;
    private static Handler mHandler = new Handler();
    private final Object lock = new Object();
    private boolean useTatoeba;
    private boolean useTranslationDictionaries;
    private boolean useMozillaForVoiceTranslation;
    private boolean whisperReducedRam;
    private int translationMode;
    private VadSilero vad;
    private boolean unhandledAppCrashOnLastRun = false;

    @Override
    public void onCreate() {
        super.onCreate();
        mainHandler = new Handler(Looper.getMainLooper());
        recentPeersDataManager = new RecentPeersDataManager(this);
        ThemeManager.restore(this);  //this will apply the night mode chose in the settings

        unhandledAppCrashOnLastRun = checkAppCrashOnLastRun();

        getMicSensitivity();
        createNotificationChannel();
        SharedPreferences sharedPreferences = getSharedPreferences("default", Context.MODE_PRIVATE);
        useTatoeba = sharedPreferences.getBoolean("useTatoeba", false);
        useTranslationDictionaries = sharedPreferences.getBoolean("useTranslationDictionaries", false);
        useMozillaForVoiceTranslation = sharedPreferences.getBoolean("useMozillaForVoiceTranslation", false);
        whisperReducedRam = sharedPreferences.getBoolean("whisperReducedRam", getTotalRamSize() <= 7000);
        translationMode = sharedPreferences.getInt("selectedTranslationModel", Translator.MOZILLA);

        long time = System.currentTimeMillis();
        vad = Vad.builder()
                .setContext(Global.this)
                .setSampleRate(SampleRate.SAMPLE_RATE_16K)
                .setFrameSize(FrameSize.FRAME_SIZE_512)
                .setMode(Mode.NORMAL)
                .setSilenceDurationMs(300)
                .setSpeechDurationMs(50)
                .build();
        android.util.Log.i("performance_vad", "Vad initialization: " + (System.currentTimeMillis() - time) + "ms");

        Translator.initializeNllbLanguagesCodes(this);
        Translator.initializeMadladLanguagesCodes(this);
        Translator.initializeMozillaLanguagesCodes(this);

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R) {
            REQUIRED_PERMISSIONS_PAIRING = new String[]{
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN,
                    Manifest.permission.ACCESS_FINE_LOCATION,
            };
        }else{
            REQUIRED_PERMISSIONS_PAIRING = new String[]{
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
            };
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            REQUIRED_PERMISSIONS_NOTIFICATIONS = new String[]{
                    Manifest.permission.POST_NOTIFICATIONS
            };
        }else{
            REQUIRED_PERMISSIONS_NOTIFICATIONS = new String[0];
        }
    }

    private boolean checkAppCrashOnLastRun() {
        boolean appCrashedOnLastRun = false;
        SharedPreferences prefs = getSharedPreferences("default", Context.MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);

            // Get the most recent exit reason (0 = current process, 1 = max records to return)
            List<ApplicationExitInfo> exitInfoList = am.getHistoricalProcessExitReasons(getPackageName(), 0, 1);

            if (!exitInfoList.isEmpty()) {
                ApplicationExitInfo exitInfo = exitInfoList.get(0);

                // Check if the app was actively being used by the user when it died
                boolean wasInForeground = exitInfo.getImportance() == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;

                if (wasInForeground) {
                    switch (exitInfo.getReason()) {

                        case ApplicationExitInfo.REASON_LOW_MEMORY:
                        case ApplicationExitInfo.REASON_CRASH_NATIVE:
                        case ApplicationExitInfo.REASON_CRASH:
                            appCrashedOnLastRun = true;
                            Log.e("CrashDetection", "App crashed in the previous run.");
                            break;
                    }
                }
            }
        }else{
            // Check the flag on startup
            boolean dirtyExit = prefs.getBoolean("is_running_in_foreground", false);

            if (dirtyExit) {
                appCrashedOnLastRun = true;
                Log.e("CrashDetection", "App crashed in the previous run.");
            }
        }

        // Register lifecycle observer to track foreground/background transitions, for API <= 29 (Android 10) check
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @SuppressLint("ApplySharedPref")
            @Override
            public void onStart(@NonNull LifecycleOwner owner) {
                // App is entering the foreground
                prefs.edit().putBoolean("is_running_in_foreground", true).commit();
            }

            @SuppressLint("ApplySharedPref")
            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                // App safely entered the background.
                // If the OS kills it now (background kill), it's normal system behavior, not a foreground crash.
                prefs.edit().putBoolean("is_running_in_foreground", false).commit();
            }
        });

        return appCrashedOnLastRun;
    }


    public void initializeEngine(){
        if(translator == null && !translatorInitializing){
            Log.i("app", "Engine initialization");
            final long initTime = System.currentTimeMillis();
            final long[] time = {System.currentTimeMillis()};
            modelsInitializing = true;
            // translator initialization
            initializeTranslator(new Translator.GeneralListener() {
                @Override
                public void onSuccess() {
                    android.util.Log.i("performance_init", "Translator initialization: " + (System.currentTimeMillis() - time[0]) + "ms");
                    time[0] = System.currentTimeMillis();

                    // tts initialization
                    getLanguagesAndCheckTTS(false, false, new Global.GetLocalesListListener() {
                        @Override
                        public void onSuccess(ArrayList<CustomLocale> result) {
                            android.util.Log.i("performance_init", "TTS check: " + (System.currentTimeMillis() - time[0]) + "ms");
                            InitEngineListener listener;
                            synchronized (initEngineListenerLock) {
                                listener = initEngineListener;
                            }
                            if(listener != null) listener.onTTSInitialized();
                        }

                        @Override
                        public void onFailure(int[] reasons, long value) {
                            InitEngineListener listener;
                            synchronized (initEngineListenerLock) {
                                listener = initEngineListener;
                            }
                            if(listener != null) listener.onTTSError(reasons, value);
                        }
                    });

                    // speech recognizer initialization
                    if(!ONLY_TEXT_TRANSLATION_MODE && speechRecognizer == null) {
                        initializeSpeechRecognizer(new NeuralNetworkApi.InitListener() {
                            @Override
                            public void onInitializationFinished() {
                                modelsInitializing = false;
                                android.util.Log.i("performance_init", "Speech recognizer initialization: " + (System.currentTimeMillis() - time[0]) + "ms");
                                android.util.Log.i("performance_init", "App initialization: " + (System.currentTimeMillis() - initTime) + "ms");
                                //here we do nothing else, the engine callback is already managed inside the method initializeSpeechRecognizer
                            }

                            @Override
                            public void onError(int[] reasons, long value) {
                                modelsInitializing = false;
                                //here we do nothing else, the error is already managed inside the method initializeSpeechRecognizer
                            }
                        });
                    }else{
                        modelsInitializing = false;
                    }
                }

                @Override
                public void onFailure(int[] reasons, long value) {
                    modelsInitializing = false;
                    //here we do nothing else, the error is already managed inside the method initializeTranslator
                }
            });
        }
    }

    public void setInitEngineListener(@Nullable InitEngineListener initEngineListener) {
        synchronized (initEngineListenerLock) {
            this.initEngineListener = initEngineListener;
        }
    }

    public boolean registerInitEngineListenerIfTranslatorNotInitialized(InitEngineListener listener) {
        synchronized (initEngineListenerLock) {
            if (translatorInitialized) {
                return false;
            }

            setInitEngineListener(listener);
            return true;
        }
    }

    public boolean registerInitEngineListenerIfRecognizerNotInitialized(InitEngineListener listener) {
        synchronized (initEngineListenerLock) {
            if (speechRecognizerInitialized) {
                return false;
            }

            setInitEngineListener(listener);
            return true;
        }
    }

    public boolean isTranslatorInitializing() {
        return translatorInitializing;
    }

    public boolean isTranslatorInitialized() {
        return translatorInitialized;
    }

    public boolean isSpeechRecognizerInitializing() {
        return speechRecognizerInitializing;
    }

    public boolean isSpeechRecognizerInitialized() {
        return speechRecognizerInitialized;
    }

    public void resetTranslationError(){
        translatorError = null;
    }

    public void resetSpeechRecognizerError(){
        speechRecognizerError = null;
        if(speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
        }
    }

    @Nullable
    public ErrorInfo getTranslatorError() {
        return translatorError;
    }

    @Nullable
    public ErrorInfo getSpeechRecognizerError() {
        return speechRecognizerError;
    }

    public void initializeTranslator(@Nullable Translator.GeneralListener initListener){
        translatorInitializing = true;
        // translator initialization
        translator = new Translator(this, getTranslationMode(), isUseMozillaForVoiceTranslation(), isUseTatoeba(), isUseTranslationDictionaries(), new Translator.GeneralListener() {
            @Override
            public void onSuccess() {
                InitEngineListener listener;
                synchronized (initEngineListenerLock) {
                    translatorInitialized = true;
                    translatorInitializing = false;
                    listener = initEngineListener;
                }
                if (listener != null) listener.onTranslatorInitialized();
                if(initListener != null) initListener.onSuccess();
            }

            @Override
            public void onFailure(int[] reasons, long value) {
                InitEngineListener listener;
                synchronized (initEngineListenerLock) {
                    translatorInitializing = false;
                    listener = initEngineListener;
                }
                translatorError = new ErrorInfo(reasons, value);
                if(listener != null) listener.onTranslatorError(reasons, value);
                if(initListener != null) initListener.onFailure(reasons, value);
            }
        });
    }

    public void initializeSpeechRecognizer(@Nullable NeuralNetworkApi.InitListener initListener){
        speechRecognizerInitializing = true;
        speechRecognizer = new Recognizer(Global.this, true, new NeuralNetworkApi.InitListener() {
            @Override
            public void onInitializationFinished() {
                InitEngineListener listener;
                synchronized (initEngineListenerLock) {
                    speechRecognizerInitialized = true;
                    speechRecognizerInitializing = false;
                    listener = initEngineListener;
                }
                if(listener != null) listener.onSpeechRecognizerInitialized();
                if(initListener != null) initListener.onInitializationFinished();
            }

            @Override
            public void onError(int[] reasons, long value) {
                InitEngineListener listener;
                synchronized (initEngineListenerLock) {
                    speechRecognizerInitializing = false;
                    listener = initEngineListener;
                }
                speechRecognizerError = new ErrorInfo(reasons, value);
                if(listener != null) listener.onSpeechRecognizerError(reasons, value);
                if(initListener != null) initListener.onError(reasons, value);
            }
        });
    }

    public void initializeBluetoothCommunicator(){
        if(bluetoothCommunicator == null){
            bluetoothCommunicator = new ConversationBluetoothCommunicator(this, getName(), BluetoothCommunicator.STRATEGY_P2P_WITH_RECONNECTION);
        }
    }

    public void destroyBluetoothCommunicator(@Nullable BluetoothCommunicator.DestroyCallback listener){
        if(bluetoothCommunicator != null){
            bluetoothCommunicator.destroy(new BluetoothCommunicator.DestroyCallback() {
                @Override
                public void onDestroyed() {
                    if(listener != null) listener.onDestroyed();
                    bluetoothCommunicator = null;
                }
            });
        }else{
            if(listener != null) listener.onDestroyed();
        }
    }

    @Nullable
    public ConversationBluetoothCommunicator getBluetoothCommunicator() {
        return bluetoothCommunicator;
    }

    public VadSilero getVad() {
        return vad;
    }

    public boolean doModelsExist() {
        return translator != null && (ONLY_TEXT_TRANSLATION_MODE || speechRecognizer != null);
    }

    public boolean areModelsLoading() {
        return modelsInitializing || translatorInitializing || speechRecognizerInitializing;
    }

    public void getLanguagesAndCheckTTS(final boolean recycleResult, boolean ignoreTTSError, final GetLocalesListListener responseListener) {
        ArrayList<CustomLocale> languages = getLanguages(RTranslatorMode.TEXT_TRANSLATION_MODE, recycleResult);
        TTS.getSupportedLanguages(this, new TTS.SupportedLanguagesListener() {    //we load TTS languages to catch eventual TTS errors
            @Override
            public void onLanguagesListAvailable(ArrayList<CustomLocale> ttsLanguages) {
                Global.this.ttsLanguages = ttsLanguages;
                responseListener.onSuccess(languages);
            }

            @Override
            public void onError(int reason) {
                if(ignoreTTSError){
                    responseListener.onSuccess(new ArrayList<>());
                }else {
                    responseListener.onFailure(new int[]{reason}, 0);
                }
            }
        });
    }

    public ArrayList<CustomLocale> getLanguages(RTranslatorMode rtranslatorMode, final boolean recycleResult) {
        ArrayList<CustomLocale> translatorLanguages = getTranslatorLanguages(rtranslatorMode, recycleResult);
        ArrayList<CustomLocale> speechRecognizerLanguages = Recognizer.getSupportedLanguages(Global.this, true);
        //we return only the languages compatible with the speech recognizer and the translator (without loading TTS languages)
        final ArrayList<CustomLocale> compatibleLanguages = new ArrayList<>();
        for (CustomLocale translatorLanguage : translatorLanguages) {
            if (CustomLocale.containsLanguage(speechRecognizerLanguages, translatorLanguage)) {
                compatibleLanguages.add(translatorLanguage);
            }
        }
        languages = compatibleLanguages;
        return compatibleLanguages;
    }

    public ArrayList<CustomLocale> getTranslatorLanguages(RTranslatorMode rtranslatorMode, final boolean recycleResult) {
        if (recycleResult) {
            if(isUseMozillaForVoiceTranslation() && (rtranslatorMode == RTranslatorMode.CONVERSATION_MODE || rtranslatorMode == RTranslatorMode.WALKIE_TALKIE_MODE)) {
                return getMozillaLanguages(true);
            }else{
                if(!translatorLanguages.isEmpty()) return translatorLanguages;
            }
        }

        // recycleResult is false
        long time = System.currentTimeMillis();
        SharedPreferences sharedPreferences = getSharedPreferences("default", Context.MODE_PRIVATE);
        int mode;
        if(translator != null){
            mode = translator.getMode();
        }else{
            mode = sharedPreferences.getInt("selectedTranslationModel", Translator.MOZILLA);
        }
        ArrayList<CustomLocale> languages = Translator.getSupportedLanguages(Global.this, true, mode);  //in the case of mozilla, this method will return all the supported languages, not only the installed ones, so for mozilla we will use the getMozillaLanguages method
        ArrayList<CustomLocale> mozillaLanguages = getMozillaLanguages(false);
        android.util.Log.i("performance_lang", "Translator language loading: " + (System.currentTimeMillis() - time) + "ms");
        if(mode == Translator.MOZILLA) {
            translatorLanguages = mozillaLanguages;
            return mozillaLanguages;
        }else{
            translatorLanguages = languages;
            if(isUseMozillaForVoiceTranslation() && (rtranslatorMode == RTranslatorMode.CONVERSATION_MODE || rtranslatorMode == RTranslatorMode.WALKIE_TALKIE_MODE)) {
                return mozillaLanguages;
            }else{
                return languages;
            }
        }
    }

    /**
     * getMozillaLanguages
     * @param recycleResult decides if recycle the result or not
     * @return the list of installed Mozilla languages
     */
    private ArrayList<CustomLocale> getMozillaLanguages(final boolean recycleResult){
        if (recycleResult && !mozillaInstalledLanguages.isEmpty()) {
            return mozillaInstalledLanguages;
        } else {
            ArrayList<DownloadGroupInfo> downloads = DownloadManager.getSavedDownloadStatus(this);
            ArrayList<MozillaLanguageDownloadInfo> mozillaLanguageDownloadInfos = getMozillaLanguagesDownloadInfo(recycleResult);
            ArrayList<CustomLocale> mozillaInstalledLanguages = new ArrayList<>();
            for (Global.MozillaLanguageDownloadInfo langDownloadInfo : mozillaLanguageDownloadInfos) {
                int index = downloads.indexOf(langDownloadInfo.downloadGroupInfo);
                if (index != -1 && downloads.get(index).isAllDownloadCompleted()) {
                    if(langDownloadInfo.lang.equalsLanguage(new CustomLocale(this, "zho"))){
                        mozillaInstalledLanguages.add(CustomLocale.getInstance(this, "zho-HKG"));
                        mozillaInstalledLanguages.add(CustomLocale.getInstance(this, "zho-TWN"));  //traditional Chinese will be available together with simplified Chinese (we use the same model for both).
                    }
                    mozillaInstalledLanguages.add(langDownloadInfo.lang);
                }
            }
            mozillaInstalledLanguages.add(new CustomLocale(this, "eng"));  //English is always present, but it isn't present in the getMozillaLanguagesDownloadInfo list, so we add it manually
            this.mozillaInstalledLanguages = mozillaInstalledLanguages;
            return mozillaInstalledLanguages;
        }
    }

    /**
     * getMozillaLanguages
     * @param recycleResult decides if recycle the result or not
     * @return the list of all supported Mozilla languages (installed and not) with also the size of each language model
     */
    public ArrayList<Translator.MozillaLanguageInfo> getMozillaLanguagesInfo(final boolean recycleResult) {
        if (recycleResult && !mozillaLanguages.isEmpty()) {
            return mozillaLanguages;
        } else {
            ArrayList<Translator.MozillaLanguageInfo> languages = Translator.getMozillaLanguagesInfo(this);
            mozillaLanguages = languages;
            return languages;
        }
    }

    public void getTTSLanguages(final boolean recycleResult, boolean ignoreError, final GetLocalesListListener responseListener){
        if(recycleResult && !ttsLanguages.isEmpty()){
            responseListener.onSuccess(ttsLanguages);
        }else{
            TTS.getSupportedLanguages(this, new TTS.SupportedLanguagesListener() {    //we load TTS languages to catch eventual TTS errors
                @Override
                public void onLanguagesListAvailable(ArrayList<CustomLocale> ttsLanguages) {
                    Global.this.ttsLanguages = ttsLanguages;
                    responseListener.onSuccess(ttsLanguages);
                }

                @Override
                public void onError(int reason) {
                    if(ignoreError) {
                        responseListener.onSuccess(new ArrayList<>());
                    }else{
                        responseListener.onFailure(new int[]{reason}, 0);
                    }
                }
            });
        }
    }


    public ArrayList<MozillaLanguageDownloadInfo> getMozillaLanguagesDownloadInfo(final boolean recycleResult){
        String downloadFolder = getFilesDir().getAbsolutePath()+"/Translation/Mozilla/";
        String baseUrl = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        ArrayList<MozillaLanguageDownloadInfo> languageDownloadInfos = new ArrayList<>();
        for(Translator.MozillaLanguageInfo langInfo : getMozillaLanguagesInfo(recycleResult)){
            String fileName = "Mozilla_"+Translator.getMozillaLanguageCode(langInfo.lang.getCode())+".zip";
            languageDownloadInfos.add(new MozillaLanguageDownloadInfo(
                    langInfo.lang,
                    new DownloadGroupInfo(new DownloadInfo[]{new DownloadInfo(fileName, baseUrl+fileName, downloadFolder, langInfo.sizeKb, false, true)})
            ));
        }
        return languageDownloadInfos;
    }

    public static class MozillaLanguageDownloadInfo {
        public CustomLocale lang;
        public DownloadGroupInfo downloadGroupInfo;

        public MozillaLanguageDownloadInfo(CustomLocale lang, DownloadGroupInfo downloadGroupInfo) {
            this.lang = lang;
            this.downloadGroupInfo = downloadGroupInfo;
        }

        @Override
        public boolean equals(@Nullable Object obj) {
            if(obj instanceof CustomLocale){
                return lang.equals(obj);
            }
            return super.equals(obj);
        }
    }

    public DownloadGroupInfo getHyMtDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "HY-MT-Optimized.zip",
                        baseUrl + "HY-MT-Optimized.zip",
                        downloadFolder + "/Translation/",
                        1790000,
                        true,
                        true)
        });
    }

    public DownloadGroupInfo getMadladDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "Madlad-Optimized.zip",
                        baseUrl + "Madlad-Optimized.zip",
                        downloadFolder + "/Translation/",
                        1380000,
                        true,
                        true)

        });
    }

    public DownloadGroupInfo getTatoebaDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "Tatoeba.zip",
                        baseUrl + "Tatoeba.zip",
                        downloadFolder + "/Translation/",
                        596000,
                        false,
                        true)

        });
    }

    public DownloadGroupInfo getInitialDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/RTranslator/releases/download/2.0.0/";
        String baseUrlAlt = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "Whisper_cache_initializer.onnx",
                        baseUrlAlt + "Whisper_cache_initializer.onnx",
                        downloadFolder,
                        13600,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_cache_initializer_batch.onnx",
                        baseUrlAlt + "Whisper_cache_initializer_batch.onnx",
                        downloadFolder,
                        13600,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_decoder.onnx",
                        baseUrlAlt + "Whisper_decoder.onnx",
                        downloadFolder,
                        172000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_detokenizer.onnx",
                        baseUrlAlt + "Whisper_detokenizer.onnx",
                        downloadFolder,
                        462,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_encoder.onnx",
                        baseUrlAlt + "Whisper_encoder.onnx",
                        downloadFolder,
                        88200,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_initializer.onnx",
                        baseUrlAlt + "Whisper_initializer.onnx",
                        downloadFolder,
                        66,
                        true,
                        false
                ),
                new DownloadInfo(
                        "TranslationDictionaries.zip",
                        baseUrlAlt + "TranslationDictionaries.zip",
                        downloadFolder + "/Translation/",
                        108000,
                        false,
                        true
                ),
        });
    }



    public DownloadGroupInfo getNllbDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/RTranslator/releases/download/2.0.0/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "NLLB_cache_initializer.onnx",
                        baseUrl + "NLLB_cache_initializer.onnx",
                        downloadFolder,
                        24000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "NLLB_decoder.onnx",
                        baseUrl + "NLLB_decoder.onnx",
                        downloadFolder,
                        171000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "NLLB_embed_and_lm_head.onnx",
                        baseUrl + "NLLB_embed_and_lm_head.onnx",
                        downloadFolder,
                        500000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "NLLB_encoder.onnx",
                        baseUrl + "NLLB_encoder.onnx",
                        downloadFolder,
                        254000,
                        true,
                        false
                ),
        });
    }

    public DownloadGroupInfo getOldHyMtDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "HY-MT.zip",
                        baseUrl + "HY-MT.zip",
                        downloadFolder + "/Translation/",
                        1790000,
                        true,
                        true)
        });
    }

    public DownloadGroupInfo getOldMadladDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "Madlad.zip",
                        baseUrl + "Madlad.zip",
                        downloadFolder + "/Translation/",
                        1380000,
                        true,
                        true)

        });
    }

    public DownloadGroupInfo getOldInitialDownloadInfo(){
        String downloadFolder = getFilesDir().getAbsolutePath();
        String baseUrl = "https://github.com/niedev/RTranslator/releases/download/2.0.0/";
        String baseUrlAlt = "https://github.com/niedev/OnnxModelsEnhancer/releases/download/v1.0.0-beta/";
        return new DownloadGroupInfo(new DownloadInfo[]{
                new DownloadInfo(
                        "Whisper_cache_initializer.onnx",
                        baseUrl + "Whisper_cache_initializer.onnx",
                        downloadFolder,
                        14000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_cache_initializer_batch.onnx",
                        baseUrl + "Whisper_cache_initializer_batch.onnx",
                        downloadFolder,
                        14000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_decoder.onnx",
                        baseUrl + "Whisper_decoder.onnx",
                        downloadFolder,
                        173000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_detokenizer.onnx",
                        baseUrl + "Whisper_detokenizer.onnx",
                        downloadFolder,
                        461,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_encoder.onnx",
                        baseUrl + "Whisper_encoder.onnx",
                        downloadFolder,
                        88000,
                        true,
                        false
                ),
                new DownloadInfo(
                        "Whisper_initializer.onnx",
                        baseUrl + "Whisper_initializer.onnx",
                        downloadFolder,
                        69,
                        true,
                        false
                ),
                new DownloadInfo(
                        "TranslationDictionaries.zip",
                        baseUrlAlt + "TranslationDictionaries.zip",
                        downloadFolder + "/Translation/",
                        108000,
                        false,
                        true
                ),
        });
    }


    @Nullable
    public Translator getTranslator() {
        return translator;
    }

    public void deleteTranslator(){
        translator = null;
    }

    @Nullable
    public Recognizer getSpeechRecognizer() {
        return speechRecognizer;
    }

    public void deleteSpeechRecognizer(){
        speechRecognizer = null;
    }

    public boolean isForeground() {
        return isForeground;
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        DefaultLifecycleObserver.super.onStop(owner);
        //App in background
        isForeground = false;
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        DefaultLifecycleObserver.super.onStart(owner);
        // App in foreground
        isForeground = true;
    }

    @Nullable
    public AccessActivity getRunningAccessActivity() {
        return accessActivity;
    }

    public void setAccessActivity(@Nullable AccessActivity accessActivity) {
        this.accessActivity = accessActivity;
    }

    public interface GetLocalesListListener {
        void onSuccess(ArrayList<CustomLocale> result);

        void onFailure(int[] reasons, long value);
    }

    public CustomLocale getLanguage(final boolean recycleResult) {
        ArrayList<CustomLocale> languages = getLanguages(RTranslatorMode.CONVERSATION_MODE, true);
        CustomLocale predefinedLanguage = CustomLocale.getDefault(this);
        CustomLocale language = null;
        if (recycleResult && Global.this.language != null) {
            language = Global.this.language;
        } else {
            SharedPreferences sharedPreferences = Global.this.getSharedPreferences("default", Context.MODE_PRIVATE);
            String code = sharedPreferences.getString("language", predefinedLanguage.getCompleteCode());
            if (code != null) {
                language = CustomLocale.getInstance(this, code);
            }
        }

        int index = CustomLocale.search(languages, language);
        if (index != -1) {
            language = languages.get(index);
        } else {
            int index2 = CustomLocale.search(languages, predefinedLanguage);
            if (index2 != -1) {
                language = predefinedLanguage;
            } else {
                language = new CustomLocale(this, "eng");
            }
        }

        Global.this.language = language;
        return language;
    }

    public CustomLocale getFirstLanguage(final boolean recycleResult) {
        final ArrayList<CustomLocale> languages = getLanguages(RTranslatorMode.WALKIE_TALKIE_MODE, true);
        CustomLocale predefinedLanguage = getLanguage(true);
        CustomLocale language = null;
        if (recycleResult && Global.this.firstLanguage != null) {
            language = Global.this.firstLanguage;
        } else {
            SharedPreferences sharedPreferences = Global.this.getSharedPreferences("default", Context.MODE_PRIVATE);
            String code = sharedPreferences.getString("firstLanguage", predefinedLanguage.getCompleteCode());
            if (code != null) {
                language = CustomLocale.getInstance(this, code);
            }
        }

        int index = CustomLocale.search(languages, language);
        if (index != -1) {
            language = languages.get(index);
        } else {
            int index2 = CustomLocale.search(languages, predefinedLanguage);
            if (index2 != -1) {
                language = predefinedLanguage;
            } else if(!languages.isEmpty()) {
                language = languages.get(0);  //we pick the first language of the list
            } else {
                language = new CustomLocale(this, "eng");
            }
        }

        Global.this.firstLanguage = language;
        return language;
    }

    public CustomLocale getSecondLanguage(final boolean recycleResult) {
        ArrayList<CustomLocale> languages = getLanguages(RTranslatorMode.WALKIE_TALKIE_MODE, true);
        CustomLocale predefinedLanguage = CustomLocale.getDefault(this);
        CustomLocale language = null;
        if (recycleResult && Global.this.secondLanguage != null) {
            language = Global.this.secondLanguage;
        } else {
            SharedPreferences sharedPreferences = Global.this.getSharedPreferences("default", Context.MODE_PRIVATE);
            String code = sharedPreferences.getString("secondLanguage", null);
            if (code != null) {
                language = CustomLocale.getInstance(this, code);
            }
        }

        int index = CustomLocale.search(languages, language);
        if (index != -1) {
            language = languages.get(index);
        } else {
            language = new CustomLocale(this, "eng");
        }

        Global.this.secondLanguage = language;
        return language;
    }

    public CustomLocale getFirstTextLanguage(final boolean recycleResult) {
        final ArrayList<CustomLocale> languages = getTranslatorLanguages(RTranslatorMode.TEXT_TRANSLATION_MODE, true);
        CustomLocale predefinedLanguage = getLanguage(true);
        CustomLocale language = null;
        if (recycleResult && Global.this.firstTextLanguage != null) {
            language = Global.this.firstTextLanguage;
        } else {
            SharedPreferences sharedPreferences = Global.this.getSharedPreferences("default", Context.MODE_PRIVATE);
            String code = sharedPreferences.getString("firstTextLanguage", predefinedLanguage.getCompleteCode());
            if (code != null) {
                language = CustomLocale.getInstance(this, code);
            }
        }

        int index = CustomLocale.search(languages, language);
        if (index != -1) {
            language = languages.get(index);
        } else {
            int index2 = CustomLocale.search(languages, predefinedLanguage);
            if (index2 != -1) {
                language = predefinedLanguage;
            } else if(!languages.isEmpty()) {
                language = languages.get(0);  //we pick the first language of the list
            } else {
                language = new CustomLocale(this, "eng");
            }
        }

        Global.this.firstTextLanguage = language;
        return language;
    }

    public CustomLocale getSecondTextLanguage(final boolean recycleResult) {
        ArrayList<CustomLocale> languages = getTranslatorLanguages(RTranslatorMode.TEXT_TRANSLATION_MODE, true);
        CustomLocale language = null;
        if (recycleResult && Global.this.secondTextLanguage != null) {
            language = Global.this.secondTextLanguage;
        } else {
            SharedPreferences sharedPreferences = Global.this.getSharedPreferences("default", Context.MODE_PRIVATE);
            String code = sharedPreferences.getString("secondTextLanguage", null);
            if (code != null) {
                language = CustomLocale.getInstance(this, code);
            }
        }

        int index = CustomLocale.search(languages, language);
        if (index != -1) {
            language = languages.get(index);
        } else {
            language = new CustomLocale(this, "eng");
        }

        Global.this.secondTextLanguage = language;
        return language;
    }

    public interface GetLocaleListener {
        void onSuccess(CustomLocale result);

        void onFailure(int[] reasons, long value);
    }

    public interface GetTwoLocaleListener {
        void onSuccess(CustomLocale language1, CustomLocale language2);

        void onFailure(int[] reasons, long value);
    }

    public void setLanguage(CustomLocale language) {
        this.language = language;
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("language", language.getCompleteCode());
        editor.apply();
        if(ConversationService.isRunning && translator != null){
            translator.loadTgtLangResourcesForConversation(language, null);
            if(getBluetoothCommunicator() != null){
                getBluetoothCommunicator().sendLanguage(language);
            }
        }
    }

    public void setFirstLanguage(CustomLocale language, boolean ignoreError, @Nullable Translator.GeneralListener listener) {
        this.firstLanguage = language;
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("firstLanguage", language.getCompleteCode());
        editor.apply();
        loadLanguagesResources(language, getSecondLanguage(true), RTranslatorMode.WALKIE_TALKIE_MODE, ignoreError, listener);
    }

    public void setSecondLanguage(CustomLocale language, boolean ignoreError, @Nullable Translator.GeneralListener listener) {
        this.secondLanguage = language;
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("secondLanguage", language.getCompleteCode());
        editor.apply();
        loadLanguagesResources(getFirstLanguage(true), language, RTranslatorMode.WALKIE_TALKIE_MODE, ignoreError, listener);
    }

    public void setFirstTextLanguage(CustomLocale language, boolean ignoreError, @Nullable Translator.GeneralListener listener) {
        this.firstTextLanguage = language;
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("firstTextLanguage", language.getCompleteCode());
        editor.apply();
        loadLanguagesResources(language, getSecondTextLanguage(true), RTranslatorMode.TEXT_TRANSLATION_MODE, ignoreError, listener);
    }

    public void setSecondTextLanguage(CustomLocale language, boolean ignoreError, @Nullable Translator.GeneralListener listener) {
        this.secondTextLanguage = language;
        CustomLocale firstLanguage = getFirstTextLanguage(true);
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("secondTextLanguage", language.getCompleteCode());
        editor.apply();
        loadLanguagesResources(getFirstTextLanguage(true), language, RTranslatorMode.TEXT_TRANSLATION_MODE, ignoreError, listener);
    }

    public void switchTextLanguages(boolean ignoreError, @Nullable Translator.GeneralListener listener) {
        CustomLocale firstLanguage = getFirstTextLanguage(true);
        CustomLocale secondLanguage = getSecondTextLanguage(true);
        this.firstTextLanguage = secondLanguage;
        this.secondTextLanguage = firstLanguage;
        SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("firstTextLanguage", this.firstTextLanguage.getCompleteCode());
        editor.putString("secondTextLanguage", this.secondTextLanguage.getCompleteCode());
        editor.apply();
        loadLanguagesResources(secondLanguage, firstLanguage, RTranslatorMode.TEXT_TRANSLATION_MODE, ignoreError, listener);
    }


    public int getAmplitudeThreshold() {
        return amplitudeThreshold;
    }


    public int getMicSensitivity() {
        if (micSensitivity == -1) {
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            micSensitivity = sharedPreferences.getInt("micSensibility", 50);
            setAmplitudeThreshold(micSensitivity);
        }
        return micSensitivity;
    }

    public void setMicSensitivity(int value) {
        micSensitivity = value;
        setAmplitudeThreshold(micSensitivity);
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt("micSensibility", value);
        editor.apply();
    }

    public int getSpeechTimeout() {
        if (speechTimeout == -1) {
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            speechTimeout = sharedPreferences.getInt("speechTimeout", Recorder.DEFAULT_SPEECH_TIMEOUT_MILLIS);
        }
        return speechTimeout;
    }

    public void setSpeechTimeout(int value) {
        speechTimeout = value;
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt("speechTimeout", value);
        editor.apply();
    }

    public int getPrevVoiceDuration() {
        if (prevVoiceDuration == -1) {
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            prevVoiceDuration = sharedPreferences.getInt("prevVoiceDuration", Recorder.DEFAULT_PREV_VOICE_DURATION);
        }
        return prevVoiceDuration;
    }

    public void setPrevVoiceDuration(int value) {
        prevVoiceDuration = value;
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt("prevVoiceDuration", value);
        editor.apply();
    }

    private void setAmplitudeThreshold(int micSensitivity) {
        float amplitudePercentage = 1f - (micSensitivity / 100f);
        if (amplitudePercentage < 0.5f) {
            amplitudeThreshold = Math.round(Recorder.MIN_AMPLITUDE_THRESHOLD + ((Recorder.DEFAULT_AMPLITUDE_THRESHOLD - Recorder.MIN_AMPLITUDE_THRESHOLD) * (amplitudePercentage * 2)));
        } else {
            amplitudeThreshold = Math.round(Recorder.DEFAULT_AMPLITUDE_THRESHOLD + ((Recorder.MAX_AMPLITUDE_THRESHOLD - Recorder.DEFAULT_AMPLITUDE_THRESHOLD) * ((amplitudePercentage - 0.5F) * 2)));
        }
    }

    public int getBeamSize() {
        if (beamSize == -1) {
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            beamSize = sharedPreferences.getInt("beamSize", TranslationFragment.DEFAULT_BEAM_SIZE);
        }
        return beamSize;
    }

    public void setBeamSize(int value) {
        beamSize = value;
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt("beamSize", value);
        editor.apply();
    }

    public boolean isUseTatoeba(){
        return useTatoeba;
    }

    public boolean isUseTranslationDictionaries(){
        return useTranslationDictionaries;
    }

    public boolean isUseMozillaForVoiceTranslation() {
        return useMozillaForVoiceTranslation;
    }

    public boolean isWhisperReducedRam() {
        // this is now always active, because with the new whisper models, there is almost no difference in performances
        // between the ram reduction mode (arena = false for every whisper model) and the normal mode (arena = true only for the encoder)
        // so now we will always have less RAM used (530MB vs 820MB).
        return true;
    }

    public void setWhisperReducedRam(boolean whisperReducedRam, @NonNull Translator.GeneralListener listener) {
        boolean changed = this.whisperReducedRam != whisperReducedRam;
        if(!ONLY_TEXT_TRANSLATION_MODE && (changed || !speechRecognizerInitialized)){
            this.whisperReducedRam = whisperReducedRam;
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("whisperReducedRam", whisperReducedRam);
            editor.apply();
            // restart of encoder session with the new option
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        boolean isSpeechRecognizerInitialized = !registerInitEngineListenerIfRecognizerNotInitialized(new InitEngineListener() {
                            @Override
                            public void onSpeechRecognizerInitialized() {
                                try {
                                    speechRecognizer.initializeEncoderSession();
                                    mainHandler.post(listener::onSuccess);
                                } catch (Exception e) {
                                    e.printStackTrace();
                                    mainHandler.post(() -> {
                                        listener.onFailure(new int[]{ErrorCodes.ERROR}, 0);
                                    });
                                }
                            }

                            @Override
                            public void onSpeechRecognizerError(int[] reasons, long value) {
                                // we ignore the error and return a success, this error will be managed
                                // when the user will open WalkieTalkie or Conversation mode
                                mainHandler.post(listener::onSuccess);
                            }
                        });
                        if(isSpeechRecognizerInitialized){  //we have not registered the engine init listener
                            speechRecognizer.initializeEncoderSession();
                            mainHandler.post(listener::onSuccess);
                        }else {   //we have registered the engine init listener
                            if (!speechRecognizerInitializing) {
                                if(speechRecognizer == null){
                                    // this means that the speech recognizer initialization has not been started
                                    // due to a previous error in the translator init, if we are here it means that this
                                    // problem has been solved (by setTranslationStatus) and we will start the initialization.
                                    // of the speech recognizer
                                    initializeSpeechRecognizer(null);  //the listener will be the engine we registered above
                                }else{
                                    // if the speech recognizer is not initializing and it is != null,
                                    // it means we had an error, so we will return a success, this error will be managed
                                    // when the user will open WalkieTalkie or Conversation mode
                                    mainHandler.post(listener::onSuccess);
                                }
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        mainHandler.post(() -> {
                            listener.onFailure(new int[]{ErrorCodes.ERROR}, 0);
                        });
                    }
                }
            }).start();
        }else{
            listener.onSuccess();
        }
    }

    public int getTranslationMode() {
        return translationMode;
    }

    public boolean isUnhandledAppCrashOnLastRun() {
        return unhandledAppCrashOnLastRun;
    }

    public void resetUnhandledAppCrashOnLastRun() {
        this.unhandledAppCrashOnLastRun = false;
    }

    public void setTranslationStatus(int translationMode, boolean useMozillaForVoiceTranslation, boolean useTatoeba, boolean useTranslationDicts, @NonNull Translator.GeneralListener listener) {
        boolean changed = this.translationMode != translationMode
                || this.useMozillaForVoiceTranslation != useMozillaForVoiceTranslation
                || this.useTatoeba != useTatoeba
                || this.useTranslationDictionaries != useTranslationDicts;
        if(changed || !translatorInitialized) {
            this.translationMode = translationMode;
            this.useMozillaForVoiceTranslation = useMozillaForVoiceTranslation;
            this.useTatoeba = useTatoeba;
            this.useTranslationDictionaries = useTranslationDicts;
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putInt("selectedTranslationModel", translationMode);
            editor.putBoolean("useMozillaForVoiceTranslation", useMozillaForVoiceTranslation);
            editor.putBoolean("useTatoeba", useTatoeba);
            editor.putBoolean("useTranslationDictionaries", useTranslationDicts);
            editor.apply();
            // update of the translator status
            resetTranslationError();
            boolean isTranslatorInitialized = !registerInitEngineListenerIfTranslatorNotInitialized(new InitEngineListener() {
                @Override
                public void onTranslatorInitialized() {
                    setInitEngineListener(null);
                    translator.setTranslationStatus(translationMode, useMozillaForVoiceTranslation, useTatoeba, useTranslationDicts, listener);
                }

                @Override
                public void onTranslatorError(int[] reasons, long value) {
                    setInitEngineListener(null);
                    listener.onFailure(new int[]{ErrorCodes.ERROR_LOADING_MODEL}, 0);
                }
            });
            if(isTranslatorInitialized){  //we have not registered the engine init listener
                translator.setTranslationStatus(translationMode, useMozillaForVoiceTranslation, useTatoeba, useTranslationDicts, listener);
            }else{   //we have registered the engine init listener
                if(!translatorInitializing){
                    if(translator != null){
                        translator.setTranslationStatus(translationMode, useMozillaForVoiceTranslation, useTatoeba, useTranslationDicts, listener);  //the listener we registered above will not be called for this
                        synchronized (initEngineListenerLock) {
                            translatorInitialized = true;
                            translatorInitializing = false;
                        }
                        setInitEngineListener(null);
                    }else{
                        initializeTranslator(null);  //the listener will be the engine we registered above
                    }
                }
            }
        }else{
            listener.onSuccess();
        }
    }

    /**
     * This method will update the languages selected for all rtranslator modes (text, walkieTalkie, conversation),
     * usually it is called after a model change for some modes, because the selected languages could be not compatible anymore with the new model.
     * In that case, this method will select a compatible language for the selected model in that rtranslator mode.
     * This method will also update the lists of languages available to each rtranslator mode based on the new selected models.
     * But it won't update the resources associated with the new languages.
     */
    public void updateLanguages() {
        getLanguages(RTranslatorMode.TEXT_TRANSLATION_MODE, false);  //this will update the recognizer langs, the translator langs and also the mozilla langs (for all the RTranslator modes)
        getFirstTextLanguage(false);
        getSecondTextLanguage(false);
        getFirstLanguage(false);
        getSecondLanguage(false);
        getLanguage(false);
    }

    /**
     * This method does the same thing as updateLanguages() but it also updates the preferences and resources of the new languages.
     * @param listener
     */
    public void updateLanguagesAndResources(Translator.GeneralListener listener){
        getLanguages(RTranslatorMode.TEXT_TRANSLATION_MODE, false);  //this will update the recognizer langs, the translator langs and also the mozilla langs (for all the RTranslator modes)
        setFirstTextLanguage(getFirstTextLanguage(false), true, new Translator.GeneralListener() {
            @Override
            public void onSuccess() {
                setSecondTextLanguage(getSecondTextLanguage(false), true, new Translator.GeneralListener() {
                    @Override
                    public void onSuccess() {
                        setFirstLanguage(getFirstLanguage(false), true, new Translator.GeneralListener() {
                            @Override
                            public void onSuccess() {
                                setSecondLanguage(getSecondLanguage(false), true, new Translator.GeneralListener() {
                                    @Override
                                    public void onSuccess() {
                                        setLanguage(getLanguage(false));
                                        mainHandler.post(() -> listener.onSuccess());
                                    }
                                });
                            }
                        });
                    }
                });
            }
        });
    }

    public String getName() {
        if (name.length() == 0) {
            final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
            name = sharedPreferences.getString("name", "user");
        }
        return name;
    }

    public void setName(String savedName) {
        name = savedName;
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("name", savedName);
        editor.apply();
        if(getBluetoothCommunicator() != null) {
            getBluetoothCommunicator().setName(savedName);  //we update the name also for communicator
        }
    }

    public Peer getMyPeer() {
        return new Peer(null, getName(), false);
    }

    public abstract static class MyPeerListener {
        public abstract void onSuccess(Peer myPeer);

        public void onFailure(int[] reasons, long value) {
        }
    }

    public void getMyID(final MyIDListener responseListener) {
        responseListener.onSuccess(Settings.Secure.getString(this.getContentResolver(), Settings.Secure.ANDROID_ID));
    }

    public abstract static class MyIDListener {
        public abstract void onSuccess(String id);

        public void onFailure(int[] reasons, long value) {
        }
    }

    public RecentPeersDataManager getRecentPeersDataManager() {
        return recentPeersDataManager;
    }

    public abstract static class ResponseListener {
        public void onSuccess() {

        }

        public void onFailure(int[] reasons, long value) {
        }
    }

    public boolean isFirstStart() {
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        return sharedPreferences.getBoolean("firstStart", true);
    }

    public void setFirstStart(boolean firstStart) {
        final SharedPreferences sharedPreferences = this.getSharedPreferences("default", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putBoolean("firstStart", firstStart);
        editor.apply();
    }


    private void createNotificationChannel(){
        String channelID = "service_background_notification";
        String channelName = getResources().getString(R.string.notification_channel_name);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel notificationChannel = new NotificationChannel(channelID, channelName, NotificationManager.IMPORTANCE_LOW);
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            notificationManager.createNotificationChannel(notificationChannel);
        }
    }

    /**
     * Returns the total RAM size of the device in MB
     */
    public int getTotalRamSize(){
        ActivityManager actManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        actManager.getMemoryInfo(memInfo);
        long totalMemory = memInfo.totalMem / 1000000L;
        android.util.Log.i("memory", "Total memory: " + totalMemory);
        return (int) totalMemory;
    }

    /**
     * Returns the available RAM size of the device in MB
     */
    public int getAvailableRamSize(){
        ActivityManager actManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        actManager.getMemoryInfo(memInfo);
        long availableMemory = memInfo.availMem;
        android.util.Log.i("memory", "Available memory in MB: " + availableMemory / 1000000);
        return (int) (availableMemory / 1000000);
    }

    /**
     * Returns (in MB) the absolute maximum native RAM allocatable by forcing the OS
     * to kill all other killable processes.
     */
    public int getMaxAllocatableRAM() {
        ActivityManager activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        if (activityManager == null) return 0;

        ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
        activityManager.getMemoryInfo(memoryInfo);

        // Total physical RAM available to the OS (already excludes GPU-reserved RAM)
        long totalRam = memoryInfo.totalMem;

        // Android doesn't have an API that shows the max amount of RAM available for native allocations before a crash occurs,
        // so the best way (also hinted here https://developer.android.com/games/optimize/memory-allocation#conservative-memory-budgets)
        // is to use a percentage of the total RAM between 50% and 25% as a hard limit of native RAM usage for a single app.
        double maxPercentage = 0.45;

        // The absolute theoretical maximum you can allocate before the OS targets YOU
        long maxAllocatable = (long) (totalRam - (totalRam*maxPercentage)) / 1000000L;

        // Return the result, ensuring we don't return a negative number on heavily constrained devices
        return (int) Math.max(0, maxAllocatable);
    }

    public int getRamThreshold(){
        ActivityManager actManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        actManager.getMemoryInfo(memInfo);
        long threshold = memInfo.threshold;
        return (int) (threshold / 1000000);
    }

    /**
     * Returns the available internal memory space in MB
     */
    public long getAvailableInternalMemorySize() {
        File internalFilesDir = this.getFilesDir();
        if(internalFilesDir != null) {
            long freeMBInternal = new File(internalFilesDir.getAbsoluteFile().toString()).getFreeSpace() / 1000000L;
            return freeMBInternal;
        }
        return -1;
    }

    /**
     * Returns the available external memory space in MB
     */
    public long getAvailableExternalMemorySize() {
        File externalFilesDir = this.getExternalFilesDir(null);
        if(externalFilesDir != null) {
            long freeMBExternal = new File(externalFilesDir.getAbsoluteFile().toString()).getFreeSpace() / 1000000L;
            return freeMBExternal;
        }
        return -1;
    }



    public boolean isNetworkOnWifi() {
        WifiManager wifi_m = (WifiManager) getSystemService(Context.WIFI_SERVICE);
        if (wifi_m.isWifiEnabled()) { // if wifi is on
            WifiInfo wifi_i = wifi_m.getConnectionInfo();
            if (wifi_i.getNetworkId() == -1) {
                return false; // Not connected to any wifi device
            }
            return true; // Connected to some wifi device
        } else {
            return false; // user turned off wifi
        }
    }

    private void loadLanguagesResources(CustomLocale firstLanguage, CustomLocale secondLanguage, RTranslatorMode mode, boolean ignoreError, Translator.GeneralListener listener){
        if(translator != null) {
            // if the translator is initialized we load the language resource.
            // We do that even if the translator is still initializing but it is not null,
            // in this case the concurrency will be managed by the langResourcesLock,
            // and in case of errors this method will just do nothing.
            translator.loadLanguageResources(firstLanguage, secondLanguage, mode, new Translator.GeneralListener() {
                @Override
                public void onSuccess() {
                    if(listener != null) listener.onSuccess();
                }

                @Override
                public void onFailure(int[] reasons, long value) {
                    if(listener != null) {
                        if (ignoreError) {
                            listener.onSuccess();
                        }else{
                            listener.onFailure(reasons, value);
                        }
                    }
                }
            });
        }else{
            listener.onSuccess();  //if the translator is not initialized yet we do not load the language resources
        }
    }

    public static abstract class InitEngineListener{
        public void onTranslatorInitialized(){}
        public void onSpeechRecognizerInitialized(){}
        public void onTTSInitialized(){}
        public void onTranslatorError(int[] reasons, long value){}
        public void onSpeechRecognizerError(int[] reasons, long value){}
        public void onTTSError(int[] reasons, long value){}
    }

    public static class ErrorInfo{
        public int[] reasons;
        public long value;

        public ErrorInfo(int[] reasons, long value) {
            this.reasons = reasons;
            this.value = value;
        }
    }
}

