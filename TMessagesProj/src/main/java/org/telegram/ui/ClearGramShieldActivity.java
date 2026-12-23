package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.blocker.ClearGramAiScanner;
import org.telegram.messenger.blocker.ClearGramBlocker;
import org.telegram.messenger.blocker.ClearGramPrefs;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * AuraGram Shield — Privacy-first, family-safe guardrails, client features,
 * 24-hour trusted-group cooldown manager, and developer credits (@wmashr).
 */
public class ClearGramShieldActivity extends BaseFragment {

    private static final int ID_PREF_SPONSORED = 101;
    private static final int ID_PREF_PREMIUM_UPSELLS = 102;
    private static final int ID_PREF_DOWNLOAD_BOOST = 103;
    private static final int ID_PREF_DISABLE_ANIM = 104;
    private static final int ID_PREF_DISABLE_CAM = 105;
    private static final int ID_PREF_HIDE_PHONE = 106;
    private static final int ID_PREF_HIDE_TYPING = 107;
    private static final int ID_PREF_CONFIRM_SEND = 108;
    private static final int ID_PREF_SHOW_SECONDS = 109;
    private static final int ID_PREF_SHOW_ID_DC = 110;
    private static final int ID_PREF_DOUBLE_TAP_REPLY = 111;
    private static final int ID_PREF_SYSTEM_FONT = 112;
    private static final int ID_PREF_GEMINI_KEY = 113;
    private static final int ID_PREF_HIDE_ALL_CHATS = 114;
    private static final int ID_PREF_BOTTOM_TABS = 115;
    private static final int ID_PREF_FOLDER_ICONS = 116;
    private static final int ID_PREF_HIDDEN_VAULT = 117;
    private static final int ID_PREF_UNLIMITED_PINS = 118;
    private static final int ID_PREF_VAULT_SECRET_CODE = 119;
    private static final int ID_PREF_SHOW_FOLDER_TAGS = 120;

    private static final int ID_ABOUT_DEV = 301;
    private static final int ID_ABOUT_SITE = 302;
    private static final int ID_ABOUT_REPO = 303;

    private static final int ID_PENDING_BASE = 1000;
    private static final int ID_WHITELIST_BASE = 2000;
    private static final int ID_BLOCKED_BASE = 3000;
    private static final int ID_VAULT_BASE = 4000;

