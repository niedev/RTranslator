package nie.translator.rtranslator.tools.gui.messages;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import nie.translator.rtranslator.R;

final class MessageActionsDialog extends Dialog {
    private final View card;

    @Nullable
    static MessageActionsDialog forCard(Activity activity, View card, GuiMessage message, boolean showTranscriptionCopy) {
        Rect visible = new Rect();
        if (!card.getLocalVisibleRect(visible) || visible.isEmpty()) return null;

        // Only capture pixels the user can see, even for a very tall message.
        Bitmap image = Bitmap.createBitmap(visible.width(), visible.height(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.translate(-visible.left, -visible.top);
        card.draw(canvas);

        int[] screen = new int[2];
        card.getLocationOnScreen(screen);
        visible.offset(screen[0], screen[1]);
        return new MessageActionsDialog(activity, card, message, visible, image, showTranscriptionCopy);
    }

    private MessageActionsDialog(Activity activity, View card, GuiMessage message,
                                 Rect boundsOnScreen, Bitmap image, boolean showTranscriptionCopy) {
        super(activity);
        this.card = card;
        setOwnerActivity(activity);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setTitle(" ");
        setCancelable(true);

        ActionLayout layout = new ActionLayout(activity, boundsOnScreen, image, message.isMine());
        layout.setOnClickListener(v -> dismiss());
        setContentView(layout);
        bindCopy(layout.menu.findViewById(R.id.message_actions_copy), message.getMessage().getText(), true);
        bindCopy(layout.menu.findViewById(R.id.message_actions_copy_transcription), message.getMessage().getTextToTranslate(), showTranscriptionCopy);

        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.50f);
        window.setWindowAnimations(0);
    }

    private void bindCopy(Button button, String value, boolean visible) {
        button.setVisibility(visible ? View.VISIBLE : View.GONE);
        if(visible) {
            boolean available = !TextUtils.isEmpty(value);
            button.setEnabled(available);
            button.setAlpha(available ? 1f : .38f);
            if (available) {
                button.setOnClickListener(v -> {
                    ClipboardManager clipboard = (ClipboardManager)
                            v.getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText(button.getText(), value));
                    dismiss();
                });
            }
        }
    }

    boolean isFor(View view) {
        return card == view;
    }

    @Override
    protected void onStart() {
        super.onStart();
        Rect visibleArea = new Rect();
        card.getWindowVisibleDisplayFrame(visibleArea);
        getWindow().setLayout(visibleArea.width(), visibleArea.height());
        // Keep the row's dimensions while the dialog displays its preview.
        card.setVisibility(View.INVISIBLE);
    }

    @Override
    protected void onStop() {
        card.setVisibility(View.VISIBLE);
        super.onStop();
    }

    private static final class ActionLayout extends ViewGroup {
        private final View menu;
        private final ImageView preview;
        private final Rect anchor;
        private final boolean sent;
        private final int gap;
        private final int[] location = new int[2];

        ActionLayout(Context context, Rect anchor, Bitmap image, boolean sent) {
            super(context);
            this.anchor = anchor;
            this.sent = sent;
            gap = Math.round(8 * getResources().getDisplayMetrics().density);
            setFitsSystemWindows(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

            preview = new ImageView(context);
            preview.setScaleType(ImageView.ScaleType.FIT_XY);
            preview.setImageBitmap(image);
            preview.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(preview);

            menu = LayoutInflater.from(context).inflate(R.layout.dialog_message_actions, this, false);
            addView(menu);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(
                    MeasureSpec.getSize(widthSpec),
                    MeasureSpec.getSize(heightSpec)
            );
        }

        private static int exact(float size) {
            return MeasureSpec.makeMeasureSpec(Math.max(1, Math.round(size)), MeasureSpec.EXACTLY);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            getLocationOnScreen(location);
            int left = getPaddingLeft() + gap;
            int right = getWidth() - getPaddingRight() - gap;
            int top = getPaddingTop() + gap;
            int bottom = getHeight() - getPaddingBottom() - gap;
            int usableWidth = Math.max(1, right - left);
            int usableHeight = Math.max(1, bottom - top);

            // Start with all the space on the requested side of the original bubble.
            // "anchor" is in screen coordinates; left and right are local to this layout.
            int sideSpace = sent
                    ? anchor.left - location[0] - left - gap
                    : right - (anchor.right - location[0]) - gap;

            int sideWidth = Math.max(1, Math.min(sideSpace, usableWidth - gap - 1));
            measureMenu(sideWidth, usableHeight);

            if (!bothLabelsFit()) {
                // When expanding, leave at least 48dp for the message preview.
                int minPreviewWidth = Math.round(48 * getResources().getDisplayMetrics().density);
                int low = sideWidth;
                int high = Math.max(sideWidth, usableWidth - gap - minPreviewWidth);

                while (low < high) {
                    int middle = low + (high - low) / 2;
                    measureMenu(middle, usableHeight);

                    if (bothLabelsFit()) {
                        high = middle;
                    } else {
                        low = middle + 1;
                    }
                }
                measureMenu(low, usableHeight);
            }

            // A scale of 1 keeps the original bubble size.
            int remainingWidth = Math.max(1, usableWidth - menu.getMeasuredWidth() - gap);
            float scale = Math.min(1f, Math.min(
                    (float) remainingWidth / anchor.width(),
                    (float) usableHeight / anchor.height()
            ));
            preview.measure(exact(anchor.width() * scale), exact(anchor.height() * scale));
            int pw = preview.getMeasuredWidth(), ph = preview.getMeasuredHeight();
            int mw = menu.getMeasuredWidth(), mh = menu.getMeasuredHeight();

            // Preserve the outer edge of the original bubble when it must shrink.
            int px = sent
                    ? clamp(anchor.right - location[0] - pw, left + mw + gap, right - pw)
                    : clamp(anchor.left - location[0], left, right - pw - gap - mw);
            int centerY = anchor.centerY() - location[1];
            int py = clamp(centerY - ph / 2, top, bottom - ph);
            int mx = sent ? px - gap - mw : px + pw + gap;
            int my = clamp(centerY - mh / 2, top, bottom - mh);
            preview.layout(px, py, px + pw, py + ph);
            menu.layout(mx, my, mx + mw, my + mh);
        }

        private static int clamp(int value, int min, int max) {
            return Math.max(min, Math.min(value, max));
        }

        private void measureMenu(int width, int maxHeight) {
            menu.measure(
                    MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST)
            );
            // Resolve the child text layouts before checking for truncation.
            menu.layout(0, 0, menu.getMeasuredWidth(), menu.getMeasuredHeight());
        }

        private boolean labelFits(int buttonId) {
            Button button = menu.findViewById(buttonId);
            if (button.getVisibility() == View.GONE) return true;

            android.text.Layout layout = button.getLayout();
            if (layout == null) return false;

            int lines = layout.getLineCount();
            if (lines < 1 || lines > 2) return false;
            if (layout.getEllipsisCount(lines - 1) > 0) return false;
            if (lines == 1) return true;

            // Accept the second line only if it starts at a legal break
            // for the label's language.
            java.text.BreakIterator breaks =
                    java.text.BreakIterator.getLineInstance(button.getTextLocale());
            breaks.setText(layout.getText().toString());
            return breaks.isBoundary(layout.getLineStart(1));
        }

        private boolean bothLabelsFit() {
            return labelFits(R.id.message_actions_copy)
                    && labelFits(R.id.message_actions_copy_transcription);
        }
    }
}
