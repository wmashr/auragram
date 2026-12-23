package org.telegram.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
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
 * WhatsApp-style Secret Vault screen unlocked by typing your Secret Code
 * into AuraGram's main chat search bar.
 */
public class AuraGramVaultActivity extends BaseFragment {

    private static final int ID_CHAT_BASE = 100;
    private UniversalRecyclerView listView;
    private List<ClearGramBlocker.WhitelistEntry> vaultEntries = new ArrayList<>();

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Secret Vault");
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

        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, this::onLongClick);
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
        vaultEntries = ClearGramPrefs.getVaultedEntries(currentAccount);
        items.add(UItem.asHeader("Locked Vault Chats (" + vaultEntries.size() + ")"));
        if (vaultEntries.isEmpty()) {
            items.add(UItem.asButton(1, "No chats in Secret Vault yet", ""));
        } else {
            for (int i = 0; i < vaultEntries.size(); i++) {
                ClearGramBlocker.WhitelistEntry e = vaultEntries.get(i);
                items.add(UItem.asButton(ID_CHAT_BASE + i, e.title, "Open"));
            }
        }
        items.add(UItem.asShadow("Tap any chat to open it directly. Long-press a chat to restore it back to your main chat list. To add a chat here, open it → 3-dot menu → 'AuraGram: Move to Hidden Vault'."));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item == null || item.id < ID_CHAT_BASE) return;
        int idx = item.id - ID_CHAT_BASE;
        if (idx >= 0 && idx < vaultEntries.size()) {
            ClearGramBlocker.WhitelistEntry entry = vaultEntries.get(idx);
            Bundle args = new Bundle();
            if (entry.dialogId < 0) {
                args.putLong("chat_id", -entry.dialogId);
            } else {
                args.putLong("user_id", entry.dialogId);
            }
            presentFragment(new ChatActivity(args));
        }
    }

    private boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item == null || item.id < ID_CHAT_BASE || getParentActivity() == null) return false;
        int idx = item.id - ID_CHAT_BASE;
        if (idx >= 0 && idx < vaultEntries.size()) {
            ClearGramBlocker.WhitelistEntry entry = vaultEntries.get(idx);
            new AlertDialog.Builder(getParentActivity())
                    .setTitle("Restore Chat?")
                    .setMessage("Move \"" + entry.title + "\" back to your main chat list?")
                    .setPositiveButton("Restore", (d, w) -> {
                        ClearGramPrefs.removeFromVault(currentAccount, entry.dialogId);
                        getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
                        if (listView != null && listView.adapter != null) {
                            listView.adapter.update(true);
                        }
                        ClearGramBlocker.showBlockedToast("Restored \"" + entry.title + "\"");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return true;
        }
        return false;
    }
}
