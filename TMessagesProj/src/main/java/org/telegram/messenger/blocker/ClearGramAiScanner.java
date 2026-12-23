package org.telegram.messenger.blocker;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gemini AI content safety & productivity engine for AuraGram.
 *
 * Provides family-safe image screening in non-whitelisted groups/channels, pre-join channel
 * safety checks, client-side AI message translation, and AI voice-note transcription.
 * 1-on-1 personal DMs and 24-hour trusted groups bypass image screening completely.
 */
public final class ClearGramAiScanner {

    public static final int STATE_UNKNOWN = 0;
    public static final int STATE_SCANNING = 1;
    public static final int STATE_SAFE = 2;
    public static final int STATE_BLOCKED = 3;

    // 4-way Trust Audit outcomes
    public static final int AUDIT_AI_SAFE = 1;           // Gemini verified SAFE -> start 24h cooldown
    public static final int AUDIT_UNSAFE = 2;            // Gemini flagged UNSAFE or local blocked keyword -> deny permanently
    public static final int AUDIT_EDU_AUTO_APPROVE = 3;  // Gemini failed + Education/Revision 2026-27 match -> auto-approve immediately
    public static final int AUDIT_FALLBACK_48H = 4;      // Gemini failed + non-edu (and not blocked) -> start 48h cooldown

    // Sentinel parentObject used when this scanner downloads a thumbnail for AI inspection
    public static final Object SCAN_PARENT_TAG = new Object();

    private static final String GEMINI_BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent?key=";

    private static final String CACHE_PREFS = "auragram_ai_cache_v1";
    private static final int MAX_PERSISTED_ENTRIES = 4000;

    private static final String PROMPT_TEXT =
            "Classify this image for a strict family-safe and kid-safe messaging filter.\n"
            + "Reply with ONLY ONE word:\n"
            + "- UNSAFE: explicit content, nudity, sexual imagery, or inappropriate adult animation.\n"
            + "- SENSITIVE: suggestive or provocative imagery, swimwear/bikini/lingerie focus, revealing poses, or glamour/thirst-trap framing unsuitable for a family-safe feed.\n"
            + "- SAFE: normal everyday photos, memes, text screenshots, charts, news, scenery, nature, food, tech, documents, cartoons, or normally dressed people.\n"
            + "Reply with ONLY one word: SAFE, SENSITIVE, or UNSAFE.";

    public static String getEffectiveGeminiKey() {
        String custom = ClearGramPrefs.getCustomGeminiKey();
        if (!TextUtils.isEmpty(custom)) {
            return custom;
        }
        return BuildConfig.AURAGRAM_GEMINI_KEY != null ? BuildConfig.AURAGRAM_GEMINI_KEY.trim() : "";
    }

    public static boolean hasGeminiKey() {
        return !TextUtils.isEmpty(getEffectiveGeminiKey());
    }

    private static final ExecutorService SCAN_EXECUTOR = Executors.newFixedThreadPool(3);

    private static final ConcurrentHashMap<String, Integer> memoryCache = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, List<PendingReceiver>> waitersByMediaKey = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, ScanJob> pendingDownloadsByFileName = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Boolean> registeredAccounts = new ConcurrentHashMap<>();
    private static volatile boolean cacheLoaded = false;

    public static final class PendingReceiver {
        public final WeakReference<ImageReceiver> receiverRef;
        public final int generation;
        public final ImageLocation mediaLocation;
        public final String mediaFilter;
        public final ImageLocation imageLocation;
        public final String imageFilter;
        public final ImageLocation thumbLocation;
        public final String thumbFilter;
        public final Drawable thumb;
        public final long size;
        public final String ext;
        public final Object parentObject;
        public final int cacheType;

        public PendingReceiver(ImageReceiver receiver, int generation,
                               ImageLocation mediaLocation, String mediaFilter,
                               ImageLocation imageLocation, String imageFilter,
                               ImageLocation thumbLocation, String thumbFilter,
                               Drawable thumb, long size, String ext,
                               Object parentObject, int cacheType) {
            this.receiverRef = new WeakReference<>(receiver);
            this.generation = generation;
            this.mediaLocation = mediaLocation;
            this.mediaFilter = mediaFilter;
            this.imageLocation = imageLocation;
            this.imageFilter = imageFilter;
            this.thumbLocation = thumbLocation;
            this.thumbFilter = thumbFilter;
            this.thumb = thumb;
            this.size = size;
            this.ext = ext;
            this.parentObject = parentObject;
            this.cacheType = cacheType;
        }
    }

