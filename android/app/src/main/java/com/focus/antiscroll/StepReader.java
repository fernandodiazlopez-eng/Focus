package com.focus.antiscroll;

import android.app.Activity;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.StepsRecord;
import android.os.Build;
import android.os.OutcomeReceiver;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.json.JSONObject;
final class StepReader {
    static final String PERMISSION = "android.permission.health.READ_STEPS";
    private final Activity activity;
    private volatile boolean available;
    private volatile boolean granted;
    private long nextRead;
    private boolean reading;
    private volatile Long steps;
    private volatile long stepsDay = Long.MIN_VALUE;

    StepReader(Activity activity) {
        this.activity = activity;
    }

    void refresh() {
        if (Build.VERSION.SDK_INT < 34 || !activity.hasWindowFocus()) {
            return;
        }
        HealthConnectManager manager = (HealthConnectManager) activity.getSystemService(HealthConnectManager.class);
        available = manager != null;
        granted = activity.checkSelfPermission(PERMISSION) == 0;
        if (!available || !granted || reading || System.currentTimeMillis() < nextRead) {
            return;
        }
        ZoneId zone = ZoneId.systemDefault();
        final LocalDate today = LocalDate.now(zone);
        final LocalDate date = LocalDate.ofEpochDay(HabitState.nextWalkDay(activity, today.toEpochDay()));
        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.equals(today) ? Instant.now() : date.plusDays(1L).atStartOfDay(zone).toInstant();
        if (end.isAfter(start)) {
            AggregateRecordsRequest<Long> request = new AggregateRecordsRequest.Builder(new TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(end).build()).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build();
            reading = true;
            nextRead = System.currentTimeMillis() + 15000;
            try {
                manager.aggregate(request, activity.getMainExecutor(), new OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException>() {
                    public void onResult(AggregateRecordsResponse<Long> result) {
                        reading = false;
                        if (activity.isDestroyed()) {
                            return;
                        }
                        Long count = result.get(StepsRecord.STEPS_COUNT_TOTAL);
                        HabitState.recordSteps(activity, date.toEpochDay(), count == null ? 0 : count, date.isBefore(today));
                        if (date.equals(today)) {
                            steps = count;
                            stepsDay = date.toEpochDay();
                        } else {
                            nextRead = 0;
                            refresh();
                        }
                    }

                    public void onError(HealthConnectException error) {
                        reading = false;
                        steps = null;
                    }
                });
            } catch (SecurityException e) {
                reading = false;
                granted = false;
            }
        }
    }

    void addStatus(JSONObject data) {
        FocusState.put(data, "stepsAvailable", Boolean.valueOf(available));
        FocusState.put(data, "stepsGranted", Boolean.valueOf(granted));
        Long count = steps;
        FocusState.put(data, "stepsToday", (count == null || stepsDay != LocalDate.now().toEpochDay()) ? JSONObject.NULL : count);
        FocusState.put(data, "stepGoal", 1500L);
    }
}
