package org.telegram.messenger.blocker;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * AuraGram immutable family-safety policy engine & server-clock 24-hour trust manager.
 *
 * Core protection rules are compiled-in to keep the messaging experience family-safe,
 * kid-friendly, and distraction-free.
 */
public final class ClearGramBlocker {

    // Compiled-in, non-disableable policy flags
    public static final boolean BLOCK_GLOBAL_SEARCH = true;
    public static final boolean BLOCK_JOIN_NEW_CHATS = true;
    public static final boolean BLOCK_SIMILAR_CHANNELS = true;
    public static final boolean BLOCK_STORIES = true;
    public static final boolean BLOCK_INLINE_BOTS = true;
    public static final boolean BLOCK_IN_APP_BROWSER = true;
    public static final boolean FORCE_SENSITIVE_FILTER_ON = true;
    public static final boolean TEXT_ONLY_NON_WHITELISTED_CHATS = true;
    public static final boolean HIDE_PROXY_SPONSOR = true;
    public static final long WHITELIST_COOLDOWN_SECONDS = 24L * 60L * 60L; // 24 hours (AI verified)
    public static final long FALLBACK_COOLDOWN_SECONDS = 48L * 60L * 60L;  // 48 hours (AI unavailable fallback)

    private static final String PREFS_NAME = "auragram_shield_v1";
    private static final String KEY_WL_PREFIX = "wl_";
    private static final String KEY_PENDING_PREFIX = "pending_";
    private static final String KEY_TITLE_PREFIX = "title_";
    private static final String KEY_AI_JOIN_OK_PREFIX = "ai_join_ok_";
    private static final String KEY_AI_HARD_BLOCK_PREFIX = "ai_hard_block_v2_";
    private static final String KEY_AI_BLOCK_TITLE_PREFIX = "ai_block_title_";

    // Known media/GIF/image inline search bots
    private static final Set<String> BLOCKED_MEDIA_BOTS = new HashSet<>();
    static {
        Collections.addAll(BLOCKED_MEDIA_BOTS,
                "gif", "pic", "vid", "bing", "tenor", "giphy", "ya", "coub", "img",
                "imagebot", "gifbot", "picbot", "videobot", "yandex", "pinterestbot");
    }

    // Explicit NSFW & suggestive ("non-sexual but hot pics") phrase substrings
    private static final String[] BLOCKED_SUBSTRINGS = new String[] {
            // Explicit / porn / adult
            "porn", "nsfw", "hentai", "onlyfans", "chaturbate", "xvideos", "pornhub",
            "xnxx", "redtube", "brazzers", "xhamster", "spankbang", "youporn", "tube8",
            "nude", "nudes", "naked", "sextape", "sexvideo", "sexchat", "sexvideos",
            "erotic", "erotica", "fetish", "bdsm", "camgirl", "camgirls", "stripper",
            "blowjob", "handjob", "cumshot", "orgasm", "masturbat", "horny", "nude leaks",
            "onlyfan", "fansly", "playboy", "penthouse", "adultonly", "adult only",
            "desimms", "desi mms", "indianmms", "indian mms", "mmsleak", "mms leak",
            "bhabhi", "hotbhabhi", "hot bhabhi",
            "hot aunty", "hotaunty", "aunty hot", "bhabhi hot", "hotdesi", "hot desi",
            "desisex", "desi sex", "indiansex", "indian sex", "xxxvideo", "xxxvideos",
            "xxxpics", "xxxpic", "sexypics", "sexypic", "sexygirl", "sexygirls",
            "sexyvideo", "sexyvideos", "sexyactress", "sexymodel", "sexybabe",
            // Suggestive / "non-sexual but hot pics" triggers
            "hotpics", "hot pics", "hotpic", "hot pic", "hotgirls", "hot girls",
            "hotgirl", "hot girl", "hotbabes", "hot babes", "hotbabe", "hot babe",
            "hotmodels", "hot models", "hotmodel", "hot model", "hotactress", "hot actress",
            "hotactresses", "hot actresses", "hotreels", "hot reels", "hotvideos", "hot videos",
            "hotvideo", "hot video", "hotdance", "hot dance", "hotsaree", "hot saree",
            "sareehot", "saree hot", "hotstatus", "hot status", "hotchicks", "hot chicks",
            "sexy pics", "sexy pic", "sexy girl", "sexy girls", "sexy actress", "sexy model",
            "sexy models", "sexy reels", "sexy dance", "sexy saree", "sexy video", "sexy videos",
            "bikini", "lingerie", "cleavage", "thirsttrap", "thirst trap", "booty",
            "waifu", "ecchi", "ahegao", "glamourgirls", "glamour girls", "instamodels",
            "insta models", "modelpics", "model pics", "actresspics", "actress pics",
            "actressgallery", "actress gallery", "actresshot", "actress hot", "actressnavel",
            "saree navel", "hotties", "crushpics", "crush pics", "boobs",
            "pussy", "milf", "slut", "whore", "escort", "callgirl", "call girl",
            "onlyfans leaks", "tango live", "tangolive", "stripchat", "bongacams", "livejasmin",
            "18+ only", "18plus", "21+ only"
    };

