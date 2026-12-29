package com.focus.antiscroll;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;
final class HolidayCalendar {
    private static final String MADRID = "https://datos.madrid.es/api/3/action/package_show?id=300082-0-calendario_laboral";
    private static final DateTimeFormatter SPANISH_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final Map<Integer, Long> nextRefresh = new HashMap();
    private static final String[] KNOWN_DATES = {"2026-01-01 2026-01-06 2026-04-02 2026-04-03 2026-05-01 2026-05-02 2026-05-15 2026-08-15 2026-10-12 2026-11-02 2026-11-09 2026-12-07 2026-12-08 2026-12-25", "2027-01-01 2027-01-06 2027-03-19 2027-03-25 2027-03-26 2027-05-01 2027-05-15 2027-08-16 2027-10-12 2027-11-01 2027-11-09 2027-12-06 2027-12-08 2027-12-25"};

    HolidayCalendar() {
    }

    static Set<String> dates(Context context, int year) {
        String downloaded = cache(context).getString(Integer.toString(year), null);
        if (downloaded == null && year >= 2026 && year <= 2027) {
            downloaded = KNOWN_DATES[year - 2026];
        }
        if (downloaded == null) {
            return null;
        }
        Set<String> result = new HashSet<>();
        Collections.addAll(result, downloaded.split(" "));
        return result;
    }

    static synchronized void refresh(Context context, final int year) {
        long now = System.currentTimeMillis();
        if (now < nextRefresh.getOrDefault(Integer.valueOf(year), 0L).longValue()) {
            return;
        }
        nextRefresh.put(Integer.valueOf(year), Long.valueOf(TimeUnit.HOURS.toMillis(2L) + now));
        final Context app = context.getApplicationContext();
        new Thread(() -> updateCalendar(app, year), "focus-calendar-" + year).start();
    }

    private static void updateCalendar(Context app, int year) {
        try {
            Set<String> days = madridDates(year);
            cache(app).edit().putString(Integer.toString(year), String.join(" ", days)).apply();
            synchronized (HolidayCalendar.class) {
                nextRefresh.put(Integer.valueOf(year), Long.valueOf(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1L)));
            }
        } catch (Exception e) {
            Log.i("FocusCalendar", "Official holiday calendar unavailable for " + year);
        }
    }

    private static SharedPreferences cache(Context context) {
        return context.getSharedPreferences("madrid_city_holidays", 0);
    }

    private static Set<String> madridDates(int year) throws Exception {
        JSONArray resources = new JSONObject(downloadText(MADRID)).getJSONObject("result").getJSONArray("resources");
        List<String> annual = new ArrayList<>();
        List<String> accumulated = new ArrayList<>();
        for (int i = 0; i < resources.length(); i++) {
            JSONObject item = resources.getJSONObject(i);
            if ("CSV".equalsIgnoreCase(item.optString("format"))) {
                String url = item.getString("url");
                if ("datos.madrid.es".equals(new URL(url).getHost())) {
                    if (item.toString().contains(Integer.toString(year))) {
                        annual.add(url);
                    } else if (item.toString().toLowerCase(Locale.ROOT).contains("acumulado")) {
                        accumulated.add(url);
                    }
                }
            }
        }
        annual.addAll(accumulated);
        for (String url2 : annual) {
            Set<String> dates = new HashSet<>();
            for (String line : downloadText(url2).split("\\R")) {
                String[] columns = line.replace("\ufeff", "").split(";", 5);
                if (columns.length >= 5 && columns[0].endsWith("/" + year) && columns[2].toLowerCase(Locale.ROOT).contains("festivo") && columns[3].toLowerCase(Locale.ROOT).startsWith("festivo")) {
                    dates.add(LocalDate.parse(columns[0], SPANISH_DATE).toString());
                }
            }
            if (dates.size() == 14) {
                return dates;
            }
        }
        throw new IOException("Incomplete city calendar");
    }

    private static String downloadText(String address) throws IOException {
        return new String(download(address), StandardCharsets.UTF_8);
    }

    private static byte[] download(String address) throws IOException {
        URL url = new URL(address);
        if (!"https".equals(url.getProtocol())) {
            throw new IOException("Calendar requires HTTPS");
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setInstanceFollowRedirects(false);
        try (InputStream input = connection.getInputStream();
             ByteArrayOutputStream data = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (data.size() + read > 4_000_000) throw new IOException("Calendar exceeds size limit");
                data.write(buffer, 0, read);
            }
            return data.toByteArray();
        } finally {
            connection.disconnect();
        }
    }
}
