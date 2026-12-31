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

package nie.translator.rtranslator.voice_translation._walkie_talkie_mode._walkie_talkie;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.Toolbar;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.core.view.accessibility.AccessibilityViewCommand;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;

import nie.translator.rtranslator.Global;
import nie.translator.rtranslator.R;
import nie.translator.rtranslator.settings.SettingsActivity;
import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.ErrorCodes;
import nie.translator.rtranslator.tools.Tools;
import nie.translator.rtranslator.tools.gui.AutoScrollTextView;
import nie.translator.rtranslator.tools.gui.ButtonMic;
import nie.translator.rtranslator.tools.gui.ButtonSound;
import nie.translator.rtranslator.tools.gui.DeactivableButton;
import nie.translator.rtranslator.tools.gui.GuiTools;
import nie.translator.rtranslator.tools.gui.messages.GuiMessage;
import nie.translator.rtranslator.tools.gui.messages.MessagesAdapter;
import nie.translator.rtranslator.tools.services_communication.ServiceCommunicator;
import nie.translator.rtranslator.tools.services_communication.ServiceCommunicatorListener;
import nie.translator.rtranslator.voice_translation.VoiceTranslationActivity;
import nie.translator.rtranslator.voice_translation.VoiceTranslationFragment;
import nie.translator.rtranslator.voice_translation.VoiceTranslationService;
import nie.translator.rtranslator.voice_translation.VoiceTranslationService.EngineStatus;
import nie.translator.rtranslator.voice_translation.neural_networks.translation.Translator;
import nie.translator.rtranslator.voice_translation.neural_networks.voice.Recognizer;


public class WalkieTalkieFragment extends VoiceTranslationFragment {
    public static final int ACCESSIBILITY_ACTIVATE_INPUTS_DELAY = 5000;
    public static final int INITIALIZE = 0;
    public static final long LONG_PRESS_THRESHOLD_MS = 700;
    private boolean isMicAutomatic = true;
    private ConstraintLayout container;
    protected ButtonMic microphone;
    private ButtonMic leftMicrophone;
    private ButtonMic rightMicrophone;
    private AutoScrollTextView leftMicLanguage;
    private AutoScrollTextView rightMicLanguage;
    private ConstraintLayout constraintLayout;
    private AppCompatImageButton exitButton;
    private MaterialButton firstLanguageSelector;
    private MaterialButton secondLanguageSelector;
    private AppCompatImageButton settingsButton;
    private ButtonSound sound;
    private ProgressBar progressBar;
    private long lastPressedLeftMic = -1;
    private long lastPressedRightMic = -1;
    private Handler mHandler = new Handler();
    //connection
    protected WalkieTalkieService.WalkieTalkieServiceCommunicator walkieTalkieServiceCommunicator;
    protected VoiceTranslationService.VoiceTranslationServiceCallback walkieTalkieServiceCallback;

