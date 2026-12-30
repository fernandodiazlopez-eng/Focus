package com.focus.antiscroll;

import android.net.Uri;
import android.view.accessibility.AccessibilityNodeInfo;
import org.json.JSONArray;
import java.net.IDN;
import java.util.Locale;
import java.util.regex.Pattern;

final class BrowserWebsite {
    private static final Pattern URL_SCHEME = Pattern.compile("^[a-z][a-z0-9+.-]*://", Pattern.CASE_INSENSITIVE);
    private static final Pattern WHITESPACE = Pattern.compile("\\s");

    private BrowserWebsite() {}

    static boolean isBlocked(AccessibilityNodeInfo root, String browser, JSONArray domains) {
        if (domains == null || domains.length() == 0) return false;
        String field = addressField(browser);
        if (field == null) return false;

        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(browser + ":id/" + field)) {
            if (!node.isVisibleToUser() || node.isFocused() || node.isPassword()) continue;
            String host = hostname(node.getText());
            if (host == null) continue;
            for (int i = 0; i < domains.length(); i++) {
                String domain = domains.optString(i);
                if (!domain.isEmpty() && (host.equals(domain) || host.endsWith("." + domain))) return true;
            }
        }
        return false;
    }

    private static String addressField(String browser) {
        switch (browser) {
            case "com.android.chrome":
            case "com.chrome.beta":
            case "com.chrome.dev":
            case "com.chrome.canary":
            case "com.brave.browser":
            case "com.brave.browser_beta":
            case "com.brave.browser_nightly":
            case "com.microsoft.emmx":
                return "url_bar";
            case "com.sec.android.app.sbrowser":
                return "location_bar_edit_text";
            case "org.mozilla.firefox":
            case "org.mozilla.firefox_beta":
            case "org.mozilla.fenix":
                return "mozac_browser_toolbar_url_view";
            default:
                return null;
        }
    }

    private static String hostname(CharSequence text) {
        if (text == null) return null;
        String address = text.toString().trim();
        if (address.isEmpty() || WHITESPACE.matcher(address).find()) return null;
        Uri uri = Uri.parse(URL_SCHEME.matcher(address).find() ? address : "https://" + address);
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return null;
        String host = uri.getHost();
        if (host == null) return null;
        try {
            String ascii = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
            return ascii.endsWith(".") ? ascii.substring(0, ascii.length() - 1) : ascii;
        } catch (IllegalArgumentException invalidHost) {
            return null;
        }
    }
}
