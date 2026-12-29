package com.focus.antiscroll;

import android.app.AlarmManager;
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
    private static final long REMINDER_INTERVAL = 2 * DAY;
    private static final long RECHECK_INTERVAL = DAY / 2;
    private static final String[] HABITS = {"focus", "night", "walk"};
    static final long STEP_GOAL = 1500;
    private static long nextNightCheck;
    private static boolean remindersRestored;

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

    private static void complete(Context context, SharedPreferences p, SharedPreferences.Editor edit, String key, int units) {
        int previous = p.getInt(key, 0);
        int count = previous + units;
        edit.putInt(key, count);
        if (p.contains(reminderKey(key))) {
            edit.remove(reminderKey(key));
            notificationManager(context).cancel(key, 1);
            notificationManager(context).cancel(key, 2);
        }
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

    private static String reminderKey(String habit) {
        return habit + "_reminder_due";
    }

    private static NotificationManager notificationManager(Context context) {
        return context.getSystemService(NotificationManager.class);
    }

    private static String habitTitle(String habit, boolean spanish) {
        switch (habit) {
            case "focus": return spanish ? "Focus activo" : "Focus active";
            case "night": return spanish ? "Buen horario" : "Good sleep schedule";
            default: return spanish ? "Dar una vuelta" : "Go outside";
        }
    }

    private static void notifyHabit(Context context, String habit, int lostDays) {
        if (!hasNotifications(context)) return;
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return;

        boolean spanish = !"en".equals(prefs(context).getString("language", "es"));
        String title = habitTitle(habit, spanish);
        String prompt = spanish ? "¿Quieres retomarlo?" : "Ready to get back into it?";
        String message;
        if (lostDays > 0) {
            String days = lostDays + (lostDays == 1 ? (spanish ? " día" : " day") : (spanish ? " días" : " days"));
            message = spanish ? "Has perdido una racha de " + days + ". " + prompt
                : "You lost a " + days + " streak. " + prompt;
        } else {
            message = spanish ? "Hace tiempo que no retomas este hábito. " + prompt
                : "It's been a while since you picked up this habit again. " + prompt;
        }
        NotificationManager manager = notificationManager(context);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
            spanish ? "Rachas de hábitos" : "Habit streaks", NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent = new Intent(context, MainActivity.class).setAction(MainActivity.OPEN_HABITS)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open = PendingIntent.getActivity(context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(habit, lostDays > 0 ? 1 : 2, new Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.focus_icon_mark)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(new Notification.BigTextStyle().bigText(message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build());
    }

    private static void recordLoss(Context context, String habit, int lostDays, long now) {
        if (lostDays <= 0) return;
        prefs(context).edit().putLong(reminderKey(habit), now + REMINDER_INTERVAL).apply();
        notifyHabit(context, habit, lostDays);
        scheduleReminders(context);
    }

    private static void scheduleReminders(Context context) {
        SharedPreferences p = prefs(context);
        long due = Long.MAX_VALUE;
        for (String habit : HABITS) due = Math.min(due, p.getLong(reminderKey(habit), Long.MAX_VALUE));
        PendingIntent alarm = PendingIntent.getBroadcast(context, 0,
            new Intent(context, HabitReminderReceiver.class), PendingIntent.FLAG_IMMUTABLE);
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (due == Long.MAX_VALUE) manager.cancel(alarm);
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, alarm);
    }

    static synchronized void onReminderDue(Context context) {
        long now = System.currentTimeMillis();
        remindersRestored = true;
        refresh(context, now);
        SharedPreferences p = prefs(context);
        LocalDate today = LocalDate.now();
        SharedPreferences.Editor updated = p.edit();
        for (String habit : HABITS) {
            String key = reminderKey(habit);
            if (p.getLong(key, Long.MAX_VALUE) > now) continue;
            boolean stillPending;
            switch (habit) {
                case "focus":
                    stillPending = !FocusState.enabled(FocusState.config(context), now);
                    break;
                case "night":
                    Set<String> vacations = p.getStringSet("vacations", Collections.emptySet());
                    stillPending = hasUsageAccess(context) && !p.getBoolean("night_unknown", false)
                        && p.getLong("night_next", 0) > today.toEpochDay()
                        && !onVacation(today.toString(), vacations)
                        && !onVacation(today.minusDays(1).toString(), vacations);
                    break;
                default:
                    // Health Connect steps are only available while Focus is open.
                    stillPending = p.getLong("walk_last_missed_day", 0) == today.minusDays(1).toEpochDay();
                    break;
            }
            if (stillPending) notifyHabit(context, habit, 0);
            updated.putLong(key, now + (stillPending ? REMINDER_INTERVAL : RECHECK_INTERVAL));
        }
        updated.apply();
        scheduleReminders(context);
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
            complete(context, p, edit, "focus", units);
            edit.apply();
        }
        if (!enabled) {
            SharedPreferences.Editor edit2 = p.edit().remove("focus_start");
            int lost = miss(p, edit2, "focus");
            edit2.apply();
            recordLoss(context, "focus", lost, now);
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
            if (!failed) complete(context, prefs, edit, "night", 1);
            else if (!optional) lost = miss(prefs, edit, "night");
            edit.apply();
            recordLoss(context, "night", lost, now);
        }
    }

    static synchronized void refresh(Context context, long now) {
        updateFocus(context, FocusState.config(context), now);
        SharedPreferences p = prefs(context);
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        updateNight(context, p, now, today, zone);
        if (!remindersRestored) {
            remindersRestored = true;
            scheduleReminders(context);
        }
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
                complete(context, p, edit, "walk", 1);
                edit.putLong("walk_last", day);
            } else if (closed) {
                edit.putLong("walk_last_missed_day", day);
                lost = miss(p, edit, "walk");
            }
        }
        if (closed) {
            edit.putLong("walk_next", 1 + day);
        }
        edit.apply();
        recordLoss(context, "walk", lost, System.currentTimeMillis());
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
