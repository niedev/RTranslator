package nie.translator.rtranslator.tools.gui;

import android.animation.Animator;
import android.content.Context;
import android.content.res.TypedArray;
import android.icu.text.DecimalFormat;
import android.icu.text.DecimalFormatSymbols;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;

import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.Locale;

import nie.translator.rtranslator.R;
import nie.translator.rtranslator.tools.Tools;
import nie.translator.rtranslator.tools.gui.animations.CustomAnimator;

public class ResourceManagerView extends ConstraintLayout {
    public enum State {
        EMPTY,
        PAUSED,
        DOWNLOADING,
        DOWNLOADED,
        PREINSTALLED
    };

    public static final int BUTTON_DELETE_LEFT_MARGIN = 0;
    public static final int BUTTON_DELETE_RIGHT_MARGIN = 6;
    public static final int BUTTON_DELETE_SIZE = 48;
    public static int BUTTON_DELETE_LEFT_MARGIN_REDUCED_PX;
    public static int BUTTON_DELETE_RIGHT_MARGIN_REDUCED_PX;
    public static int BUTTON_DELETE_SIZE_REDUCED_PX;
    public static int BUTTON_DOWNLOAD_SIZE_PX;
    public static int PROGRESS_BAR_SIZE_PX;

    private State state = State.EMPTY;
    private TextView titleResource;
    private TextView descriptionResource;
    private int modelSizeMb = 0;
    private TextView textDownload;
    private CircularProgressIndicator progressBarDownload;
    private ImageView buttonDelete;
    private ImageView buttonDownload;
    private ImageView playIcon;
    private ImageView pauseIcon;
    private ImageView errorIcon;
    private ImageView infoIcon;
    private boolean infoIconEnabled = false;
    private OnClickListener infoIconListener;
    private CustomAnimator animator = new CustomAnimator();
    private Animator animation;

    // Constructors required by Android
    public ResourceManagerView(Context context) {
        super(context);
        init(context, null);
    }

    public ResourceManagerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    public ResourceManagerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    private void init(Context context, AttributeSet attrs) {
        // Inflate the merge layout into THIS ConstraintLayout
        LayoutInflater.from(context).inflate(R.layout.component_resource_manager, this, true);

        // Bind views
        titleResource = findViewById(R.id.titleResource);
        descriptionResource = findViewById(R.id.descriptionResource);
        textDownload = findViewById(R.id.textDownload);
        progressBarDownload = findViewById(R.id.progressBarDownload);
        buttonDownload = findViewById(R.id.buttonDownload);
        buttonDelete = findViewById(R.id.buttonDelete);
        playIcon = findViewById(R.id.playImage);
        pauseIcon = findViewById(R.id.pauseImage);
        errorIcon = findViewById(R.id.errorIcon);
        infoIcon = findViewById(R.id.infoIcon);

        //initialize buttonDelete reduced measures
        ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) buttonDelete.getLayoutParams();
        BUTTON_DELETE_SIZE_REDUCED_PX = layoutParams.width;
        BUTTON_DELETE_LEFT_MARGIN_REDUCED_PX = layoutParams.leftMargin;
        BUTTON_DELETE_RIGHT_MARGIN_REDUCED_PX = layoutParams.rightMargin;
        //initialize buttonDownload measures
        layoutParams = (ConstraintLayout.LayoutParams) buttonDownload.getLayoutParams();
        BUTTON_DOWNLOAD_SIZE_PX = layoutParams.width;
        //initialize progressBar measures
        PROGRESS_BAR_SIZE_PX = progressBarDownload.getIndicatorSize();

