package com.wristtube.app;

import android.content.Context;

/** Tiny two-language switch (Simplified Chinese default, English optional). */
public class I18n {
    private static volatile boolean english = false;

    private I18n() {
    }

    public static void init(Context ctx) {
        if (ctx == null) return;
        try {
            english = new Prefs(ctx).english();
        } catch (Throwable ignored) {
        }
    }

    public static boolean isEnglish() {
        return english;
    }

    public static void setEnglish(Context ctx, boolean en) {
        english = en;
        if (ctx != null) {
            try {
                new Prefs(ctx).setEnglish(en);
            } catch (Throwable ignored) {
            }
        }
    }

    /** zh is the original Chinese copy; en is the English copy. */
    public static String t(String zh, String en) {
        return english ? en : zh;
    }
}
