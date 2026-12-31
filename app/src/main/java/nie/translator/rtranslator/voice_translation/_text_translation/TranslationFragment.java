package nie.translator.rtranslator.voice_translation._text_translation;

import static android.content.Context.CLIPBOARD_SERVICE;

import android.animation.Animator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.LocaleSpan;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.Toolbar;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Locale;

import nie.translator.rtranslator.Global;
import nie.translator.rtranslator.R;
import nie.translator.rtranslator.bluetooth.Message;
import nie.translator.rtranslator.settings.SettingsActivity;
import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.TTS;
import nie.translator.rtranslator.tools.Tools;
import nie.translator.rtranslator.tools.gui.GuiTools;
import nie.translator.rtranslator.tools.gui.animations.CustomAnimator;
import nie.translator.rtranslator.tools.gui.messages.GuiMessage;
import nie.translator.rtranslator.voice_translation.FullScreenTextActivity;
import nie.translator.rtranslator.voice_translation.VoiceTranslationActivity;
import nie.translator.rtranslator.voice_translation.neural_networks.translation.Translator;

public class TranslationFragment extends Fragment {
    public static final int DEFAULT_BEAM_SIZE = 1;
    public static final int MAX_BEAM_SIZE = 6;
    private VoiceTranslationActivity activity;
    private Global global;
    private Translator.TranslateListener translateListener;
    private TextWatcher inputTextListener;
    private TextWatcher outputTextListener;
    private TTS tts;
    private UtteranceProgressListener ttsListener;

    //TranslatorFragment's GUI
    private MaterialButton translateButton;
    private FloatingActionButton walkieTalkieButton;
    private FloatingActionButton conversationButton;
    private FloatingActionButton walkieTalkieButtonSmall;
    private FloatingActionButton conversationButtonSmall;
    private TextView walkieTalkieButtonText;
    private TextView conversationButtonText;
    private EditText inputText;
    private EditText outputText;
    private android.app.AlertDialog checkDialog;
    private View checkButton;

    private void offerCheck(String original, String result, CustomLocale source, CustomLocale target) {
        if (source == null || target == null || source.equalsLanguage(target)
                || result == null || result.trim().isEmpty()) {
            checkButton.setVisibility(View.GONE);
            return;
        }
        checkButton.setVisibility(View.VISIBLE);
        checkButton.setOnClickListener(v -> {
            Translator engine = global.getTranslator();
            if (engine == null || engine.isTranslating() || checkDialog != null) {
                return;
            }
            android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(requireContext())
                    .setTitle(R.string.check_translation)
                    .setMessage(R.string.check_pending)
                    .setPositiveButton(android.R.string.ok, null).create();
            checkDialog = dialog;
            dialog.setOnDismissListener(d -> {
                if (checkDialog == dialog) checkDialog = null;
            });
            dialog.show();
            engine.translateQueued(result, target, source, global.getBeamSize(),
                    Global.RTranslatorMode.TEXT_TRANSLATION_MODE, new Translator.TranslateListener() {
                @Override
                public void onTranslatedText(String input, String text, String[] synonyms, long id,
                                             boolean isFinal, ResultType type, CustomLocale from, CustomLocale to) {
                    if (isFinal && checkDialog == dialog && isAdded()) {
                        dialog.setMessage(getString(R.string.check_result, original, text));
                    }
                }

                @Override
                public void onFailure(int[] reasons, long value) {
                    v.post(() -> {
                        if (checkDialog == dialog && isAdded()) {
                            dialog.setMessage(getString(R.string.error_translating));
                        }
                    });
                }
            });
        });
    }
    private MaterialButton firstLanguageSelector;
    private MaterialButton secondLanguageSelector;
    private AppCompatImageButton invertLanguagesButton;
    private View lineSeparator;
    private ConstraintLayout toolbarContainer;
    private TextView title;
    private AppCompatImageButton settingsButton;
    private AppCompatImageButton settingsButtonReduced;
    private AppCompatImageButton backButton;
    private FloatingActionButton copyInputButton;
    private FloatingActionButton copyOutputButton;
    private FloatingActionButton fullScreenOutputButton;
    private FloatingActionButton cancelTextButton;
    private FloatingActionButton ttsInputButton;
    private FloatingActionButton ttsOutputButton;
    private LinearLayout mainContainer;
    private ConstraintLayout inputContainer;
    private ConstraintLayout outputContainer;
    private TextView resultTypeText;
    private TextView synonymsText;
    private ProgressBar progressBar;
    private CustomAnimator animator = new CustomAnimator();
    private Animator colorAnimator = null;
    private int activatedColor = R.attr.colorPrimary;
    private int deactivatedColor = R.attr.colorDeactivated;
    private boolean isKeyboardShowing = false;
    private boolean isScreenReduced = false;
    private boolean isInputEmpty = true;
    private boolean isOutputEmpty = true;
    private boolean isOutputTypeVisible = false;
    private boolean isSynonymsTextVisible = false;
    private boolean isRestoringOutputText = false;
    ViewTreeObserver.OnGlobalLayoutListener layoutListener;
    private static final int REDUCED_GUI_THRESHOLD_DP = 550;
    private static final int synonymsTopMargin = 4;