    private UniversalRecyclerView listView;
    private List<ClearGramBlocker.WhitelistEntry> pendingEntries = new ArrayList<>();
    private List<ClearGramBlocker.WhitelistEntry> whitelistedEntries = new ArrayList<>();
    private List<ClearGramBlocker.WhitelistEntry> blockedEntries = new ArrayList<>();
    private List<ClearGramBlocker.WhitelistEntry> vaultEntries = new ArrayList<>();

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("AuraGram Shield");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));

        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        fragmentView = frameLayout;
        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        pendingEntries = ClearGramBlocker.getPendingEntries(currentAccount);
        whitelistedEntries = ClearGramBlocker.getWhitelistedEntries(currentAccount);
        blockedEntries = ClearGramBlocker.getAiBlockedEntries(currentAccount);
        vaultEntries = ClearGramPrefs.getVaultedEntries(currentAccount);

        items.add(UItem.asHeader("AuraGram Family & Focus Shield (Active)"));
        items.add(UItem.asButton(1, "Global Discovery Search", "Protected"));
        items.add(UItem.asButton(2, "Pre-Join Community Verification", "Gemini AI"));
        items.add(UItem.asButton(3, "Unverified Group Media", "Paused"));
        items.add(UItem.asButton(4, "Trust Audit (Latest 10 Messages)", "Gemini AI"));
        items.add(UItem.asButton(5, "Trust Cooldown (AI / Fallback)", "24h / 48h"));
        items.add(UItem.asButton(6, "Offline Education Auto-Approve", "35k+ STEM Terms"));
        items.add(UItem.asButton(7, "Safe Content & Proxy Sponsor Filter", "Locked ON"));
        items.add(UItem.asShadow("Zero API quota waste: unverified group media stays paused until you tap 'Trust Group (24h)'. Gemini AI audits the latest 10 messages in 1 check (24h cooldown if safe). If AI is unavailable, Combined Maths, Physics, ICT & Revision 2026/27 groups auto-approve, and other clean groups unlock after a 48h server-clock cooldown."));

        items.add(UItem.asHeader("AuraGram Privacy, Speed & Comfort"));
        items.add(UItem.asCheck(ID_PREF_SPONSORED, "Hide Sponsored Channel Ads").setChecked(ClearGramPrefs.hideSponsoredMessages()));
        items.add(UItem.asCheck(ID_PREF_PREMIUM_UPSELLS, "Hide Premium / Stars / Gift Upsells").setChecked(ClearGramPrefs.hidePremiumUpsells()));
        items.add(UItem.asCheck(ID_PREF_DOWNLOAD_BOOST, "Download Speed Boost (8 Parallel Chunks)").setChecked(ClearGramPrefs.downloadSpeedBoost()));
        items.add(UItem.asCheck(ID_PREF_DISABLE_ANIM, "Calm UI (Pause Animated Stickers & Emoji)").setChecked(ClearGramPrefs.disableAnimatedStickersEmoji()));
        items.add(UItem.asCheck(ID_PREF_DISABLE_CAM, "Disable Attach Sheet Camera Preview").setChecked(ClearGramPrefs.disableAttachCameraPreview()));
        items.add(UItem.asCheck(ID_PREF_HIDE_PHONE, "Hide Phone Number in Settings").setChecked(ClearGramPrefs.hidePhoneNumber()));
        items.add(UItem.asCheck(ID_PREF_HIDE_TYPING, "Hide Typing / Recording Indicator").setChecked(ClearGramPrefs.hideTypingStatus()));
        items.add(UItem.asCheck(ID_PREF_CONFIRM_SEND, "Confirm Before Voice, Stickers & Calls").setChecked(ClearGramPrefs.confirmBeforeSending()));
        items.add(UItem.asCheck(ID_PREF_SHOW_SECONDS, "Show Seconds in Message Timestamps").setChecked(ClearGramPrefs.showSecondsInTime()));
        items.add(UItem.asCheck(ID_PREF_SHOW_ID_DC, "Show User/Chat ID & DC in Profiles").setChecked(ClearGramPrefs.showProfileIdAndDc()));
        items.add(UItem.asCheck(ID_PREF_DOUBLE_TAP_REPLY, "Double-Tap Message to Reply").setChecked(ClearGramPrefs.doubleTapToReply()));
        items.add(UItem.asCheck(ID_PREF_SYSTEM_FONT, "Use Android System Font (Restart App)").setChecked(ClearGramPrefs.useSystemFont()));
        items.add(UItem.asButton(ID_PREF_GEMINI_KEY, "Gemini AI API Key", ClearGramAiScanner.hasGeminiKey() ? "Configured" : "Not Set"));
        items.add(UItem.asShadow("Tap any message for AI Translate (Gemini), any voice note for AI Transcribe (Gemini), or the 3-dot chat menu for Jump to First Message."));

        items.add(UItem.asHeader("Extended Tabs, Folders, Vault & Pins"));
        items.add(UItem.asCheck(ID_PREF_SHOW_FOLDER_TAGS, "Show Colored Folder Tags in Chat List").setChecked(ClearGramPrefs.showFolderTags()));
        items.add(UItem.asCheck(ID_PREF_HIDE_ALL_CHATS, "Hide 'All Chats' Folder Tab").setChecked(ClearGramPrefs.hideAllChatsTab()));
        items.add(UItem.asCheck(ID_PREF_BOTTOM_TABS, "Move Folder Bar to Bottom (Restart App)").setChecked(ClearGramPrefs.bottomFolderTabs()));
        items.add(UItem.asCheck(ID_PREF_FOLDER_ICONS, "Use Folder Icons Instead of Text").setChecked(ClearGramPrefs.folderIconsOnly()));
        items.add(UItem.asCheck(ID_PREF_HIDDEN_VAULT, "Enable Hidden Chat Vault").setChecked(ClearGramPrefs.enableHiddenVault()));
        items.add(UItem.asButton(ID_PREF_VAULT_SECRET_CODE, "Vault Secret Code (Search Unlock)", ClearGramPrefs.hasVaultSecretCode() ? "Active (Hidden)" : "Not Set"));
        items.add(UItem.asCheck(ID_PREF_UNLIMITED_PINS, "Unlimited Local Pinned Chats").setChecked(ClearGramPrefs.unlimitedPins()));
        items.add(UItem.asShadow("WhatsApp-style Secret Code: once set, your Hidden Vault disappears completely from Settings—just type your secret code into AuraGram's main Search Bar to unlock and open vaulted chats."));

        if (ClearGramPrefs.enableHiddenVault() && !ClearGramPrefs.hasVaultSecretCode() && !vaultEntries.isEmpty()) {
            items.add(UItem.asHeader("Hidden Chat Vault (" + vaultEntries.size() + ")"));
            for (int i = 0; i < vaultEntries.size(); i++) {
                ClearGramBlocker.WhitelistEntry e = vaultEntries.get(i);
                items.add(UItem.asButton(ID_VAULT_BASE + i, e.title, "Open / Restore"));
            }
            items.add(UItem.asShadow("Vaulted chats stay hidden from your main chat list. Tap any chat above to open it or restore it."));
        }

        items.add(UItem.asHeader("Pending 24-Hour Trust Cooldowns"));
        if (pendingEntries.isEmpty()) {
            items.add(UItem.asButton(10, "No pending requests", ""));
        } else {
            for (int i = 0; i < pendingEntries.size(); i++) {
                ClearGramBlocker.WhitelistEntry e = pendingEntries.get(i);
                items.add(UItem.asButton(ID_PENDING_BASE + i, e.title, ClearGramBlocker.formatDuration(e.remainingSec)));
            }
        }
        items.add(UItem.asShadow("Trust cooldowns use Telegram's synced server clock. Tap a pending chat to cancel."));

        items.add(UItem.asHeader("Trusted Groups & Channels"));
        if (whitelistedEntries.isEmpty()) {
            items.add(UItem.asButton(11, "No trusted groups or channels yet", ""));
        } else {
            for (int i = 0; i < whitelistedEntries.size(); i++) {
                ClearGramBlocker.WhitelistEntry e = whitelistedEntries.get(i);
                items.add(UItem.asButton(ID_WHITELIST_BASE + i, e.title, "Full Media"));
            }
        }
        items.add(UItem.asShadow("To trust a family, study, or work group for full media, open it → 3-dot menu → 'AuraGram: Trust Group (24h)'. Tap any entry above to revoke immediately."));

        if (!blockedEntries.isEmpty()) {
            items.add(UItem.asHeader("Restricted Groups (Re-Check)"));
            for (int i = 0; i < blockedEntries.size(); i++) {
                ClearGramBlocker.WhitelistEntry e = blockedEntries.get(i);
                items.add(UItem.asButton(ID_BLOCKED_BASE + i, e.title, "Re-Check"));
            }
            items.add(UItem.asShadow("If a legitimate study/revision group was restricted by mistake, tap it to re-verify with AuraGram AI & our 35,000+ Education filter. Unsafe groups remain restricted."));
        }

        items.add(UItem.asHeader("About AuraGram"));
        items.add(UItem.asButton(ID_ABOUT_DEV, "Developer & Maintainer", "@wmashr"));
        items.add(UItem.asButton(ID_ABOUT_SITE, "Official Website", "wmashr.github.io/auragram"));
        items.add(UItem.asButton(ID_ABOUT_REPO, "Open Source (GPLv2+)", "github.com/wmashr/auragram"));
        items.add(UItem.asShadow("AuraGram is an independent, privacy-first, family-safe open-source Telegram client developed and maintained by wmashr."));
    }

    private void openExternalLink(String url) {
        if (getParentActivity() == null) {
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            getParentActivity().startActivity(intent);
        } catch (Throwable ignore) {
            AndroidUtilities.addToClipboard(url);
            ClearGramBlocker.showBlockedToast("Link copied: " + url);
        }
    }

    private void showVaultSecretCodeDialog() {
        if (getParentActivity() == null) return;
        final boolean hasExisting = ClearGramPrefs.hasVaultSecretCode();
        if (hasExisting) {
            EditText verifyInput = new EditText(getParentActivity());
            verifyInput.setHint("Enter current secret code");
            verifyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            FrameLayout box = new FrameLayout(getParentActivity());
            int pad = AndroidUtilities.dp(20);
            box.setPadding(pad, AndroidUtilities.dp(8), pad, 0);
            box.addView(verifyInput, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            new AlertDialog.Builder(getParentActivity())
                    .setTitle("Manage Vault Secret Code")
                    .setMessage("Enter your current secret code to change or disable it.")
                    .setView(box)
                    .setPositiveButton("Change Code", (d, w) -> {
                        if (!ClearGramPrefs.matchesVaultSecretCode(verifyInput.getText().toString())) {
                            ClearGramBlocker.showBlockedToast("Incorrect secret code");
                            return;
                        }
                        showSetNewSecretCodeDialog();
                    })
                    .setNeutralButton("Remove Code", (d, w) -> {
                        if (!ClearGramPrefs.matchesVaultSecretCode(verifyInput.getText().toString())) {
                            ClearGramBlocker.showBlockedToast("Incorrect secret code");
                            return;
                        }
                        ClearGramPrefs.setVaultSecretCode("");
                        if (listView != null && listView.adapter != null) listView.adapter.update(true);
                        ClearGramBlocker.showBlockedToast("Vault secret code removed");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            showSetNewSecretCodeDialog();
        }
    }

    private void showSetNewSecretCodeDialog() {
        if (getParentActivity() == null) return;
        EditText input = new EditText(getParentActivity());
        input.setHint("e.g. 7788, ghost, or an emoji");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        FrameLayout box = new FrameLayout(getParentActivity());
        int pad = AndroidUtilities.dp(20);
        box.setPadding(pad, AndroidUtilities.dp(8), pad, 0);
        box.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        new AlertDialog.Builder(getParentActivity())
                .setTitle("Set Vault Secret Code")
                .setMessage("Type this secret code into AuraGram's main Search Bar anytime to open your hidden chats. While active, vaulted chats are completely invisible in Settings.")
                .setView(box)
                .setPositiveButton("Save Secret Code", (d, w) -> {
                    String code = input.getText().toString().trim();
                    if (code.length() < 2) {
                        ClearGramBlocker.showBlockedToast("Please enter at least 2 characters");
                        return;
                    }
                    ClearGramPrefs.setVaultSecretCode(code);
                    if (listView != null && listView.adapter != null) listView.adapter.update(true);
                    ClearGramBlocker.showBlockedToast("Secret code saved! Type it in Search Bar to open Vault.");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showGeminiKeyDialog() {
        if (getParentActivity() == null) {
            return;
        }
        EditText input = new EditText(getParentActivity());
        input.setHint("Paste your Gemini API key (optional override)");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        input.setText(ClearGramPrefs.getCustomGeminiKey());
        FrameLayout container = new FrameLayout(getParentActivity());
        int pad = AndroidUtilities.dp(20);
        container.setPadding(pad, AndroidUtilities.dp(8), pad, 0);
        container.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        new AlertDialog.Builder(getParentActivity())
                .setTitle("Gemini AI API Key")
                .setMessage("Powers AuraGram AI Safety Shield, AI Translate, and AI Voice Transcription. Get a free key at aistudio.google.com.")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    ClearGramPrefs.setCustomGeminiKey(input.getText().toString());
                    if (listView != null && listView.adapter != null) {
                        listView.adapter.update(true);
                    }
                    ClearGramBlocker.showBlockedToast("Gemini API key updated");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item == null || getParentActivity() == null) {
            return;
        }
        switch (item.id) {
            case ID_PREF_SPONSORED:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_HIDE_SPONSORED, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_PREMIUM_UPSELLS:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_HIDE_PREMIUM_UPSELLS, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_DOWNLOAD_BOOST:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_DOWNLOAD_SPEED_BOOST, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_DISABLE_ANIM:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_DISABLE_ANIMATED_MEDIA, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_DISABLE_CAM:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_DISABLE_CAMERA_PREVIEW, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_HIDE_PHONE:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_HIDE_PHONE_NUMBER, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_HIDE_TYPING:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_HIDE_TYPING_STATUS, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_CONFIRM_SEND:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_CONFIRM_BEFORE_SEND, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_SHOW_SECONDS:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_SHOW_SECONDS, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_SHOW_ID_DC:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_SHOW_PROFILE_ID_DC, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_DOUBLE_TAP_REPLY:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_DOUBLE_TAP_REPLY, true);
                listView.adapter.update(true);
                return;
            case ID_PREF_SYSTEM_FONT:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_USE_SYSTEM_FONT, true);
                listView.adapter.update(true);
                ClearGramBlocker.showBlockedToast("Restart AuraGram to apply font change everywhere");
                return;
            case ID_PREF_GEMINI_KEY:
                showGeminiKeyDialog();
                return;
            case ID_PREF_SHOW_FOLDER_TAGS: {
                boolean next = !ClearGramPrefs.showFolderTags();
                ClearGramPrefs.setShowFolderTags(next);
                getMessagesController().setFolderTags(next);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogFiltersUpdated);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogsNeedReload, true);
                listView.adapter.update(true);
                return;
            }
            case ID_PREF_HIDE_ALL_CHATS:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_HIDE_ALL_CHATS_TAB, false);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogFiltersUpdated);
                listView.adapter.update(true);
                return;
            case ID_PREF_BOTTOM_TABS:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_BOTTOM_FOLDER_TABS, false);
                listView.adapter.update(true);
                ClearGramBlocker.showBlockedToast("Restart AuraGram to apply bottom folder bar");
                return;
            case ID_PREF_FOLDER_ICONS:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_FOLDER_ICONS_ONLY, false);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogFiltersUpdated);
                listView.adapter.update(true);
                return;
            case ID_PREF_HIDDEN_VAULT:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_ENABLE_HIDDEN_VAULT, true);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                return;
            case ID_PREF_UNLIMITED_PINS:
                ClearGramPrefs.toggle(ClearGramPrefs.KEY_UNLIMITED_PINS, true);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                return;
            case ID_PREF_VAULT_SECRET_CODE:
                showVaultSecretCodeDialog();
                return;
            case ID_ABOUT_DEV:
                openExternalLink("https://github.com/wmashr");
                return;
            case ID_ABOUT_SITE:
                openExternalLink("https://wmashr.github.io/auragram/");
                return;
            case ID_ABOUT_REPO:
                openExternalLink("https://github.com/wmashr/auragram");
                return;
        }
        if (item.id >= ID_VAULT_BASE) {
            int idx = item.id - ID_VAULT_BASE;
            if (idx >= 0 && idx < vaultEntries.size()) {
                ClearGramBlocker.WhitelistEntry entry = vaultEntries.get(idx);
                new AlertDialog.Builder(getParentActivity())
                        .setTitle(entry.title)
                        .setMessage("Open this vaulted chat or restore it to your main chat list?")
                        .setPositiveButton("Open Chat", (d, w) -> {
                            android.os.Bundle args = new android.os.Bundle();
                            if (entry.dialogId < 0) {
                                args.putLong("chat_id", -entry.dialogId);
                            } else {
                                args.putLong("user_id", entry.dialogId);
                            }
                            presentFragment(new ChatActivity(args));
                        })
                        .setNeutralButton("Restore to Main", (d, w) -> {
                            ClearGramPrefs.removeFromVault(currentAccount, entry.dialogId);
                            getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogsNeedReload);
                            if (listView != null && listView.adapter != null) listView.adapter.update(true);
                            ClearGramBlocker.showBlockedToast("Restored \"" + entry.title + "\"");
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        } else if (item.id >= ID_PENDING_BASE && item.id < ID_WHITELIST_BASE) {
            int idx = item.id - ID_PENDING_BASE;
            if (idx >= 0 && idx < pendingEntries.size()) {
                ClearGramBlocker.WhitelistEntry entry = pendingEntries.get(idx);
                new AlertDialog.Builder(getParentActivity())
                        .setTitle("Cancel Trust Request?")
                        .setMessage("Cancel the 24-hour trust cooldown for \"" + entry.title + "\"?")
                        .setPositiveButton("Cancel Request", (d, w) -> {
                            ClearGramBlocker.cancelPendingWhitelist(currentAccount, entry.dialogId);
                            if (listView != null && listView.adapter != null) {
                                listView.adapter.update(true);
                            }
                        })
                        .setNegativeButton("Keep Waiting", null)
                        .show();
            }
        } else if (item.id >= ID_BLOCKED_BASE && item.id < ID_VAULT_BASE) {
            int idx = item.id - ID_BLOCKED_BASE;
            if (idx >= 0 && idx < blockedEntries.size()) {
                ClearGramBlocker.WhitelistEntry entry = blockedEntries.get(idx);
                long chatId = -entry.dialogId;
                new AlertDialog.Builder(getParentActivity())
                        .setTitle("Re-Check Restricted Group?")
                        .setMessage("Re-verify \"" + entry.title + "\" with AuraGram AI & Education filter? Only verified safe or study groups will be unlocked.")
                        .setPositiveButton("Re-Verify Now", (d, w) -> {
                            ClearGramBlocker.clearChatAiHardBlocked(currentAccount, chatId);
                            org.telegram.tgnet.TLRPC.Chat chat = org.telegram.messenger.MessagesController.getInstance(currentAccount).getChat(chatId);
                            if (chat == null) {
                                if (listView != null && listView.adapter != null) listView.adapter.update(true);
                                ClearGramBlocker.showBlockedToast("Cleared block cache — open the chat to re-verify.");
                                return;
                            }
                            AlertDialog spinner = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
                            spinner.show();
                            ClearGramAiScanner.auditGroupWithFallback(currentAccount, chat, outcome -> {
                                try { spinner.dismiss(); } catch (Throwable ignore) {}
                                if (outcome == ClearGramAiScanner.AUDIT_UNSAFE) {
                                    ClearGramBlocker.markChatAiHardBlocked(currentAccount, chatId);
                                    ClearGramBlocker.showBlockedToast("Still restricted: failed Family Safety check.");
                                } else if (outcome == ClearGramAiScanner.AUDIT_EDU_AUTO_APPROVE) {
                                    ClearGramBlocker.approveWhitelistImmediately(currentAccount, entry.dialogId, entry.title);
                                    ClearGramBlocker.showBlockedToast("Verified as Study/Revision group — unlocked!");
                                } else if (outcome == ClearGramAiScanner.AUDIT_FALLBACK_48H) {
                                    ClearGramBlocker.requestWhitelistWithDuration(currentAccount, entry.dialogId, entry.title, ClearGramBlocker.FALLBACK_COOLDOWN_SECONDS);
                                    ClearGramBlocker.showBlockedToast("Unblocked — 48-hour fallback cooldown started.");
                                } else {
                                    ClearGramBlocker.requestWhitelist(currentAccount, entry.dialogId, entry.title);
                                    ClearGramBlocker.showBlockedToast("Verified safe — unblocked & 24-hour trust cooldown started.");
                                }
                                if (listView != null && listView.adapter != null) {
                                    listView.adapter.update(true);
                                }
                            });
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        } else if (item.id >= ID_WHITELIST_BASE && item.id < ID_BLOCKED_BASE) {
            int idx = item.id - ID_WHITELIST_BASE;
            if (idx >= 0 && idx < whitelistedEntries.size()) {
                ClearGramBlocker.WhitelistEntry entry = whitelistedEntries.get(idx);
                new AlertDialog.Builder(getParentActivity())
                        .setTitle("Remove Trusted Status?")
                        .setMessage("Return \"" + entry.title + "\" to AuraGram AI Family Safety filtering?")
                        .setPositiveButton("Remove Now", (d, w) -> {
                            ClearGramBlocker.removeWhitelist(currentAccount, entry.dialogId);
                            if (listView != null && listView.adapter != null) {
                                listView.adapter.update(true);
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        } else if (item.id >= 1 && item.id <= 7) {
            ClearGramBlocker.showBlockedToast("Built-in AuraGram Family Safety protection (always active)");
        }
    }
}
