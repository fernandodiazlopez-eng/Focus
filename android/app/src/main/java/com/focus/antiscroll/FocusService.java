package com.focus.antiscroll;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.app.KeyguardManager;
import android.telecom.TelecomManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.ZonedDateTime;
import java.time.LocalTime;
import java.util.regex.Pattern;

public final class FocusService extends AccessibilityService {
    private static final String INSTAGRAM = "com.instagram.android";
    private static final String TIKTOK = "com.zhiliaoapp.musically";
    private static final String TIKTOK_ALT = "com.ss.android.ugc.trill";
    private static final String YOUTUBE = "com.google.android.youtube";
    private static final String[] DAYS = {"L", "M", "X", "J", "V", "S", "D"};
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastCheck;
    private String lastFeed = "";
    private long lastIntervention;
    private long lastYouTubeRedirect = -3000;
    private long lastHomeScrollCorrection;
    private final Runnable recheckInstagram = this::check;
    private final Runnable recheckInstagramOnEntry = this::check;
    private long lastInstagramThread = -1;
    private long sharedReelOpenedAt = -1;
    private boolean instagramThreadVisible;
    private long explorePreviewRequestedAt = -1;
    private TextView exploreShield;
    private final Rect exploreShieldBounds = new Rect();
    private boolean sharedReelAdvanced;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            HabitState.refresh(FocusService.this, System.currentTimeMillis());
            check();
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onServiceConnected() {
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_VIEW_CLICKED &&
            INSTAGRAM.equals(String.valueOf(event.getPackageName())) && FocusState.hasAccessibilityConsent(this)) {
            AccessibilityNodeInfo source = event.getSource();
            if (isInstagramDirectNode(source) || (instagramThreadVisible && source == null)) {
                lastInstagramThread = SystemClock.elapsedRealtime();
            }
            check();
        } else if (type == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED &&
            INSTAGRAM.equals(String.valueOf(event.getPackageName()))) {
            AccessibilityNodeInfo source = event.getSource();
            for (int depth = 0; source != null && depth < 8; depth++, source = source.getParent()) {
                String id = String.valueOf(source.getViewIdResourceName());
                if (id.startsWith(INSTAGRAM + ":id/explore_") ||
                    id.equals(INSTAGRAM + ":id/grid_card_layout_container")) {
                    explorePreviewRequestedAt = SystemClock.elapsedRealtime();
                    break;
                }
            }
            check();
        } else if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (INSTAGRAM.equals(String.valueOf(event.getPackageName()))) {
                if (sharedReelOpenedAt >= 0 && hasAdvancedSharedReel(event)) sharedReelAdvanced = true;
                check(event);
            }
        } else if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            INSTAGRAM.equals(String.valueOf(event.getPackageName()))) {
            lastHomeScrollCorrection = 0;
            check();
            handler.removeCallbacks(recheckInstagramOnEntry);
            handler.postDelayed(recheckInstagramOnEntry, 150);
        } else if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (INSTAGRAM.equals(String.valueOf(event.getPackageName()))) {
                handler.removeCallbacks(recheckInstagram);
                handler.postDelayed(recheckInstagram, 75);
            }
        } else {
            check();
        }
    }

    @Override public void onInterrupt() {
        lastFeed = "";
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(recheckInstagram);
        handler.removeCallbacks(recheckInstagramOnEntry);
        hideExploreShield();
        super.onDestroy();
    }

    private void check() {
        check(null);
    }

    private void check(AccessibilityEvent scrollEvent) {
        long elapsed = SystemClock.elapsedRealtime();
        long duration = elapsed - lastCheck;
        lastCheck = elapsed;
        String previousFeed = lastFeed;
        lastFeed = "";

        if (!FocusState.hasAccessibilityConsent(this) ||
            !getSystemService(PowerManager.class).isInteractive() ||
            getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            hideExploreShield();
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) {
            hideExploreShield();
            return;
        }
        String app = root.getPackageName().toString();
        JSONObject config = FocusState.config(this);
        long now = System.currentTimeMillis();

        JSONObject block = config.optJSONObject("appBlock");
        if (block != null && block.optBoolean("enabled") && activeRule(block, now)) {
            if (blocksApp(block, app)) {
                hideExploreShield();
                intervene(elapsed, true, root, app);
                return;
            }
            if (BrowserWebsite.isBlocked(root, app, block.optJSONArray("websites"))) {
                hideExploreShield();
                if (elapsed - lastIntervention >= 700) {
                    lastIntervention = elapsed;
                    if (!performGlobalAction(GLOBAL_ACTION_BACK)) performGlobalAction(GLOBAL_ACTION_HOME);
                    Toast.makeText(this, R.string.website_blocked, Toast.LENGTH_SHORT).show();
                }
                return;
            }
        }

        if (!FocusState.enabled(config, now)) {
            hideExploreShield();
            resetSharedReel();
            return;
        }
        if (INSTAGRAM.equals(app)) {
            checkInstagram(root, config, elapsed, now, feedDuration(app, previousFeed, duration), scrollEvent);
            return;
        }
        hideExploreShield();
        resetSharedReel();
        explorePreviewRequestedAt = -1;
        lastHomeScrollCorrection = 0;
        String network = detectedFeed(root, app);
        if (network == null) return;
        if (noScroll(config) || FocusState.consume(this, network, feedDuration(app, previousFeed, duration), now)) {
            intervene(elapsed, false, root, app);
        } else {
            lastFeed = app;
        }
    }

    private static long feedDuration(String app, String previousFeed, long duration) {
        // A delayed sample after sleep or a stalled process does not prove continuous use.
        return app.equals(previousFeed) && duration <= 1500 ? duration : 0;
    }

    private static boolean noScroll(JSONObject config) {
        String mode = config.optString("mode");
        return "no_scroll".equals(mode) || "no_scroll_normal".equals(mode);
    }

    private void checkInstagram(AccessibilityNodeInfo root, JSONObject config, long elapsed, long now,
                                long duration, AccessibilityEvent scrollEvent) {
        boolean reel = visibleId(root, INSTAGRAM, "clips_viewer_view_pager", "clips_viewer_container",
            "clips_viewer_fragment");
        if (!reel && visibleId(root, INSTAGRAM, "story_viewer", "story_viewer_root", "story_viewer_container",
            "reel_viewer", "reel_viewer_root", "reel_viewer_container", "reel_viewer_layout")) {
            hideExploreShield();
            resetSharedReel();
            lastHomeScrollCorrection = 0;
            return;
        }
        boolean sameWindow = scrollEvent != null && scrollEvent.getWindowId() == root.getWindowId();
        AccessibilityNodeInfo source = sameWindow ? scrollEvent.getSource() : null;
        AccessibilityNodeInfo home = reel ? null : instagramHomeFeed(root, source);
        boolean sharedReel = allowSharedReel(root, reel, elapsed);
        if (home == null) lastHomeScrollCorrection = 0;
        Rect explore = reel || home != null || instagramThreadVisible ? null : instagramExploreBounds(root);
        boolean explorePreview = home == null && !instagramThreadVisible &&
            isInstagramExplorePreview(root, explore, reel, elapsed);
        if (home == null && explore == null && !reel && !explorePreview) {
            hideExploreShield();
            return;
        }

        boolean blocked = noScroll(config) || FocusState.consume(this, "Instagram", duration, now);
        updateExploreShield(blocked ? explore : null);
        if (!blocked) {
            lastFeed = INSTAGRAM;
        } else if (explorePreview) {
            if (elapsed - lastIntervention >= 700 && performGlobalAction(GLOBAL_ACTION_BACK)) {
                lastIntervention = elapsed;
                explorePreviewRequestedAt = -1;
            }
        } else if (home != null) {
            if (sameWindow && (source == null || isScrollWithinHome(source, home)) &&
                isAdvancingHomeScroll(scrollEvent, home, elapsed)) {
                pinInstagramHome(home, elapsed);
            }
        } else if (reel && !sharedReel) {
            intervene(elapsed, false, root, INSTAGRAM);
        }
    }

    private void intervene(long elapsed, boolean fullBlock, AccessibilityNodeInfo root, String app) {
        if (elapsed - lastIntervention < 700) return;
        lastIntervention = elapsed;
        if (fullBlock) {
            performGlobalAction(GLOBAL_ACTION_HOME);
        } else if (YOUTUBE.equals(app)) {
            if (!leaveYouTubeFeed(root, elapsed)) return;
        } else if ((TIKTOK.equals(app) || TIKTOK_ALT.equals(app)) &&
            clickNamedTab(root, "Profile", "Perfil", "Inbox", "Bandeja de entrada")) {
            // Stay inside TikTok so the user can switch to search or messages.
        } else if (!performGlobalAction(GLOBAL_ACTION_BACK)) {
            performGlobalAction(GLOBAL_ACTION_HOME);
        }
        Toast.makeText(this, fullBlock ? R.string.app_blocked : R.string.feed_blocked, Toast.LENGTH_SHORT).show();
    }

    private boolean leaveYouTubeFeed(AccessibilityNodeInfo root, long elapsed) {
        if (clickNamedTab(root, "Subscriptions", "Suscripciones")) return true;
        if (elapsed - lastYouTubeRedirect < 3000) return false;

        // Shorts may open without a navigation bar. Target only the installed YouTube
        // app, so Android cannot fall back to a browser or the launcher.
        lastYouTubeRedirect = elapsed;
        Intent subscriptions = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/feed/subscriptions"))
            .setPackage(YOUTUBE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(subscriptions);
            return true;
        } catch (android.content.ActivityNotFoundException | SecurityException ignored) {
            return false;
        }
    }

    private String detectedFeed(AccessibilityNodeInfo root, String app) {
        switch (app) {
            case TIKTOK:
            case TIKTOK_ALT:
                return isTikTokFeed(root) ? "TikTok" : null;
            case YOUTUBE:
                boolean shorts = visibleId(root, app, "reel_watch_fragment_root",
                    "reel_watch_player", "reel_recycler", "reel_player_page_container");
                boolean home = visibleId(root, app, "browse_fragment", "browse_results") &&
                    !visibleId(root, app, "search_edit_text", "watch_player", "player_view") &&
                    hasSelectedLabel(root, "Home", "Inicio");
                return shorts || home ? "YouTube" : null;
            default:
                return null;
        }
    }

    private Rect instagramExploreBounds(AccessibilityNodeInfo root) {
        if (instagramSearchIsEditing(root) || visibleId(root, INSTAGRAM, "search_results_list")) return null;

        Rect landing = visibleExploreLandingBounds(root);
        if (landing != null) return landing;
        if (visibleId(root, INSTAGRAM, "search_results_grid", "search_results_container")) return null;
        return exploreGridBounds(root);
    }

    private boolean isInstagramExplorePreview(AccessibilityNodeInfo root, Rect explore, boolean reel, long elapsed) {
        boolean recentPress = explorePreviewRequestedAt >= 0 && elapsed - explorePreviewRequestedAt <= 1500;
        if (explore == null && exploreShield == null && !recentPress) return false;
        return (reel && recentPress) || visibleId(root, INSTAGRAM, "explore_video_preview",
            "explore_reel_preview", "clips_preview_video", "video_preview_player") ||
            (visibleId(root, INSTAGRAM, "peek_view", "media_preview_container", "explore_media_preview") &&
                visibleId(root, INSTAGRAM, "video_player", "video_view", "clips_video_container"));
    }

    private void updateExploreShield(Rect grid) {
        if (grid == null || grid.isEmpty()) {
            hideExploreShield();
            return;
        }
        if (exploreShield != null && exploreShieldBounds.equals(grid)) return;

        WindowManager windows = getSystemService(WindowManager.class);
        WindowManager.LayoutParams layout = new WindowManager.LayoutParams(grid.width(), grid.height(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE);
        layout.gravity = Gravity.TOP | Gravity.LEFT;
        layout.setTitle("Focus Instagram search shield");
        layout.x = grid.left;
        layout.y = grid.top;
        try {
            if (exploreShield == null) {
                TextView shield = new TextView(this);
                shield.setBackgroundColor(Color.rgb(16, 16, 16));
                shield.setTextColor(Color.WHITE);
                shield.setText(R.string.explore_search_only);
                shield.setGravity(Gravity.CENTER);
                shield.setOnTouchListener((view, event) -> true);
                windows.addView(shield, layout);
                exploreShield = shield;
            } else {
                windows.updateViewLayout(exploreShield, layout);
            }
            exploreShieldBounds.set(grid);
        } catch (WindowManager.BadTokenException | IllegalArgumentException ignored) {
            hideExploreShield();
        }
    }

    private boolean instagramSearchIsEditing(AccessibilityNodeInfo root) {
        for (String id : new String[]{"search_edit_text", "action_bar_search_edit_text"}) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/" + id)) {
                if (node.isVisibleToUser() && node.isEditable() && node.isFocused()) return true;
            }
        }
        return false;
    }

    private Rect visibleInstagramBounds(AccessibilityNodeInfo root, String id, boolean selected) {
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/" + id)) {
            if (!node.isVisibleToUser() || (selected && !isInstagramTabSelected(node))) continue;
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) return bounds;
        }
        return null;
    }

    private Rect visibleExploreLandingBounds(AccessibilityNodeInfo root) {
        Rect searchTab = visibleInstagramBounds(root, "search_tab", false);
        Rect searchBar = visibleInstagramBounds(root, "explore_action_bar", false);
        if (searchTab == null || searchBar == null || searchBar.bottom >= searchTab.top) return null;

        Rect viewport = new Rect();
        root.getBoundsInScreen(viewport);
        return new Rect(viewport.left, searchBar.bottom, viewport.right, searchTab.top);
    }

    private Rect exploreGridBounds(AccessibilityNodeInfo root) {
        for (String id : new String[]{"explore_grid", "explore_grid_recycler_view", "explore_recycler_view",
            "explore_grid_view", "explore_recycler", "explore_feed_recycler_view"}) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/" + id)) {
                if (!node.isVisibleToUser()) continue;
                Rect bounds = new Rect();
                node.getBoundsInScreen(bounds);
                if (!bounds.isEmpty()) return bounds;
            }
        }
        if (visibleInstagramBounds(root, "search_tab", true) == null &&
            !hasSelectedLabel(root, "Search", "Buscar", "Explore", "Explorar", "Buscar y explorar")) return null;
        Rect viewport = new Rect();
        root.getBoundsInScreen(viewport);
        Rect candidate = new Rect();
        findExploreList(root, viewport, candidate, 0, new int[]{0});
        return candidate.isEmpty() ? null : candidate;
    }

    private void findExploreList(AccessibilityNodeInfo node, Rect viewport, Rect candidate,
                                 int depth, int[] visited) {
        if (node == null || depth > 24 || visited[0]++ >= 350 || !node.isVisibleToUser()) return;
        if (node.isScrollable()) {
            Rect item = new Rect();
            node.getBoundsInScreen(item);
            if (item.width() >= viewport.width() * 0.8 && item.height() >= viewport.height() * 0.35 &&
                item.top >= viewport.top && item.bottom < viewport.bottom &&
                item.height() > candidate.height()) candidate.set(item);
        }
        for (int index = 0; index < node.getChildCount() && visited[0] < 350; index++) {
            findExploreList(node.getChild(index), viewport, candidate, depth + 1, visited);
        }
    }

    private void hideExploreShield() {
        if (exploreShield == null) return;
        getSystemService(WindowManager.class).removeViewImmediate(exploreShield);
        exploreShield = null;
        exploreShieldBounds.setEmpty();
    }

    private boolean allowSharedReel(AccessibilityNodeInfo root, boolean reel, long elapsed) {
        if (!reel) {
            sharedReelOpenedAt = -1;
            sharedReelAdvanced = false;
            instagramThreadVisible = hasInstagramDirectScreen(root, 0, new int[]{0});
            if (instagramThreadVisible) {
                lastInstagramThread = elapsed;
            } else {
                lastInstagramThread = -1;
            }
            return false;
        }
        instagramThreadVisible = false;
        boolean fromMessages = lastInstagramThread >= 0 && elapsed - lastInstagramThread <= 5000;
        if (sharedReelOpenedAt < 0 && fromMessages) {
            sharedReelOpenedAt = elapsed;
            lastInstagramThread = -1;
        }
        return sharedReelOpenedAt >= 0 && !sharedReelAdvanced;
    }

    private void resetSharedReel() {
        instagramThreadVisible = false;
        lastInstagramThread = -1;
        sharedReelOpenedAt = -1;
        sharedReelAdvanced = false;
    }

    private AccessibilityNodeInfo instagramHomeFeed(AccessibilityNodeInfo root, AccessibilityNodeInfo source) {
        if (visibleId(root, INSTAGRAM, "following_feed_recycler_view", "chronological_feed_recycler_view",
            "comments_recycler_view")) return null;

        Rect tab = visibleInstagramBounds(root, "feed_tab", false);
        Rect container = visibleInstagramBounds(root, "sticky_header_list", false);
        boolean mainToolbar = visibleId(root, INSTAGRAM, "main_feed_action_bar");
        // On reopen the tab icon can be unselected while the restored Home pager already scrolls.
        boolean mainPager = tab != null && container != null &&
            visibleId(root, INSTAGRAM, "swipeable_tab_view_pager", "swipeable_nav_view_pager_inner_recycler_view");
        if (!mainToolbar && !mainPager && visibleInstagramBounds(root, "feed_tab", true) == null &&
            !hasSelectedLabel(root, "Home", "Inicio")) return null;
        for (String id : new String[]{"search_tab", "profile_tab", "clips_tab", "direct_tab"}) {
            if (visibleInstagramBounds(root, id, true) != null) return null;
        }

        for (String id : new String[]{"feed_list", "feed_recycler_view", "home_feed_recycler_view"}) {
            for (AccessibilityNodeInfo list : root.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/" + id)) {
                if (list.isVisibleToUser()) return list;
            }
        }

        for (AccessibilityNodeInfo list : root.findAccessibilityNodeInfosByViewId("android:id/list")) {
            if (list.isVisibleToUser() && fillsInstagramFeed(list, container, tab, root)) return list;
        }
        // Some builds expose the recycler only as the source of the scroll event.
        if (source != null && source.isVisibleToUser() && source.isScrollable() &&
            fillsInstagramFeed(source, container, tab, root)) return source;
        return null;
    }

    private boolean fillsInstagramFeed(AccessibilityNodeInfo list, Rect container, Rect tab,
                                       AccessibilityNodeInfo root) {
        Rect bounds = new Rect();
        list.getBoundsInScreen(bounds);
        if (container != null) {
            Rect overlap = new Rect(bounds);
            return overlap.intersect(container) && overlap.width() >= container.width() * 0.9 &&
                overlap.height() >= container.height() * 0.8;
        }
        if (tab == null) return false;
        Rect viewport = new Rect();
        root.getBoundsInScreen(viewport);
        return bounds.width() >= viewport.width() * 0.9 && bounds.height() >= viewport.height() * 0.6 &&
            Math.abs(tab.top - bounds.bottom) <= tab.height();
    }

    private boolean isScrollWithinHome(AccessibilityNodeInfo source, AccessibilityNodeInfo feed) {
        for (int depth = 0; source != null && depth < 8; depth++, source = source.getParent()) {
            if (feed.equals(source)) return true;
        }
        return false;
    }

    private boolean isAdvancingHomeScroll(AccessibilityEvent event, AccessibilityNodeInfo feed, long elapsed) {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            int verticalDelta = event.getScrollDeltaY();
            if (verticalDelta > 0) return true;
            if (verticalDelta < -1 || event.getScrollDeltaX() > 0 || event.getScrollDeltaX() < -1) return false;
        }
        // Some lists omit scroll deltas. Only use their position after the correction has settled.
        return elapsed - lastHomeScrollCorrection >= 600 &&
            (event.getFromIndex() > 0 || event.getScrollY() > 0) &&
            (feed.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD) ||
                feed.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP));
    }

    private boolean isInstagramTabSelected(AccessibilityNodeInfo tab) {
        if (tab.isSelected()) return true;
        for (int index = 0; index < tab.getChildCount(); index++) {
            AccessibilityNodeInfo child = tab.getChild(index);
            if (child != null && child.isVisibleToUser() && child.isSelected()) return true;
        }
        return false;
    }

    private boolean hasInstagramDirectScreen(AccessibilityNodeInfo node, int depth, int[] visited) {
        if (node == null || depth > 32 || visited[0]++ >= 450 || !node.isVisibleToUser()) return false;
        if (isInstagramDirectId(node)) return true;
        for (int index = 0; index < node.getChildCount() && visited[0] < 450; index++) {
            if (hasInstagramDirectScreen(node.getChild(index), depth + 1, visited)) return true;
        }
        return false;
    }

    private boolean isInstagramDirectNode(AccessibilityNodeInfo node) {
        for (int depth = 0; node != null && depth < 12; depth++, node = node.getParent()) {
            if (isInstagramDirectId(node)) return true;
        }
        return false;
    }

    private boolean isInstagramDirectId(AccessibilityNodeInfo node) {
        String id = String.valueOf(node.getViewIdResourceName());
        return id.startsWith(INSTAGRAM + ":id/direct_thread") ||
            id.startsWith(INSTAGRAM + ":id/direct_message") ||
            id.startsWith(INSTAGRAM + ":id/direct_text_message") ||
            id.startsWith(INSTAGRAM + ":id/direct_row");
    }

    private boolean hasAdvancedSharedReel(AccessibilityEvent event) {
        if (SystemClock.elapsedRealtime() - sharedReelOpenedAt < 250) return false;
        AccessibilityNodeInfo source = event.getSource();
        for (int depth = 0; source != null && depth < 10; depth++, source = source.getParent()) {
            if (isReelPager(source)) {
                return (android.os.Build.VERSION.SDK_INT >= 28 && event.getScrollDeltaY() != 0) ||
                    event.getFromIndex() > 0 || event.getToIndex() > 0 ||
                    event.getScrollY() > 0;
            }
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        return android.os.Build.VERSION.SDK_INT >= 28 && event.getScrollDeltaY() > 0 && root != null &&
            INSTAGRAM.equals(String.valueOf(root.getPackageName())) &&
            visibleId(root, INSTAGRAM, "clips_viewer_view_pager", "clips_viewer_container", "clips_viewer_fragment") &&
            hasLabel(root, false, "Send to a friend", "Enviar a un amigo");
    }

    private boolean isReelPager(AccessibilityNodeInfo node) {
        if (node == null) return false;
        String id = String.valueOf(node.getViewIdResourceName());
        String role = String.valueOf(node.getClassName());
        return id.endsWith(":id/clips_viewer_view_pager") || id.endsWith(":id/clips_viewer_container") ||
            role.endsWith("ViewPager") || role.endsWith("ViewPager2");
    }

    private void pinInstagramHome(AccessibilityNodeInfo feed, long elapsed) {
        if (elapsed - lastHomeScrollCorrection < 250) return;
        lastHomeScrollCorrection = elapsed;

        Bundle position = new Bundle();
        position.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_ROW_INT, 0);
        position.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_COLUMN_INT, 0);
        if (!feed.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_TO_POSITION.getId(), position) &&
            !feed.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
            feed.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId());
        }
    }

    private boolean clickNamedTab(AccessibilityNodeInfo root, String... labels) {
        for (String label : labels) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(label)) {
                if (!node.isVisibleToUser() ||
                    (!label.equalsIgnoreCase(String.valueOf(node.getText())) &&
                     !label.equalsIgnoreCase(String.valueOf(node.getContentDescription())))) continue;
                AccessibilityNodeInfo parent = node.getParent();
                if (node.isClickable() && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                if (parent != null && parent.isClickable() &&
                    parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            }
        }
        return false;
    }

    private boolean isTikTokFeed(AccessibilityNodeInfo root) {
        TikTokScreen screen = new TikTokScreen();
        screen.inspect(root);
        if (screen.otherTab || screen.editing) return false;

        // Feed headers and action buttons may be exposed as content descriptions,
        // and the selected tab can include additional accessibility text.
        return screen.feedSelected || (screen.feedHeader && (screen.homeSelected || screen.videoAction || screen.verticalPager)) ||
            (screen.homeSelected && screen.verticalPager && screen.videoAction);
    }

    private static final class TikTokScreen {
        private static final int MAX_NODES = 500;
        private static final Pattern VIDEO_ACTION_COUNT = Pattern.compile(
            "(?:me gusta|comentarios|compartir|likes?|comments?|share)\\s+\\d.*|" +
            "\\d[\\d.,]*[km]?\\s+(?:me gusta|likes?|comentarios|comments?)");
        boolean feedHeader;
        boolean feedSelected;
        boolean homeSelected;
        boolean otherTab;
        boolean editing;
        boolean videoAction;
        boolean verticalPager;
        int inspected;

        void inspect(AccessibilityNodeInfo node) {
            if (inspected++ >= MAX_NODES || !node.isVisibleToUser()) return;
            CharSequence role = node.getClassName();
            editing |= node.isEditable() || "android.widget.EditText".contentEquals(String.valueOf(role));
            String roleName = String.valueOf(role);
            verticalPager |= roleName.endsWith("ViewPager") || roleName.endsWith("ViewPager2") ||
                node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN) &&
                node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_PAGE_DOWN);

            AccessibilityNodeInfo parent = node.getParent();
            boolean selected = node.isSelected() || (parent != null && parent.isSelected());
            inspectLabel(node.getText(), selected);
            inspectLabel(node.getContentDescription(), selected);

            for (int index = 0; index < node.getChildCount() && inspected < MAX_NODES; index++) {
                AccessibilityNodeInfo child = node.getChild(index);
                if (child != null) inspect(child);
            }
        }

        private void inspectLabel(CharSequence text, boolean selected) {
            if (text == null) return;
            String label = text.toString().trim().toLowerCase(java.util.Locale.ROOT);
            videoAction |= VIDEO_ACTION_COUNT.matcher(label).matches();
            int separator = label.indexOf(',');
            if (separator >= 0) label = label.substring(0, separator).trim();
            switch (label) {
                case "para ti": case "for you": case "siguiendo": case "following":
                    feedHeader = true;
                    feedSelected |= selected;
                    break;
                case "inicio": case "home":
                    homeSelected |= selected;
                    break;
                case "bandeja de entrada": case "inbox": case "perfil": case "profile":
                case "buscar": case "search": case "tienda": case "shop":
                    otherTab |= selected;
                    break;
                case "compartir": case "share": case "comentarios": case "comments":
                case "me gusta": case "like":
                    videoAction = true;
                    break;
                default:
                    break;
            }
        }
    }

    private boolean visibleId(AccessibilityNodeInfo root, String app, String... ids) {
        for (String id : ids) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(app + ":id/" + id)) {
                if (node.isVisibleToUser()) return true;
            }
        }
        return false;
    }

    private boolean hasSelectedLabel(AccessibilityNodeInfo root, String... labels) {
        return hasLabel(root, true, labels);
    }

    private boolean hasLabel(AccessibilityNodeInfo root, boolean selected, String... labels) {
        for (String label : labels) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(label)) {
                if (!node.isVisibleToUser()) continue;
                String title = String.valueOf(node.getText());
                String description = String.valueOf(node.getContentDescription());
                if (!label.equalsIgnoreCase(title) && !label.equalsIgnoreCase(description)) continue;
                AccessibilityNodeInfo parent = node.getParent();
                if (!selected || node.isSelected() || (parent != null && parent.isSelected())) return true;
            }
        }
        return false;
    }

    private boolean blocksApp(JSONObject block, String app) {
        JSONArray apps = block.optJSONArray("apps");
        JSONArray categories = block.optJSONArray("categories");
        if ((apps == null || apps.length() == 0) && (categories == null || categories.length() == 0)) return false;
        if (!isEligible(this, app)) return false;
        if (contains(apps, app)) return true;
        try {
            ApplicationInfo info = getPackageManager().getApplicationInfo(app, 0);
            return contains(apps, info.loadLabel(getPackageManager()).toString()) ||
                contains(categories, category(info));
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    private static boolean activeRule(JSONObject block, long now) {
        switch (block.optString("method")) {
            case "timer": return block.optLong("timerEndsAt") > now;
            case "password": return true;
            case "schedule":
                JSONArray days = block.optJSONArray("scheduleDays");
                ZonedDateTime date = ZonedDateTime.now();
                LocalTime time = date.toLocalTime();
                int weekday = date.getDayOfWeek().getValue() - 1;
                boolean today = contains(days, DAYS[weekday]);
                String from = block.optString("scheduleStart");
                String to = block.optString("scheduleEnd");
                boolean inside;
                try {
                    if (from.isEmpty() || to.isEmpty() || from.equals(to)) {
                        inside = today;
                    } else {
                        LocalTime start = LocalTime.parse(from);
                        LocalTime end = LocalTime.parse(to);
                        inside = end.isAfter(start)
                            ? today && !time.isBefore(start) && time.isBefore(end)
                            : (today && !time.isBefore(start)) ||
                                (contains(days, DAYS[(weekday + 6) % 7]) && time.isBefore(end));
                    }
                } catch (java.time.DateTimeException invalid) {
                    return false;
                }
                return block.optBoolean("scheduleAllowOnly") ? !inside : inside;
            default: return false;
        }
    }

    private static boolean contains(JSONArray items, String wanted) {
        if (items == null || wanted == null) return false;
        for (int index = 0; index < items.length(); index++) {
            if (wanted.equalsIgnoreCase(items.optString(index))) return true;
        }
        return false;
    }

    static String category(ApplicationInfo app) {
        switch (app.packageName) {
            case "com.android.chrome":
            case "org.mozilla.firefox":
            case "com.microsoft.emmx":
            case "com.sec.android.app.sbrowser": return "browsers";
            default:
                switch (app.category) {
                    case ApplicationInfo.CATEGORY_SOCIAL: return "social";
                    case ApplicationInfo.CATEGORY_VIDEO: return "video";
                    case ApplicationInfo.CATEGORY_GAME: return "games";
                    default: return null;
                }
        }
    }

    static boolean isEligible(Context context, String app) {
        if (context.getPackageName().equals(app) || app.equals("android") ||
            app.equals("com.android.settings") || app.equals("com.android.systemui")) return false;
        TelecomManager telecom = context.getSystemService(TelecomManager.class);
        if (telecom != null && (app.equals(telecom.getDefaultDialerPackage()) ||
            app.equals(telecom.getSystemDialerPackage()))) return false;
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo launcher = context.getPackageManager().resolveActivity(home, 0);
        return launcher == null || !app.equals(launcher.activityInfo.packageName);
    }
}
