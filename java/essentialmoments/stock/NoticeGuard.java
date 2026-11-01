package essentialmoments.stock;

import android.app.Dialog;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;

/**
 * Hides the start-up "Software notice" dialog of the port (title \u8f6f\u4ef6\u8bf4\u660e: author, Coolapk update note, "free software, do not pay") without having to find its text in the code.
 *
 * Patch 87 calls afterShow(dialog) right after every Dialog.show() of the app. When the shown window contains one of the notice's phrases it is made invisible at once and dismissed, so its
 * listeners still run and the camera flow goes on. Any other dialog is left alone. Tag EMNotice.
 */
public final class NoticeGuard {
    private static final String TAG = "EMNotice";
    // software notice title, "do not pay", "update on Coolapk", the author's name
    private static final String[] KEYS = {"\u8f6f\u4ef6\u8bf4\u660e", "\u5207\u52ff\u4ed8\u8d39", "\u66f4\u65b0\u8bf7\u5230\u9177\u5b89", "\u6211\u7684\u5929\u554a"};

    private NoticeGuard() {}

    public static void afterShow(final Dialog dialog) {
        try {
            if (dialog == null || dialog.getWindow() == null) {
                return;
            }
            if (hide(dialog)) {
                return;
            }
            // the content of some dialogs is filled in a moment after show()
            dialog.getWindow().getDecorView().postDelayed(new Runnable() {
                @Override
                public void run() {
                    hide(dialog);
                }
            }, 80);
        } catch (Throwable e) {
            Log.w(TAG, "check failed", e);
        }
    }

    private static boolean hide(final Dialog dialog) {
        try {
            Window window = dialog.getWindow();
            if (window == null) {
                return false;
            }
            View root = window.getDecorView();
            if (!contains(root, 0)) {
                return false;
            }
            Log.i(TAG, "software notice dialog hidden");
            root.setAlpha(0f);
            window.setDimAmount(0f);
            window.setWindowAnimations(0);
            root.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        dialog.dismiss();
                    } catch (Throwable e) {
                        Log.w(TAG, "dismiss failed", e);
                    }
                }
            });
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "hide failed", e);
            return false;
        }
    }

    private static boolean contains(View view, int depth) {
        if (view == null || depth > 24) {
            return false;
        }
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null) {
                String s = text.toString();
                for (String key : KEYS) {
                    if (s.contains(key)) {
                        return true;
                    }
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (contains(group.getChildAt(i), depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }
}
