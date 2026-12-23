package org.telegram.messenger.blocker;

import android.content.Context;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Offline educational group verifier backed by 35,000+ Combined Maths, Physics, ICT,
 * and A/L Revision (2024–2030) keywords in assets/auragram_edu_keywords.txt.
 *
 * Used strictly as a fallback when Gemini AI is unavailable (offline/rate-limited/error)
 * and ONLY after verifying zero restricted keywords are present.
 */
public final class ClearGramEduMatcher {

    private static final String ASSET_FILE = "auragram_edu_keywords.txt";
    private static volatile HashSet<String> eduKeywords;

    private ClearGramEduMatcher() {}

    private static HashSet<String> getKeywords() {
        HashSet<String> set = eduKeywords;
        if (set != null) {
            return set;
        }
        synchronized (ClearGramEduMatcher.class) {
            if (eduKeywords != null) {
                return eduKeywords;
            }
            HashSet<String> loaded = new HashSet<>(40000);
            Context ctx = ApplicationLoader.applicationContext;
            if (ctx != null) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(ctx.getAssets().open(ASSET_FILE), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String trimmed = line.trim();
                        if (trimmed.length() >= 2) {
                            loaded.add(trimmed);
                        }
                    }
                } catch (Throwable ignore) {
                }
            }
            // Essential built-in fallback terms in case asset stream ever fails
            loaded.add("revision 2026");
            loaded.add("revision 2027");
            loaded.add("combined maths");
            loaded.add("physics");
            loaded.add("ict");
            loaded.add("a/l");
            loaded.add("past paper");
            loaded.add("marking scheme");
            eduKeywords = loaded;
            return loaded;
        }
    }

    public static int getKeywordCount() {
        return getKeywords().size();
    }

    /**
     * Returns true if the group/channel metadata or latest messages clearly match
     * Combined Maths, Physics, ICT, or Revision 2026/2027 educational content
     * AND contain zero restricted keywords.
     */
    public static boolean isEducational(String title, String username, String about, List<String> recentMessages) {
        // Hard safety check: never auto-approve if any restricted keyword is present
        if (ClearGramBlocker.matchesBlockedKeywords(title)
                || ClearGramBlocker.matchesBlockedKeywords(username)
                || ClearGramBlocker.matchesBlockedKeywords(about)) {
            return false;
        }
        if (recentMessages != null) {
            for (int i = 0; i < recentMessages.size(); i++) {
                if (ClearGramBlocker.matchesBlockedKeywords(recentMessages.get(i))) {
                    return false;
                }
            }
        }

        HashSet<String> dict = getKeywords();
        if (dict.isEmpty()) {
            return false;
        }

        // 1. Check high-signal metadata (title, username, description): 1 strong match is enough
        Set<String> metaMatches = new HashSet<>();
        collectMatches(title, dict, metaMatches);
        collectMatches(username, dict, metaMatches);
        collectMatches(about, dict, metaMatches);
        if (!metaMatches.isEmpty()) {
            return true;
        }

        // 2. Check latest messages: require at least 2 distinct educational terms across recent messages
        if (recentMessages != null && !recentMessages.isEmpty()) {
            Set<String> msgMatches = new HashSet<>();
            for (int i = 0; i < recentMessages.size(); i++) {
                collectMatches(recentMessages.get(i), dict, msgMatches);
                if (msgMatches.size() >= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void collectMatches(String raw, HashSet<String> dict, Set<String> out) {
        if (TextUtils.isEmpty(raw)) {
            return;
        }
        String lower = raw.toLowerCase(Locale.US);
        // Check slash-preserving tokens like "a/l", "o/l", "tcp/ip"
        if (lower.contains("a/l")) {
            out.add("a/l");
        }
        if (lower.contains("o/l")) {
            out.add("o/l");
        }
        if (lower.contains("tcp/ip")) {
            out.add("tcp/ip");
        }
        // Normalize punctuation to spaces and split into tokens
        String cleaned = lower.replaceAll("[^a-z0-9\\s]", " ").trim();
        if (cleaned.isEmpty()) {
            return;
        }
        String[] tokens = cleaned.split("\\s+");
        for (int i = 0; i < tokens.length; i++) {
            String t1 = tokens[i];
            if (t1.length() >= 3 && dict.contains(t1)) {
                out.add(t1);
            }
            if (i + 1 < tokens.length) {
                String t2 = t1 + " " + tokens[i + 1];
                if (dict.contains(t2)) {
                    out.add(t2);
                }
            }
            if (i + 2 < tokens.length) {
                String t3 = t1 + " " + tokens[i + 1] + " " + tokens[i + 2];
                if (dict.contains(t3)) {
                    out.add(t3);
                }
            }
            if (out.size() >= 3) {
                return;
            }
        }
    }
}
