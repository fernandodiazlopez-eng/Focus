package com.focus.antiscroll;

import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import android.os.UserManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import org.json.JSONArray;
import org.json.JSONObject;
final class HabitState {
    private static final String CHANNEL = "habit_streaks";
    private static final long DAY = 86400000;
    private static final long FIVE_MINUTES = 300000;
    static final long STEP_GOAL = 1500;
    private static long nextNightCheck;

    HabitState() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("habits", Context.MODE_PRIVATE);
    }

    static boolean supportsNights() {
        return Build.VERSION.SDK_INT >= 28;
    }

    static boolean hasUsageAccess(Context context) {
        return supportsNights() && ((AppOpsManager) context.getSystemService(AppOpsManager.class)).checkOpNoThrow("android:get_usage_stats", Process.myUid(), context.getPackageName()) == 0;
    }

    static boolean hasNotifications(Context context) {
        return ((NotificationManager) context.getSystemService(NotificationManager.class)).areNotificationsEnabled();
    }

    private static void complete(SharedPreferences p, SharedPreferences.Editor edit, String key, int units) {
        int previous = p.getInt(key, 0);
        int count = previous + units;
        edit.putInt(key, count);
        if (count / 21 > previous / 21) {
            edit.putBoolean(key + "_wildcard", true);
        }
    }

    private static int miss(SharedPreferences p, SharedPreferences.Editor edit, String key) {
        if (p.getBoolean(key + "_wildcard", false)) {
            edit.putBoolean(key + "_wildcard", false);
            return 0;
        }
        edit.putInt(key, 0);
        return p.getInt(key, 0);
    }

    private static void notifyLoss(Context context, String key, int lost) {
        String title;
        StringBuilder sb;
        String str;
        if (lost == 0 || !hasNotifications(context)) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            return;
        }
        boolean es = !prefs(context).getString("language", "es").equals("en");
        if (key.equals("focus")) {
            title = es ? "Focus activo" : "Focus active";
        } else if (key.equals("night")) {
            title = es ? "Buen horario" : "Good sleep schedule";
        } else {
            title = es ? "Dar una vuelta" : "Go outside";
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, es ? "Rachas de hábitos" : "Habit streaks", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder contentTitle = new Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.focus_icon_mark).setContentTitle(title);
        if (es) {
            sb = new StringBuilder();
            str = "Has perdido tu racha de ";
        } else {
            sb = new StringBuilder();
            str = "You lost your streak of ";
        }
        manager.notify(key, 1, contentTitle.setContentText(sb.append(str).append(lost).append(".").toString()).setContentIntent(open).setAutoCancel(true).build());
    }

    static synchronized void updateFocus(Context context, JSONObject config, long now) {
        SharedPreferences p = prefs(context);
        long start = p.getLong("focus_start", 0L);
        boolean enabled = FocusState.enabled(config, now);
        if (start == 0) {
            if (enabled) {
                p.edit().putLong("focus_start", now).apply();
            }
            return;
        }
        long end = enabled ? now : Math.min(now, config.optLong("pendingDeactivateAt", now));
        int units = (int) Math.max(0L, (end - start) / DAY);
        if (units > 0) {
            SharedPreferences.Editor edit = p.edit().putLong("focus_start", (((long) units) * DAY) + start);
            complete(p, edit, "focus", units);
            edit.apply();
        }
        if (!enabled) {
            SharedPreferences.Editor edit2 = p.edit().remove("focus_start");
            int lost = miss(p, edit2, "focus");
            edit2.apply();
            notifyLoss(context, "focus", lost);
        }
    }

    static synchronized void syncFocus(Context context, String config) {
        long now = System.currentTimeMillis();
        updateFocus(context, FocusState.config(context), now);
        FocusState.saveConfig(context, config);
        updateFocus(context, FocusState.config(context), now);
    }
    private static long timestamp(LocalDate date, int hour, ZoneId zone) {
        return date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli();
    }

    private static boolean onVacation(String date, Set<String> periods) {
        for (String period : periods) {
            if (date.compareTo(period.substring(0, 10)) >= 0 && date.compareTo(period.substring(11)) <= 0) {
                return true;
            }
        }
        return false;
    }
    private static Boolean exceeded(Context context, LocalDate night, long from, long until, ZoneId zone) {
        try {
            UsageStatsManager manager = context.getSystemService(UsageStatsManager.class);
            UsageEvents events = manager.queryEvents(timestamp(night.minusDays(1), 0, zone), until);
            if (events == null) return null;

            UsageEvents.Event event = new UsageEvents.Event();
            boolean interactive = false;
            boolean unlocked = false;
            long session = -1;
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                long at = event.getTimeStamp();
                switch (event.getEventType()) {
                    case UsageEvents.Event.SCREEN_INTERACTIVE: interactive = true; break;
                    case UsageEvents.Event.SCREEN_NON_INTERACTIVE: interactive = false; break;
                    case UsageEvents.Event.KEYGUARD_SHOWN: unlocked = false; break;
                    case UsageEvents.Event.KEYGUARD_HIDDEN: unlocked = true; break;
                    case UsageEvents.Event.DEVICE_SHUTDOWN:
                    case UsageEvents.Event.DEVICE_STARTUP:
                        interactive = false;
                        unlocked = false;
                        break;
                    default: continue;
                }
                if (interactive && unlocked) {
                    if (session < 0) session = at;
                } else if (session >= 0) {
                    if (at - Math.max(from, session) > FIVE_MINUTES) return true;
                    session = -1;
                }
            }
            return session >= 0 && until - Math.max(from, session) > FIVE_MINUTES;
        } catch (SecurityException unavailable) {
            return null;
        }
    }

    private static void updateNight(Context context, SharedPreferences prefs, long now, LocalDate today, ZoneId zone) {
        if (!hasUsageAccess(context)) {
            if (prefs.contains("night_next")) {
                prefs.edit().remove("night_next").putBoolean("night_unknown", true).apply();
            }
            return;
        }
        if (!context.getSystemService(UserManager.class).isUserUnlocked() || now < nextNightCheck) return;
        nextNightCheck = now + 15_000;

        long stored = prefs.getLong("night_next", today.plusDays(1).toEpochDay());
        long first = Math.max(stored, today.minusDays(2).toEpochDay());
        if (first != stored) {
            prefs.edit().putLong("night_next", first).putBoolean("night_unknown", true).apply();
        } else if (!prefs.contains("night_next")) {
            prefs.edit().putLong("night_next", first).apply();
        }

        Set<String> vacations = prefs.getStringSet("vacations", Collections.emptySet());
        for (long day = first; day <= today.toEpochDay(); day++) {
            LocalDate night = LocalDate.ofEpochDay(day);
            LocalDate evening = night.minusDays(1);
            String date = evening.toString();
            long end = timestamp(night, 7, zone);
            HolidayCalendar.refresh(context, evening.getYear());
            Set<String> holidays = HolidayCalendar.dates(context, evening.getYear());
            if (onVacation(date, vacations)) {
                if (now < end) return;
                prefs.edit().putLong("night_next", day + 1).apply();
                continue;
            }
            if (holidays == null) return;

            int weekday = evening.getDayOfWeek().getValue();
            boolean optional = weekday == 5 || weekday == 6 || holidays.contains(date);
            Boolean failed = exceeded(context, night, timestamp(night, 0, zone), Math.min(now, end), zone);
            if (failed == null || (!failed && now < end)) return;
            SharedPreferences.Editor edit = prefs.edit().putLong("night_next", day + 1).remove("night_unknown");
            int lost = 0;
            if (!failed) complete(prefs, edit, "night", 1);
            else if (!optional) lost = miss(prefs, edit, "night");
            edit.apply();
            notifyLoss(context, "night", lost);
        }
    }

    static synchronized void refresh(Context context, long now) {
        updateFocus(context, FocusState.config(context), now);
        SharedPreferences p = prefs(context);
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        updateNight(context, p, now, today, zone);
    }

    static synchronized long nextWalkDay(Context context, long today) {
        long next;
        SharedPreferences p = prefs(context);
        long stored = p.getLong("walk_next", today);
        next = Math.max(today - 27, Math.min(today, stored));
        if (!p.contains("walk_next") || stored < next) {
            p.edit().putLong("walk_next", next).apply();
        }
        return next;
    }

    static synchronized void recordSteps(Context context, long day, long count, boolean closed) {
        SharedPreferences p = prefs(context);
        if (day != p.getLong("walk_next", day)) {
            return;
        }
        SharedPreferences.Editor edit = p.edit();
        int lost = 0;
        if (p.getLong("walk_last", 0L) != day) {
            if (count >= STEP_GOAL) {
                complete(p, edit, "walk", 1);
                edit.putLong("walk_last", day);
            } else if (closed) {
                lost = miss(p, edit, "walk");
            }
        }
        if (closed) {
            edit.putLong("walk_next", 1 + day);
        }
        edit.apply();
        notifyLoss(context, "walk", lost);
    }

    static synchronized void setVacation(Context context, String from, String to, boolean remove) {
        LocalDate start = LocalDate.parse(from);
        LocalDate end = LocalDate.parse(to);
        if (end.isBefore(start) || start.getYear() < 2000 || end.getYear() > 9999) {
            return;
        }
        SharedPreferences p = prefs(context);
        Set<String> dates = new HashSet<>(p.getStringSet("vacations", Collections.emptySet()));
        String period = start + "/" + end;
        if (remove) {
            dates.remove(period);
        } else {
            dates.add(period);
        }
        p.edit().putStringSet("vacations", dates).apply();
        nextNightCheck = 0L;
    }

    static synchronized JSONObject snapshot(Context context, String language) {
        JSONObject data;
        SharedPreferences p = prefs(context);
        if (!language.equals(p.getString("language", ""))) {
            p.edit().putString("language", language).apply();
        }
        refresh(context, System.currentTimeMillis());
        data = new JSONObject();
        String[] strArr = {"focus", "night", "walk"};
        for (int i = 0; i < 3; i++) {
            String key = strArr[i];
            JSONObject item = new JSONObject();
            FocusState.put(item, "count", Integer.valueOf(p.getInt(key, 0)));
            FocusState.put(item, "wildcard", Boolean.valueOf(p.getBoolean(key + "_wildcard", false)));
            FocusState.put(data, key, item);
        }
        FocusState.put(data, "walkToday", Boolean.valueOf(p.getLong("walk_last", 0L) == LocalDate.now().toEpochDay()));
        FocusState.put(data, "usageAccess", Boolean.valueOf(hasUsageAccess(context)));
        FocusState.put(data, "supportsNights", Boolean.valueOf(supportsNights()));
        FocusState.put(data, "nightUnknown", Boolean.valueOf(p.getBoolean("night_unknown", false)));
        LocalDate today = LocalDate.now();
        int calendarYear = LocalDate.ofEpochDay(p.getLong("night_next", today.plusDays(1L).toEpochDay())).minusDays(1L).getYear();
        HolidayCalendar.refresh(context, calendarYear);
        FocusState.put(data, "pendingCalendarYear", HolidayCalendar.dates(context, calendarYear) == null ? Integer.valueOf(calendarYear) : JSONObject.NULL);
        FocusState.put(data, "notifications", Boolean.valueOf(hasNotifications(context)));
        FocusState.put(data, "vacations", new JSONArray(new TreeSet<>(p.getStringSet("vacations", Collections.emptySet()))));
        return data;
    }
}