        // Apply custom XML attributes if provided
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.ResourceManagerView);

            if (a.hasValue(R.styleable.ResourceManagerView_modelTitle)) {
                titleResource.setText(a.getString(R.styleable.ResourceManagerView_modelTitle));
            }
            if (a.hasValue(R.styleable.ResourceManagerView_modelDescription)) {
                String descriptionText = a.getString(R.styleable.ResourceManagerView_modelDescription);
                if(descriptionText != null && !descriptionText.isEmpty()){
                    descriptionResource.setText(descriptionText);
                }else{
                    descriptionResource.setVisibility(GONE);
                }
            }
            if (a.hasValue(R.styleable.ResourceManagerView_modelSize)) {
                float sizeInMB = a.getInt(R.styleable.ResourceManagerView_modelSize, 0);
                setModelSize(sizeInMB);
            }
            if (a.hasValue(R.styleable.ResourceManagerView_state)) {
                int stateIndex = a.getInt(R.styleable.ResourceManagerView_state, 0);
                if(stateIndex >= 0 && stateIndex < State.values().length) {
                    setState(State.values()[stateIndex], false);
                }
            }
            if (a.hasValue(R.styleable.ResourceManagerView_infoIconEnabled)) {
                infoIconEnabled = a.getBoolean(R.styleable.ResourceManagerView_infoIconEnabled, false);
            }

            a.recycle();
        }

        if(infoIconEnabled){
            infoIcon.setVisibility(VISIBLE);
        }else{
            infoIcon.setVisibility(INVISIBLE);
            infoIcon.setOnClickListener(null);
        }

        // Set up callbacks
        buttonDownload.setOnClickListener(v -> {
            if (listener != null && state == State.EMPTY) {
                listener.onDownloadClicked();
            }
        });
        progressBarDownload.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if(listener != null) {
                    if(state == State.PAUSED) {
                        listener.onResumeClicked();
                    }else if(state == State.DOWNLOADING) {
                        listener.onPauseClicked();
                    }
                }
            }
        });
        pauseIcon.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if(listener != null) {
                    if(state == State.DOWNLOADING) {
                        listener.onPauseClicked();
                    }
                }
            }
        });
        playIcon.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if(listener != null) {
                    if(state == State.PAUSED) {
                        listener.onResumeClicked();
                    }
                }
            }
        });
        buttonDelete.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if(listener != null) {
                    listener.onDeletePressed();
                }
            }
        });
    }

    // Public APIs to manipulate the component from the Activity/Fragment ---

    public void setInfoIconClickListener(OnClickListener infoIconListener){
        if(infoIconEnabled) {
            this.infoIconListener = infoIconListener;
            if (infoIcon.getVisibility() == VISIBLE) {
                infoIcon.setOnClickListener(infoIconListener);  //here we set the click listener
            }
        }
    }

    public void setState(State state, boolean animate) {
        State oldState = this.state;
        this.state = state;
        if(animation != null && this.state != oldState && animate) {
            animation.cancel();
            animation = null;
        }
        if(state != State.DOWNLOADING && state != State.PAUSED){
            //we delete the eventual text progress and restore the normal text that show the size of the model
            setModelSize(modelSizeMb);
        }
        if(state != State.PREINSTALLED){
            //we reset the padding of the textDownload
            textDownload.setPadding(0, 0, 0, 0);
        }
        if(animate) {
            if(this.state != oldState && oldState != State.PREINSTALLED) {  //the preinstalled state cannot be changed
                switch (state) {
                    case DOWNLOADING:
                        if (oldState == State.EMPTY) {
                            animation = animator.animateResourceDownloadStart(getContext(), buttonDownload, progressBarDownload, pauseIcon, buttonDelete, new CustomAnimator.Listener() {
                                @Override
                                public void onAnimationEnd() {
                                    animation = null;
                                    GuiTools.requestAccessibilityFocus(pauseIcon);
                                }
                            });
                        } else if (oldState == State.PAUSED) {
                            applyStateDownloading();
                            GuiTools.requestAccessibilityFocus(pauseIcon);
                        }
                        if (errorIcon.getVisibility() != INVISIBLE) {   //we eventually remove the error
                            changeErrorIconVisibility(false);
                        }
                        break;
                    case PAUSED:
                        if (oldState == State.DOWNLOADING) {
                            applyStatePaused();
                            GuiTools.requestAccessibilityFocus(playIcon);
                        }
                        break;
                    case EMPTY:
                        if (oldState == State.DOWNLOADING || oldState == State.PAUSED || oldState == State.DOWNLOADED) {
                            ImageView pauseOrResumeIcon;
                            if (pauseIcon.getVisibility() == View.VISIBLE) {
                                pauseOrResumeIcon = pauseIcon;
                            } else {
                                pauseOrResumeIcon = playIcon;
                            }
                            animation = animator.animateResourceDeletion(getContext(), buttonDownload, progressBarDownload, pauseOrResumeIcon, buttonDelete, new CustomAnimator.Listener() {
                                @Override
                                public void onAnimationEnd() {
                                    animation = null;
                                    GuiTools.requestAccessibilityFocus(buttonDownload);
                                }
                            });
                        }
                        if (errorIcon.getVisibility() != INVISIBLE) {   //we eventually remove the error
                            changeErrorIconVisibility(false);
                        }
                        break;
                    case DOWNLOADED:
                        if (oldState == State.DOWNLOADING) {
                            animation = animator.animateResourceDownloadCompleted(getContext(), buttonDownload, progressBarDownload, pauseIcon, buttonDelete, new CustomAnimator.Listener() {
                                @Override
                                public void onAnimationEnd() {
                                    animation = null;
                                    GuiTools.requestAccessibilityFocus(buttonDelete);
                                }
                            });
                        }
                        break;
                }
            }
        }else{
            // Force reset all alphas so cancelled animations don't leave views transparent
            buttonDownload.setAlpha(1f);
            progressBarDownload.setAlpha(1f);
            pauseIcon.setAlpha(1f);
            playIcon.setAlpha(1f);
            buttonDelete.setAlpha(1f);

            switch (state) {
                case DOWNLOADING:
                    applyStateDownloading();
                    if (errorIcon.getVisibility() != INVISIBLE) {   //we eventually remove the error
                        changeErrorIconVisibility(false);
                    }
                    break;
                case PAUSED:
                    applyStatePaused();
                    break;
                case EMPTY:
                    applyStateEmpty();
                    if (errorIcon.getVisibility() != INVISIBLE) {   //we eventually remove the error
                        changeErrorIconVisibility(false);
                    }
                    break;
                case DOWNLOADED:
                    applyStateDownloaded();
                    break;
                case PREINSTALLED:
                    applyStatePreinstalled();
                    break;
            }
        }
    }

    public String getTitle() {
        return titleResource.getText().toString();
    }

    public void setTitle(@Nullable String title) {
        if(title != null) this.titleResource.setText(title);
    }

    public String getDescription() {
        return descriptionResource.getText().toString();
    }

    public void setDescription(@Nullable String description) {
        if(description != null && !description.isEmpty()) {
            this.descriptionResource.setText(description);
        }else{
            this.descriptionResource.setVisibility(GONE);
        }
    }

    public int getModelSizeMb() {
        return modelSizeMb;
    }

    public void setModelSize(float modelSizeMb) {
        if(modelSizeMb > 0) {
            this.modelSizeMb = (int) modelSizeMb;
            if(modelSizeMb >= 1000){
                DecimalFormat df = new DecimalFormat("0.#", new DecimalFormatSymbols(Locale.US));
                textDownload.setText(df.format(modelSizeMb / 1000) + " GB");
            }else{
                DecimalFormat df = new DecimalFormat("0");
                textDownload.setText(df.format(modelSizeMb) + " MB");
            }
        }
    }

    private void applyStateDownloading(){
        buttonDownload.setVisibility(INVISIBLE);
        progressBarDownload.setVisibility(VISIBLE);
        pauseIcon.setVisibility(VISIBLE);
        playIcon.setVisibility(INVISIBLE);
        buttonDelete.setVisibility(VISIBLE);
        setButtonDeleteSize(false, false);
        setButtonDownloadAndProgressBarSize(false);
        buttonDownload.setClickable(false);
        pauseIcon.setClickable(true);
        playIcon.setClickable(false);
        buttonDelete.setClickable(true);
    }

    private void applyStatePaused(){
        buttonDownload.setVisibility(INVISIBLE);
        progressBarDownload.setVisibility(VISIBLE);
        pauseIcon.setVisibility(INVISIBLE);
        playIcon.setVisibility(VISIBLE);
        buttonDelete.setVisibility(VISIBLE);
        setButtonDeleteSize(false, false);
        setButtonDownloadAndProgressBarSize(false);
        buttonDownload.setClickable(false);
        pauseIcon.setClickable(false);
        playIcon.setClickable(true);
        buttonDelete.setClickable(true);
    }

    private void applyStateEmpty(){
        buttonDownload.setVisibility(VISIBLE);
        progressBarDownload.setVisibility(INVISIBLE);
        pauseIcon.setVisibility(INVISIBLE);
        playIcon.setVisibility(INVISIBLE);
        buttonDelete.setVisibility(INVISIBLE);
        setButtonDeleteSize(true, true);
        setButtonDownloadAndProgressBarSize(false);
        buttonDownload.setClickable(true);
        pauseIcon.setClickable(false);
        playIcon.setClickable(false);
        buttonDelete.setClickable(false);
    }

    private void applyStateDownloaded(){
        buttonDownload.setVisibility(INVISIBLE);
        progressBarDownload.setVisibility(INVISIBLE);
        pauseIcon.setVisibility(INVISIBLE);
        playIcon.setVisibility(INVISIBLE);
        buttonDelete.setVisibility(VISIBLE);
        setButtonDeleteSize(false, true);
        setButtonDownloadAndProgressBarSize(true);
        buttonDownload.setClickable(false);
        pauseIcon.setClickable(false);
        playIcon.setClickable(false);
        buttonDelete.setClickable(true);
    }

    private void applyStatePreinstalled(){
        buttonDownload.setVisibility(INVISIBLE);
        progressBarDownload.setVisibility(INVISIBLE);
        pauseIcon.setVisibility(INVISIBLE);
        playIcon.setVisibility(INVISIBLE);
        buttonDelete.setVisibility(INVISIBLE);
        setButtonDeleteSize(true, false);
        setButtonDownloadAndProgressBarSize(true);
        buttonDownload.setClickable(false);
        pauseIcon.setClickable(false);
        playIcon.setClickable(false);
        buttonDelete.setClickable(false);
        textDownload.setText(getContext().getString(R.string.preinstalled));
        int preinstalledTextPadding = Tools.convertDpToPixels(getContext(), 10);
        textDownload.setPadding(0, 0, preinstalledTextPadding, 0);
    }

    private void setButtonDeleteSize(boolean reduced, boolean marginsReduced){
        int buttonDeleteLeftMargin = marginsReduced ? ResourceManagerView.BUTTON_DELETE_LEFT_MARGIN_REDUCED_PX : Tools.convertDpToPixels(getContext(), ResourceManagerView.BUTTON_DELETE_LEFT_MARGIN);
        if(reduced) {
            int buttonDeleteRightMargin = ResourceManagerView.BUTTON_DELETE_RIGHT_MARGIN_REDUCED_PX;
            int buttonDeleteSize = ResourceManagerView.BUTTON_DELETE_SIZE_REDUCED_PX;
            ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) buttonDelete.getLayoutParams();
            layoutParams.width = buttonDeleteSize;
            //layoutParams.height = buttonDeleteSize;
            layoutParams.rightMargin = buttonDeleteRightMargin;
            buttonDelete.setLayoutParams(layoutParams);
        }else{
            int buttonDeleteRightMargin = Tools.convertDpToPixels(getContext(), ResourceManagerView.BUTTON_DELETE_RIGHT_MARGIN);
            int buttonDeleteSize = Tools.convertDpToPixels(getContext(), ResourceManagerView.BUTTON_DELETE_SIZE);
            ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) buttonDelete.getLayoutParams();
            layoutParams.width = buttonDeleteSize;
            //layoutParams.height = buttonDeleteSize;
            layoutParams.rightMargin = buttonDeleteRightMargin;
            buttonDelete.setLayoutParams(layoutParams);
        }
    }

    private void setButtonDownloadAndProgressBarSize(boolean reduced) {
        if(reduced) {
            /*int padding = 0;
            progressBarDownload.setPadding(padding, padding, padding, padding);
            progressBarDownload.setIndicatorSize(0);
            progressBarDownload.setTrackThickness(0);*/
            ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) buttonDownload.getLayoutParams();
            layoutParams.width = 1;
            buttonDownload.setLayoutParams(layoutParams);
            progressBarDownload.setIndicatorSize(0);
        }else{
            ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) buttonDownload.getLayoutParams();
            layoutParams.width = BUTTON_DOWNLOAD_SIZE_PX;
            buttonDownload.setLayoutParams(layoutParams);
            progressBarDownload.setIndicatorSize(PROGRESS_BAR_SIZE_PX);
        }
    }

    public void setDownloadProgress(int progress) {
        setDownloadProgress(progress, false, false);
    }

    public void setDownloadProgress(int progress, boolean unzipping, boolean testing) {
        if(progress > 0 && !unzipping && !testing) {
            // show the progress in the progress bar
            progressBarDownload.setIndeterminate(false);
            progressBarDownload.setProgress(progress);
            // show the numerical progress
            if (modelSizeMb > 0 && (state == State.DOWNLOADING || state == State.PAUSED)) {
                if (modelSizeMb >= 1000) {
                    DecimalFormat df = new DecimalFormat("0.#", new DecimalFormatSymbols(Locale.US));
                    float modelSizeGb = (float) modelSizeMb / 1000F;
                    // even when the file downloaded is compressed (the size of the model is larger than the size downloaded),
                    // we show the progress considering the percentage on the final uncompressed size, to make the compression transparent.
                    float modelDownloadedGb = Math.max(0.000001f, (progress * modelSizeGb) / 100);   //the value will be minimum 0.00001 to avoid having -0 in the final text.
                    textDownload.setText(df.format(modelDownloadedGb) + "/" + df.format(modelSizeGb) + " GB");
                } else {
                    DecimalFormat df = new DecimalFormat("0");
                    // even when the file downloaded is compressed (the size of the model is larger than the size downloaded),
                    // we show the progress considering the percentage on the final uncompressed size, to make the compression transparent.
                    float modelDownloadedMb = Math.max(0.000001f, (float) (progress * modelSizeMb) / 100);   //the value will be minimum 0.00001 to avoid having -0 in the final text.
                    textDownload.setText(df.format(modelDownloadedMb) + "/" + df.format(modelSizeMb) + " MB");
                }
            }
            return;
        }
        if(unzipping){
            progressBarDownload.setIndeterminate(true);
            if (state == State.DOWNLOADING || state == State.PAUSED) {
                textDownload.setText(getResources().getString(R.string.unzipping));
            }
            return;
        }
        if(testing){
            progressBarDownload.setIndeterminate(true);
            if (state == State.DOWNLOADING || state == State.PAUSED) {
                textDownload.setText(getResources().getString(R.string.testing_integrity));
            }
            return;
        }
    }

    public void setError(int reason){
        changeErrorIconVisibility(reason != -1);
    }

    public void changeErrorIconVisibility(boolean visible){
        if(visible){
            // make error icon visible and clickable
            errorIcon.setVisibility(VISIBLE);
            errorIcon.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if(listener != null){
                        listener.onErrorPressed();
                    }
                }
            });
            // make info icon invisible and not clickable
            infoIcon.setVisibility(INVISIBLE);
            infoIcon.setOnClickListener(null);
        }else {
            // make error icon invisible and not clickable
            errorIcon.setVisibility(INVISIBLE);
            errorIcon.setOnClickListener(null);
            // make info icon visible and clickable
            if(infoIconEnabled) {
                infoIcon.setVisibility(VISIBLE);
                infoIcon.setOnClickListener(infoIconListener);
            }
        }
    }

    // --- Callback Interface (Similar to passing a function prop in React) ---

    public interface Listener {
        void onDownloadClicked();
        void onPauseClicked();
        void onResumeClicked();
        void onDeletePressed();
        void onErrorPressed();
    }

    private Listener listener;

    public void setListener(Listener listener) {
        this.listener = listener;
    }
}
