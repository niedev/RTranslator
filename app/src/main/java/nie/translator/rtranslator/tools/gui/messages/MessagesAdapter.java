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

package nie.translator.rtranslator.tools.gui.messages;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.LocaleSpan;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.cardview.widget.CardView;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.GestureDetectorCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.core.view.accessibility.AccessibilityViewCommand;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Locale;

import nie.translator.rtranslator.Global;
import nie.translator.rtranslator.R;
import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.Tools;
import nie.translator.rtranslator.tools.gui.GuiTools;
import nie.translator.rtranslator.voice_translation.FullScreenTextActivity;

/** Is used to connect to the RecycleView, which functions as a ListView, a list of strings, which will be inserted in the ViewHolder layout and this will be inserted in the list**/
public class MessagesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int MINE = 0;
    private static final int NON_MINE = 1;
    private ArrayList<GuiMessage> messages = new ArrayList<>();
    private Callback callback;
    private long playingMessageID = -1;
    private static boolean showOriginalTranscriptionMsg;
    private Activity activity;
    @Nullable
    private MessageActionsDialog actionsDialog;
    @Nullable
    private RecyclerView recyclerView;

    public MessagesAdapter(ArrayList<GuiMessage> messages, Activity activity, long playingMessageID, @NonNull Callback callback) {
        this.callback = callback;
        this.playingMessageID = playingMessageID;
        this.activity = activity;
        if (messages != null) {
            if (!messages.isEmpty()) {
                callback.onFirstItemAdded();
            }
            this.messages.addAll(messages);
            notifyItemRangeInserted(0, messages.size() - 1);
        }
        showOriginalTranscriptionMsg = activity.getSharedPreferences("default", Context.MODE_PRIVATE).getBoolean("ShowOriginalTranscriptionMsgPreference", false);
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        switch (viewType) {
            case MINE:
                return new SendHolder(activity, LayoutInflater.from(parent.getContext()), parent);
            case NON_MINE:
                return new ReceivedHolder(activity, LayoutInflater.from(parent.getContext()), parent);
        }
        return new SendHolder(activity, LayoutInflater.from(parent.getContext()), parent);  // to not return null
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof MessageHolder) {
            MessageHolder messageHolder = (MessageHolder) holder;
            final GuiMessage message = messages.get(position);
            View.OnClickListener playListener = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (callback != null && v instanceof android.widget.ImageView) {
                        boolean play = false;
                        if(playingMessageID != message.getMessageID()) play = true;
                        callback.onTTSButtonClick(message, play);
                    }
                }
            };
            dismissActionsFor(messageHolder);
            messageHolder.bind(message, playingMessageID, playListener);
            messageHolder.container.setOnLongClickListener(v -> showActions(messageHolder));
        }
    }

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
        this.recyclerView = recyclerView;
    }

    @Override
    public void onDetachedFromRecyclerView(@NonNull RecyclerView recyclerView) {
        if (actionsDialog != null) {
            actionsDialog.dismiss();
        }
        this.recyclerView = null;
        super.onDetachedFromRecyclerView(recyclerView);
    }

    @Override
    public int getItemViewType(int position) {
        GuiMessage message = messages.get(position);
        if (message.isMine()) {
            return MINE;
        } else {
            return NON_MINE;
        }
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
    }

    @Override
    public boolean onFailedToRecycleView(@NonNull RecyclerView.ViewHolder holder) {
        return super.onFailedToRecycleView(holder);
    }

    public void addMessage(GuiMessage message) {
        if (getItemCount() == 0) {
            callback.onFirstItemAdded();
        }
        messages.add(message);
        notifyItemInserted(getItemCount() - 1);
        //we do an eventual automatic scroll (only if we are at the bottom of the recyclerview)
        if(((LinearLayoutManager) recyclerView.getLayoutManager()).findLastVisibleItemPosition() == getItemCount()-2){
            recyclerView.smoothScrollToPosition(getItemCount()-1);
        }
    }

    public void setMessage(int index, GuiMessage message) {
        messages.set(index, message);
        //notifyItemRangeChanged(0, getItemCount());
        notifyItemChanged(index);
    }

    public int getMessageIndex(long messageID){
        for(int i = 0; i < messages.size(); i++){
            if(messages.get(i).getMessageID() == messageID){
                return i;
            }
        }
        return -1;
    }

    @Nullable
    public GuiMessage getMessage(long messageID){
        for(int i = 0; i < messages.size(); i++){
            if(messages.get(i).getMessageID() == messageID){
                return messages.get(i);
            }
        }
        return null;
    }

    public GuiMessage getMessage(int index) {
        return messages.get(index);
    }

    public int indexOf(GuiMessage message) {
        return messages.indexOf(message);
    }

    public ArrayList<GuiMessage> getMessages() {
        return messages;
    }

    public long getPlayingMessageID() {
        return playingMessageID;
    }

    public void setPlayingMessageID(long playingMessageID) {
        long oldPlayingMessageId = this.playingMessageID;
        this.playingMessageID = playingMessageID;
        if(oldPlayingMessageId != playingMessageID){
            if(oldPlayingMessageId != -1) {
                int index = getMessageIndex(oldPlayingMessageId);
                notifyItemChanged(index);
            }
            if(playingMessageID != -1){
                int index = getMessageIndex(playingMessageID);
                if (index != -1) {
                    notifyItemChanged(index);
                    if (recyclerView != null) {
                        recyclerView.smoothScrollToPosition(index);
                    }
                }
            }
        }
    }

    /** The layout for each item in the RecycleView list*/
    private static class ReceivedHolder extends MessageHolder {
        TextView sender;
        protected FloatingActionButton errorButton;

        ReceivedHolder(Activity activity, LayoutInflater inflater, ViewGroup parent) {
            super(activity, inflater.inflate(R.layout.component_message_received, parent, false));
            sender = itemView.findViewById(R.id.text_sender);
            errorButton = itemView.findViewById(R.id.error_button);
        }

        @Override
        public void bind(GuiMessage message, long playingMessageID, View.OnClickListener playListener) {
            super.bind(message, playingMessageID, playListener);
            // Bind eventual sender text
            if(message.getMessage().getSender() != null) {
                sender.setText(message.getMessage().getSender().getName());
            }else{
                sender.setVisibility(View.GONE);
            }
            if(message.isError()) {
                // Bind error button status and listener
                ttsButton.setVisibility(View.GONE);
                errorButton.setVisibility(View.VISIBLE);
                errorButton.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showErrorMessageDialog(message.getSourceLanguage());
                    }
                });
            }
        }
    }

    /** The layout for each item in the RecycleView list*/
    private static class SendHolder extends MessageHolder {
        SendHolder(Activity activity, LayoutInflater inflater, ViewGroup parent) {
            super(activity, inflater.inflate(R.layout.component_message_send, parent, false));
        }
    }

    private static abstract class MessageHolder extends RecyclerView.ViewHolder {
        @Nullable
        protected GuiMessage message;
        protected TextView originalTextToBeTranslated;
        protected TextView text;
        protected FloatingActionButton ttsButton;
        protected CardView container;
        protected Activity activity;

        @SuppressLint("ClickableViewAccessibility")
        public MessageHolder(Activity activity, @NonNull View itemView) {
            super(itemView);
            this.activity = activity;
            container = itemView.findViewById(R.id.cardContainer);
            originalTextToBeTranslated = itemView.findViewById(R.id.original_text_to_be_translated);
            if (!showOriginalTranscriptionMsg) {
                originalTextToBeTranslated.setVisibility(View.GONE);
            }
            text = itemView.findViewById(R.id.text);
            ttsButton = itemView.findViewById(R.id.tts_button);

            // Gesture Detector for sighted users
            GestureDetectorCompat gestureDetector = new GestureDetectorCompat(itemView.getContext(), new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                    Context context = itemView.getContext();
                    Toast.makeText(context, context.getResources().getString(R.string.description_double_tap_fullscreen), Toast.LENGTH_SHORT).show();
                    return true;
                }

                @Override
                public boolean onDoubleTap(@NonNull MotionEvent e) {
                    if(message != null) {
                        startFullScreenTextActivity(itemView.getContext(), message.getMessage().getText(), message.getContentLanguage());
                    }
                    return true;
                }

                @Override
                public void onLongPress(@NonNull MotionEvent e) {
                    container.performLongClick();
                }

                @Override
                public boolean onDown(@NonNull MotionEvent e) {
                    // Must return true to consume the initial touch and detect subsequent taps
                    return true;
                }
            });

            // Attach touch listener to the container
            container.setOnTouchListener((v, event) -> {
                // Let the gesture detector handle the touch events
                return gestureDetector.onTouchEvent(event);
            });

            Context context = itemView.getContext();

            // Accessibility configuration for TalkBack users
            ViewCompat.replaceAccessibilityAction(
                    container,
                    AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
                    context.getResources().getString(R.string.description_message_fullscreen), // Determines what Talkback TTS says
                    new AccessibilityViewCommand() {
                        @Override
                        public boolean perform(@NonNull View view, @Nullable CommandArguments arguments) {
                            if(message != null) {
                                startFullScreenTextActivity(itemView.getContext(), message.getMessage().getText(), message.getContentLanguage());
                            }
                            return true;
                        }
                    }
            );
        }

        public void bind(GuiMessage message, long playingMessageID, View.OnClickListener playListener){
            this.message = message;
            configureDirection(originalTextToBeTranslated, message.getSourceLanguage());
            configureDirection(text, message.getContentLanguage());
            // Bind message text
            setText(message.getMessage().getTextToTranslate(), message.getMessage().getText());
            // Bind tts button status and listener
            setIsPlayingTTS(message.getMessageID() == playingMessageID);
            ttsButton.setOnClickListener(playListener);
            // Force remeasurement after updating the text
            text.requestLayout();
            originalTextToBeTranslated.requestLayout();
            // insert language infos in the views for accessibility
            GuiTools.setTextLanguageInfoForAccessibility(originalTextToBeTranslated, message.getSourceLanguage());
            GuiTools.setTextLanguageInfoForAccessibility(text, message.getContentLanguage());
        }

        private void configureDirection(android.widget.TextView view, CustomLocale language) {
            java.util.Locale locale = language == null ? java.util.Locale.getDefault() : language.getLocale();
            view.setTextLocale(locale);
            boolean rtl = android.text.TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL;
            view.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
        }

        private void setText(String originalTextToBeTranslated, String text){
            if(originalTextToBeTranslated != null && !originalTextToBeTranslated.isEmpty()){
                this.originalTextToBeTranslated.setVisibility(View.VISIBLE);
                this.originalTextToBeTranslated.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
                this.originalTextToBeTranslated.setText(originalTextToBeTranslated);
            }else{
                this.originalTextToBeTranslated.setVisibility(View.GONE);
            }
            this.text.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
            this.text.setText(text);
        }

        public boolean isPlayingTTS() {
            return ((int) ttsButton.getTag() == R.drawable.stop_icon);
        }

        public void setIsPlayingTTS(boolean playingTTS) {
            if(playingTTS) {
                ttsButton.setImageResource(R.drawable.stop_icon);
                ttsButton.setTag(R.drawable.stop_icon);
            }else{
                ttsButton.setImageResource(R.drawable.sound_icon);
                ttsButton.setTag(R.drawable.sound_icon);
            }
        }

        public void showErrorMessageDialog(CustomLocale sourceLanguage){
            final View editDialogLayout = activity.getLayoutInflater().inflate(R.layout.dialog_error, null);

            final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity, R.style.MyThemeOverlay_MaterialComponents_MaterialAlertDialog);
            builder.setCancelable(true);

            AlertDialog dialog = builder.create();
            dialog.setView(editDialogLayout, 0, Tools.convertDpToPixels(activity, 16), 0, 0);
            dialog.show();

            TextView textView = editDialogLayout.findViewById(R.id.textView);
            MaterialButton okButton = editDialogLayout.findViewById(R.id.ok_button);

            //textView.setText(activity.getResources().getText(R.string.error_download));
            textView.setText(activity.getString(R.string.error_message, sourceLanguage.getDisplayName()));

            okButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                }
            });
        }
    }

    private boolean showActions(MessageHolder holder) {
        if (holder.message == null || !holder.container.isAttachedToWindow()
                || activity.isFinishing() || activity.isDestroyed()) {
            return false;
        }

        if (actionsDialog != null) {
            actionsDialog.dismiss();
        }

        MessageActionsDialog dialog = MessageActionsDialog.forCard(activity, holder.container, holder.message, showOriginalTranscriptionMsg);
        if (dialog == null) {
            return false;
        }

        actionsDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (actionsDialog == dialog) {
                actionsDialog = null;
            }
        });
        dialog.show();
        return true;
    }

    private void dismissActionsFor(@NonNull RecyclerView.ViewHolder holder) {
        if (actionsDialog != null && holder instanceof MessageHolder
                && actionsDialog.isFor(((MessageHolder) holder).container)) {
            actionsDialog.dismiss();
        }
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        dismissActionsFor(holder);
        super.onViewDetachedFromWindow(holder);
    }

    private static void startFullScreenTextActivity(Context context, String text, CustomLocale language) {
        Intent intent = new Intent(context, FullScreenTextActivity.class);
        intent.putExtra(FullScreenTextActivity.EXTRA_TEXT, text);
        intent.putExtra(FullScreenTextActivity.EXTRA_LANGUAGE, language);
        context.startActivity(intent);
    }

    public interface Callback {
        void onFirstItemAdded();
        void onTTSButtonClick(GuiMessage message, boolean play);
    }
}