    public WalkieTalkieFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        walkieTalkieServiceCommunicator = new WalkieTalkieService.WalkieTalkieServiceCommunicator(0);
        walkieTalkieServiceCallback = new WalkieTalkieServiceCallback();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_walkie_talkie, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        constraintLayout = view.findViewById(R.id.container);
        container = view.findViewById(R.id.walkie_talkie_main_container);
        firstLanguageSelector = view.findViewById(R.id.first_lang_selector);
        secondLanguageSelector = view.findViewById(R.id.second_lang_selector);
        exitButton = view.findViewById(R.id.exitButton);
        sound = view.findViewById(R.id.soundButton);
        microphone = view.findViewById(R.id.buttonMic);
        microphone.initialize(this, false, view.findViewById(R.id.leftLine), view.findViewById(R.id.centerLine), view.findViewById(R.id.rightLine));
        leftMicrophone = view.findViewById(R.id.buttonMicFirst);
        leftMicrophone.initialize(null, true, view.findViewById(R.id.leftLineL), view.findViewById(R.id.centerLineL), view.findViewById(R.id.rightLineL));
        rightMicrophone = view.findViewById(R.id.buttonMicSecond);
        rightMicrophone.initialize(null, true, view.findViewById(R.id.leftLineR), view.findViewById(R.id.centerLineR), view.findViewById(R.id.rightLineR));
        leftMicLanguage = view.findViewById(R.id.textButton1);
        rightMicLanguage = view.findViewById(R.id.textButton2);
        settingsButton = view.findViewById(R.id.settingsButton);
        progressBar = view.findViewById(R.id.progressBar);
        description.setText(R.string.description_walkie_talkie);
        android.widget.TextView tableToggle = view.findViewById(R.id.title);
        tableToggle.setText(R.string.table_enter);
        tableToggle.setOnClickListener(v -> {
            View panels = view.findViewById(R.id.tablePanels);
            boolean enter = panels.getVisibility() != View.VISIBLE;
            panels.setVisibility(enter ? View.VISIBLE : View.GONE);
            view.findViewById(R.id.include4).setVisibility(enter ? View.INVISIBLE : View.VISIBLE);
            tableToggle.setText(enter ? R.string.table_exit : R.string.table_enter);
            refreshTable();
        });
        deactivateInputs(DeactivableButton.DEACTIVATED_FOR_WAIT_ENGINE);
        //container.setVisibility(View.INVISIBLE);  //we make the UI invisible until the restore of the attributes from the service (to avoid instant changes of the UI).
        Global globalApp = (Global) requireActivity().getApplication();
        //Set TalkBack initial brief
        String accessibilityBrief = getResources().getString(R.string.title_fragment_walkie_talkie) + ", " + getResources().getString(R.string.from) + " "
                + globalApp.getFirstLanguage(true).getDisplayName() + " " + getResources().getString(R.string.to) + " "
                + globalApp.getSecondLanguage(true).getDisplayName();
        view.setAccessibilityPaneTitle(accessibilityBrief);
    }

    private void refreshTable() {
        View root = getView();
        if (root == null || root.findViewById(R.id.tablePanels).getVisibility() != View.VISIBLE) {
            return;
        }
        Global app = (Global) requireActivity().getApplication();
        CustomLocale first = app.getFirstLanguage(true);
        CustomLocale second = app.getSecondLanguage(true);
        if (first == null || second == null) {
            return;
        }
        String near = first.getDisplayName();
        String far = second.getDisplayName();
        if (mAdapter != null && mAdapter.getItemCount() > 0) {
            GuiMessage last = mAdapter.getMessage(mAdapter.getItemCount() - 1);
            if (last != null && !last.isError() && last.getMessage() != null
                    && last.getSourceLanguage() != null && last.getContentLanguage() != null) {
                String original = last.getMessage().getTextToTranslate();
                String translated = last.getMessage().getText();
                if (original == null) original = "";
                if (translated == null) translated = "";
                if (first.equalsLanguage(last.getSourceLanguage()) && second.equalsLanguage(last.getContentLanguage())) {
                    near = original;
                    far = translated;
                } else if (second.equalsLanguage(last.getSourceLanguage()) && first.equalsLanguage(last.getContentLanguage())) {
                    near = translated;
                    far = original;
                }
            }
        }
        android.widget.TextView top = root.findViewById(R.id.tableFar);
        android.widget.TextView bottom = root.findViewById(R.id.tableNear);
        configurePanel(top, second);
        configurePanel(bottom, first);
        top.setText(far);
        bottom.setText(near);
        ((android.widget.ScrollView) top.getParent()).scrollTo(0, 0);
        ((android.widget.ScrollView) bottom.getParent()).scrollTo(0, 0);
    }

    private static void configurePanel(android.widget.TextView panel, CustomLocale language) {
        panel.setTextLocale(language.getLocale());
        boolean rtl = android.text.TextUtils.getLayoutDirectionFromLocale(language.getLocale())
                == View.LAYOUT_DIRECTION_RTL;
        panel.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
    }

    private String getViewName(View view) {
        if (view.getId() == View.NO_ID) {
            return view.getClass().getSimpleName();
        }

        try {
            return getResources()
                    .getResourceEntryName(view.getId());
        } catch (Exception e) {
            return view.getClass().getSimpleName();
        }
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        final View.OnClickListener deactivatedClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //Toast.makeText(activity, getResources().getString(R.string.error_wait_initialization), Toast.LENGTH_SHORT).show();
            }
        };
        final View.OnClickListener micMissingClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.showPermissionDialog(VoiceTranslationActivity.WALKIE_TALKIE_FRAGMENT);
            }
        };
        final View.OnClickListener waitingEngineLoadClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(activity, getResources().getString(R.string.error_wait_initialization), Toast.LENGTH_SHORT).show();
            }
        };
        Toolbar toolbar = activity.findViewById(R.id.toolbarWalkieTalkie);
        activity.setSupportActionBar(toolbar);
        // we give the constraint layout the information on the system measures (status bar etc.), which has the fragmentContainer,
        // because they are not passed to it if started with a Transaction and therefore it overlaps the status bar because it fitsSystemWindows does not work
        WindowInsets windowInsets = activity.getFragmentContainer().getRootWindowInsets();
        if (windowInsets != null) {
            constraintLayout.dispatchApplyWindowInsets(windowInsets.replaceSystemWindowInsets(windowInsets.getSystemWindowInsetLeft(),windowInsets.getSystemWindowInsetTop(),windowInsets.getSystemWindowInsetRight(),0));
        }

        // setting of the selected languages
        setFirstLanguage(global.getFirstLanguage(true));
        setSecondLanguage(global.getSecondLanguage(true));

        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(activity, SettingsActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            }
        });

        sound.setOnClickListenerForDeactivated(deactivatedClickListener);
        sound.setOnClickListenerForTTSError(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(global, R.string.error_tts_toast, Toast.LENGTH_SHORT).show();
            }
        });
        sound.setOnClickListenerForActivated(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (sound.isMute()) {
                    startSound();
                } else {
                    stopSound();
                }
            }
        });

        microphone.setOnClickListenerForActivated(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (microphone.getState() == ButtonMic.STATE_NORMAL) {
                    if(isMicAutomatic) {
                        if (microphone.isMute()) {
                            startMicrophone(true);
                        } else {
                            stopMicrophone(true);
                        }
                    }else{
                        switchMicMode(true);
                    }
                }
            }
        });
        microphone.setOnClickListenerForDeactivatedForMissingMicPermission(micMissingClickListener);
        microphone.setOnClickListenerForDeactivated(deactivatedClickListener);
        microphone.setOnClickListenerForEngineWait(waitingEngineLoadClickListener);
        setAutoMicDescriptionHandlerForAccessibility(microphone);

        leftMicrophone.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch(event.getAction()) {
                    case MotionEvent.ACTION_DOWN:  // PRESSED
                        if (leftMicrophone.getActivationStatus() == DeactivableButton.ACTIVATED && leftMicrophone.getState() == ButtonMic.STATE_NORMAL) {
                            if(isMicAutomatic) {
                                switchMicMode(false);
                            }
                            if(!leftMicrophone.isListening()){
                                walkieTalkieServiceCommunicator.startRecognizingFirstLanguage();
                                //leftMicrophone.onVoiceStarted();
                            }else{
                                //leftMicrophone.onVoiceEnded();
                                walkieTalkieServiceCommunicator.stopRecognizingFirstLanguage();
                            }
                            lastPressedLeftMic = System.currentTimeMillis();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:  // RELEASED
                        if(leftMicrophone.getActivationStatus() == DeactivableButton.ACTIVATED){
                            if(leftMicrophone.getState() == ButtonMic.STATE_NORMAL && lastPressedLeftMic != -1){
                                if(System.currentTimeMillis() - lastPressedLeftMic <= LONG_PRESS_THRESHOLD_MS){  //short click release
                                    //we already started the recording in the ACTION_DOWN, so we do nothing here (the stop will be done in the next click in ACTION_DOWN)
                                }else{   //long click release
                                    if(leftMicrophone.isListening()){
                                        //leftMicrophone.onVoiceEnded();
                                        walkieTalkieServiceCommunicator.stopRecognizingFirstLanguage();
                                    }
                                }
                            }
                        }else{
                            leftMicrophone.performClick();
                        }
                        lastPressedLeftMic = -1;
                        return true;
                }
                return false;
            }
        });
        leftMicrophone.setOnClickListenerForDeactivatedForMissingMicPermission(micMissingClickListener);
        leftMicrophone.setOnClickListenerForDeactivated(deactivatedClickListener);
        leftMicrophone.setOnClickListenerForEngineWait(waitingEngineLoadClickListener);
        setManualMicClickListenerForAccessibility(leftMicrophone, Global.LanguageNumber.FIRST);
        setManualMicDescriptionHandlerForAccessibility(leftMicrophone, Global.LanguageNumber.FIRST);

        rightMicrophone.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch(event.getAction()) {
                    case MotionEvent.ACTION_DOWN:  // PRESSED
                        if (rightMicrophone.getActivationStatus() == DeactivableButton.ACTIVATED && rightMicrophone.getState() == ButtonMic.STATE_NORMAL) {
                            if(isMicAutomatic) {
                                switchMicMode(false);
                            }
                            if(!rightMicrophone.isListening()){
                                //rightMicrophone.onVoiceStarted();
                                walkieTalkieServiceCommunicator.startRecognizingSecondLanguage();
                            }else{
                                walkieTalkieServiceCommunicator.stopRecognizingSecondLanguage();
                            }
                            lastPressedRightMic = System.currentTimeMillis();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:  // RELEASED
                        if(rightMicrophone.getActivationStatus() == DeactivableButton.ACTIVATED){
                            if(rightMicrophone.getState() == ButtonMic.STATE_NORMAL && lastPressedRightMic != -1){
                                if(System.currentTimeMillis() - lastPressedRightMic <= LONG_PRESS_THRESHOLD_MS){  //short click release

                                }else{   //long click release
                                    if(rightMicrophone.isListening()){
                                        walkieTalkieServiceCommunicator.stopRecognizingSecondLanguage();
                                    }
                                }
                            }
                        }else{
                            rightMicrophone.performClick();
                        }
                        lastPressedRightMic = -1;
                        return true;
                }
                return false;
            }
        });
        rightMicrophone.setOnClickListenerForDeactivatedForMissingMicPermission(micMissingClickListener);
        rightMicrophone.setOnClickListenerForDeactivated(deactivatedClickListener);
        rightMicrophone.setOnClickListenerForEngineWait(waitingEngineLoadClickListener);
        setManualMicClickListenerForAccessibility(rightMicrophone, Global.LanguageNumber.SECOND);
        setManualMicDescriptionHandlerForAccessibility(rightMicrophone, Global.LanguageNumber.SECOND);

        exitButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d("button", "exitButton pressed");
                activity.onBackPressed();
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getArguments() != null) {
            if (getArguments().getBoolean("firstStart", false)) {
                getArguments().remove("firstStart");
                mHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        connectToService();
                    }
                }, 300);
            } else {
                connectToService();
            }
        } else {
            connectToService();
        }
    }

    @Override
    protected void connectToService() {
        activity.connectToWalkieTalkieService(walkieTalkieServiceCallback, new ServiceCommunicatorListener() {
            @Override
            public void onServiceCommunicator(ServiceCommunicator serviceCommunicator) {
                walkieTalkieServiceCommunicator = (WalkieTalkieService.WalkieTalkieServiceCommunicator) serviceCommunicator;
                restoreAttributesFromService();
                // listener setting for the two language selectors
                firstLanguageSelector.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLanguageListDialog(Global.LanguageNumber.FIRST);
                    }
                });
                secondLanguageSelector.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLanguageListDialog(Global.LanguageNumber.SECOND);
                    }
                });
                Log.d("restore_attributes", "language selector listeners");
            }

            @Override
            public void onFailure(int[] reasons, long value) {
                WalkieTalkieFragment.super.onFailureConnectingWithService(reasons, value);
            }
        });
    }

    @Override
    public void restoreAttributesFromService() {
        walkieTalkieServiceCommunicator.getAttributes(new VoiceTranslationService.AttributesListener() {
            @Override
            public void onSuccess(ArrayList<GuiMessage> messages, boolean isMicMute, boolean isAudioMute, boolean isTTSError,
                                  VoiceTranslationService.EngineStatus translatorEngineStatus, VoiceTranslationService.EngineStatus speechRecognizerEngineStatus,
                                  final boolean isEditTextOpen, boolean isBluetoothHeadsetConnected, boolean isMicAutomatic, boolean isMicActivated, long speakingUtteranceId, int listeningMic) {
                // initialization with service values
                //container.setVisibility(View.VISIBLE);
                mAdapter = new MessagesAdapter(messages, activity, speakingUtteranceId, new MessagesAdapter.Callback() {
                    @Override
                    public void onFirstItemAdded() {
                        descriptionContainer.setVisibility(View.GONE);
                        mRecyclerView.setVisibility(View.VISIBLE);
                    }

                    @Override
                    public void onTTSButtonClick(final GuiMessage message, final boolean play) {
                        if(play){
                            final String textToSpeak = message.getMessage().getText();
                            final String utteranceId = String.valueOf(message.getMessageID());
                            CustomLocale language = message.getContentLanguage();
                            global.getTTSLanguages(true, false, new Global.GetLocalesListListener() {
                                @Override
                                public void onSuccess(ArrayList<CustomLocale> ttsLanguages) {
                                    if (CustomLocale.containsLanguage(ttsLanguages, language)) { // check if the language can be spoken
                                        walkieTalkieServiceCommunicator.speakText(textToSpeak, language.getCode(), utteranceId);
                                    }else{
                                        Toast.makeText(activity, getString(R.string.error_tts_missing_lang), Toast.LENGTH_LONG).show();
                                    }
                                }

                                @Override
                                public void onFailure(int[] reasons, long value) {
                                    activity.manageTTSError();
                                }
                            });
                        }else{
                            walkieTalkieServiceCommunicator.stopSpeakingText();
                        }
                    }
                });
                mRecyclerView.setAdapter(mAdapter);
                refreshTable();
                Log.d("restore_attributes", "adapter");
                // restore microphone and sound status
                boolean animate = true;
                if(isMicAutomatic) {
                    microphone.setMute(isMicMute, animate);
                    leftMicrophone.setMute(true, animate);
                    rightMicrophone.setMute(true, animate);
                    if(isMicActivated) {
                        if (listeningMic == VoiceTranslationService.AUTO_LANGUAGE) {
                            microphone.onVoiceStarted(animate);
                        } else {
                            microphone.onVoiceEnded(animate);
                        }
                    }else{
                        microphone.onVoiceEnded(animate);
                    }
                    leftMicrophone.onVoiceEnded(animate);
                    rightMicrophone.onVoiceEnded(animate);
                }else{
                    WalkieTalkieFragment.this.isMicAutomatic = false;
                    microphone.setMute(true, animate);
                    leftMicrophone.setMute(false, animate);
                    rightMicrophone.setMute(false, animate);
                    if(isMicActivated) {
                        if (listeningMic == VoiceTranslationService.FIRST_LANGUAGE) {
                            leftMicrophone.onVoiceStarted(animate);
                        } else {
                            leftMicrophone.onVoiceEnded(animate);
                        }
                        if (listeningMic == VoiceTranslationService.SECOND_LANGUAGE) {
                            rightMicrophone.onVoiceStarted(animate);
                        } else {
                            rightMicrophone.onVoiceEnded(animate);
                        }
                    }else{
                        leftMicrophone.onVoiceEnded(animate);
                        rightMicrophone.onVoiceEnded(animate);
                    }
                    microphone.onVoiceEnded(animate);
                }
                Log.d("restore_attributes", "mics");

                sound.setMute(isAudioMute);
                if(isTTSError){
                    activity.manageTTSError();
                    sound.deactivate(DeactivableButton.DEACTIVATED_FOR_TTS_ERROR);
                }
                Log.d("restore_attributes", "sound");

                if(!Tools.hasPermissions(activity, Global.REQUIRED_PERMISSIONS_VOICE)){
                    deactivateInputs(DeactivableButton.DEACTIVATED_FOR_MISSING_MIC_PERMISSION);
                } else {
                    if(translatorEngineStatus == EngineStatus.INITIALIZED && speechRecognizerEngineStatus == EngineStatus.INITIALIZED) {
                        Log.i("restore_attributes", "engine loaded");
                        initializeInputs(isMicActivated);
                    } else if(translatorEngineStatus == EngineStatus.ERROR){
                        manageTranslatorError();
                    } else if(speechRecognizerEngineStatus == EngineStatus.ERROR){
                        manageSpeechRecognizerError();
                    }else{
                        Log.i("restore_attributes", "engine loading");
                        progressBar.setVisibility(View.VISIBLE);
                    }
                }
            }
        });
    }

    public void initializeInputs(boolean isMicActivated){
        if (isMicActivated) {
            if (!microphone.isMute()) {
                if (GuiTools.isTalkBackActive(global)) {
                    // if talkBack is used we delay the inputs and mic activations to have the time to read the initial brief.
                    // Only in this mode, system animation of the mic recording interrupts the initial brief, so this is necessary.
                    // Plus a user wouldn't speak when he/she hears the initia brief, so this shouldn't be a problem.
                    mHandler.postDelayed(() -> activateInputs(true), ACCESSIBILITY_ACTIVATE_INPUTS_DELAY);
                } else {
                    activateInputs(true);
                }
            } else {
                activateInputs(false);
            }
        } else {
            deactivateInputs(DeactivableButton.DEACTIVATED);
        }
        //we hide the loading
        progressBar.setVisibility(View.GONE);
    }


    @Override
    public void startMicrophone(boolean changeAspect) {
        if (changeAspect) {
            microphone.setMute(false);
        }
        walkieTalkieServiceCommunicator.startMic();
    }

    @Override
    public void stopMicrophone(boolean changeAspect) {
        if (changeAspect) {
            microphone.setMute(true);
        }
        walkieTalkieServiceCommunicator.stopMic(changeAspect);
    }

    protected void startSound() {
        sound.setMute(false);
        walkieTalkieServiceCommunicator.startSound();
    }

    protected void stopSound() {
        sound.setMute(true);
        walkieTalkieServiceCommunicator.stopSound();
    }

    @Override
    protected void deactivateInputs(int cause) {
        microphone.deactivate(cause);
        leftMicrophone.deactivate(cause);
        rightMicrophone.deactivate(cause);
        if (cause == DeactivableButton.DEACTIVATED) {
            sound.deactivate(DeactivableButton.DEACTIVATED);
        } else {
            sound.activate(false);  // to activate the button sound which otherwise remains deactivated and when clicked it shows the message "wait for initialization"
        }
    }

    @Override
    protected void activateInputs(boolean start) {
        Log.d("mic", "activatedInputs");
        microphone.activate(start);
        leftMicrophone.activate(false);
        rightMicrophone.activate(false);
        sound.activate(false);
    }

    private void switchMicMode(boolean automatic){
        if(isMicAutomatic != automatic){
            //walkieTalkieServiceCallback.onVoiceEnded();
            isMicAutomatic = automatic;
            if(!isMicAutomatic){  //we switched from automatic to manual
                microphone.setMute(true);
                leftMicrophone.setMute(false);
                rightMicrophone.setMute(false);
                walkieTalkieServiceCommunicator.startManualRecognition();
            }else{  //we switched from manual to automatic
                walkieTalkieServiceCommunicator.stopManualRecognition();
                microphone.setMute(false);
                leftMicrophone.setMute(true);
                rightMicrophone.setMute(true);
            }
        }
    }


    private void showLanguageListDialog(final Global.LanguageNumber languageNumber) {
        String title = "";
        switch (languageNumber) {
            case FIRST: {
                title = global.getResources().getString(R.string.dialog_select_first_language);
                break;
            }
            case SECOND: {
                title = global.getResources().getString(R.string.dialog_select_second_language);
                break;
            }
        }

        final ArrayList<CustomLocale> languages = global.getLanguages(Global.RTranslatorMode.WALKIE_TALKIE_MODE, true);
        CustomLocale selectedLanguage;
        if (languageNumber == Global.LanguageNumber.FIRST) {
            selectedLanguage = global.getFirstLanguage(false);
        } else {  //languageNumber == 2
            selectedLanguage = global.getSecondLanguage(false);
        }

        ArrayList<CustomLocale> highQualityLanguages = new ArrayList<>();
        ArrayList<CustomLocale> highQualityTranslatorLanguages = Translator.getSupportedLanguages(global, false, global.getTranslationMode());
        ArrayList<CustomLocale> highQualityRecognizerLanguages = Recognizer.getSupportedLanguages(global, false);
        for (CustomLocale translatorLanguage : highQualityTranslatorLanguages) {
            if (CustomLocale.containsLanguage(highQualityRecognizerLanguages, translatorLanguage)) {
                highQualityLanguages.add(translatorLanguage);
            }
        }
        GuiTools.showLanguageListDialog(activity, title, languages, highQualityLanguages, selectedLanguage, true,true, new GuiTools.OnLanguageClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id, CustomLocale item) {
                if (item != null && languages.contains(item)) {
                    switch (languageNumber) {
                        case FIRST: {
                            setFirstLanguage(item);
                            break;
                        }
                        case SECOND: {
                            setSecondLanguage(item);
                            break;
                        }
                    }
                }
            }
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        mHandler.removeCallbacksAndMessages(null);
        firstLanguageSelector.setOnClickListener(null);
        secondLanguageSelector.setOnClickListener(null);
        activity.disconnectFromWalkieTalkieService(walkieTalkieServiceCommunicator);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        //updates the background when rotating (we have different backgrounds for portrait and landscape, to manage the action bar background color)
        View root = getView();
        if (root != null) {
            root.setBackground(AppCompatResources.getDrawable(root.getContext(), R.drawable.bg_fragment));
        }
    }

    private void setFirstLanguage(CustomLocale language) {
        // new language setting in the WalkieTalkieService
        walkieTalkieServiceCommunicator.changeFirstLanguage(language);
        // save firstLanguage selected
        global.setFirstLanguage(language, true, null);
        // change language displayed
        firstLanguageSelector.setText(language.getDisplayName());
        leftMicLanguage.setText(language.getDisplayName());
        refreshTable();
    }

    private void setSecondLanguage(CustomLocale language) {
        // new language setting in the WalkieTalkieService
        walkieTalkieServiceCommunicator.changeSecondLanguage(language);
        // save secondLanguage selected
        global.setSecondLanguage(language, true, null);
        // change language displayed
        secondLanguageSelector.setText(language.getDisplayName());
        rightMicLanguage.setText(language.getDisplayName());
        refreshTable();
    }

    private void setManualMicClickListenerForAccessibility(ButtonMic buttonMic, Global.LanguageNumber languageNumber){
        // Accessibility click listener for TalkBack users (overwrites the default touch listener when the user uses TalkBack)
        // That's because onTouchListener doesn't work with Talkback (only onClickListener does).
        ViewCompat.replaceAccessibilityAction(
                buttonMic,
                AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
                null,
                new AccessibilityViewCommand() {
                    @Override
                    public boolean perform(@NonNull View view, @Nullable CommandArguments arguments) {
                        if (buttonMic.getActivationStatus() == DeactivableButton.ACTIVATED && buttonMic.getState() == ButtonMic.STATE_NORMAL) {
                            if(isMicAutomatic) {
                                switchMicMode(false);
                            }
                            if(!buttonMic.isListening()){
                                if(languageNumber == Global.LanguageNumber.FIRST) {
                                    walkieTalkieServiceCommunicator.startRecognizingFirstLanguage();
                                }else{
                                    walkieTalkieServiceCommunicator.startRecognizingSecondLanguage();
                                }
                            }else{
                                if(languageNumber == Global.LanguageNumber.FIRST) {
                                    walkieTalkieServiceCommunicator.stopRecognizingFirstLanguage();
                                }else{
                                    walkieTalkieServiceCommunicator.stopRecognizingSecondLanguage();
                                }
                            }
                        }
                        return true;
                    }
                }
        );
    }

    private void setManualMicDescriptionHandlerForAccessibility(ButtonMic buttonMic, Global.LanguageNumber languageNumber){
        // Intercepts TalkBack interaction with leftMicLanguage and changes the description based on the current selected language and mic status.
        ViewCompat.setAccessibilityDelegate(buttonMic, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(@NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                // Grab the current language name
                String language;
                if(languageNumber == Global.LanguageNumber.FIRST){
                    language = global.getFirstLanguage(true).getDisplayName();
                }else{
                    language = global.getSecondLanguage(true).getDisplayName();
                }

                // Grab whatever text is currently inside the EditText
                CharSequence description;
                if(buttonMic.isMute() || !buttonMic.isListening()){
                    description = getResources().getString(R.string.description_start_manual_recognition, language);
                }else{  //buttonMic is listening  (so also not mute)
                    description = getResources().getString(R.string.description_stop_manual_recognition, language);
                }

                // Tell TalkBack to read this specific description
                info.setText(description);
            }
        });
    }

    private void setAutoMicDescriptionHandlerForAccessibility(ButtonMic buttonMic){
        // Intercepts TalkBack interaction with the passed buttonMic and changes the description based on the current selected language and mic status.
        ViewCompat.setAccessibilityDelegate(buttonMic, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(@NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                // Grab whatever text is currently inside the EditText
                CharSequence description;
                if(buttonMic.isMute()){
                    description = getResources().getString(R.string.description_start_automatic_recognition);
                }else{
                    description = getResources().getString(R.string.description_stop_automatic_recognition);
                }

                // Tell TalkBack to read this specific description
                info.setText(description);
            }
        });
    }

    private void manageSpeechRecognizerError() {
        activity.manageSpeechRecognizerError();
    }

    private void manageTranslatorError(){
        activity.manageTranslatorError();
    }



    public class WalkieTalkieServiceCallback extends VoiceTranslationService.VoiceTranslationServiceCallback {
        @Override
        public void onEngineLoaded() {
            Log.d("engine", "onEngineLoaded");
            initializeInputs(true);
        }

        @Override
        public void onTTSStarted(String utteranceId) {
            super.onTTSStarted(utteranceId);
            if(utteranceId != null) {
                long id = Long.parseLong(utteranceId);
                mAdapter.setPlayingMessageID(id);
            }
        }

        @Override
        public void onTTSDone(String utteranceId) {
            super.onTTSDone(utteranceId);
            if (utteranceId != null) {
                mAdapter.setPlayingMessageID(-1);
            }
        }

        @Override
        public void onVoiceStarted(int mode) {
            super.onVoiceStarted(mode);
            if(mode == VoiceTranslationService.AUTO_LANGUAGE && !microphone.isMute()) {
                microphone.onVoiceStarted(true);
                Log.e("onVoiceStart", "onVoiceStart center");
            }else if(mode == VoiceTranslationService.FIRST_LANGUAGE && !leftMicrophone.isMute()) {
                leftMicrophone.onVoiceStarted(true);
                Log.e("onVoiceStart", "onVoiceStart left");
            }else if(mode == VoiceTranslationService.SECOND_LANGUAGE && !rightMicrophone.isMute()) {
                rightMicrophone.onVoiceStarted(true);
                Log.e("onVoiceStart", "onVoiceStart right");
            }
        }

        @Override
        public void onVoiceEnded() {
            super.onVoiceEnded();
            microphone.onVoiceEnded(true);
            leftMicrophone.onVoiceEnded(true);
            rightMicrophone.onVoiceEnded(true);
        }

        @Override
        public void onVolumeLevel(float volumeLevel) {
            super.onVolumeLevel(volumeLevel);
            if(microphone.isListening()) {
                microphone.updateVolumeLevel(volumeLevel);
            }else if(leftMicrophone.isListening()){
                leftMicrophone.updateVolumeLevel(volumeLevel);
            }else if(rightMicrophone.isListening()){
                rightMicrophone.updateVolumeLevel(volumeLevel);
            }
        }

        @Override
        public void onMicActivated() {
            super.onMicActivated();
            Log.d("mic", "onMicActivated");
            if(!microphone.isActivated()) {
                microphone.activate(false);
            }
            if(!leftMicrophone.isActivated()) {
                leftMicrophone.activate(false);
            }
            if(!rightMicrophone.isActivated()) {
                rightMicrophone.activate(false);
            }
        }

        @Override
        public void onMicDeactivated() {
            super.onMicDeactivated();
            if (microphone.getState() == ButtonMic.STATE_NORMAL && microphone.isActivated()) {
                microphone.deactivate(DeactivableButton.DEACTIVATED);
            }
            if (leftMicrophone.getState() == ButtonMic.STATE_NORMAL && leftMicrophone.isActivated()) {
                leftMicrophone.deactivate(DeactivableButton.DEACTIVATED);
            }
            if (rightMicrophone.getState() == ButtonMic.STATE_NORMAL && rightMicrophone.isActivated()) {
                rightMicrophone.deactivate(DeactivableButton.DEACTIVATED);
            }
        }

        @Override
        public void onMessage(GuiMessage message) {
            super.onMessage(message);
            if (message != null) {
                int messageIndex = mAdapter.getMessageIndex(message.getMessageID());
                if(messageIndex != -1) {
                    if((!mRecyclerView.isAnimating() && !mRecyclerView.getLayoutManager().isSmoothScrolling()) || message.isFinal()) {
                        if(message.isFinal()){
                            if(mRecyclerView.getItemAnimator() != null) {
                                mRecyclerView.getItemAnimator().endAnimations();
                            }
                        }
                        mAdapter.setMessage(messageIndex, message);
                    }
                }else{
                    if(mRecyclerView.getItemAnimator() != null) {
                        mRecyclerView.getItemAnimator().endAnimations();
                    }
                    mAdapter.addMessage(message);
                }
                refreshTable();
            }
        }

        @Override
        public void onError(int[] reasons, long value) {
            for (int aReason : reasons) {
                switch (aReason) {
                    case ErrorCodes.SAFETY_NET_EXCEPTION:
                    case ErrorCodes.MISSED_CONNECTION:
                        activity.showInternetLackDialog(R.string.error_internet_lack_services, null);
                        break;
                    case ErrorCodes.MISSING_GOOGLE_TTS:
                    case ErrorCodes.GOOGLE_TTS_ERROR:
                        activity.manageTTSError();
                        sound.deactivate(DeactivableButton.DEACTIVATED_FOR_TTS_ERROR);
                        break;
                    case ErrorCodes.ERROR_LOADING_TRANSLATOR:
                        manageTranslatorError();
                        break;
                    case ErrorCodes.ERROR_LOADING_SPEECH_RECOGNIZER:
                        manageSpeechRecognizerError();
                        break;
                    case ErrorCodes.ERROR_EXECUTING_MODEL:
                        Toast.makeText(activity, getString(R.string.error_translating), Toast.LENGTH_SHORT).show();
                        break;
                    /*case ErrorCodes.MISSING_MIC_PERMISSION: {
                        if(getContext() != null) {
                            requestPermissions(VoiceTranslationService.REQUIRED_PERMISSIONS, VoiceTranslationService.REQUEST_CODE_REQUIRED_PERMISSIONS);
                        }
                        break;
                    }*/
                    default: {
                        activity.onError(aReason, value);
                        break;
                    }
                }
            }
        }
    }
}