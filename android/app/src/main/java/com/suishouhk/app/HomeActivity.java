package com.suishouhk.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HomeActivity extends Activity {

    private static final String BASE = "https://hongkongwork.duckdns.org";
    private static final int REQ_LOCATION = 301;
    private static final int COLOR_ACTIVE = Color.parseColor("#10B981");
    private static final int COLOR_INACTIVE = Color.parseColor("#94A3B8");

    private View root;
    private View homeScroll;
    private View placeholderPage;
    private TextView tvPlaceholderEmoji;
    private TextView tvPlaceholderTitle;
    private TextView tvHomeSubtitle;
    private ImageView btnRefreshHome;
    private LinearLayout bottomNav;

    private TextView tvWeatherDistrict;
    private TextView tvWeatherTemp;
    private TextView tvWeatherCond;
    private TextView tvWeatherRain;
    private TextView tvExchangeValue;
    private TextView tvExchangeSub;
    private TextView tvMtrDistance;
    private TextView tvMtrStation;
    private TextView tvMtrLines;
    private TextView tvMtrNext;
    private View cardHolo;
    private View cardWuyue;

    private ImageView ivNavHome;
    private ImageView ivNavNotes;
    private ImageView ivNavExpenses;
    private ImageView ivNavIncome;
    private TextView tvNavHome;
    private TextView tvNavNotes;
    private TextView tvNavExpenses;
    private TextView tvNavIncome;

    private double lat = 22.3193;
    private double lng = 114.1694;

    private View incomePage;
    private IncomeController incomeController;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(3);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupWindow();
        setContentView(R.layout.activity_home);
        bindViews();
        setupInsets();
        setupNav();
        setupCards();
        setupDate();
        setupLogoClip();
        incomePage = findViewById(R.id.incomePage);
        incomeController = new IncomeController(this, incomePage);
        setupUpdateUi();

        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            applyLastLocation();
            loadAll();
        } else {
            loadAll();
            boolean asked = getSharedPreferences("suishouhk", MODE_PRIVATE).getBoolean("asked_location", false);
            if (!asked) {
                requestPermissions(
                        new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                        REQ_LOCATION);
            }
        }
    }

    private void setupWindow() {
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        flags |= View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        decor.setSystemUiVisibility(flags);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
    }

    private void bindViews() {
        root = findViewById(R.id.homeRoot);
        homeScroll = findViewById(R.id.homeScroll);
        placeholderPage = findViewById(R.id.placeholderPage);
        tvPlaceholderEmoji = findViewById(R.id.tvPlaceholderEmoji);
        tvPlaceholderTitle = findViewById(R.id.tvPlaceholderTitle);
        tvHomeSubtitle = findViewById(R.id.tvHomeSubtitle);
        btnRefreshHome = findViewById(R.id.btnRefreshHome);
        bottomNav = findViewById(R.id.bottomNav);

        tvWeatherDistrict = findViewById(R.id.tvWeatherDistrict);
        tvWeatherTemp = findViewById(R.id.tvWeatherTemp);
        tvWeatherCond = findViewById(R.id.tvWeatherCond);
        tvWeatherRain = findViewById(R.id.tvWeatherRain);
        tvExchangeValue = findViewById(R.id.tvExchangeValue);
        tvExchangeSub = findViewById(R.id.tvExchangeSub);
        tvMtrDistance = findViewById(R.id.tvMtrDistance);
        tvMtrStation = findViewById(R.id.tvMtrStation);
        tvMtrLines = findViewById(R.id.tvMtrLines);
        tvMtrNext = findViewById(R.id.tvMtrNext);

        cardHolo = findViewById(R.id.cardHolo);
        cardWuyue = findViewById(R.id.cardWuyue);

        ivNavHome = findViewById(R.id.ivNavHome);
        ivNavNotes = findViewById(R.id.ivNavNotes);
        ivNavExpenses = findViewById(R.id.ivNavExpenses);
        ivNavIncome = findViewById(R.id.ivNavIncome);
        tvNavHome = findViewById(R.id.tvNavHome);
        tvNavNotes = findViewById(R.id.tvNavNotes);
        tvNavExpenses = findViewById(R.id.tvNavExpenses);
        tvNavIncome = findViewById(R.id.tvNavIncome);
    }

    private void setupLogoClip() {
        View logo = findViewById(R.id.homeLogo);
        if (logo != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            logo.setClipToOutline(true);
        }
    }

    @SuppressWarnings("deprecation")
    private void setupInsets() {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = Math.max(insets.getSystemWindowInsetBottom(), 0);
            v.setPadding(0, top, 0, 0);
            int density = Math.round(getResources().getDisplayMetrics().density);
            ViewGroup.LayoutParams lp = bottomNav.getLayoutParams();
            lp.height = 64 * density + bottom;
            bottomNav.setLayoutParams(lp);
            bottomNav.setPadding(0, 0, 0, bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    private void setupNav() {
        findViewById(R.id.navHome).setOnClickListener(v -> showTab(0));
        findViewById(R.id.navNotes).setOnClickListener(v -> showTab(1));
        findViewById(R.id.navExpenses).setOnClickListener(v -> showTab(2));
        findViewById(R.id.navIncome).setOnClickListener(v -> showTab(3));
        applyNavState(0);
    }

    private void showTab(int index) {
        homeScroll.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        boolean placeholder = index == 1 || index == 2;
        placeholderPage.setVisibility(placeholder ? View.VISIBLE : View.GONE);
        incomePage.setVisibility(index == 3 ? View.VISIBLE : View.GONE);
        String[] emojis = {null, "📝", "💸", "💰"};
        String[] titles = {null,
                getString(R.string.tab_notes),
                getString(R.string.tab_expenses),
                getString(R.string.tab_income)};
        if (placeholder) {
            tvPlaceholderEmoji.setText(emojis[index]);
            tvPlaceholderTitle.setText(titles[index]);
        }
        applyNavState(index);
        if (index == 3) incomeController.onShow();
    }

    private void applyNavState(int index) {
        ImageView[] icons = {ivNavHome, ivNavNotes, ivNavExpenses, ivNavIncome};
        TextView[] labels = {tvNavHome, tvNavNotes, tvNavExpenses, tvNavIncome};
        for (int i = 0; i < icons.length; i++) {
            icons[i].setColorFilter(i == index ? COLOR_ACTIVE : COLOR_INACTIVE);
            labels[i].setTextColor(i == index ? COLOR_ACTIVE : COLOR_INACTIVE);
        }
    }

    private void setupUpdateUi() {
        TextView btnVersion = findViewById(R.id.btnHomeVersion);
        btnVersion.setText("v" + UpdateChecker.versionName(this) + " · 检查更新");
        btnVersion.setOnClickListener(v -> UpdateChecker.check(this, true));
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateChecker.check(this, false);
    }

    private void setupDate() {
        Calendar c = Calendar.getInstance();
        String[] week = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        String date = (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日 "
                + week[c.get(Calendar.DAY_OF_WEEK) - 1];
        tvHomeSubtitle.setText("香港 · " + date);
    }

    private void setupCards() {
        btnRefreshHome.setOnClickListener(v -> {
            btnRefreshHome.animate().rotationBy(360f).setDuration(500).start();
            loadAll();
        });
        View.OnClickListener openLink = v -> {
            if (v.getId() == R.id.cardHolo) {
                openUrl(BASE + "/holo");
            } else if (v.getId() == R.id.cardWuyue) {
                openUrl(BASE + "/wuyue.html");
            }
        };
        cardHolo.setOnClickListener(openLink);
        cardWuyue.setOnClickListener(openLink);
        findViewById(R.id.cardBus).setOnClickListener(v ->
                Toast.makeText(this, "巴士收藏下一步再做", Toast.LENGTH_SHORT).show());
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "打不开链接", Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    private void applyLastLocation() {
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm == null) return;
            Location best = null;
            String[] providers = {
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
            };
            for (String p : providers) {
                try {
                    Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) {
                        best = l;
                    }
                } catch (SecurityException ignored) {
                } catch (Exception ignored) {
                }
            }
            if (best != null) {
                lat = best.getLatitude();
                lng = best.getLongitude();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION) {
            getSharedPreferences("suishouhk", MODE_PRIVATE).edit().putBoolean("asked_location", true).apply();
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                applyLastLocation();
                loadAll();
            }
        }
    }

    private void loadAll() {
        loadWeather();
        loadMtr();
        loadExchange();
    }

    private void loadWeather() {
        io.execute(() -> {
            try {
                String url = BASE + "/api/weather?lat=" + lat + "&lng=" + lng;
                JSONObject json = new JSONObject(httpGet(url));
                if (!json.optBoolean("success")) throw new Exception("weather failed");
                JSONObject d = json.getJSONObject("data");
                JSONObject cur = d.getJSONObject("current");
                JSONObject loc = d.getJSONObject("location");
                JSONArray rain = d.optJSONArray("next3Hours");

                double temp = cur.optDouble("temperature", 0);
                double feels = cur.optDouble("feelsLike", temp);
                int code = cur.optInt("weatherCode", -1);
                int prob = 0;
                if (rain != null) {
                    for (int i = 0; i < rain.length(); i++) {
                        JSONObject r = rain.optJSONObject(i);
                        if (r != null) prob = Math.max(prob, r.optInt("prob", 0));
                    }
                }

                final String district = loc.optString("district", "香港");
                final String tempText = Math.round(temp) + "°";
                final String condText = weatherIcon(code) + " " + weatherName(code)
                        + " · 体感 " + Math.round(feels) + "°";
                final String rainText = "☔ 3 小时降雨 " + prob + "%";

                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tvWeatherDistrict.setText(district);
                    tvWeatherTemp.setText(tempText);
                    tvWeatherCond.setText(condText);
                    tvWeatherRain.setText(rainText);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tvWeatherTemp.setText("--°");
                    tvWeatherCond.setText("获取失败");
                    tvWeatherRain.setText("点右上角刷新重试");
                });
            }
        });
    }

    private void loadMtr() {
        io.execute(() -> {
            try {
                String url = BASE + "/api/mtr?lat=" + lat + "&lng=" + lng;
                JSONObject json = new JSONObject(httpGet(url));
                if (!json.optBoolean("success")) throw new Exception("mtr failed");
                JSONObject d = json.getJSONObject("data");
                JSONObject station = d.getJSONObject("station");
                JSONArray lines = d.optJSONArray("lines");

                final String name = station.optString("nameTc", "—");
                double distanceKm = d.optDouble("distanceKm", -1);
                final String distanceText = distanceKm < 0 ? ""
                        : (distanceKm < 1
                        ? Math.round(distanceKm * 1000) + "m"
                        : String.format(Locale.US, "%.1fkm", distanceKm));

                StringBuilder names = new StringBuilder();
                JSONArray stationLines = station.optJSONArray("lines");
                if (stationLines != null) {
                    for (int i = 0; i < stationLines.length(); i++) {
                        JSONObject l = stationLines.optJSONObject(i);
                        if (l == null) continue;
                        if (names.length() > 0) names.append(" · ");
                        names.append(l.optString("name", ""));
                    }
                }
                final String lineText = names.length() > 0 ? names.toString() : "—";

                String nextText = "暂无班次";
                if (lines != null) {
                    outer:
                    for (int i = 0; i < lines.length(); i++) {
                        JSONObject line = lines.optJSONObject(i);
                        if (line == null) continue;
                        JSONArray up = line.optJSONArray("up");
                        JSONArray down = line.optJSONArray("down");
                        if (up != null && up.length() > 0) {
                            JSONObject t = up.optJSONObject(0);
                            if (t != null) {
                                nextText = "下一班 " + t.optString("dest", "") + " " + etaText(t.optInt("ttnt", 0));
                                break outer;
                            }
                        }
                        if (down != null && down.length() > 0) {
                            JSONObject t = down.optJSONObject(0);
                            if (t != null) {
                                nextText = "下一班 " + t.optString("dest", "") + " " + etaText(t.optInt("ttnt", 0));
                                break outer;
                            }
                        }
                    }
                }
                final String fNext = nextText;

                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tvMtrStation.setText(name);
                    tvMtrDistance.setText(distanceText);
                    tvMtrLines.setText(lineText);
                    tvMtrNext.setText(fNext);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tvMtrStation.setText("--");
                    tvMtrLines.setText("获取失败");
                    tvMtrNext.setText("下一班 --");
                });
            }
        });
    }

    private void loadExchange() {
        io.execute(() -> {
            try {
                JSONObject json = new JSONObject(httpGet(BASE + "/api/exchange-rate"));
                if (!json.optBoolean("success")) throw new Exception("rate failed");
                JSONObject d = json.getJSONObject("data");
                double rate = d.optDouble("hkdToCny", 0);
                double reverse = d.optDouble("cnyToHkd", 0);
                final String valueText = "¥" + String.format(Locale.US, "%.2f", 100 * rate);
                final String subText = "1 CNY = " + String.format(Locale.US, "%.4f", reverse) + " HKD";
                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tvExchangeValue.setText(valueText);
                    tvExchangeSub.setText(subText);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tvExchangeValue.setText("¥--");
                    tvExchangeSub.setText("获取失败");
                });
            }
        });
    }

    private String etaText(int ttnt) {
        if (ttnt <= 0) return "即将";
        return ttnt + "分";
    }

    private String weatherName(int code) {
        switch (code) {
            case 0: return "晴天";
            case 1: return "大致晴朗";
            case 2: return "多云";
            case 3: return "阴天";
            case 45: return "雾";
            case 48: return "雾凇";
            case 51: return "小毛毛雨";
            case 53: return "毛毛雨";
            case 55: return "大毛毛雨";
            case 61: return "小雨";
            case 63: return "中雨";
            case 65: return "大雨";
            case 71: return "小雪";
            case 73: return "中雪";
            case 75: return "大雪";
            case 77: return "雪粒";
            case 80: return "小阵雨";
            case 81: return "中阵雨";
            case 82: return "大阵雨";
            case 85: return "小阵雪";
            case 86: return "大阵雪";
            case 95: return "雷暴";
            case 96: return "雷暴伴冰雹";
            case 99: return "雷暴伴大冰雹";
            default: return "";
        }
    }

    private String weatherIcon(int code) {
        switch (code) {
            case 0: return "☀️";
            case 1: return "🌤️";
            case 2: return "⛅";
            case 3: return "☁️";
            case 45: case 48: return "🌫️";
            case 51: case 53: case 55: return "🌦️";
            case 61: case 63: case 65: return "🌧️";
            case 71: case 73: case 75: case 77: return "🌨️";
            case 80: case 81: return "🌦️";
            case 82: return "🌧️";
            case 85: case 86: return "🌨️";
            case 95: case 96: case 99: return "⛈️";
            default: return "🌤️";
        }
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public void onBackPressed() {
        if (placeholderPage.getVisibility() == View.VISIBLE
                || (incomePage != null && incomePage.getVisibility() == View.VISIBLE)) {
            showTab(0);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
        if (incomeController != null) incomeController.dispose();
    }
}