    //animations
    private int textActionButtonHeight;
    private int textActionButtonBottomMargin;
    private int actionButtonHeight;
    private int translateButtonHeight;
    private int actionButtonTopMargin;
    private int actionButtonBottomMargin;
    @Nullable
    private Animator animationKeyboardButton;
    @Nullable
    private Animator animationKeyboardTop;
    @Nullable
    private Animator animationInput;
    @Nullable
    private Animator animationOutput;
    @Nullable
    private Animator animationResultType;
    @Nullable
    private Animator animationSynonyms;


    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_translation, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        firstLanguageSelector = view.findViewById(R.id.first_lang_selector);
        secondLanguageSelector = view.findViewById(R.id.second_lang_selector);
        invertLanguagesButton = view.findViewById(R.id.invertLanguages);
        translateButton = view.findViewById(R.id.buttonTranslate);
        translateButton.setActivated(false);  //the translation button always starts deactivated, and it will be activated when we will connect to the translator or when it will be initialized (if it is the first start)
        walkieTalkieButton = view.findViewById(R.id.buttonMicFirst);
        conversationButton = view.findViewById(R.id.buttonMicSecond);
        walkieTalkieButtonSmall = view.findViewById(R.id.buttonWalkieTalkieSmall);
        conversationButtonSmall = view.findViewById(R.id.buttonConversationSmall);
        walkieTalkieButtonText = view.findViewById(R.id.textButton1);
        conversationButtonText = view.findViewById(R.id.textButton2);
        inputText = view.findViewById(R.id.multiAutoCompleteTextView);
        outputText = view.findViewById(R.id.multiAutoCompleteTextView2);
        checkButton = view.findViewById(R.id.checkTranslation);
        lineSeparator = view.findViewById(R.id.lineSeparator);
        toolbarContainer = view.findViewById(R.id.toolbarTranslatorContainer);
        title = view.findViewById(R.id.title2);
        settingsButton = view.findViewById(R.id.settingsButton);
        settingsButtonReduced = view.findViewById(R.id.settingsButton2);
        backButton = view.findViewById(R.id.backButton);
        copyInputButton = view.findViewById(R.id.copyButtonInput);
        copyOutputButton = view.findViewById(R.id.copyButtonOutput);
        fullScreenOutputButton = view.findViewById(R.id.fullscreenButtonOutput);
        cancelTextButton = view.findViewById(R.id.cancelButtonInput);
        ttsInputButton = view.findViewById(R.id.tts_button);
        ttsOutputButton = view.findViewById(R.id.ttsButtonOutput);
        mainContainer = view.findViewById(R.id.mainContainer);
        inputContainer = view.findViewById(R.id.inputContainer);
        outputContainer = view.findViewById(R.id.outputContainer);
        resultTypeText = view.findViewById(R.id.resultTypeText);
        synonymsText = view.findViewById(R.id.synonymsText);
        progressBar = view.findViewById(R.id.progressBar);
        //we set the initial tag for the tts buttons
        ttsInputButton.setTag(R.drawable.sound_icon);
        ttsOutputButton.setTag(R.drawable.sound_icon);
    }

    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        activity = (VoiceTranslationActivity) requireActivity();
        global = (Global) activity.getApplication();
        Toolbar toolbar = activity.findViewById(R.id.toolbarTranslator);
        activity.setSupportActionBar(toolbar);
        //inputText.setImeOptions(EditorInfo.IME_ACTION_GO);
        //inputText.setRawInputType(InputType.TYPE_CLASS_TEXT);

        // setting of the selected languages
        setDisplayedFirstLanguage(global.getFirstTextLanguage(true));
        setDisplayedSecondLanguage(global.getSecondTextLanguage(true));

        View.OnClickListener walkieTalkieButtonListener = new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if(!Global.ONLY_TEXT_TRANSLATION_MODE) {
                    activity.setFragment(VoiceTranslationActivity.WALKIE_TALKIE_FRAGMENT, true);
                }else{
                    Toast.makeText(global, getString(R.string.error_text_mode), Toast.LENGTH_SHORT).show();
                }
            }
        };
        View.OnClickListener conversationButtonListener = new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if(!Global.ONLY_TEXT_TRANSLATION_MODE) {
                    activity.setFragment(VoiceTranslationActivity.PAIRING_FRAGMENT, true);
                }else{
                    Toast.makeText(global, getString(R.string.error_text_mode), Toast.LENGTH_SHORT).show();
                }
            }
        };
        walkieTalkieButton.setOnClickListener(walkieTalkieButtonListener);
        conversationButton.setOnClickListener(conversationButtonListener);
        walkieTalkieButtonSmall.setOnClickListener(walkieTalkieButtonListener);
        conversationButtonSmall.setOnClickListener(conversationButtonListener);
        translateListener = new Translator.TranslateListener() {
            @Override
            public void onTranslatedText(String textToTranslate, String translatedText, String[] synonyms, long resultID, boolean isFinal, ResultType resultType, CustomLocale inputLanguage, CustomLocale outputLanguage) {
                checkButton.setVisibility(View.GONE);
                outputText.setText(translatedText);
                if (isFinal) offerCheck(textToTranslate, translatedText, inputLanguage, outputLanguage);
                if(isFinal){
                    //eventually we show result type text
                    if(resultType != ResultType.NORMAL){
                        isOutputTypeVisible = true;
                        if(animationResultType != null) {
                            animationResultType.cancel();
                        }
                        if(resultType == ResultType.DICTIONARY){
                            resultTypeText.setText(getString(R.string.dictionary));
                        }else if(resultType == ResultType.TATOEBA){
                            resultTypeText.setText("Tatoeba");  //this will not be a resource because the name is the same for all languages
                        }
                        animationResultType = animator.animateViewAppearance(activity, resultTypeText, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationResultType = null;
                            }
                        });
                    }
                    //eventually we show the synonyms of the translated word
                    if(synonyms != null && synonyms.length > 0){
                        isSynonymsTextVisible = true;
                        if(animationSynonyms != null) {
                            animationSynonyms.cancel();
                        }
                        StringBuilder t = new StringBuilder(synonyms[0]);
                        for(int i=1; i<synonyms.length; i++){
                            t.append(", ").append(synonyms[i]);
                        }
                        synonymsText.setText(t.toString());
                        animationSynonyms = animator.animateSynonymsTextEnlargement(activity, synonymsText, synonymsTopMargin, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationSynonyms = null;
                            }
                        });
                    }
                    activateTranslationButton();
                }
            }

            @Override
            public void onFailure(int[] reasons, long value) {
                Toast.makeText(activity, getString(R.string.error_translating), Toast.LENGTH_SHORT).show();
                activateTranslationButton();
            }
        };
        translateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if(translateButton.isActivated()) {
                    String text = inputText.getText().toString();

                    /*if (text.isEmpty()) {   //test code  todo: remove before release
                        text = "Also unlike 2014, there aren’t nearly as many loopholes. You can’t just buy a 150-watt incandescent or a three-way bulb — the ban covers any normal bulb that generates less than 45 lumens per watt, which pretty much rules out both incandescent and halogen tech in their entirety.";
                        inputText.setText(text);
                    }*/

                    if (!text.isEmpty()) {
                        CustomLocale firstLanguage = global.getFirstTextLanguage(true);
                        CustomLocale secondLanguage = global.getSecondTextLanguage(true);
                        //we deactivate translate button
                        deactivateTranslationButton();
                        //we start the translation
                        if (global.getTranslator() != null) {
                            global.getTranslator().translate(text, firstLanguage, secondLanguage, global.getBeamSize(), true, Global.RTranslatorMode.TEXT_TRANSLATION_MODE);
                        }
                    }
                } else if(global.isTranslatorInitializing()) {
                    Toast.makeText(activity, getResources().getString(R.string.error_wait_initialization), Toast.LENGTH_SHORT).show();
                }
            }
        });
        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(activity, SettingsActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            }
        });
        settingsButtonReduced.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(activity, SettingsActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            }
        });
        backButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if(!isKeyboardShowing) {
                    activity.onBackPressed();
                }else {
                    View view = activity.getCurrentFocus();
                    if (view != null) {
                        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                        imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
                    }
                }
            }
        });
        copyInputButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = inputText.getText().toString();
                if(!text.isEmpty()){
                    ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(CLIPBOARD_SERVICE);
                    ClipData clip = ClipData.newPlainText("text", text);
                    clipboard.setPrimaryClip(clip);
                }
            }
        });
        copyOutputButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = outputText.getText().toString();
                if(!text.isEmpty()){
                    ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(CLIPBOARD_SERVICE);
                    ClipData clip = ClipData.newPlainText("text", text);
                    clipboard.setPrimaryClip(clip);
                }
            }
        });
        cancelTextButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (global.getTranslator() != null) {
                    global.getTranslator().stopTranslate();
                    global.getTranslator().resetLastOutput();
                }
                inputText.setText("");
                outputText.setText("");
                activateTranslationButton();
            }
        });
        fullScreenOutputButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startFullScreenTextActivity(outputText.getText().toString(), global.getSecondTextLanguage(true));
            }
        });
        // accessibility initialization
        setTextLanguageInfoForAccessibility(inputText, Global.LanguageNumber.FIRST);
        setTextLanguageInfoForAccessibility(outputText, Global.LanguageNumber.SECOND);
        setTextLanguageInfoForAccessibility(synonymsText, Global.LanguageNumber.SECOND);
    }

    public void onStart() {
        super.onStart();

        //we hide the keyboard
        if(getView() != null) {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(getView().getWindowToken(), 0);
        }

        inputTextListener = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if(global.getTranslator() != null){
                    CustomLocale language = global.getFirstTextLanguage(true);
                    global.getTranslator().setLastInputText(new GuiMessage(new Message(global, s.toString()), language, language, true, true));
                }
                if(isInputEmpty != s.toString().isEmpty()){  //the input editText transitioned from empty to not empty or vice versa
                    isInputEmpty = s.toString().isEmpty();
                    if(animationInput != null) {
                        animationInput.cancel();
                    }
                    if(!s.toString().isEmpty()) {
                        animationInput = animator.animateInputAppearance(activity, ttsInputButton, copyInputButton, cancelTextButton, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationInput = null;
                            }
                        });
                    }else{
                        animationInput = animator.animateInputDisappearance(activity, ttsInputButton, copyInputButton, cancelTextButton, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationInput = null;
                            }
                        });
                    }
                }
            }
        };
        inputText.addTextChangedListener(inputTextListener);
        inputText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //we start the compress animations
                /*if (!isKeyboardShowing) {
                    isKeyboardShowing = true;
                    onKeyboardVisibilityChanged(true);
                }*/
            }
        });

        outputTextListener = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {
                checkButton.setVisibility(View.GONE);
                if(!isRestoringOutputText) {
                    //we eventually make the result type disappear
                    if (isOutputTypeVisible) {
                        isOutputTypeVisible = false;
                        if (animationResultType != null) {
                            animationResultType.cancel();
                        }
                        animationResultType = animator.animateViewDisappearance(activity, resultTypeText, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationResultType = null;
                            }
                        });
                    }
                    //we eventually make the synonyms of the result disappear
                    if (isSynonymsTextVisible) {
                        isSynonymsTextVisible = false;
                        if (animationSynonyms != null) {
                            animationSynonyms.cancel();
                        }
                        animationSynonyms = animator.animateSynonymsTextReduction(activity, synonymsText, synonymsTopMargin, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationSynonyms = null;
                            }
                        });
                    }
                }
                //if the output text is empty we make it disappear, if it is not we eventually make it appear
                if(isOutputEmpty != s.toString().isEmpty()){  //the output editText transitioned from empty to not empty or vice versa
                    isOutputEmpty = s.toString().isEmpty();
                    if(animationOutput != null) {
                        animationOutput.cancel();
                    }
                    if(!s.toString().isEmpty()) {
                        animationOutput = animator.animateOutputAppearance(activity, outputContainer, lineSeparator, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationOutput = null;
                            }
                        });
                    }else{
                        animationOutput = animator.animateOutputDisappearance(activity, outputContainer, lineSeparator, new CustomAnimator.Listener() {
                            @Override
                            public void onAnimationEnd() {
                                super.onAnimationEnd();
                                animationOutput = null;
                            }
                        });
                    }
                }
                isRestoringOutputText = false;
            }
        };
        outputText.addTextChangedListener(outputTextListener);

        mainContainer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (outputContainer.getVisibility() != View.VISIBLE) {
                    focusAndShowKeyboard(inputText);
                }
            }
        });

        inputContainer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                focusAndShowKeyboard(inputText);
            }
        });

        boolean isTranslatorInitialized = !global.registerInitEngineListenerIfTranslatorNotInitialized(new Global.InitEngineListener() {
            @Override
            public void onTranslatorInitialized() {
                //we set the input text to the translator (in case the user has typed during the loading)
                CustomLocale language = global.getFirstTextLanguage(true);
                global.getTranslator().setLastInputText(new GuiMessage(new Message(global, inputText.getText().toString()), language, language, true, true));
                //we attach the translateListener
                global.getTranslator().addCallback(translateListener);
                //we activate the translation button
                activateTranslationButton();
                //we hide the loading
                progressBar.setVisibility(View.GONE);
            }

            @Override
            public void onTTSInitialized() {

            }

            @Override
            public void onTranslatorError(int[] reasons, long value) {
                manageTranslatorError();
            }

            @Override
            public void onTTSError(int[] reasons, long value) {
                manageTTSError();
            }
        });

        if(isTranslatorInitialized) {
            //we restore the last input and output text
            GuiMessage lastInputText = global.getTranslator().getLastInputText();
            GuiMessage lastOutputText = global.getTranslator().getLastOutputText();
            if (lastInputText != null) {
                inputText.setText(lastInputText.getMessage().getText());
            }
            if (lastOutputText != null) {
                isRestoringOutputText = true;
                outputText.setText(lastOutputText.getMessage().getText());
                checkButton.setVisibility(View.GONE);
            }
            //we attach the translate listener
            global.getTranslator().addCallback(translateListener);
            //we restore the translation button state based on the translation status
            if (global.getTranslator().isTranslating()) {
                deactivateTranslationButton();
            } else {
                activateTranslationButton();
            }
            //we hide the loading (in case the user has exit the app when the loading was visible and re entered after the engine has loaded)
            progressBar.setVisibility(View.GONE);
        }else{
            progressBar.setVisibility(View.VISIBLE);
            if(global.getTranslatorError() != null){
                manageTranslatorError();
            }
        }

        //we attach the click listener for the language selectors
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
        invertLanguagesButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                animator.animateSwitchLanguages(activity, firstLanguageSelector, secondLanguageSelector, invertLanguagesButton, new CustomAnimator.Listener() {
                    @Override
                    public void onAnimationEnd() {
                        super.onAnimationEnd();
                        switchLanguages();
                    }
                });
            }
        });
        //we set some buttons to not clickable (it is done here as well as in the xml because Android sets clickable to true when we set an onClickListener)
        backButton.setClickable(false);
        settingsButtonReduced.setClickable(false);
        walkieTalkieButtonSmall.setClickable(false);
        conversationButtonSmall.setClickable(false);
        //we set the listener for the keyboard opening or changes in virtual screen size (rotation or window resize)
        layoutListener = new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if(translateButtonHeight == 0){
                    //we set the animations parameters
                    textActionButtonHeight = walkieTalkieButtonText.getHeight();
                    textActionButtonBottomMargin = ((ConstraintLayout.LayoutParams) walkieTalkieButtonText.getLayoutParams()).bottomMargin;
                    actionButtonHeight = walkieTalkieButton.getHeight();
                    translateButtonHeight = translateButton.getHeight();
                    ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) walkieTalkieButton.getLayoutParams();
                    actionButtonTopMargin = layoutParams.topMargin;
                    actionButtonBottomMargin = layoutParams.bottomMargin;
                }

                if(getView() != null && translateButtonHeight > 0) {  //we start detecting keyboard only when the view is rendered (we use the translateButtonHeight to detect that)
                    int screenHeight = getView().getRootView().getHeight();
                    int screenHeightDp = (int) Tools.convertPixelsToDp(activity, screenHeight);

                    if(screenHeightDp < REDUCED_GUI_THRESHOLD_DP){
                        //screen is reduced
                        if(!isScreenReduced){
                            isScreenReduced = true;

                            onScreenSizeChanged(true);
                        }
                    }else{
                        //screen is not reduced
                        if(isScreenReduced){
                            isScreenReduced = false;
                            onScreenSizeChanged(false);
                        }
                    }
                    // r.bottom is the bottom position of the window of the fragment (number of pixels from the top of the screen).
                    // keyboardHeight is the difference between screenHeight (pixels from top to bottom of the screen) and r.button (pixels from the top of the screen and the bottom of the window of the Fragment).
                    Rect r = new Rect();
                    getView().getWindowVisibleDisplayFrame(r);
                    int keyboardHeight = screenHeight - r.bottom;

                    Log.d("keyboard", "keypadHeight = " + keyboardHeight);

                    if (keyboardHeight > screenHeight * 0.15) { // 0.15 ratio is perhaps enough to determine keyboard height.
                        // keyboard is opened
                        if (!isKeyboardShowing) {
                            isKeyboardShowing = true;
                            onKeyboardVisibilityChanged(true);
                        }
                    } else {
                        // keyboard is closed
                        if (isKeyboardShowing) {
                            isKeyboardShowing = false;
                            onKeyboardVisibilityChanged(false);
                        }
                    }
                }
            }
        };
        if(getView() != null) {
            getView().getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        }

        // tts initialization
        ttsListener = new UtteranceProgressListener() {
            @Override
            public void onStart(String s) {
            }

            @Override
            public void onDone(String s) {
                if(((int) ttsInputButton.getTag()) == R.drawable.stop_icon){
                    ttsInputButton.setImageResource(R.drawable.sound_icon);
                    ttsInputButton.setTag(R.drawable.sound_icon);
                }
                if(((int) ttsOutputButton.getTag()) == R.drawable.stop_icon){
                    ttsOutputButton.setImageResource(R.drawable.sound_icon);
                    ttsOutputButton.setTag(R.drawable.sound_icon);
                }
            }

            @Override
            public void onError(String s) {
            }
        };
        initializeTTS();

        ttsInputButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if(((int) ttsInputButton.getTag()) == R.drawable.stop_icon){
                    tts.stop();
                    ttsListener.onDone("");  //we call this to make eventual visual updates to the tts buttons (stop() doesn't call onDone automatically)
                }else {
                    CustomLocale firstLanguage = global.getFirstTextLanguage(true);
                    global.getTTSLanguages(true, false, new Global.GetLocalesListListener() {
                        @Override
                        public void onSuccess(ArrayList<CustomLocale> ttsLanguages) {
                            if (CustomLocale.containsLanguage(ttsLanguages, firstLanguage)) { // check if the language can be spoken
                                tts.stop();
                                ttsListener.onDone("");  //we call this to make eventual visual updates to the tts buttons (stop() doesn't call onDone automatically)
                                speak(inputText.getText().toString(), firstLanguage);
                                ttsInputButton.setImageResource(R.drawable.stop_icon);
                                ttsInputButton.setTag(R.drawable.stop_icon);
                            }else{
                                Toast.makeText(activity, getString(R.string.error_tts_missing_lang), Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onFailure(int[] reasons, long value) {
                            manageTTSError();
                        }
                    });
                }
            }
        });

        ttsOutputButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if(((int) ttsOutputButton.getTag()) == R.drawable.stop_icon){
                    tts.stop();
                    ttsListener.onDone("");  //we call this to make eventual visual updates to the tts buttons (stop() doesn't call onDone automatically)
                }else {
                    CustomLocale secondLanguage = global.getSecondTextLanguage(true);
                    global.getTTSLanguages(true, false, new Global.GetLocalesListListener() {
                        @Override
                        public void onSuccess(ArrayList<CustomLocale> ttsLanguages) {
                            if (CustomLocale.containsLanguage(ttsLanguages, secondLanguage)) { // check if the language can be speak
                                tts.stop();
                                ttsListener.onDone("");  //we call this to make eventual visual updates to the tts buttons (stop() doesn't call onDone automatically)
                                speak(outputText.getText().toString(), secondLanguage);
                                ttsOutputButton.setImageResource(R.drawable.stop_icon);
                                ttsOutputButton.setTag(R.drawable.stop_icon);
                            }else{
                                Toast.makeText(activity, getString(R.string.error_tts_missing_lang), Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onFailure(int[] reasons, long value) {
                            manageTTSError();
                        }
                    });
                }
            }
        });
    }

    private void onKeyboardVisibilityChanged(boolean opened) {
        if(!isScreenReduced) {
            changeGuiCompression(opened, true);
        }
    }

    private void onScreenSizeChanged(boolean reduced){
        if(!reduced && isKeyboardShowing){
            changeGuiCompression(true, true);
        } else {
            changeGuiCompression(reduced, false);
        }
    }

    private void changeGuiCompression(boolean compress, boolean hideActionButtons){
        if(activity != null) {
            if (animationKeyboardButton != null) {
                animationKeyboardButton.cancel();
            }
            if(animationKeyboardTop != null){
                animationKeyboardTop.cancel();
            }
            if (compress) {
                animationKeyboardButton = animator.animateTranslationButtonsCompress(activity, this, walkieTalkieButton, walkieTalkieButtonText, conversationButton, conversationButtonText, walkieTalkieButtonSmall, conversationButtonSmall, hideActionButtons, new CustomAnimator.Listener() {
                    @Override
                    public void onAnimationEnd() {
                        super.onAnimationEnd();
                        animationKeyboardButton = null;
                    }
                });
                animationKeyboardTop = animator.animateCompressActionBar(activity, toolbarContainer, title, progressBar, settingsButton, settingsButtonReduced, backButton, new CustomAnimator.Listener() {
                    @Override
                    public void onAnimationEnd() {
                        super.onAnimationEnd();
                        animationKeyboardTop = null;
                    }
                });
            } else {
                animationKeyboardButton = animator.animateTranslationButtonsEnlarge(activity, this, walkieTalkieButton, walkieTalkieButtonText, conversationButton, conversationButtonText, walkieTalkieButtonSmall, conversationButtonSmall, new CustomAnimator.Listener() {
                    @Override
                    public void onAnimationEnd() {
                        super.onAnimationEnd();
                        animationKeyboardButton = null;
                    }
                });
                animationKeyboardTop = animator.animateEnlargeActionBar(activity, toolbarContainer, title, progressBar, settingsButton, settingsButtonReduced, backButton, new CustomAnimator.Listener() {
                    @Override
                    public void onAnimationEnd() {
                        super.onAnimationEnd();
                        animationKeyboardTop = null;
                    }
                });
            }
        }
    }

    private void initializeTTS() {
        tts = new TTS(activity, new TTS.InitListener() {  // tts initialization (to be improved, automatic package installation)
            @Override
            public void onInit() {
                if(tts != null) {
                    tts.setOnUtteranceProgressListener(ttsListener);
                }
            }

            @Override
            public void onError(int reason) {
                tts = null;
                //notifyError(new int[]{reason}, -1);
            }
        });
    }

    public void speak(String text, CustomLocale language) {
        if (tts != null && tts.isActive()) {
            if (tts.getVoice() != null && language.equals(new CustomLocale(global, tts.getVoice().getLocale()))) {
                tts.speak(text, TextToSpeech.QUEUE_ADD, null, "c01");
            } else {
                tts.setLanguage(language, activity);
                tts.speak(text, TextToSpeech.QUEUE_ADD, null, "c01");
            }
        }
    }

    private void activateTranslationButton(){
        if(colorAnimator != null){
            colorAnimator.cancel();
        }
        if(!translateButton.isActivated()) {
            colorAnimator = animator.createAnimatorColor(translateButton, GuiTools.getColorStateList(activity, deactivatedColor).getDefaultColor(), GuiTools.getColorStateList(activity, activatedColor).getDefaultColor(), activity.getResources().getInteger(R.integer.durationShort));
            colorAnimator.addListener(new Animator.AnimatorListener() {
                @Override
                public void onAnimationStart(@NonNull Animator animation) {
                }

                @Override
                public void onAnimationEnd(@NonNull Animator animation) {
                    translateButton.setActivated(true);
                    colorAnimator = null;
                }

                @Override
                public void onAnimationCancel(@NonNull Animator animation) {
                }

                @Override
                public void onAnimationRepeat(@NonNull Animator animation) {
                }
            });
            colorAnimator.start();
        }else{
            translateButton.setBackgroundColor(GuiTools.getColorStateList(activity, activatedColor).getDefaultColor());
        }
    }

    private void deactivateTranslationButton(){
        if(colorAnimator != null){
            colorAnimator.cancel();
        }
        if(translateButton.isActivated()) {
            translateButton.setActivated(false);
            colorAnimator = animator.createAnimatorColor(translateButton, GuiTools.getColorStateList(activity, activatedColor).getDefaultColor(), GuiTools.getColorStateList(activity, deactivatedColor).getDefaultColor(), activity.getResources().getInteger(R.integer.durationShort));
            colorAnimator.addListener(new Animator.AnimatorListener() {
                @Override
                public void onAnimationStart(@NonNull Animator animation) {
                }

                @Override
                public void onAnimationEnd(@NonNull Animator animation) {
                    colorAnimator = null;
                }

                @Override
                public void onAnimationCancel(@NonNull Animator animation) {
                }

                @Override
                public void onAnimationRepeat(@NonNull Animator animation) {
                }
            });
            colorAnimator.start();
        }else{
            translateButton.setBackgroundColor(GuiTools.getColorStateList(activity, deactivatedColor).getDefaultColor());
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

        final ArrayList<CustomLocale> languages = global.getTranslatorLanguages(Global.RTranslatorMode.TEXT_TRANSLATION_MODE, true);
        CustomLocale selectedLanguage;
        if (languageNumber == Global.LanguageNumber.FIRST) {
            selectedLanguage = global.getFirstTextLanguage(false);
        } else {
            selectedLanguage = global.getSecondTextLanguage(false);
        }

        ArrayList<CustomLocale> highQualityLanguages = Translator.getSupportedLanguages(global, false, global.getTranslationMode());
        GuiTools.showLanguageListDialog(activity, title, languages, highQualityLanguages, selectedLanguage, true, true, new GuiTools.OnLanguageClickListener() {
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
        if (checkDialog != null) {
            checkDialog.dismiss();
            checkDialog = null;
        }
        if(getView() != null) {
            getView().getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
        }
        firstLanguageSelector.setOnClickListener(null);
        secondLanguageSelector.setOnClickListener(null);
        invertLanguagesButton.setOnClickListener(null);
        inputText.removeTextChangedListener(inputTextListener);
        outputText.removeTextChangedListener(outputTextListener);
        inputText.clearFocus();
        outputText.clearFocus();
        //we detach the translate listener and the initEngineListener
        if(global.getTranslator() != null) {
            global.getTranslator().removeCallback(translateListener);
        }
        global.setInitEngineListener(null);
    }

    private void setFirstLanguage(CustomLocale language) {
        deactivateTranslationButton();
        // save firstLanguage selected
        global.setFirstTextLanguage(language, true, new Translator.GeneralListener() {
            @Override
            public void onSuccess() {
                activateTranslationButton();
            }
        });
        // change language displayed
        setDisplayedFirstLanguage(language);
    }

    private void setSecondLanguage(CustomLocale language) {
        deactivateTranslationButton();
        // save secondLanguage selected
        global.setSecondTextLanguage(language, true, new Translator.GeneralListener() {
            @Override
            public void onSuccess() {
                activateTranslationButton();
            }
        });
        // change language displayed
        setDisplayedSecondLanguage(language);
    }

    private void setDisplayedFirstLanguage(CustomLocale language){
        // change language displayed
        firstLanguageSelector.setText(language.getDisplayName());
    }

    private void setDisplayedSecondLanguage(CustomLocale language){
        // change language displayed
        secondLanguageSelector.setText(language.getDisplayName());
    }

    private void switchLanguages() {
        deactivateTranslationButton();
        global.switchTextLanguages(true, new Translator.GeneralListener() {
            @Override
            public void onSuccess() {
                activateTranslationButton();
            }
        });
        // change language displayed
        firstLanguageSelector.setText(global.getFirstTextLanguage(true).getDisplayName());
        secondLanguageSelector.setText(global.getSecondTextLanguage(true).getDisplayName());
    }

    // Helper method to handle focus and keyboard visibility
    private void focusAndShowKeyboard(EditText editText) {
        // Request focus for the EditText
        editText.requestFocus();

        // Summon the soft keyboard
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void startFullScreenTextActivity(String text, CustomLocale language) {
        Intent intent = new Intent(activity, FullScreenTextActivity.class);
        intent.putExtra(FullScreenTextActivity.EXTRA_TEXT, text);
        intent.putExtra(FullScreenTextActivity.EXTRA_LANGUAGE, language);
        startActivity(intent);
    }

    public int getTextActionButtonHeight() {
        return textActionButtonHeight;
    }

    public int getTextActionButtonBottomMargin() {
        return textActionButtonBottomMargin;
    }

    public int getActionButtonHeight() {
        return actionButtonHeight;
    }

    public int getTranslateButtonHeight(){
        return translateButtonHeight;
    }

    public int getActionButtonTopMargin() {
        return actionButtonTopMargin;
    }

    public int getActionButtonBottomMargin() {
        return actionButtonBottomMargin;
    }

    private void setTextLanguageInfoForAccessibility(View view, Global.LanguageNumber languageNumber){
        // Intercepts TalkBack interaction with the passed view and adds the language info to the text read by it.
        // This way, if the system TTS supports the language, TalkBack with read it with that language (otherwise it will use the default system language).
        ViewCompat.setAccessibilityDelegate(view, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(@NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);

                // Grab the current language
                Locale language;
                if(languageNumber == Global.LanguageNumber.FIRST) {
                    language = global.getFirstTextLanguage(true).getLocale();
                } else {
                    language = global.getSecondTextLanguage(true).getLocale();
                }

                // Grab whatever text is currently inside the EditText
                CharSequence currentText = info.getText();

                if (currentText != null && currentText.length() > 0) {
                    SpannableString accessibleText = new SpannableString(currentText);

                    // Tell TalkBack to read this specific node in the source language
                    accessibleText.setSpan(
                            new LocaleSpan(language),
                            0,
                            accessibleText.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    );

                    info.setText(accessibleText);
                }
            }
        });
    }

    private void manageTTSError() {
        activity.manageTTSError();
    }

    private void manageTranslatorError(){
        activity.manageTranslatorError();
    }
}
