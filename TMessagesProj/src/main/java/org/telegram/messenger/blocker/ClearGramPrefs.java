package org.telegram.messenger.blocker;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * Client-side comfort, clutter-removal, speed, and privacy preferences for AuraGram.
 *
 * Core family-safety and AI moderation guardrails remain compiled-in inside ClearGramBlocker.
 */
public final class ClearGramPrefs {

    private static final String PREFS_NAME = "auragram_client_prefs_v1";
    public static final String KEY_CUSTOM_GEMINI_KEY = "custom_gemini_api_key";

    public static final String KEY_HIDE_SPONSORED = "hide_sponsored_messages";
    public static final String KEY_HIDE_PREMIUM_UPSELLS = "hide_premium_upsells";
    public static final String KEY_DOWNLOAD_SPEED_BOOST = "download_speed_boost";
    public static final String KEY_DISABLE_ANIMATED_MEDIA = "disable_animated_stickers_emoji";
    public static final String KEY_DISABLE_CAMERA_PREVIEW = "disable_attach_camera_preview";
    public static final String KEY_HIDE_PHONE_NUMBER = "hide_phone_number";
    public static final String KEY_HIDE_TYPING_STATUS = "hide_typing_status";
    public static final String KEY_CONFIRM_BEFORE_SEND = "confirm_before_send";
    public static final String KEY_SHOW_SECONDS = "show_seconds_in_time";
    public static final String KEY_SHOW_PROFILE_ID_DC = "show_profile_id_dc";
    public static final String KEY_DOUBLE_TAP_REPLY = "double_tap_to_reply";
    public static final String KEY_USE_SYSTEM_FONT = "use_system_font";

    private ClearGramPrefs() {}

    private static SharedPreferences getPrefs() {
        Context ctx = ApplicationLoader.applicationContext;
        return ctx != null ? ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) : null;
    }

    public static boolean getBool(String key, boolean defVal) {
        SharedPreferences p = getPrefs();
        return p != null ? p.getBoolean(key, defVal) : defVal;
    }

    public static boolean toggle(String key, boolean defVal) {
        boolean next = !getBool(key, defVal);
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(key, next).apply();
        }
        return next;
    }

    public static boolean hideSponsoredMessages() {
        return getBool(KEY_HIDE_SPONSORED, true);
    }

    public static boolean hidePremiumUpsells() {
        return getBool(KEY_HIDE_PREMIUM_UPSELLS, true);
    }

    public static boolean downloadSpeedBoost() {
        return getBool(KEY_DOWNLOAD_SPEED_BOOST, true);
    }

    public static boolean disableAnimatedStickersEmoji() {
        return getBool(KEY_DISABLE_ANIMATED_MEDIA, true);
    }

    public static boolean disableAttachCameraPreview() {
        return getBool(KEY_DISABLE_CAMERA_PREVIEW, true);
    }

    public static boolean hidePhoneNumber() {
        return getBool(KEY_HIDE_PHONE_NUMBER, true);
    }

    public static boolean hideTypingStatus() {
        return getBool(KEY_HIDE_TYPING_STATUS, true);
    }

    public static boolean confirmBeforeSending() {
        return getBool(KEY_CONFIRM_BEFORE_SEND, true);
    }

    public static boolean showSecondsInTime() {
        return getBool(KEY_SHOW_SECONDS, true);
    }

    public static boolean showProfileIdAndDc() {
        return getBool(KEY_SHOW_PROFILE_ID_DC, true);
    }

    public static boolean doubleTapToReply() {
        return getBool(KEY_DOUBLE_TAP_REPLY, true);
    }

    public static boolean useSystemFont() {
        return getBool(KEY_USE_SYSTEM_FONT, true);
    }

    public static String getCustomGeminiKey() {
        SharedPreferences p = getPrefs();
        return p != null ? p.getString(KEY_CUSTOM_GEMINI_KEY, "") : "";
    }

    public static void setCustomGeminiKey(String key) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_CUSTOM_GEMINI_KEY, key != null ? key.trim() : "").apply();
        }
    }
}