    // Short tokens matched with strict word boundaries (avoiding academic words like "Ass." / "oral" / "analysis")
    private static final Pattern WORD_BOUNDARY_PATTERN = Pattern.compile(
            "(^|[^a-z0-9])(xxx|sex|fap|cum|tits|cock|dick|anal|boob|hot18|mms|jav|av18|p0rn|pr0n|s3x)([^a-z0-9]|$)",
            Pattern.CASE_INSENSITIVE
    );

    public static final class WhitelistEntry {
        public final long dialogId;
        public final String title;
        public final long unlockServerTimeSec; // 0 if already active
        public final long remainingSec;        // 0 if already active

        public WhitelistEntry(long dialogId, String title, long unlockServerTimeSec, long remainingSec) {
            this.dialogId = dialogId;
            this.title = title;
            this.unlockServerTimeSec = unlockServerTimeSec;
            this.remainingSec = remainingSec;
        }
    }

    private ClearGramBlocker() {}

    private static SharedPreferences getPrefs() {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) {
            return null;
        }
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Uses Telegram's MTProto server-synced UTC clock so changing the Android system clock
     * cannot bypass the 24-hour whitelist cooldown.
     */
    public static long getTrustedServerTimeSec(int account) {
        try {
            int serverTime = ConnectionsManager.getInstance(account).getCurrentTime();
            if (serverTime > 1700000000) {
                return serverTime & 0xFFFFFFFFL;
            }
        } catch (Throwable ignore) {
        }
        return System.currentTimeMillis() / 1000L;
    }

