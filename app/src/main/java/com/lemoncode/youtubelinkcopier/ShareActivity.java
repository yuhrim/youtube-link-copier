package com.lemoncode.youtubelinkcopier;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.Toast;

/**
 * Headless share target: receives shared text, keeps only the normalized YouTube link,
 * copies it and finishes immediately. No UI, no launcher entry.
 */
public class ShareActivity extends Activity {

    private static final int CHECK_COLOR = 0xFF00C853;   // green tick
    private static final int TOAST_TEXT_COLOR = 0xFFF5F5F5; // light text

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            handleShare(getIntent());
        } catch (Throwable ignored) {
            // A malformed share must never crash the app or copy garbage: stay silent.
        } finally {
            finish();
        }
    }

    private void handleShare(Intent intent) {
        if (intent == null) {
            return;
        }
        String url = YouTubeUrlNormalizer.findAndNormalize(extractSharedText(intent));
        if (url == null) {
            showToast(getString(R.string.toast_not_found), false);
            return;
        }
        copyToClipboard(url);
        showToast(getString(R.string.toast_copied), true);
    }

    /** Reads the shared text from EXTRA_TEXT and falls back to the Intent's ClipData. */
    private String extractSharedText(Intent intent) {
        CharSequence extra = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (extra == null) {
            extra = intent.getStringExtra(Intent.EXTRA_TEXT);
        }
        if (extra != null && extra.length() > 0) {
            return extra.toString();
        }

        ClipData clipData = intent.getClipData();
        if (clipData != null) {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < clipData.getItemCount(); i++) {
                CharSequence text = clipData.getItemAt(i).coerceToText(this);
                if (text != null && text.length() > 0) {
                    builder.append(text).append('\n');
                }
            }
            if (builder.length() > 0) {
                return builder.toString();
            }
        }
        return null;
    }

    private void copyToClipboard(String url) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("", url));
        }
    }

    private void showToast(String message, boolean success) {
        CharSequence text;
        if (success) {
            String full = getString(R.string.check_mark) + " " + message;
            SpannableString spannable = new SpannableString(full);
            int tickEnd = getString(R.string.check_mark).length();
            spannable.setSpan(new ForegroundColorSpan(CHECK_COLOR), 0, tickEnd,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            spannable.setSpan(new ForegroundColorSpan(TOAST_TEXT_COLOR), tickEnd, full.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text = spannable;
        } else {
            text = message;
        }
        Toast toast = Toast.makeText(this, text, Toast.LENGTH_SHORT);
        toast.show();
    }
}
