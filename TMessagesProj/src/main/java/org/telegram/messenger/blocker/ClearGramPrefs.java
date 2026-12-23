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
    public static final String KEY_HIDE_ALL_CHATS_TAB = "hide_all_chats_tab";
    public static final String KEY_BOTTOM_FOLDER_TABS = "bottom_folder_tabs";
    public static final String KEY_FOLDER_ICONS_ONLY = "folder_icons_only";
    public static final String KEY_ENABLE_HIDDEN_VAULT = "enable_hidden_vault";
    public static final String KEY_UNLIMITED_PINS = "unlimited_local_pins";

    private static final String KEY_VAULT_PREFIX = "vault_";
    private static final String KEY_VAULT_TITLE_PREFIX = "vault_title_";
    private static final String KEY_VAULT_SECRET_HASH = "vault_secret_sha256";
    private static final String KEY_LOCAL_PIN_PREFIX = "lpin_";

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

    // --- Extended Tabs, Folders, Vault & Unlimited Pins (all toggleable) ---

    public static boolean hideAllChatsTab() {
        return getBool(KEY_HIDE_ALL_CHATS_TAB, false);
    }

    public static boolean bottomFolderTabs() {
        return getBool(KEY_BOTTOM_FOLDER_TABS, false);
    }

    public static boolean folderIconsOnly() {
        return getBool(KEY_FOLDER_ICONS_ONLY, false);
    }

    public static boolean enableHiddenVault() {
        return getBool(KEY_ENABLE_HIDDEN_VAULT, true);
    }

    public static boolean unlimitedPins() {
        return getBool(KEY_UNLIMITED_PINS, true);
    }

    public static String getFolderIconLabel(org.telegram.messenger.MessagesController.DialogFilter filter) {
        if (filter == null || filter.isDefault()) {
            return "\uD83D\uDCAC"; // 💬 All Chats
        }
        String name = filter.name != null ? filter.name.trim() : "";
        // If user already started folder name with an emoji, use that first symbol
        if (!name.isEmpty()) {
            int firstCp = name.codePointAt(0);
            if (firstCp > 0x2600) {
                int len = Character.charCount(firstCp);
                return name.substring(0, len);
            }
        }
        String lower = name.toLowerCase(java.util.Locale.US);
        if (lower.contains("study") || lower.contains("rev") || lower.contains("math")
                || lower.contains("phys") || lower.contains("ict") || lower.contains("edu")
                || lower.contains("class") || lower.contains("exam") || lower.contains("school")) {
            return "\uD83D\uDCDA"; // 📚
        }
        if (lower.contains("work") || lower.contains("job") || lower.contains("office") || lower.contains("dev")) {
            return "\uD83D\uDCBC"; // 💼
        }
        if (lower.contains("fam") || lower.contains("home")) {
            return "\uD83C\uDFE0"; // 🏠
        }
        if (lower.contains("news") || lower.contains("channel")) {
            return "\uD83D\uDCE2"; // 📢
        }
        if (lower.contains("group") || lower.contains("chat")) {
            return "\uD83D\uDC65"; // 👥
        }
        if (lower.contains("bot")) {
            return "\uD83E\uDD16"; // 🤖
        }
        if (lower.contains("unread")) {
            return "\uD83D\uDCE9"; // 📩
        }
        if ((filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_CHANNELS) != 0
                && (filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_GROUPS) == 0) {
            return "\uD83D\uDCE2"; // 📢
        }
        if ((filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_GROUPS) != 0
                && (filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_CONTACTS) == 0) {
            return "\uD83D\uDC65"; // 👥
        }
        if ((filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_BOTS) != 0
                && (filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_CONTACTS) == 0) {
            return "\uD83E\uDD16"; // 🤖
        }
        if ((filter.flags & org.telegram.messenger.MessagesController.DIALOG_FILTER_FLAG_CONTACTS) != 0) {
            return "\uD83D\uDC64"; // 👤
        }
        return "\uD83D\uDCC1"; // 📁
    }

    // --- Hidden / Archived Vault ---

    public static void addToVault(int account, long dialogId, String title) {
        SharedPreferences p = getPrefs();
        if (p == null || dialogId == 0) return;
        String safeTitle = (title != null && !title.isEmpty()) ? title : ("Chat " + dialogId);
        p.edit()
                .putBoolean(KEY_VAULT_PREFIX + account + "_" + dialogId, true)
                .putString(KEY_VAULT_TITLE_PREFIX + account + "_" + dialogId, safeTitle)
                .apply();
    }

    public static void removeFromVault(int account, long dialogId) {
        SharedPreferences p = getPrefs();
        if (p == null || dialogId == 0) return;
        p.edit()
                .remove(KEY_VAULT_PREFIX + account + "_" + dialogId)
                .remove(KEY_VAULT_TITLE_PREFIX + account + "_" + dialogId)
                .apply();
    }

    public static boolean isInVault(int account, long dialogId) {
        if (!enableHiddenVault() || dialogId == 0) return false;
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_VAULT_PREFIX + account + "_" + dialogId, false);
    }

    public static java.util.List<ClearGramBlocker.WhitelistEntry> getVaultedEntries(int account) {
        java.util.List<ClearGramBlocker.WhitelistEntry> out = new java.util.ArrayList<>();
        SharedPreferences p = getPrefs();
        if (p == null) return out;
        String prefix = KEY_VAULT_PREFIX + account + "_";
        for (java.util.Map.Entry<String, ?> e : p.getAll().entrySet()) {
            if (e.getKey() != null && e.getKey().startsWith(prefix) && Boolean.TRUE.equals(e.getValue())) {
                try {
                    long did = Long.parseLong(e.getKey().substring(prefix.length()));
                    String title = p.getString(KEY_VAULT_TITLE_PREFIX + account + "_" + did, "Chat " + did);
                    out.add(new ClearGramBlocker.WhitelistEntry(did, title, 0L, 0L));
                } catch (NumberFormatException ignore) {
                }
            }
        }
        java.util.Collections.sort(out, java.util.Comparator.comparing(x -> x.title.toLowerCase(java.util.Locale.US)));
        return out;
    }

    // --- Unlimited Local Pins ---

    public static void setLocalPin(int account, long dialogId, boolean pinned) {
        SharedPreferences p = getPrefs();
        if (p == null || dialogId == 0) return;
        String key = KEY_LOCAL_PIN_PREFIX + account + "_" + dialogId;
        if (pinned) {
            p.edit().putLong(key, System.currentTimeMillis()).apply();
        } else {
            p.edit().remove(key).apply();
        }
    }

    public static long getLocalPinTime(int account, long dialogId) {
        if (!unlimitedPins() || dialogId == 0) return 0L;
        SharedPreferences p = getPrefs();
        return p != null ? p.getLong(KEY_LOCAL_PIN_PREFIX + account + "_" + dialogId, 0L) : 0L;
    }

    public static boolean isLocallyPinned(int account, long dialogId) {
        return getLocalPinTime(account, dialogId) > 0L;
    }

    // --- WhatsApp-Style Secret Code for Hidden Chat Vault ---

    private static String sha256(String raw) {
        if (raw == null) return "";
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(("auragram_vault_salt_v1:" + raw.trim()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b & 0xff));
            }
            return hex.toString();
        } catch (Throwable e) {
            return raw.trim();
        }
    }

    public static boolean hasVaultSecretCode() {
        SharedPreferences p = getPrefs();
        String h = p != null ? p.getString(KEY_VAULT_SECRET_HASH, "") : "";
        return h != null && !h.isEmpty();
    }

    public static void setVaultSecretCode(String secretCode) {
        SharedPreferences p = getPrefs();
        if (p == null) return;
        if (secretCode == null || secretCode.trim().isEmpty()) {
            p.edit().remove(KEY_VAULT_SECRET_HASH).apply();
        } else {
            p.edit().putString(KEY_VAULT_SECRET_HASH, sha256(secretCode)).apply();
        }
    }

    public static boolean matchesVaultSecretCode(String input) {
        if (input == null || input.trim().isEmpty()) return false;
        SharedPreferences p = getPrefs();
        if (p == null) return false;
        String stored = p.getString(KEY_VAULT_SECRET_HASH, "");
        return !stored.isEmpty() && stored.equals(sha256(input));
    }
}