    public static String normalizeText(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return "";
        }
        String lower = raw.toLowerCase(Locale.US);
        // Normalize common separators while keeping + for 18+
        return lower.replace('_', ' ').replace('-', ' ').replace('.', ' ').replace('/', ' ');
    }

    public static boolean matchesBlockedKeywords(String text) {
        if (TextUtils.isEmpty(text)) {
            return false;
        }
        String norm = normalizeText(text);
        String compact = norm.replace(" ", "");
        for (String kw : BLOCKED_SUBSTRINGS) {
            if (norm.contains(kw)) {
                return true;
            }
            // Only match space-stripped compact form for longer explicit compound terms (>= 6 chars)
            if (kw.length() >= 6 && !kw.contains(" ") && compact.contains(kw)) {
                return true;
            }
        }
        return WORD_BOUNDARY_PATTERN.matcher(norm).find();
    }

    public static boolean hasSensitiveRestriction(ArrayList<TLRPC.RestrictionReason> reasons) {
        if (reasons == null || reasons.isEmpty()) {
            return false;
        }
        for (int i = 0; i < reasons.size(); i++) {
            TLRPC.RestrictionReason r = reasons.get(i);
            if (r != null && "sensitive".equalsIgnoreCase(r.reason)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isChatHardBlocked(int account, TLRPC.Chat chat) {
        if (chat == null) {
            return false;
        }
        SharedPreferences prefs = getPrefs();
        if (prefs != null && prefs.getBoolean(KEY_AI_HARD_BLOCK_PREFIX + account + "_" + chat.id, false)) {
            return true;
        }
        if (hasSensitiveRestriction(chat.restriction_reason)) {
            return true;
        }
        if (matchesBlockedKeywords(chat.title)) {
            return true;
        }
        if (matchesBlockedKeywords(chat.username)) {
            return true;
        }
        if (chat.usernames != null) {
            for (int i = 0; i < chat.usernames.size(); i++) {
                TLRPC.TL_username u = chat.usernames.get(i);
                if (u != null && matchesBlockedKeywords(u.username)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isUserOrBotHardBlocked(int account, TLRPC.User user) {
        if (user == null) {
            return false;
        }
        if (hasSensitiveRestriction(user.restriction_reason)) {
            return true;
        }
        if (user.bot) {
            String uname = user.username != null ? user.username.toLowerCase(Locale.US) : "";
            if (BLOCKED_MEDIA_BOTS.contains(uname)) {
                return true;
            }
            if (matchesBlockedKeywords(user.username)
                    || matchesBlockedKeywords(user.first_name)
                    || matchesBlockedKeywords(user.last_name)) {
                return true;
            }
            if (user.usernames != null) {
                for (int i = 0; i < user.usernames.size(); i++) {
                    TLRPC.TL_username u = user.usernames.get(i);
                    if (u != null) {
                        String alt = u.username != null ? u.username.toLowerCase(Locale.US) : "";
                        if (BLOCKED_MEDIA_BOTS.contains(alt) || matchesBlockedKeywords(alt)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public static boolean isDialogHardBlocked(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        MessagesController mc = MessagesController.getInstance(account);
        if (dialogId < 0) {
            return isChatHardBlocked(account, mc.getChat(-dialogId));
        } else {
            return isUserOrBotHardBlocked(account, mc.getUser(dialogId));
        }
    }

    private static String wlKey(int account, long dialogId) {
        return KEY_WL_PREFIX + account + "_" + dialogId;
    }

    private static String pendingKey(int account, long dialogId) {
        return KEY_PENDING_PREFIX + account + "_" + dialogId;
    }

    private static String titleKey(int account, long dialogId) {
        return KEY_TITLE_PREFIX + account + "_" + dialogId;
    }

    /**
     * Promotes any pending whitelist request whose 24-hour server-clock timer has elapsed.
     */
    public static synchronized void syncPendingWhitelists(int account) {
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return;
        }
        long now = getTrustedServerTimeSec(account);
        String prefix = KEY_PENDING_PREFIX + account + "_";
        Map<String, ?> all = prefs.getAll();
        SharedPreferences.Editor editor = null;
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (key != null && key.startsWith(prefix) && entry.getValue() instanceof Long) {
                long unlockAt = (Long) entry.getValue();
                if (now >= unlockAt) {
                    try {
                        long dialogId = Long.parseLong(key.substring(prefix.length()));
                        if (editor == null) {
                            editor = prefs.edit();
                        }
                        editor.remove(key);
                        if (!isDialogHardBlocked(account, dialogId)) {
                            editor.putBoolean(wlKey(account, dialogId), true);
                        }
                    } catch (NumberFormatException ignore) {
                    }
                }
            }
        }
        if (editor != null) {
            editor.apply();
        }
    }

    public static boolean isWhitelisted(int account, long dialogId) {
        if (dialogId >= 0) {
            return true;
        }
        if (isDialogHardBlocked(account, dialogId)) {
            return false;
        }
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return false;
        }
        if (prefs.getBoolean(wlKey(account, dialogId), false)) {
            return true;
        }
        long unlockAt = prefs.getLong(pendingKey(account, dialogId), 0L);
        if (unlockAt > 0L) {
            long now = getTrustedServerTimeSec(account);
            if (now >= unlockAt) {
                prefs.edit()
                        .remove(pendingKey(account, dialogId))
                        .putBoolean(wlKey(account, dialogId), true)
                        .apply();
                return true;
            }
        }
        return false;
    }

    public static long getPendingUnlockRemainingSec(int account, long dialogId) {
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return 0L;
        }
        long unlockAt = prefs.getLong(pendingKey(account, dialogId), 0L);
        if (unlockAt <= 0L) {
            return 0L;
        }
        long now = getTrustedServerTimeSec(account);
        if (now >= unlockAt) {
            // Auto-promote
            isWhitelisted(account, dialogId);
            return 0L;
        }
        return unlockAt - now;
    }

    /**
     * Queues a server-clock cooldown (default 24h when AI verified, or 48h when AI is unavailable).
     * Returns null on success, or an error message if denied.
     */
    public static String requestWhitelist(int account, long dialogId, String title) {
        return requestWhitelistWithDuration(account, dialogId, title, WHITELIST_COOLDOWN_SECONDS);
    }

    public static String requestWhitelistWithDuration(int account, long dialogId, String title, long cooldownSeconds) {
        if (dialogId >= 0) {
            return "1-on-1 DMs already allow media.";
        }
        TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
        if (isChatHardBlocked(account, chat)) {
            return "Denied: This community is restricted by AuraGram Safety Shield and cannot be added to Trusted Groups.";
        }
        if (isWhitelisted(account, dialogId)) {
            return "This chat is already whitelisted.";
        }
        long remaining = getPendingUnlockRemainingSec(account, dialogId);
        if (remaining > 0L) {
            return "Already pending — unlocks in " + formatDuration(remaining) + ".";
        }
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return "Storage unavailable.";
        }
        long unlockAt = getTrustedServerTimeSec(account) + cooldownSeconds;
        String safeTitle = !TextUtils.isEmpty(title) ? title : (chat != null && !TextUtils.isEmpty(chat.title) ? chat.title : ("Chat " + (-dialogId)));
        prefs.edit()
                .putLong(pendingKey(account, dialogId), unlockAt)
                .putString(titleKey(account, dialogId), safeTitle)
                .apply();
        return null;
    }

    /**
     * Auto-approves a verified educational group (Combined Maths / Physics / ICT / Revision 2026-2027)
     * when Gemini AI is unavailable, provided zero restricted keywords are present.
     */
    public static String approveWhitelistImmediately(int account, long dialogId, String title) {
        if (dialogId >= 0) {
            return null;
        }
        TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
        if (isChatHardBlocked(account, chat)) {
            return "Denied: Restricted by AuraGram Safety Shield.";
        }
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return "Storage unavailable.";
        }
        String safeTitle = !TextUtils.isEmpty(title) ? title : (chat != null && !TextUtils.isEmpty(chat.title) ? chat.title : ("Chat " + (-dialogId)));
        prefs.edit()
                .remove(pendingKey(account, dialogId))
                .putBoolean(wlKey(account, dialogId), true)
                .putString(titleKey(account, dialogId), safeTitle)
                .apply();
        return null;
    }

    public static void cancelPendingWhitelist(int account, long dialogId) {
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return;
        }
        prefs.edit().remove(pendingKey(account, dialogId)).apply();
    }

    public static void removeWhitelist(int account, long dialogId) {
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return;
        }
        prefs.edit()
                .remove(wlKey(account, dialogId))
                .remove(pendingKey(account, dialogId))
                .apply();
    }

    public static List<WhitelistEntry> getWhitelistedEntries(int account) {
        syncPendingWhitelists(account);
        List<WhitelistEntry> result = new ArrayList<>();
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return result;
        }
        String prefix = KEY_WL_PREFIX + account + "_";
        Map<String, ?> all = prefs.getAll();
        MessagesController mc = MessagesController.getInstance(account);
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (key != null && key.startsWith(prefix) && Boolean.TRUE.equals(entry.getValue())) {
                try {
                    long dialogId = Long.parseLong(key.substring(prefix.length()));
                    TLRPC.Chat chat = mc.getChat(-dialogId);
                    String title = chat != null && !TextUtils.isEmpty(chat.title)
                            ? chat.title
                            : prefs.getString(titleKey(account, dialogId), "Chat " + (-dialogId));
                    result.add(new WhitelistEntry(dialogId, title, 0L, 0L));
                } catch (NumberFormatException ignore) {
                }
            }
        }
        Collections.sort(result, Comparator.comparing(e -> e.title.toLowerCase(Locale.US)));
        return result;
    }

    public static List<WhitelistEntry> getPendingEntries(int account) {
        syncPendingWhitelists(account);
        List<WhitelistEntry> result = new ArrayList<>();
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return result;
        }
        long now = getTrustedServerTimeSec(account);
        String prefix = KEY_PENDING_PREFIX + account + "_";
        Map<String, ?> all = prefs.getAll();
        MessagesController mc = MessagesController.getInstance(account);
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (key != null && key.startsWith(prefix) && entry.getValue() instanceof Long) {
                try {
                    long dialogId = Long.parseLong(key.substring(prefix.length()));
                    long unlockAt = (Long) entry.getValue();
                    long remaining = Math.max(0L, unlockAt - now);
                    if (remaining > 0L) {
                        TLRPC.Chat chat = mc.getChat(-dialogId);
                        String title = chat != null && !TextUtils.isEmpty(chat.title)
                                ? chat.title
                                : prefs.getString(titleKey(account, dialogId), "Chat " + (-dialogId));
                        result.add(new WhitelistEntry(dialogId, title, unlockAt, remaining));
                    }
                } catch (NumberFormatException ignore) {
                }
            }
        }
        Collections.sort(result, Comparator.comparingLong(e -> e.remainingSec));
        return result;
    }

    public static String formatDuration(long seconds) {
        if (seconds <= 0) {
            return "Ready";
        }
        long hours = seconds / 3600L;
        long mins = (seconds % 3600L) / 60L;
        if (hours > 0) {
            return hours + "h " + mins + "m";
        }
        long secs = seconds % 60L;
        return mins + "m " + secs + "s";
    }

    /**
     * Media policy:
     *  - 1-on-1 DMs with non-blocked users -> ALLOWED
     *  - Channels & non-whitelisted groups -> BLOCKED (text-only mode)
     *  - Whitelisted non-blocked groups/channels -> ALLOWED
     */
    public static boolean isDialogMediaAllowed(int account, long dialogId) {
        if (!TEXT_ONLY_NON_WHITELISTED_CHATS) {
            return true;
        }
        if (dialogId == 0) {
            return true;
        }
        if (dialogId > 0) {
            TLRPC.User user = MessagesController.getInstance(account).getUser(dialogId);
            return !isUserOrBotHardBlocked(account, user);
        }
        // dialogId < 0 => group / supergroup / channel
        TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
        if (isChatHardBlocked(account, chat)) {
            return false;
        }
        return isWhitelisted(account, dialogId);
    }

    public static boolean isChatMediaAllowed(int account, TLRPC.Chat chat) {
        if (chat == null) {
            return true;
        }
        return isDialogMediaAllowed(account, -chat.id);
    }

    /**
     * Checks whether a FileLoader parentObject should be blocked from downloading.
     * - Allows ClearGramAiScanner's own thumbnail fetches.
     * - Allows normal group & channel profile photos (blocks only hard-blocked chats).
     * - Allows Gemini-approved photos in non-whitelisted groups/channels.
     * - Blocks videos, GIFs, stickers, and unapproved/flagged photos in non-whitelisted chats.
     */
    public static boolean shouldBlockFileDownload(int account, Object parentObject) {
        if (parentObject == null || parentObject == ClearGramAiScanner.SCAN_PARENT_TAG) {
            return false;
        }
        if (parentObject instanceof MessageObject) {
            MessageObject mo = (MessageObject) parentObject;
            long did = mo.getDialogId();
            if (!isDialogMediaAllowed(account, did)) {
                if (isDialogHardBlocked(account, did)) {
                    return true;
                }
                if (mo.messageOwner != null && isVisualMedia(mo.messageOwner.media)) {
                    return true;
                }
            }
        } else if (parentObject instanceof TLRPC.Chat) {
            TLRPC.Chat chat = (TLRPC.Chat) parentObject;
            if (isChatHardBlocked(account, chat)) {
                return true;
            }
        } else if (parentObject instanceof TLRPC.User) {
            TLRPC.User user = (TLRPC.User) parentObject;
            if (isUserOrBotHardBlocked(account, user)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true if the MessageMedia contains any visual/suggestive media (photos, videos,
     * GIFs, stickers, round videos, webpage previews with images/videos, paid media, stories, games).
     * Plain voice messages, audio files, and non-image/non-video documents (e.g., PDFs) return false.
     */
    public static boolean isVisualMedia(TLRPC.MessageMedia media) {
        if (media == null || media instanceof TLRPC.TL_messageMediaEmpty) {
            return false;
        }
        if (media instanceof TLRPC.TL_messageMediaPhoto
                || media instanceof TLRPC.TL_messageMediaPaidMedia
                || media instanceof TLRPC.TL_messageMediaStory
                || media instanceof TLRPC.TL_messageMediaStory_layer162
                || media instanceof TLRPC.TL_messageMediaGame
                || media instanceof TLRPC.TL_messageMediaVideoStream
                || media instanceof TLRPC.TL_messageMediaVideo_layer45) {
            return true;
        }
        if (media instanceof TLRPC.TL_messageMediaWebPage) {
            TLRPC.TL_messageMediaWebPage wp = (TLRPC.TL_messageMediaWebPage) media;
            if (wp.webpage != null) {
                return wp.webpage.photo != null || wp.webpage.document != null || !TextUtils.isEmpty(wp.webpage.embed_url);
            }
            return false;
        }
        if (media instanceof TLRPC.TL_messageMediaDocument) {
            TLRPC.Document doc = media.document;
            if (doc == null) {
                return true;
            }
            String mime = doc.mime_type != null ? doc.mime_type.toLowerCase(Locale.US) : "";
            if (mime.startsWith("image/") || mime.startsWith("video/") || mime.contains("webp") || mime.contains("tgsticker") || mime.contains("x-tgsticker")) {
                return true;
            }
            if (doc.attributes != null) {
                for (int i = 0; i < doc.attributes.size(); i++) {
                    TLRPC.DocumentAttribute attr = doc.attributes.get(i);
                    if (attr instanceof TLRPC.TL_documentAttributeVideo
                            || attr instanceof TLRPC.TL_documentAttributeImageSize
                            || attr instanceof TLRPC.TL_documentAttributeAnimated
                            || attr instanceof TLRPC.TL_documentAttributeSticker) {
                        return true;
                    }
                }
            }
            // If it has embedded thumbnails and isn't audio/voice/pdf, block visual preview
            if (doc.thumbs != null && !doc.thumbs.isEmpty() && !mime.startsWith("audio/")) {
                return true;
            }
            return false;
        }
        return false;
    }

    private static String describeBlockedMedia(TLRPC.MessageMedia media) {
        if (media instanceof TLRPC.TL_messageMediaPhoto) {
            return "[Photo paused by AuraGram — trust group (24h) to view]";
        }
        if (media instanceof TLRPC.TL_messageMediaPaidMedia) {
            return "[Paid media filtered by AuraGram]";
        }
        if (media instanceof TLRPC.TL_messageMediaStory || media instanceof TLRPC.TL_messageMediaStory_layer162) {
            return "[Story hidden by AuraGram]";
        }
        if (media instanceof TLRPC.TL_messageMediaWebPage) {
            return "[Link preview paused by AuraGram]";
        }
        if (media instanceof TLRPC.TL_messageMediaDocument && media.document != null) {
            String mime = media.document.mime_type != null ? media.document.mime_type.toLowerCase(Locale.US) : "";
            if (mime.startsWith("video/")) {
                return "[Video paused by AuraGram — trust group (24h) to view]";
            }
            if (mime.startsWith("image/")) {
                return "[Image paused by AuraGram — trust group (24h) to view]";
            }
            return "[Media paused by AuraGram — trust group (24h) to view]";
        }
        return "[Media paused by AuraGram — trust group (24h) to view]";
    }

    /**
     * Non-destructively returns a sanitized in-memory copy of a TLRPC.Message when the chat is
     * unverified (media paused until AI 10-message audit + 24h trust cooldown) or matches keywords.
     * Zero Gemini API calls are made while scrolling.
     */
    public static TLRPC.Message sanitizeMessageForDisplay(int account, TLRPC.Message original) {
        if (original == null || !(original instanceof TLRPC.TL_message)) {
            return original;
        }
        long dialogId = MessageObject.getDialogId(original);
        boolean mediaBlocked = !isDialogMediaAllowed(account, dialogId);
        boolean textKeywordBlocked = (dialogId < 0) && !isWhitelisted(account, dialogId) && matchesBlockedKeywords(original.message);
        boolean stripMedia = mediaBlocked && isVisualMedia(original.media);

        if (!stripMedia && !textKeywordBlocked) {
            return original;
        }

        TLRPC.TL_message copy = shallowCopyMessage(original);
        if (stripMedia) {
            String label = describeBlockedMedia(original.media);
            copy.media = new TLRPC.TL_messageMediaEmpty();
            copy.grouped_id = 0;
            copy.invert_media = false;
            copy.flags &= ~512; // clear media flag bit if set
            if (textKeywordBlocked) {
                copy.message = "[Message filtered by AuraGram Safety Shield]";
                copy.entities = new ArrayList<>();
            } else if (TextUtils.isEmpty(copy.message)) {
                copy.message = label;
                copy.entities = new ArrayList<>();
            } else {
                copy.message = copy.message + "\n" + label;
            }
        } else if (textKeywordBlocked) {
            copy.message = "[Message filtered by AuraGram Safety Shield]";
            copy.entities = new ArrayList<>();
        }
        return copy;
    }

    private static TLRPC.TL_message shallowCopyMessage(TLRPC.Message src) {
        TLRPC.TL_message dst = new TLRPC.TL_message();
        dst.id = src.id;
        dst.from_id = src.from_id;
        dst.from_boosts_applied = src.from_boosts_applied;
        dst.peer_id = src.peer_id;
        dst.saved_peer_id = src.saved_peer_id;
        dst.date = src.date;
        dst.expire_date = src.expire_date;
        dst.action = src.action;
        dst.message = src.message;
        dst.media = src.media;
        dst.flags = src.flags;
        dst.flags2 = src.flags2;
        dst.mentioned = src.mentioned;
        dst.media_unread = src.media_unread;
        dst.out = src.out;
        dst.unread = src.unread;
        dst.entities = src.entities != null ? new ArrayList<>(src.entities) : new ArrayList<>();
        dst.via_bot_name = src.via_bot_name;
        dst.reply_markup = src.reply_markup;
        dst.views = src.views;
        dst.forwards = src.forwards;
        dst.replies = src.replies;
        dst.edit_date = src.edit_date;
        dst.silent = src.silent;
        dst.post = src.post;
        dst.from_scheduled = src.from_scheduled;
        dst.legacy = src.legacy;
        dst.reactions_are_possible = src.reactions_are_possible;
        dst.edit_hide = src.edit_hide;
        dst.pinned = src.pinned;
        dst.fwd_from = src.fwd_from;
        dst.via_bot_id = src.via_bot_id;
        dst.via_business_bot_id = src.via_business_bot_id;
        dst.reply_to = src.reply_to;
        dst.post_author = src.post_author;
        dst.grouped_id = src.grouped_id;
        dst.reactions = src.reactions;
        dst.restriction_reason = src.restriction_reason;
        dst.ttl_period = src.ttl_period;
        dst.quick_reply_shortcut_id = src.quick_reply_shortcut_id;
        dst.effect = src.effect;
        dst.noforwards = src.noforwards;
        dst.invert_media = src.invert_media;
        dst.offline = src.offline;
        dst.video_processing_pending = src.video_processing_pending;
        dst.factcheck = src.factcheck;
        dst.report_delivery_until_date = src.report_delivery_until_date;
        dst.paid_message_stars = src.paid_message_stars;
        dst.suggested_post = src.suggested_post;
        dst.paid_suggested_post_stars = src.paid_suggested_post_stars;
        dst.paid_suggested_post_ton = src.paid_suggested_post_ton;
        dst.schedule_repeat_period = src.schedule_repeat_period;
        dst.summary_from_language = src.summary_from_language;
        dst.from_rank = src.from_rank;
        dst.guestchat_via_from = src.guestchat_via_from;
        dst.rich_message = src.rich_message;
        dst.send_state = src.send_state;
        dst.fwd_msg_id = src.fwd_msg_id;
        dst.attachPath = src.attachPath;
        dst.params = src.params;
        dst.pollMediaAttachPaths = src.pollMediaAttachPaths;
        dst.random_id = src.random_id;
        dst.local_id = src.local_id;
        dst.dialog_id = src.dialog_id;
        dst.ttl = src.ttl;
        dst.destroyTime = src.destroyTime;
        dst.destroyTimeMillis = src.destroyTimeMillis;
        dst.layer = src.layer;
        dst.seq_in = src.seq_in;
        dst.seq_out = src.seq_out;
        dst.with_my_score = src.with_my_score;
        dst.replyMessage = src.replyMessage;
        dst.reqId = src.reqId;
        dst.realId = src.realId;
        dst.stickerVerified = src.stickerVerified;
        dst.isThreadMessage = src.isThreadMessage;
        dst.originalLanguage = src.originalLanguage;
        dst.translatedToLanguage = src.translatedToLanguage;
        dst.translatedText = src.translatedText;
        return dst;
    }

    public static void markChatAiHardBlocked(int account, long chatId) {
        SharedPreferences prefs = getPrefs();
        if (prefs != null && chatId > 0) {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(chatId);
            String title = (chat != null && !TextUtils.isEmpty(chat.title)) ? chat.title : ("Chat " + chatId);
            prefs.edit()
                    .putBoolean(KEY_AI_HARD_BLOCK_PREFIX + account + "_" + chatId, true)
                    .putString(KEY_AI_BLOCK_TITLE_PREFIX + account + "_" + chatId, title)
                    .apply();
        }
    }

    public static void clearChatAiHardBlocked(int account, long chatId) {
        SharedPreferences prefs = getPrefs();
        if (prefs != null && chatId > 0) {
            prefs.edit()
                    .remove(KEY_AI_HARD_BLOCK_PREFIX + account + "_" + chatId)
                    .remove(KEY_AI_BLOCK_TITLE_PREFIX + account + "_" + chatId)
                    .apply();
        }
    }

    public static List<WhitelistEntry> getAiBlockedEntries(int account) {
        List<WhitelistEntry> result = new ArrayList<>();
        SharedPreferences prefs = getPrefs();
        if (prefs == null) {
            return result;
        }
        String prefix = KEY_AI_HARD_BLOCK_PREFIX + account + "_";
        Map<String, ?> all = prefs.getAll();
        MessagesController mc = MessagesController.getInstance(account);
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (key != null && key.startsWith(prefix) && Boolean.TRUE.equals(entry.getValue())) {
                try {
                    long chatId = Long.parseLong(key.substring(prefix.length()));
                    TLRPC.Chat chat = mc.getChat(chatId);
                    String title = (chat != null && !TextUtils.isEmpty(chat.title))
                            ? chat.title
                            : prefs.getString(KEY_AI_BLOCK_TITLE_PREFIX + account + "_" + chatId, "Chat " + chatId);
                    result.add(new WhitelistEntry(-chatId, title, 0L, 0L));
                } catch (NumberFormatException ignore) {
                }
            }
        }
        Collections.sort(result, Comparator.comparing(e -> e.title.toLowerCase(Locale.US)));
        return result;
    }

    public static void approveAiJoin(int account, long chatId) {
        SharedPreferences prefs = getPrefs();
        if (prefs != null && chatId > 0) {
            prefs.edit().putBoolean(KEY_AI_JOIN_OK_PREFIX + account + "_" + chatId, true).apply();
        }
    }

    public static boolean isAiJoinApproved(int account, long chatId) {
        SharedPreferences prefs = getPrefs();
        return prefs != null && chatId > 0 && prefs.getBoolean(KEY_AI_JOIN_OK_PREFIX + account + "_" + chatId, false);
    }

    public static void showBlockedToast(String message) {
        AndroidUtilities.runOnUIThread(() -> {
            Context ctx = ApplicationLoader.applicationContext;
            if (ctx != null) {
                Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
