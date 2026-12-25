package dngsoftware.acerfid.ui;

import android.app.Dialog;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.Window;
import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import dngsoftware.acerfid.R;

public final class Dialogs {
    private Dialogs() {}

    public static void confirm(AppCompatActivity activity, @StringRes int title, CharSequence message,
                        @StringRes int action, Runnable onConfirm) {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(colored(activity, activity.getString(title), R.color.primary_brand))
                .setMessage(colored(activity, message, R.color.text_main))
                .setPositiveButton(action, (d, which) -> onConfirm.run())
                .setNegativeButton(R.string.cancel, null)
                .create();
        show(activity, dialog);
        int buttonColor = ContextCompat.getColor(activity, R.color.primary_brand);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(buttonColor);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(buttonColor);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.color.background_alt);
        }
    }

    public static Dialog fullScreen(AppCompatActivity activity, View content) {
        Dialog dialog = new Dialog(activity, R.style.Theme_AceRFID);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setContentView(content);
        return dialog;
    }

    /** Shows a dialog that closes with its activity. Uses the dialog's dismiss listener. */
    public static void show(AppCompatActivity activity, Dialog dialog) {
        LifecycleEventObserver observer = (source, event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) dialog.dismiss();
        };
        activity.getLifecycle().addObserver(observer);
        dialog.setOnDismissListener(d -> activity.getLifecycle().removeObserver(observer));
        dialog.show();
    }

    private static CharSequence colored(AppCompatActivity activity, CharSequence text, @ColorRes int color) {
        SpannableString result = new SpannableString(text);
        result.setSpan(new ForegroundColorSpan(ContextCompat.getColor(activity, color)), 0, text.length(), 0);
        return result;
    }
}