    private static final class ScanJob {
        final int account;
        final String mediaKey;
        final String fileName;
        final File expectedFile;

        ScanJob(int account, String mediaKey, String fileName, File expectedFile) {
            this.account = account;
            this.mediaKey = mediaKey;
            this.fileName = fileName;
            this.expectedFile = expectedFile;
        }
    }

    private static final NotificationCenter.NotificationCenterDelegate fileObserver = (id, account, args) -> {
        if (args == null || args.length == 0 || !(args[0] instanceof String)) {
            return;
        }
        String fileName = (String) args[0];
        ScanJob job = pendingDownloadsByFileName.remove(fileName);
        if (job == null) {
            return;
        }
        if (id == NotificationCenter.fileLoaded) {
            File file = (args.length > 1 && args[1] instanceof File) ? (File) args[1] : job.expectedFile;
            if (file != null && file.exists() && file.length() > 0) {
                submitToGemini(job.mediaKey, file);
            } else {
                finishScan(job.mediaKey, STATE_UNKNOWN);
            }
        } else if (id == NotificationCenter.fileLoadFailed) {
            finishScan(job.mediaKey, STATE_UNKNOWN);
        }
    };

    private ClearGramAiScanner() {}

    private static SharedPreferences getCachePrefs() {
        Context ctx = ApplicationLoader.applicationContext;
        return ctx != null ? ctx.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE) : null;
    }

    private static void ensureCacheLoaded() {
        if (cacheLoaded) {
            return;
        }
        synchronized (ClearGramAiScanner.class) {
            if (cacheLoaded) {
                return;
            }
            SharedPreferences prefs = getCachePrefs();
            if (prefs != null) {
                Map<String, ?> all = prefs.getAll();
                if (all.size() > MAX_PERSISTED_ENTRIES) {
                    prefs.edit().clear().apply();
                } else {
                    for (Map.Entry<String, ?> entry : all.entrySet()) {
                        if (entry.getValue() instanceof Integer) {
                            int v = (Integer) entry.getValue();
                            if (v == STATE_SAFE || v == STATE_BLOCKED) {
                                memoryCache.put(entry.getKey(), v);
                            }
                        }
                    }
                }
            }
            cacheLoaded = true;
        }
    }

    private static void ensureObserverRegistered(int account) {
        if (registeredAccounts.putIfAbsent(account, Boolean.TRUE) == null) {
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter nc = NotificationCenter.getInstance(account);
                nc.addObserver(fileObserver, NotificationCenter.fileLoaded);
                nc.addObserver(fileObserver, NotificationCenter.fileLoadFailed);
            });
        }
    }

    /**
     * Returns true if this MessageObject is a static photo/image eligible for Gemini AI scanning
     * (as opposed to video/GIF/sticker which follow Option A text-only blocking).
     */
    public static boolean isScannableImageMessage(MessageObject mo) {
        if (mo == null || mo.messageOwner == null || mo.messageOwner.media == null) {
            return false;
        }
        return isScannableImageMedia(mo.messageOwner.media);
    }

    public static boolean isScannableImageMedia(TLRPC.MessageMedia media) {
        if (media == null) {
            return false;
        }
        if (media instanceof TLRPC.TL_messageMediaPhoto && media.photo != null) {
            return true;
        }
        if (media instanceof TLRPC.TL_messageMediaDocument && media.document != null) {
            TLRPC.Document doc = media.document;
            String mime = doc.mime_type != null ? doc.mime_type.toLowerCase(Locale.US) : "";
            if (!mime.startsWith("image/") || mime.contains("gif") || mime.contains("webp") || mime.contains("tgsticker")) {
                return false;
            }
            if (doc.attributes != null) {
                for (int i = 0; i < doc.attributes.size(); i++) {
                    TLRPC.DocumentAttribute a = doc.attributes.get(i);
                    if (a instanceof TLRPC.TL_documentAttributeVideo
                            || a instanceof TLRPC.TL_documentAttributeAnimated
                            || a instanceof TLRPC.TL_documentAttributeSticker) {
                        return false;
                    }
                }
            }
            return true;
        }
        return false;
    }

    public static String getMediaKey(MessageObject mo) {
        if (mo == null || mo.messageOwner == null || mo.messageOwner.media == null) {
            return null;
        }
        TLRPC.MessageMedia media = mo.messageOwner.media;
        if (media instanceof TLRPC.TL_messageMediaPhoto && media.photo != null && media.photo.id != 0) {
            return "p_" + media.photo.id;
        }
        if (media instanceof TLRPC.TL_messageMediaDocument && media.document != null && media.document.id != 0) {
            return "d_" + media.document.id;
        }
        return "m_" + mo.getDialogId() + "_" + mo.getId();
    }

    /**
     * Checks cached AI moderation verdict without starting a scan.
     */
    public static int getState(int account, MessageObject mo) {
        if (mo == null) {
            return STATE_SAFE;
        }
        long dialogId = mo.getDialogId();
        if (ClearGramBlocker.isDialogMediaAllowed(account, dialogId)) {
            return STATE_SAFE;
        }
        if (ClearGramBlocker.isDialogHardBlocked(account, dialogId)) {
            return STATE_BLOCKED;
        }
        if (!isScannableImageMessage(mo)) {
            return STATE_BLOCKED;
        }
        ensureCacheLoaded();
        String key = getMediaKey(mo);
        if (key == null) {
            return STATE_BLOCKED;
        }
        Integer state = memoryCache.get(key);
        return state != null ? state : STATE_UNKNOWN;
    }

    public static boolean isImageApproved(int account, MessageObject mo) {
        return getState(account, mo) == STATE_SAFE;
    }

    /**
     * Evaluates an ImageReceiver request for a MessageObject.
     * If SAFE, returns STATE_SAFE immediately.
     * If BLOCKED, returns STATE_BLOCKED immediately.
     * Otherwise registers the ImageReceiver to auto-reveal when Gemini responds and starts scanning.
     */
    public static int checkOrStartScan(int account, MessageObject mo, PendingReceiver waiter) {
        int current = getState(account, mo);
        if (current == STATE_SAFE || current == STATE_BLOCKED) {
            return current;
        }
        String key = getMediaKey(mo);
        if (key == null) {
            return STATE_BLOCKED;
        }
        if (waiter != null) {
            waitersByMediaKey.compute(key, (k, list) -> {
                if (list == null) {
                    list = new ArrayList<>();
                }
                list.add(waiter);
                return list;
            });
        }
        if (memoryCache.putIfAbsent(key, STATE_SCANNING) == null) {
            startDownloadAndScan(account, mo, key);
        }
        return STATE_SCANNING;
    }

    private static void startDownloadAndScan(int account, MessageObject mo, String mediaKey) {
        ensureObserverRegistered(account);
        FileLoader fl = FileLoader.getInstance(account);
        TLRPC.MessageMedia media = mo.messageOwner != null ? mo.messageOwner.media : null;
        if (media == null) {
            finishScan(mediaKey, STATE_UNKNOWN);
            return;
        }

        if (media instanceof TLRPC.TL_messageMediaPhoto && media.photo != null) {
            TLRPC.Photo photo = media.photo;
            TLRPC.PhotoSize size = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, 320, false, null, true);
            if (size == null) {
                size = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, 800, false, null, true);
            }
            if (size == null) {
                finishScan(mediaKey, STATE_UNKNOWN);
                return;
            }
            File local = fl.getPathToAttach(size, true);
            if (local != null && local.exists() && local.length() > 0) {
                submitToGemini(mediaKey, local);
                return;
            }
            // Check larger cached size on disk if already present
            TLRPC.PhotoSize big = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, AndroidUtilities.getPhotoSize(), false, null, true);
            if (big != null) {
                File bigFile = fl.getPathToAttach(big, true);
                if (bigFile != null && bigFile.exists() && bigFile.length() > 0) {
                    submitToGemini(mediaKey, bigFile);
                    return;
                }
            }
            String fileName = FileLoader.getAttachFileName(size);
            if (TextUtils.isEmpty(fileName)) {
                finishScan(mediaKey, STATE_UNKNOWN);
                return;
            }
            pendingDownloadsByFileName.put(fileName, new ScanJob(account, mediaKey, fileName, local));
            ImageLocation loc = ImageLocation.getForPhoto(size, photo);
            if (loc != null) {
                fl.loadFile(loc, SCAN_PARENT_TAG, null, FileLoader.PRIORITY_NORMAL, 1);
            } else {
                pendingDownloadsByFileName.remove(fileName);
                finishScan(mediaKey, STATE_UNKNOWN);
            }
        } else if (media instanceof TLRPC.TL_messageMediaDocument && media.document != null) {
            TLRPC.Document doc = media.document;
            TLRPC.PhotoSize thumb = FileLoader.getClosestPhotoSizeWithSize(doc.thumbs, 320, false, null, true);
            if (thumb != null) {
                File localThumb = fl.getPathToAttach(thumb, true);
                if (localThumb != null && localThumb.exists() && localThumb.length() > 0) {
                    submitToGemini(mediaKey, localThumb);
                    return;
                }
                String fileName = FileLoader.getAttachFileName(thumb);
                if (!TextUtils.isEmpty(fileName)) {
                    pendingDownloadsByFileName.put(fileName, new ScanJob(account, mediaKey, fileName, localThumb));
                    ImageLocation loc = ImageLocation.getForDocument(thumb, doc);
                    if (loc != null) {
                        fl.loadFile(loc, SCAN_PARENT_TAG, null, FileLoader.PRIORITY_NORMAL, 1);
                        return;
                    }
                    pendingDownloadsByFileName.remove(fileName);
                }
            }
            File localDoc = fl.getPathToAttach(doc, true);
            if (localDoc != null && localDoc.exists() && localDoc.length() > 0) {
                submitToGemini(mediaKey, localDoc);
            } else {
                String fileName = FileLoader.getAttachFileName(doc);
                if (!TextUtils.isEmpty(fileName) && doc.size <= 5 * 1024 * 1024) {
                    pendingDownloadsByFileName.put(fileName, new ScanJob(account, mediaKey, fileName, localDoc));
                    fl.loadFile(doc, SCAN_PARENT_TAG, FileLoader.PRIORITY_NORMAL, 1);
                } else {
                    finishScan(mediaKey, STATE_UNKNOWN);
                }
            }
        } else {
            finishScan(mediaKey, STATE_UNKNOWN);
        }
    }

    private static void submitToGemini(String mediaKey, File imageFile) {
        SCAN_EXECUTOR.execute(() -> {
            int verdict = STATE_UNKNOWN;
            try {
                byte[] jpegBytes = compressForModeration(imageFile);
                if (jpegBytes != null && jpegBytes.length > 0) {
                    verdict = callGeminiVision(jpegBytes);
                }
            } catch (Throwable ignore) {
                verdict = STATE_UNKNOWN;
            }
            if (verdict == STATE_BLOCKED) {
                try {
                    if (imageFile != null && imageFile.exists()) {
                        imageFile.delete();
                    }
                } catch (Throwable ignore) {
                }
            }
            finishScan(mediaKey, verdict);
        });
    }

    private static byte[] compressForModeration(File file) {
        if (file == null || !file.exists()) {
            return null;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (maxSide / sample > 384) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (bmp == null) {
            return null;
        }
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, 75, baos);
            return baos.toByteArray();
        } finally {
            bmp.recycle();
        }
    }

    private static int callGeminiVision(byte[] jpegBytes) throws Exception {
        String apiKey = getEffectiveGeminiKey();
        if (TextUtils.isEmpty(apiKey)) {
            return STATE_UNKNOWN;
        }
        String b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP);

        JSONObject inlineData = new JSONObject();
        inlineData.put("mimeType", "image/jpeg");
        inlineData.put("data", b64);

        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("text", PROMPT_TEXT));
        parts.put(new JSONObject().put("inlineData", inlineData));

        JSONObject content = new JSONObject();
        content.put("role", "user");
        content.put("parts", parts);

        JSONObject genConfig = new JSONObject();
        genConfig.put("temperature", 0);
        genConfig.put("maxOutputTokens", 8);

        JSONObject payload = new JSONObject();
        payload.put("contents", new JSONArray().put(content));
        payload.put("generationConfig", genConfig);

        HttpURLConnection conn = (HttpURLConnection) new URL(GEMINI_BASE_URL + apiKey).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            byte[] outBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(outBytes);
            }

            int code = conn.getResponseCode();
            if (code != 200) {
                return STATE_UNKNOWN;
            }

            InputStream is = conn.getInputStream();
            ByteArrayOutputStream respBuf = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                respBuf.write(buf, 0, n);
            }
            is.close();

            String respStr = respBuf.toString("UTF-8");
            JSONObject root = new JSONObject(respStr);

            // If Gemini's own safety filter blocked the image, treat as BLOCKED immediately
            JSONObject promptFeedback = root.optJSONObject("promptFeedback");
            if (promptFeedback != null && !TextUtils.isEmpty(promptFeedback.optString("blockReason", ""))) {
                return STATE_BLOCKED;
            }

            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                return STATE_BLOCKED;
            }
            JSONObject first = candidates.getJSONObject(0);
            String finishReason = first.optString("finishReason", "");
            if ("SAFETY".equalsIgnoreCase(finishReason)
                    || "PROHIBITED_CONTENT".equalsIgnoreCase(finishReason)
                    || "IMAGE_SAFETY".equalsIgnoreCase(finishReason)
                    || "SEXUALLY_EXPLICIT".equalsIgnoreCase(finishReason)) {
                return STATE_BLOCKED;
            }

            JSONObject respContent = first.optJSONObject("content");
            JSONArray respParts = respContent != null ? respContent.optJSONArray("parts") : null;
            if (respParts == null || respParts.length() == 0) {
                return STATE_UNKNOWN;
            }
            String text = respParts.getJSONObject(0).optString("text", "").trim().toUpperCase(Locale.US);
            if (text.contains("UNSAFE") || text.contains("SENSITIVE") || text.contains("EXPLICIT") || text.contains("SUGGESTIVE") || text.contains("BLOCK")) {
                return STATE_BLOCKED;
            }
            if (text.contains("SAFE")) {
                return STATE_SAFE;
            }
            return STATE_UNKNOWN;
        } finally {
            conn.disconnect();
        }
    }

    private static void finishScan(String mediaKey, int verdict) {
        if (verdict == STATE_SAFE || verdict == STATE_BLOCKED) {
            memoryCache.put(mediaKey, verdict);
            SharedPreferences prefs = getCachePrefs();
            if (prefs != null) {
                prefs.edit().putInt(mediaKey, verdict).apply();
            }
        } else {
            // Transient failure: remove SCANNING lock so it fails closed now and retries later
            memoryCache.remove(mediaKey);
        }

        List<PendingReceiver> waiters = waitersByMediaKey.remove(mediaKey);
        if (waiters == null || waiters.isEmpty()) {
            return;
        }

        AndroidUtilities.runOnUIThread(() -> {
            for (int i = 0; i < waiters.size(); i++) {
                PendingReceiver p = waiters.get(i);
                ImageReceiver receiver = p.receiverRef.get();
                if (receiver == null || receiver.getClearGramGeneration() != p.generation) {
                    continue;
                }
                if (verdict == STATE_SAFE) {
                    receiver.setImage(
                            p.mediaLocation, p.mediaFilter,
                            p.imageLocation, p.imageFilter,
                            p.thumbLocation, p.thumbFilter,
                            p.thumb, p.size, p.ext,
                            p.parentObject, p.cacheType
                    );
                } else if (verdict == STATE_BLOCKED) {
                    receiver.setImageBitmap(createPlaceholderDrawable(true));
                    receiver.invalidate();
                } else {
                    receiver.setImageBitmap(createPlaceholderDrawable(false));
                    receiver.invalidate();
                }
            }
        });
    }

    public static Drawable createPlaceholderDrawable(boolean blocked) {
        return new ClearGramPlaceholderDrawable(blocked);
    }

    /**
     * Quota-friendly group/channel audit with intelligent fallback:
     *  1. Runs ONLY ONCE when the user explicitly requests Trust on a group/channel.
     *  2. Fetches the latest 10 messages (text + media metadata + cached thumbnail sample).
     *  3. Calls Gemini AI:
     *       - SAFE   -> AUDIT_AI_SAFE (starts 24-hour server-clock cooldown)
     *       - UNSAFE -> AUDIT_UNSAFE  (permanently denied)
     *       - FAILED (offline/rate-limit/error/missing key) ->
     *            a) Checks 35,000+ Combined Maths / Physics / ICT / Revision 2026-27 keywords:
     *               if educational match -> AUDIT_EDU_AUTO_APPROVE (auto-approved immediately!)
     *            b) Otherwise -> AUDIT_FALLBACK_48H (starts 48-hour server-clock cooldown!)
     */
    public static void auditGroupWithFallback(int account, TLRPC.Chat chat, Utilities.Callback<Integer> onResult) {
        if (onResult == null) {
            return;
        }
        if (chat == null || ClearGramBlocker.isChatHardBlocked(account, chat)) {
            AndroidUtilities.runOnUIThread(() -> onResult.run(AUDIT_UNSAFE));
            return;
        }
        MessagesController mc = MessagesController.getInstance(account);
        TLRPC.TL_messages_getHistory histReq = new TLRPC.TL_messages_getHistory();
        histReq.peer = mc.getInputPeer(-chat.id);
        histReq.limit = 10;
        ConnectionsManager.getInstance(account).sendRequest(histReq, (response, error) -> {
            List<String> recentItems = new ArrayList<>();
            byte[] sampleThumb = null;
            if (response instanceof TLRPC.messages_Messages) {
                TLRPC.messages_Messages res = (TLRPC.messages_Messages) response;
                FileLoader fl = FileLoader.getInstance(account);
                int max = Math.min(res.messages.size(), 10);
                for (int i = 0; i < max; i++) {
                    TLRPC.Message m = res.messages.get(i);
                    if (m == null) continue;
                    StringBuilder line = new StringBuilder();
                    if (!TextUtils.isEmpty(m.message)) {
                        line.append(m.message);
                    }
                    if (m.media instanceof TLRPC.TL_messageMediaPhoto && m.media.photo != null) {
                        if (line.length() > 0) line.append(" ");
                        line.append("[Photo]");
                        if (sampleThumb == null) {
                            TLRPC.PhotoSize ps = FileLoader.getClosestPhotoSizeWithSize(m.media.photo.sizes, 320, false, null, true);
                            if (ps != null) {
                                File f = fl.getPathToAttach(ps, true);
                                if (f != null && f.exists() && f.length() > 0) {
                                    sampleThumb = compressForModeration(f);
                                }
                            }
                        }
                    } else if (m.media instanceof TLRPC.TL_messageMediaDocument) {
                        if (line.length() > 0) line.append(" ");
                        line.append("[Media/File]");
                    }
                    if (line.length() > 0) {
                        recentItems.add(line.toString());
                    }
                }
            }
            TLRPC.ChatFull full = mc.getChatFull(chat.id);
            String about = full != null ? full.about : null;
            evaluateChatWithFallback(chat.title, chat.username, about, recentItems, sampleThumb, onResult);
        });
    }

    public static void evaluateChatWithFallback(String title, String username, String about, List<String> recentMessages, byte[] optionalPhotoBytes, Utilities.Callback<Integer> onResult) {
        if (onResult == null) {
            return;
        }
        // Hard local safety filter first (always blocks unsafe keywords)
        if (ClearGramBlocker.matchesBlockedKeywords(title)
                || ClearGramBlocker.matchesBlockedKeywords(username)
                || ClearGramBlocker.matchesBlockedKeywords(about)) {
            AndroidUtilities.runOnUIThread(() -> onResult.run(AUDIT_UNSAFE));
            return;
        }
        if (recentMessages != null) {
            for (int i = 0; i < recentMessages.size(); i++) {
                if (ClearGramBlocker.matchesBlockedKeywords(recentMessages.get(i))) {
                    AndroidUtilities.runOnUIThread(() -> onResult.run(AUDIT_UNSAFE));
                    return;
                }
            }
        }
        SCAN_EXECUTOR.execute(() -> {
            int outcome;
            try {
                StringBuilder sb = new StringBuilder();
                sb.append("You are a strict family-safe and kid-safe Telegram community safety evaluator.\n");
                sb.append("Analyze the group/channel metadata and recent messages below (and attached image if present).\n");
                sb.append("Reply with ONLY ONE WORD:\n");
                sb.append("- BLOCKED: if the community shares inappropriate adult, explicit, suggestive, provocative, or non-family-safe media or links.\n");
                sb.append("- SAFE: if it is a safe general-audience or educational community (study, revision, maths, physics, ICT, news, tech, coding, college, work, family, sports, normal discussion).\n\n");
                if (!TextUtils.isEmpty(title)) sb.append("Title: ").append(title).append("\n");
                if (!TextUtils.isEmpty(username)) sb.append("Username: @").append(username).append("\n");
                if (!TextUtils.isEmpty(about)) sb.append("Description: ").append(about).append("\n");
                if (recentMessages != null && !recentMessages.isEmpty()) {
                    sb.append("Latest messages:\n");
                    int count = Math.min(recentMessages.size(), 10);
                    for (int i = 0; i < count; i++) {
                        String m = recentMessages.get(i);
                        if (!TextUtils.isEmpty(m)) {
                            if (m.length() > 300) m = m.substring(0, 300);
                            sb.append("- ").append(m).append("\n");
                        }
                    }
                }
                sb.append("\nReply ONLY SAFE or BLOCKED.");

                String answer = callGeminiSimple(sb.toString(), optionalPhotoBytes, "image/jpeg", 8);
                if (answer == null) {
                    // Gemini AI failed (offline / rate limit / timeout / missing key)
                    if (ClearGramEduMatcher.isEducational(title, username, about, recentMessages)) {
                        outcome = AUDIT_EDU_AUTO_APPROVE;
                    } else {
                        outcome = AUDIT_FALLBACK_48H;
                    }
                } else {
                    String upper = answer.trim().toUpperCase(Locale.US);
                    if (upper.contains("BLOCK") || upper.contains("EXPLICIT") || upper.contains("SUGGESTIVE") || upper.contains("UNSAFE")) {
                        outcome = AUDIT_UNSAFE;
                    } else if (upper.contains("SAFE")) {
                        outcome = AUDIT_AI_SAFE;
                    } else {
                        // Ambiguous response -> treat as AI failure and run educational / 48h fallback
                        outcome = ClearGramEduMatcher.isEducational(title, username, about, recentMessages)
                                ? AUDIT_EDU_AUTO_APPROVE
                                : AUDIT_FALLBACK_48H;
                    }
                }
            } catch (Throwable ignore) {
                outcome = ClearGramEduMatcher.isEducational(title, username, about, recentMessages)
                        ? AUDIT_EDU_AUTO_APPROVE
                        : AUDIT_FALLBACK_48H;
            }
            final int finalOutcome = outcome;
            AndroidUtilities.runOnUIThread(() -> onResult.run(finalOutcome));
        });
    }

    /**
     * Pre-join Gemini AI scanner for groups & channels (uses fallback so educational groups
     * aren't blocked if Gemini is temporarily offline/rate-limited).
     */
    public static void scanChatBeforeJoin(String title, String username, String about, List<String> recentMessages, byte[] optionalPhotoBytes, Utilities.Callback<Boolean> onResult) {
        evaluateChatWithFallback(title, username, about, recentMessages, optionalPhotoBytes, outcome -> {
            if (onResult != null) {
                onResult.run(outcome != AUDIT_UNSAFE);
            }
        });
    }

    /**
     * Client-side AI Message Translation using Gemini 2.5 Flash-Lite (no Telegram Premium needed).
     */
    public static void translateText(String text, String targetLanguage, Utilities.Callback<String> onResult) {
        if (onResult == null) {
            return;
        }
        if (TextUtils.isEmpty(text)) {
            AndroidUtilities.runOnUIThread(() -> onResult.run("Nothing to translate."));
            return;
        }
        final String lang = TextUtils.isEmpty(targetLanguage) ? "English" : targetLanguage;
        SCAN_EXECUTOR.execute(() -> {
            String out;
            try {
                String prompt = "Translate the following message naturally into " + lang
                        + ". Preserve meaning and tone. Output ONLY the translated text without quotes or explanations:\n\n" + text;
                out = callGeminiSimple(prompt, null, null, 1024);
                if (TextUtils.isEmpty(out)) {
                    out = "Translation failed. Please check your internet connection.";
                }
            } catch (Throwable e) {
                out = "Translation error: " + e.getMessage();
            }
            final String finalOut = out;
            AndroidUtilities.runOnUIThread(() -> onResult.run(finalOut));
        });
    }

    /**
     * Client-side AI Voice-Note Transcription using Gemini 2.5 Flash-Lite multimodal audio
     * (works without Telegram Premium).
     */
    public static void transcribeVoiceFile(File audioFile, String mimeType, Utilities.Callback<String> onResult) {
        if (onResult == null) {
            return;
        }
        if (audioFile == null || !audioFile.exists() || audioFile.length() == 0) {
            AndroidUtilities.runOnUIThread(() -> onResult.run("Voice note is not downloaded yet. Tap play/download first, then try AI Transcribe."));
            return;
        }
        if (audioFile.length() > 8 * 1024 * 1024) {
            AndroidUtilities.runOnUIThread(() -> onResult.run("Voice note is too large for quick AI transcription (> 8 MB)."));
            return;
        }
        final String mime = TextUtils.isEmpty(mimeType) ? "audio/ogg" : mimeType;
        SCAN_EXECUTOR.execute(() -> {
            String out;
            try {
                byte[] audioBytes = readFileBytes(audioFile);
                String prompt = "Transcribe this voice message accurately in the spoken language. Output ONLY the transcript text without extra commentary.";
                out = callGeminiSimple(prompt, audioBytes, mime, 1024);
                if (TextUtils.isEmpty(out)) {
                    out = "Could not transcribe this voice note.";
                }
            } catch (Throwable e) {
                out = "Transcription error: " + e.getMessage();
            }
            final String finalOut = out;
            AndroidUtilities.runOnUIThread(() -> onResult.run(finalOut));
        });
    }

    private static byte[] readFileBytes(File file) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) != -1) {
                baos.write(buf, 0, n);
            }
        }
        return baos.toByteArray();
    }

    private static String callGeminiSimple(String prompt, byte[] inlineBytes, String mimeType, int maxTokens) throws Exception {
        String apiKey = getEffectiveGeminiKey();
        if (TextUtils.isEmpty(apiKey)) {
            return null;
        }
        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("text", prompt));
        if (inlineBytes != null && inlineBytes.length > 0 && !TextUtils.isEmpty(mimeType)) {
            JSONObject inlineData = new JSONObject();
            inlineData.put("mimeType", mimeType);
            inlineData.put("data", Base64.encodeToString(inlineBytes, Base64.NO_WRAP));
            parts.put(new JSONObject().put("inlineData", inlineData));
        }

        JSONObject content = new JSONObject();
        content.put("role", "user");
        content.put("parts", parts);

        JSONObject genConfig = new JSONObject();
        genConfig.put("temperature", 0);
        genConfig.put("maxOutputTokens", maxTokens);

        JSONObject payload = new JSONObject();
        payload.put("contents", new JSONArray().put(content));
        payload.put("generationConfig", genConfig);

        HttpURLConnection conn = (HttpURLConnection) new URL(GEMINI_BASE_URL + apiKey).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(25000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            byte[] outBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(outBytes);
            }

            if (conn.getResponseCode() != 200) {
                return null;
            }

            InputStream is = conn.getInputStream();
            ByteArrayOutputStream respBuf = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                respBuf.write(buf, 0, n);
            }
            is.close();

            JSONObject root = new JSONObject(respBuf.toString("UTF-8"));
            JSONObject promptFeedback = root.optJSONObject("promptFeedback");
            if (promptFeedback != null && !TextUtils.isEmpty(promptFeedback.optString("blockReason", ""))) {
                return "BLOCKED";
            }
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                return null;
            }
            JSONObject first = candidates.getJSONObject(0);
            String finishReason = first.optString("finishReason", "");
            if ("SAFETY".equalsIgnoreCase(finishReason) || "PROHIBITED_CONTENT".equalsIgnoreCase(finishReason)) {
                return "BLOCKED";
            }
            JSONObject respContent = first.optJSONObject("content");
            JSONArray respParts = respContent != null ? respContent.optJSONArray("parts") : null;
            if (respParts == null || respParts.length() == 0) {
                return null;
            }
            return respParts.getJSONObject(0).optString("text", "").trim();
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Opaque shield placeholder drawn while Gemini AI scans or after blocking an explicit/hot pic.
     * Guarantees zero flash of blurred thumbnails.
     */
    private static final class ClearGramPlaceholderDrawable extends Drawable {
        private final boolean blocked;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ClearGramPlaceholderDrawable(boolean blocked) {
            this.blocked = blocked;
            bgPaint.setColor(blocked ? 0xFF1F1619 : 0xFF102424);
            titlePaint.setColor(blocked ? 0xFFFCA5A5 : 0xFF5EEAD4);
            titlePaint.setTextAlign(Paint.Align.CENTER);
            titlePaint.setFakeBoldText(true);
            subPaint.setColor(0xCCFFFFFF);
            subPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            canvas.drawRect(b, bgPaint);

            float minDim = Math.min(b.width(), b.height());
            if (minDim < AndroidUtilities.dp(42)) {
                return;
            }
            float titleSize = Math.max(AndroidUtilities.dp(11), Math.min(AndroidUtilities.dp(15), minDim * 0.09f));
            float subSize = Math.max(AndroidUtilities.dp(9), Math.min(AndroidUtilities.dp(12), minDim * 0.07f));
            titlePaint.setTextSize(titleSize);
            subPaint.setTextSize(subSize);

            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            if (blocked) {
                canvas.drawText("Filtered by AuraGram AI", cx, cy - AndroidUtilities.dp(3), titlePaint);
                if (minDim >= AndroidUtilities.dp(80)) {
                    canvas.drawText("Family Safety Shield", cx, cy + subSize + AndroidUtilities.dp(3), subPaint);
                }
            } else {
                canvas.drawText("AuraGram AI", cx, cy - AndroidUtilities.dp(3), titlePaint);
                if (minDim >= AndroidUtilities.dp(80)) {
                    canvas.drawText("Verifying image safety...", cx, cy + subSize + AndroidUtilities.dp(3), subPaint);
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
            bgPaint.setAlpha(alpha);
            titlePaint.setAlpha(alpha);
            subPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            bgPaint.setColorFilter(colorFilter);
            titlePaint.setColorFilter(colorFilter);
            subPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }
}
