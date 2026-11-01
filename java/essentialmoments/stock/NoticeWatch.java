package essentialmoments.stock;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds and hides the port's start-up "Software notice" whatever way it is shown (tags EMWin, EMNotice).
 *
 * NoticeGuard only sees dialogs shown through Dialog.show(). This watcher looks at every window of the app (WindowManagerGlobal's root views, a hidden field read by reflection) a few times
 * after the app starts and after every activity resume, and at the content of every resumed activity. A window or activity whose text holds one of the notice's phrases is made invisible and
 * touch-through (a window), or finished (an activity). Every window is logged once with its class and its first texts, so the log shows what the notice really is.
 */
public final class NoticeWatch {
    private static final String TAG = "EMWin";
    // software notice title, "do not pay", "update on Coolapk", the author's name
    private static final String[] KEYS = {"\u8f6f\u4ef6\u8bf4\u660e", "\u5207\u52ff\u4ed8\u8d39", "\u66f4\u65b0\u8bf7\u5230\u9177\u5b89", "\u6211\u7684\u5929\u554a"};
    private static final long[] DELAYS = {300, 1000, 2000, 3000, 4000, 5000, 6000, 8000, 10000};

    private static boolean started;
    private static Handler handler;
    private static boolean unreadableLogged;
    private static final Map<View, Boolean> seen = Collections.synchronizedMap(new IdentityHashMap<View, Boolean>());

    private NoticeWatch() {}

    public static synchronized void start(Context context) {
        if (started) {
            return;
        }
        try {
            Context app = context == null ? null : context.getApplicationContext();
            if (!(app instanceof Application)) {
                return;
            }
            started = true;
            handler = new Handler(Looper.getMainLooper());
            ((Application) app).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityResumed(Activity activity) {
                    Log.i(TAG, "resumed " + activity.getClass().getName());
                    checkActivity(activity);
                    schedule();
                }

                @Override
                public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                    Log.i(TAG, "created " + activity.getClass().getName());
                }

                @Override
                public void onActivityStarted(Activity activity) {}

                @Override
                public void onActivityPaused(Activity activity) {}

                @Override
                public void onActivityStopped(Activity activity) {}

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

                @Override
                public void onActivityDestroyed(Activity activity) {}
            });
            schedule();
        } catch (Throwable e) {
            Log.w(TAG, "watch not started", e);
        }
    }

    private static void schedule() {
        for (long d : DELAYS) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    scan();
                }
            }, d);
        }
    }

    private static void checkActivity(Activity activity) {
        try {
            View root = activity.getWindow().getDecorView();
            if (contains(root, 0)) {
                Log.i(TAG, "notice activity finished: " + activity.getClass().getName());
                activity.finish();
            }
        } catch (Throwable e) {
            Log.w(TAG, "activity check failed", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void scan() {
        try {
            Class<?> c = Class.forName("android.view.WindowManagerGlobal");
            Object global = c.getMethod("getInstance").invoke(null);
            Field f = c.getDeclaredField("mViews");
            f.setAccessible(true);
            List<View> roots;
            synchronized (global) {
                roots = new ArrayList<>((List<View>) f.get(global));
            }
            for (View root : roots) {
                inspect(root);
            }
        } catch (Throwable e) {
            if (!unreadableLogged) {
                unreadableLogged = true;
                Log.w(TAG, "windows not readable: " + e);
            }
        }
    }

    private static void inspect(View root) {
        boolean first = seen.put(root, Boolean.TRUE) == null;
        boolean notice = contains(root, 0);
        if (first) {
            StringBuilder texts = new StringBuilder();
            collect(root, texts, 0);
            Log.i(TAG, "window " + root.getClass().getName() + " ctx=" + root.getContext().getClass().getSimpleName() + " texts=[" + texts + "]");
        }
        if (notice && root.getAlpha() != 0f) {
            neutralise(root);
        }
    }

    private static void neutralise(View root) {
        try {
            root.setAlpha(0f);
            root.setVisibility(View.INVISIBLE);
            if (root.getLayoutParams() instanceof WindowManager.LayoutParams) {
                WindowManager.LayoutParams lp = (WindowManager.LayoutParams) root.getLayoutParams();
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                lp.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
                lp.dimAmount = 0f;
                ((WindowManager) root.getContext().getSystemService(Context.WINDOW_SERVICE)).updateViewLayout(root, lp);
            }
            Log.i(TAG, "EMNotice: software notice window hidden (" + root.getClass().getName() + ")");
        } catch (Throwable e) {
            Log.w(TAG, "hide failed", e);
        }
    }

    private static void collect(View view, StringBuilder out, int depth) {
        if (view == null || depth > 24 || out.length() > 220) {
            return;
        }
        if (view instanceof TextView) {
            CharSequence t = ((TextView) view).getText();
            if (t != null && t.length() > 0) {
                if (out.length() > 0) {
                    out.append(" | ");
                }
                String s = t.toString().replace('\n', ' ');
                out.append(s.length() > 40 ? s.substring(0, 40) : s);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out, depth + 1);
            }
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
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (contains(g.getChildAt(i), depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }
}
