package com.suishouhk.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 收入模块（原生实现，样式对齐网站收入页） */
public class IncomeController {

    private static final String[] SHIFTS = {"早班", "晚班", "半工", "日班", "补贴"};
    private static final String[] INDUSTRIES = {"地盘", "酒楼", "补贴"};
    private static final String[] COMPANIES = {"国益", "煌府", "益哥"};
    private static final String[] FILTER_OPTIONS = {"全部", "地盘", "酒楼", "补贴"};

    private interface StringCallback {
        void onPick(String value);
    }

    private static class Pattern {
        String industry, company, shift;
        double hours, amount;
        int count;
        String latestDate;
    }

    private final Activity activity;
    private final View page;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);

    private int year;
    private int month;
    private String industryFilter = null;
    private boolean showAmount = false;
    private boolean loaded = false;
    private boolean loading = false;
    private int requestSeq = 0;

    private final List<IncomeRecord> items = new ArrayList<>();
    private JSONObject stats;

    private TextView tvMonth;
    private ImageView btnPrev;
    private ImageView btnNext;
    private TextView tvIncomeEmoji;
    private TextView tvIncomeLabel;
    private TextView tvIncomeValue;
    private TextView tvIncomeDays;
    private TextView tvIncomeHours;
    private TextView tvIncomeRecords;
    private TextView btnFilter;
    private TextView btnToggle;
    private TextView btnCharts;
    private View incomeLoading;
    private IncomeCalendarView calendar;

    private Runnable loadingRunnable;

    public IncomeController(Activity activity, View page) {
        this.activity = activity;
        this.page = page;
        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH) + 1;
        bindViews();
        setupUi();
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private float sp(float v) {
        return v * activity.getResources().getDisplayMetrics().scaledDensity;
    }

    private void bindViews() {
        tvMonth = page.findViewById(R.id.tvIncomeMonth);
        btnPrev = page.findViewById(R.id.btnIncomePrev);
        btnNext = page.findViewById(R.id.btnIncomeNext);
        tvIncomeEmoji = page.findViewById(R.id.tvIncomeEmoji);
        tvIncomeLabel = page.findViewById(R.id.tvIncomeLabel);
        tvIncomeValue = page.findViewById(R.id.tvIncomeValue);
        tvIncomeDays = page.findViewById(R.id.tvIncomeDays);
        tvIncomeHours = page.findViewById(R.id.tvIncomeHours);
        tvIncomeRecords = page.findViewById(R.id.tvIncomeRecords);
        btnFilter = page.findViewById(R.id.btnIncomeFilter);
        btnToggle = page.findViewById(R.id.btnIncomeToggle);
        btnCharts = page.findViewById(R.id.btnIncomeCharts);
        incomeLoading = page.findViewById(R.id.incomeLoading);
        calendar = page.findViewById(R.id.incomeCalendar);
        calendar.setMonth(year, month, items, showAmount);
    }

    private void setupUi() {
        btnPrev.setOnClickListener(v -> changeMonth(-1));
        btnNext.setOnClickListener(v -> changeMonth(1));
        page.findViewById(R.id.btnIncomeYear).setOnClickListener(v ->
                Toast.makeText(activity, "年度报告下一步做", Toast.LENGTH_SHORT).show());
        btnFilter.setOnClickListener(v -> showFilterDialog());
        btnToggle.setOnClickListener(v -> {
            showAmount = !showAmount;
            calendar.setShowAmount(showAmount);
            applyShowAmount();
        });
        btnCharts.setOnClickListener(v ->
                Toast.makeText(activity, "数据分析下一步做", Toast.LENGTH_SHORT).show());
        page.findViewById(R.id.btnAddIncome).setOnClickListener(v -> openSheet(null));
        calendar.setOnDayClickListener(this::openDayDialog);
        updateMonthLabel();
        updateFilterLabel();
        updateToggleLabel();
        updateStats();
    }

    public void onShow() {
        if (Api.token(activity).isEmpty()) {
            try {
                activity.startActivity(new Intent(activity, MainActivity.class));
                activity.finish();
            } catch (Exception ignored) {
            }
            return;
        }
        load();
    }

    public void dispose() {
        if (loadingRunnable != null) main.removeCallbacks(loadingRunnable);
        io.shutdownNow();
    }

    private void changeMonth(int delta) {
        if (loading) return;
        Calendar now = Calendar.getInstance();
        now.set(year, month - 1, 1);
        now.add(Calendar.MONTH, delta);
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH) + 1;
        updateMonthLabel();
        load();
    }

    private void updateMonthLabel() {
        tvMonth.setText(String.format(Locale.US, "%d年%02d月", year, month));
    }

    private void updateFilterLabel() {
        String emoji;
        if ("地盘".equals(industryFilter)) emoji = "🏗️";
        else if ("酒楼".equals(industryFilter)) emoji = "🍽️";
        else if ("补贴".equals(industryFilter)) emoji = "💰";
        else emoji = "🏭";
        btnFilter.setText(emoji + "  ▾");
    }

    private void updateToggleLabel() {
        btnToggle.setText(showAmount ? "💰" : "🏷️");
    }

    private void applyShowAmount() {
        updateToggleLabel();
        updateStats();
    }

    private void showFilterDialog() {
        int checked = 0;
        if ("地盘".equals(industryFilter)) checked = 1;
        else if ("酒楼".equals(industryFilter)) checked = 2;
        else if ("补贴".equals(industryFilter)) checked = 3;
        AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle("筛选行业");
        b.setSingleChoiceItems(FILTER_OPTIONS, checked, (d, which) -> {
            industryFilter = which == 0 ? null : FILTER_OPTIONS[which];
            updateFilterLabel();
            d.dismiss();
            load();
        });
        b.show();
    }

    private void showLoadingSoon() {
        if (incomeLoading.getVisibility() == View.VISIBLE) return;
        if (loadingRunnable != null) main.removeCallbacks(loadingRunnable);
        loadingRunnable = () -> {
            if (loading) incomeLoading.setVisibility(View.VISIBLE);
        };
        main.postDelayed(loadingRunnable, 200);
    }

    private void hideLoading() {
        if (loadingRunnable != null) {
            main.removeCallbacks(loadingRunnable);
            loadingRunnable = null;
        }
        incomeLoading.setVisibility(View.GONE);
    }

    private void load() {
        final int seq = ++requestSeq;
        loading = true;
        showLoadingSoon();
        final int fy = year;
        final int fm = month;
        final String fi = industryFilter;
        io.execute(() -> {
            try {
                String path = "/api/income?year=" + fy + "&month=" + fm
                        + "&page=1&limit=2000"
                        + (fi != null ? "&industry=" + android.net.Uri.encode(fi) : "");
                JSONObject json = Api.request(activity, "GET", path, null);
                if (!json.optBoolean("success")) {
                    throw new Exception(json.optString("error", "加载失败"));
                }
                JSONObject data = json.optJSONObject("data");
                final List<IncomeRecord> list = new ArrayList<>();
                JSONArray arr = data != null ? data.optJSONArray("items") : null;
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) list.add(IncomeRecord.fromJson(o));
                    }
                }
                final JSONObject fStats = data != null ? data.optJSONObject("stats") : null;
                main.post(() -> {
                    if (seq != requestSeq) return;
                    loading = false;
                    loaded = true;
                    hideLoading();
                    if (activity.isFinishing()) return;
                    items.clear();
                    items.addAll(list);
                    stats = fStats;
                    updateAll();
                });
            } catch (Api.AuthException e) {
                main.post(() -> {
                    if (seq != requestSeq) return;
                    loading = false;
                    hideLoading();
                    handleAuthExpired();
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (seq != requestSeq) return;
                    loading = false;
                    hideLoading();
                    if (!activity.isFinishing()) {
                        Toast.makeText(activity, "加载失败，请稍后重试", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void handleAuthExpired() {
        activity.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE).edit().remove("token").apply();
        Toast.makeText(activity, "登录已过期，请重新登录", Toast.LENGTH_LONG).show();
        try {
            activity.startActivity(new Intent(activity, MainActivity.class));
            activity.finish();
        } catch (Exception ignored) {
        }
    }

    private void updateAll() {
        updateMonthLabel();
        updateFilterLabel();
        updateToggleLabel();
        updateStats();
        calendar.setMonth(year, month, items, showAmount);
    }

    private void updateStats() {
        double totalIncome = 0;
        double totalHours = 0;
        int totalRecords = 0;
        if (stats != null) {
            totalIncome = stats.optDouble("totalIncome", 0);
            totalHours = stats.optDouble("totalHours", 0);
            totalRecords = stats.optInt("totalRecords", 0);
        }

        Calendar now = Calendar.getInstance();
        boolean currentMonth = year == now.get(Calendar.YEAR) && month == now.get(Calendar.MONTH) + 1;
        int daysInMonth = getDaysInMonth(year, month);
        int totalDays = currentMonth ? now.get(Calendar.DAY_OF_MONTH) : daysInMonth;

        Set<String> workDays = new HashSet<>();
        for (IncomeRecord r : items) {
            if (r.date == null || r.date.length() < 10) continue;
            String d = r.date.substring(0, 10);
            int dayNum;
            try {
                dayNum = Integer.parseInt(d.substring(8, 10));
            } catch (Exception e) {
                continue;
            }
            if (dayNum <= totalDays) workDays.add(d);
        }

        tvIncomeDays.setText(workDays.size() + " / " + totalDays + " 天");
        tvIncomeHours.setText(String.format(Locale.US, "%.1f h", totalHours));
        tvIncomeRecords.setText(totalRecords + " 笔");

        tvIncomeLabel.setVisibility(View.VISIBLE);
        tvIncomeLabel.setText(R.string.income_label);
        if (showAmount) {
            tvIncomeEmoji.setText("💰");
            tvIncomeValue.setText("$ " + Math.round(totalIncome));
        } else {
            tvIncomeEmoji.setText("💪");
            tvIncomeValue.setText("做牛做马");
        }
    }

    private int getDaysInMonth(int y, int m) {
        Calendar c = Calendar.getInstance();
        c.set(y, m - 1, 1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    private String ymd(int y, int m, int d) {
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d);
    }

    private int dayOfMonth(String date) {
        if (date == null || date.length() < 10) return -1;
        try {
            return Integer.parseInt(date.substring(8, 10));
        } catch (Exception e) {
            return -1;
        }
    }

    private String dateLabel(String date) {
        if (date == null || date.length() < 10) return "";
        try {
            int y = Integer.parseInt(date.substring(0, 4));
            int m = Integer.parseInt(date.substring(5, 7));
            int d = Integer.parseInt(date.substring(8, 10));
            Calendar c = Calendar.getInstance();
            c.set(y, m - 1, d);
            String[] week = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
            return String.format(Locale.US, "%d月%d日 %s", m, d, week[c.get(Calendar.DAY_OF_WEEK) - 1]);
        } catch (Exception e) {
            return date;
        }
    }

    // ================== 日详情 ==================

    private void openDayDialog(int day) {
        final List<IncomeRecord> recs = new ArrayList<>();
        for (IncomeRecord r : items) {
            if (dayOfMonth(r.date) == day) recs.add(r);
        }
        double total = 0;
        for (IncomeRecord r : recs) total += r.amount;

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_day_income, null);
        dialog.setContentView(view);
        ((TextView) view.findViewById(R.id.tvDayDialogTitle)).setText(
                String.format(Locale.US, "%d年%02d月%02d日", year, month, day));
        ((TextView) view.findViewById(R.id.tvDayTotal)).setText(String.format(Locale.US, "HK$ %.2f", total));
        ((TextView) view.findViewById(R.id.tvDayCount)).setText(recs.size() + " 笔");

        LinearLayout container = view.findViewById(R.id.dayRecordsContainer);
        for (final IncomeRecord r : recs) {
            container.addView(buildDayRow(r, dialog));
        }

        view.findViewById(R.id.btnDayClose).setOnClickListener(v -> dialog.dismiss());
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.55f);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.9f);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            w.setAttributes(lp);
        }
        dialog.show();
    }

    private View buildDayRow(final IncomeRecord r, final Dialog dayDialog) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        boxLp.topMargin = dp(10);
        box.setLayoutParams(boxLp);
        box.setPadding(0, dp(10), 0, 0);

        View divider = new View(activity);
        divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        divider.setBackgroundColor(Color.parseColor("#F1F5F9"));

        LinearLayout first = new LinearLayout(activity);
        first.setOrientation(LinearLayout.HORIZONTAL);
        first.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(activity);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(10), dp(10));
        dot.setLayoutParams(dotLp);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setCornerRadius(dp(2));
        dotBg.setColor(companyColor(r.company));
        dot.setBackground(dotBg);
        first.addView(dot);

        TextView industry = new TextView(activity);
        industry.setText(r.industry);
        industry.setTextSize(11);
        industry.setTextColor(Color.parseColor("#047857"));
        industry.setPadding(dp(6), dp(2), dp(6), dp(2));
        GradientDrawable indBg = new GradientDrawable();
        indBg.setCornerRadius(dp(4));
        indBg.setColor(Color.parseColor("#ECFDF5"));
        industry.setBackground(indBg);
        LinearLayout.LayoutParams indLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        indLp.leftMargin = dp(6);
        first.addView(industry, indLp);

        if (r.shift != null && !r.shift.isEmpty()) {
            TextView shift = new TextView(activity);
            shift.setText(r.shift);
            shift.setTextSize(11);
            shift.setTextColor(Color.parseColor("#94A3B8"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            first.addView(shift, lp);
        }
        if (r.company != null && !r.company.isEmpty()) {
            TextView company = new TextView(activity);
            company.setText(r.company);
            company.setTextSize(11);
            company.setTextColor(Color.parseColor("#94A3B8"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            first.addView(company, lp);
        }
        box.addView(first);

        LinearLayout second = new LinearLayout(activity);
        second.setOrientation(LinearLayout.HORIZONTAL);
        second.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams secondLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secondLp.topMargin = dp(4);

        TextView amount = new TextView(activity);
        amount.setText(String.format(Locale.US, "HK$ %.2f", r.amount));
        amount.setTextSize(14);
        amount.setTextColor(Color.parseColor("#1F2937"));
        amount.setTypeface(amount.getTypeface(), android.graphics.Typeface.BOLD);
        second.addView(amount);

        if (r.hours > 0) {
            TextView hours = new TextView(activity);
            hours.setText(String.format(Locale.US, "%.1fh", r.hours));
            hours.setTextSize(11);
            hours.setTextColor(Color.parseColor("#94A3B8"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(8);
            second.addView(hours, lp);
        }

        View spacer = new View(activity);
        second.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));

        TextView edit = new TextView(activity);
        edit.setText("编辑");
        edit.setTextSize(12);
        edit.setTextColor(Color.parseColor("#60A5FA"));
        edit.setPadding(dp(8), dp(4), dp(8), dp(4));
        edit.setOnClickListener(v -> {
            dayDialog.dismiss();
            openSheet(r);
        });
        second.addView(edit);

        TextView delete = new TextView(activity);
        delete.setText("删除");
        delete.setTextSize(12);
        delete.setTextColor(Color.parseColor("#F87171"));
        delete.setPadding(dp(8), dp(4), dp(8), dp(4));
        delete.setOnClickListener(v -> confirmDelete(r, dayDialog));
        second.addView(delete);

        box.addView(second, secondLp);

        if (r.note != null && !r.note.isEmpty()) {
            TextView note = new TextView(activity);
            note.setText(r.note);
            note.setTextSize(11);
            note.setTextColor(Color.parseColor("#94A3B8"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(3);
            box.addView(note, lp);
        }

        return box;
    }

    private void confirmDelete(final IncomeRecord r, final Dialog dayDialog) {
        new AlertDialog.Builder(activity)
                .setMessage("确定删除这条收入记录？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, w) -> {
                    dayDialog.dismiss();
                    io.execute(() -> {
                        try {
                            JSONObject json = Api.request(activity, "DELETE", "/api/income/" + r.id, null);
                            final boolean ok = json.optBoolean("success");
                            final String msg = json.optString("error", "删除失败");
                            main.post(() -> {
                                if (activity.isFinishing()) return;
                                Toast.makeText(activity, ok ? "已删除" : msg, Toast.LENGTH_SHORT).show();
                                if (ok) load();
                            });
                        } catch (Exception e) {
                            main.post(() -> {
                                if (!activity.isFinishing()) {
                                    Toast.makeText(activity, "删除失败", Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
                })
                .show();
    }

    private static int companyColor(String company) {
        switch (company == null ? "" : company) {
            case "国益": return Color.parseColor("#D4536A");
            case "煌府": return Color.parseColor("#3B7DD8");
            case "益哥": return Color.parseColor("#44A64D");
            case "司": return Color.parseColor("#D97A2E");
            default: return Color.parseColor("#8B5CF6");
        }
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    // ================== 新增 / 编辑底部弹层 ==================

    private static class SheetHolder {
        Dialog dialog;
        View root;
        TextView tabTemplate, tabForm;
        View templatePanel;
        View formPanel;
        TextView tvQuickDate, tvQuickDateLabel, tvQuickDaySummary;
        TextView chipToday, chipYesterday, chipDayBefore;
        LinearLayout patternContainer;
        TextView tvPatternHint, tvPatternTotal, btnPatternClear, btnPatternSubmit;
        TextView tvFormShift, tvFormDate, tvFormIndustry, tvFormCompany;
        EditText etFormAmount, etFormHours, etFormNote;
        TextView btnFormSave, btnFormCancel;
    }

    private SheetHolder sheet;
    private String quickDate;
    private final Set<String> selectedKeys = new HashSet<>();
    private final List<Pattern> patterns = new ArrayList<>();
    private boolean quickBusy = false;

    private void openSheet(final IncomeRecord edit) {
        final boolean isEdit = edit != null;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final View root = LayoutInflater.from(activity).inflate(R.layout.dialog_income_sheet, null);
        dialog.setContentView(root);

        final SheetHolder h = new SheetHolder();
        h.dialog = dialog;
        int screenH = activity.getResources().getDisplayMetrics().heightPixels;
        MaxHeightScrollView sheetScroll = root.findViewById(R.id.sheetScroll);
        sheetScroll.setMaxHeight(Math.max(dp(220), (int) (screenH * 0.72f) - dp(110)));
        h.root = root;
        h.tabTemplate = root.findViewById(R.id.tabTemplate);
        h.tabForm = root.findViewById(R.id.tabForm);
        h.templatePanel = root.findViewById(R.id.templatePanel);
        h.formPanel = root.findViewById(R.id.formPanel);
        h.tvQuickDate = root.findViewById(R.id.tvQuickDate);
        h.tvQuickDateLabel = root.findViewById(R.id.tvQuickDateLabel);
        h.tvQuickDaySummary = root.findViewById(R.id.tvQuickDaySummary);
        h.chipToday = root.findViewById(R.id.chipToday);
        h.chipYesterday = root.findViewById(R.id.chipYesterday);
        h.chipDayBefore = root.findViewById(R.id.chipDayBefore);
        h.patternContainer = root.findViewById(R.id.patternContainer);
        h.tvPatternHint = root.findViewById(R.id.tvPatternHint);
        h.tvPatternTotal = root.findViewById(R.id.tvPatternTotal);
        h.btnPatternClear = root.findViewById(R.id.btnPatternClear);
        h.btnPatternSubmit = root.findViewById(R.id.btnPatternSubmit);
        h.tvFormShift = root.findViewById(R.id.tvFormShift);
        h.tvFormDate = root.findViewById(R.id.tvFormDate);
        h.tvFormIndustry = root.findViewById(R.id.tvFormIndustry);
        h.tvFormCompany = root.findViewById(R.id.tvFormCompany);
        h.etFormAmount = root.findViewById(R.id.etFormAmount);
        h.etFormHours = root.findViewById(R.id.etFormHours);
        h.etFormNote = root.findViewById(R.id.etFormNote);
        h.btnFormSave = root.findViewById(R.id.btnFormSave);
        h.btnFormCancel = root.findViewById(R.id.btnFormCancel);
        sheet = h;

        ((TextView) root.findViewById(R.id.sheetTitle)).setText(
                isEdit ? R.string.income_edit_title : R.string.income_add_title);
        root.findViewById(R.id.sheetClose).setOnClickListener(v -> dialog.dismiss());

        selectedKeys.clear();
        Calendar now = Calendar.getInstance();
        quickDate = ymd(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        buildPatterns();

        if (isEdit) {
            root.findViewById(R.id.sheetTabs).setVisibility(View.GONE);
            showForm(h, edit);
        } else {
            setupTemplateUi(h);
            showTemplate(h);
        }

        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.4f);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            w.setAttributes(lp);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    private void showTemplate(SheetHolder h) {
        h.templatePanel.setVisibility(View.VISIBLE);
        h.formPanel.setVisibility(View.GONE);
        h.tabTemplate.setBackgroundResource(R.drawable.bg_segment_selected);
        h.tabTemplate.setTextColor(Color.parseColor("#0F172A"));
        h.tabForm.setBackgroundResource(0);
        h.tabForm.setTextColor(Color.parseColor("#64748B"));
        updateQuickDateUi();
        renderPatterns();
    }

    private void showForm(SheetHolder h, IncomeRecord edit) {
        h.templatePanel.setVisibility(View.GONE);
        h.formPanel.setVisibility(View.VISIBLE);
        h.tabTemplate.setBackgroundResource(0);
        h.tabTemplate.setTextColor(Color.parseColor("#64748B"));
        h.tabForm.setBackgroundResource(R.drawable.bg_segment_selected);
        h.tabForm.setTextColor(Color.parseColor("#0F172A"));

        if (edit == null) {
            h.tvFormShift.setText("早班  ▾");
            h.tvFormDate.setText(quickDate == null ? ymd(Calendar.getInstance().get(Calendar.YEAR),
                    Calendar.getInstance().get(Calendar.MONTH) + 1,
                    Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) : quickDate);
            h.tvFormIndustry.setText("地盘  ▾");
            h.tvFormCompany.setText("国益  ▾");
            h.etFormAmount.setText("");
            h.etFormHours.setText("");
            h.etFormNote.setText("");
            h.btnFormSave.setText(R.string.income_save);
        } else {
            h.tvFormShift.setText((edit.shift == null || edit.shift.isEmpty() ? "早班" : edit.shift) + "  ▾");
            h.tvFormDate.setText(edit.date != null && edit.date.length() >= 10 ? edit.date.substring(0, 10) : "");
            h.tvFormIndustry.setText((edit.industry == null || edit.industry.isEmpty() ? "地盘" : edit.industry) + "  ▾");
            h.tvFormCompany.setText((edit.company == null || edit.company.isEmpty() ? "国益" : edit.company) + "  ▾");
            h.etFormAmount.setText(trimNumber(edit.amount));
            h.etFormHours.setText(edit.hours > 0 ? trimNumber(edit.hours) : "");
            h.etFormNote.setText(edit.note == null ? "" : edit.note);
            h.btnFormSave.setText(R.string.income_save_edit);
        }

        h.tvFormShift.setOnClickListener(v -> pickOption("班次", SHIFTS, h.tvFormShift));
        h.tvFormIndustry.setOnClickListener(v -> pickOption("行业", INDUSTRIES, h.tvFormIndustry));
        h.tvFormCompany.setOnClickListener(v -> pickOption("公司", COMPANIES, h.tvFormCompany));
        h.tvFormDate.setOnClickListener(v -> {
            String date = h.tvFormDate.getText().toString().trim();
            int[] ymdd = parseYmd(date);
            Calendar c = Calendar.getInstance();
            if (ymdd == null) {
                ymdd = new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)};
            }
            DatePickerDialog picker = new DatePickerDialog(activity, (view, y, m, d) -> {
                h.tvFormDate.setText(ymd(y, m + 1, d));
            }, ymdd[0], ymdd[1] - 1, ymdd[2]);
            picker.show();
        });

        final IncomeRecord editRecord = edit;
        h.btnFormCancel.setOnClickListener(v -> h.dialog.dismiss());
        h.btnFormSave.setOnClickListener(v -> saveForm(h, editRecord));
    }

    private String trimNumber(double v) {
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.US, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private int[] parseYmd(String s) {
        if (s == null || s.length() < 10) return null;
        try {
            return new int[]{
                    Integer.parseInt(s.substring(0, 4)),
                    Integer.parseInt(s.substring(5, 7)),
                    Integer.parseInt(s.substring(8, 10))
            };
        } catch (Exception e) {
            return null;
        }
    }

    private void pickOption(String title, final String[] options, final TextView target) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setItems(options, (d, which) -> target.setText(options[which] + "  ▾"))
                .show();
    }

    private void saveForm(final SheetHolder h, final IncomeRecord edit) {
        String date = h.tvFormDate.getText().toString().trim();
        String amountStr = h.etFormAmount.getText().toString().trim();
        if (date.isEmpty() || amountStr.isEmpty()) {
            Toast.makeText(activity, "请填写日期和金额", Toast.LENGTH_SHORT).show();
            return;
        }
        double amount;
        double hours = 0;
        try {
            amount = Double.parseDouble(amountStr);
            String hs = h.etFormHours.getText().toString().trim();
            if (!hs.isEmpty()) hours = Double.parseDouble(hs);
        } catch (Exception e) {
            Toast.makeText(activity, "金额/工时格式不正确", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount <= 0) {
            Toast.makeText(activity, "请输入正确的金额", Toast.LENGTH_SHORT).show();
            return;
        }

        final IncomeRecord rec = new IncomeRecord();
        rec.date = date;
        rec.amount = amount;
        rec.hours = hours;
        rec.note = h.etFormNote.getText().toString().trim();
        rec.shift = stripArrow(h.tvFormShift.getText().toString());
        rec.industry = stripArrow(h.tvFormIndustry.getText().toString());
        rec.company = stripArrow(h.tvFormCompany.getText().toString());
        rec.id = edit != null ? edit.id : null;

        h.btnFormSave.setEnabled(false);
        h.btnFormSave.setAlpha(0.6f);
        h.btnFormSave.setText("保存中...");

        io.execute(() -> {
            try {
                JSONObject json;
                if (edit != null) {
                    json = Api.request(activity, "PUT", "/api/income/" + edit.id, rec.toBody());
                } else {
                    json = Api.request(activity, "POST", "/api/income", rec.toBody());
                }
                final boolean ok = json.optBoolean("success");
                final String msg = json.optString("error", "保存失败");
                main.post(() -> {
                    if (activity.isFinishing()) return;
                    if (ok) {
                        h.dialog.dismiss();
                        Toast.makeText(activity, "已保存", Toast.LENGTH_SHORT).show();
                        load();
                    } else {
                        h.btnFormSave.setEnabled(true);
                        h.btnFormSave.setAlpha(1f);
                        h.btnFormSave.setText(edit != null ? R.string.income_save_edit : R.string.income_save);
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (activity.isFinishing()) return;
                    h.btnFormSave.setEnabled(true);
                    h.btnFormSave.setAlpha(1f);
                    h.btnFormSave.setText(edit != null ? R.string.income_save_edit : R.string.income_save);
                    Toast.makeText(activity, "保存失败", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private String stripArrow(String s) {
        if (s == null) return "";
        return s.replace("▾", "").replace("  ", " ").trim();
    }

    // ================== 模板补记 ==================

    private void setupTemplateUi(final SheetHolder h) {
        h.tabTemplate.setOnClickListener(v -> showTemplate(h));
        h.tabForm.setOnClickListener(v -> {
            if (quickDate == null) quickDate = ymd(Calendar.getInstance().get(Calendar.YEAR),
                    Calendar.getInstance().get(Calendar.MONTH) + 1,
                    Calendar.getInstance().get(Calendar.DAY_OF_MONTH));
            showForm(h, null);
        });

        h.tvQuickDate.setOnClickListener(v -> openQuickDatePicker(h));
        h.chipToday.setOnClickListener(v -> setQuickDate(h, dayShift(0)));
        h.chipYesterday.setOnClickListener(v -> setQuickDate(h, dayShift(1)));
        h.chipDayBefore.setOnClickListener(v -> setQuickDate(h, dayShift(2)));
        h.btnPatternClear.setOnClickListener(v -> {
            selectedKeys.clear();
            renderPatterns();
        });
        h.btnPatternSubmit.setOnClickListener(v -> submitSelected());
    }

    private String dayShift(int ago) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -ago);
        return ymd(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private void openQuickDatePicker(SheetHolder h) {
        int[] parts = parseYmd(quickDate);
        Calendar now = Calendar.getInstance();
        if (parts == null) parts = new int[]{now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)};
        DatePickerDialog picker = new DatePickerDialog(activity, (view, y, m, d) -> {
            setQuickDate(h, ymd(y, m + 1, d));
        }, parts[0], parts[1] - 1, parts[2]);
        picker.show();
    }

    private void setQuickDate(SheetHolder h, String date) {
        quickDate = date;
        updateQuickDateUi();
        renderPatterns();
    }

    private void updateQuickDateUi() {
        SheetHolder h = sheet;
        if (h == null) return;
        h.tvQuickDate.setText(quickDate);
        h.tvQuickDateLabel.setText(dateLabel(quickDate));
        h.chipToday.setSelected(quickDate.equals(dayShift(0)));
        h.chipYesterday.setSelected(quickDate.equals(dayShift(1)));
        h.chipDayBefore.setSelected(quickDate.equals(dayShift(2)));
        updateChipColors(h.chipToday);
        updateChipColors(h.chipYesterday);
        updateChipColors(h.chipDayBefore);
        refreshQuickDaySummary();
    }

    private void updateChipColors(TextView chip) {
        boolean sel = chip.isSelected();
        chip.setTextColor(sel ? Color.parseColor("#047857") : Color.parseColor("#475569"));
        chip.setTypeface(null, sel ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private void refreshQuickDaySummary() {
        final SheetHolder h = sheet;
        if (h == null) return;
        final List<IncomeRecord> dayRecs = new ArrayList<>();
        boolean sameMonth = false;
        int[] parts = parseYmd(quickDate);
        if (parts != null && parts[0] == year && parts[1] == month) {
            sameMonth = true;
            for (IncomeRecord r : items) {
                if (r.date != null && r.date.length() >= 10 && r.date.substring(0, 10).equals(quickDate)) {
                    dayRecs.add(r);
                }
            }
        }
        if (sameMonth) {
            setQuickDaySummary(dayRecs);
            return;
        }
        h.tvQuickDaySummary.setText("加载中…");
        if (parts == null) return;
        final String targetDate = quickDate;
        io.execute(() -> {
            List<IncomeRecord> fetched = new ArrayList<>();
            try {
                String path = "/api/income?year=" + parts[0] + "&month=" + parts[1] + "&page=1&limit=500";
                JSONObject json = Api.request(activity, "GET", path, null);
                if (json.optBoolean("success")) {
                    JSONObject data = json.optJSONObject("data");
                    JSONArray arr = data != null ? data.optJSONArray("items") : null;
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) continue;
                            IncomeRecord r = IncomeRecord.fromJson(o);
                            if (r.date != null && r.date.length() >= 10
                                    && r.date.substring(0, 10).equals(targetDate)) {
                                fetched.add(r);
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            final List<IncomeRecord> result = fetched;
            main.post(() -> {
                if (sheet != h || !targetDate.equals(quickDate)) return;
                setQuickDaySummary(result);
            });
        });
    }

    private void setQuickDaySummary(List<IncomeRecord> recs) {
        SheetHolder h = sheet;
        if (h == null) return;
        if (recs.isEmpty()) {
            h.tvQuickDaySummary.setText(R.string.income_day_empty);
        } else {
            double total = 0;
            for (IncomeRecord r : recs) total += r.amount;
            h.tvQuickDaySummary.setText(String.format(Locale.US, "当天已记 %d 笔 · HK$ %.0f", recs.size(), total));
        }
    }

    private void buildPatterns() {
        patterns.clear();
        Calendar limit = Calendar.getInstance();
        limit.add(Calendar.MONTH, -2);
        Map<String, Pattern> map = new LinkedHashMap<>();
        for (IncomeRecord i : items) {
            if (i.date == null || i.date.isEmpty()) continue;
            int[] p = parseYmd(i.date);
            Calendar d = Calendar.getInstance();
            if (p != null) d.set(p[0], p[1] - 1, p[2]);
            if (d.before(limit)) continue;
            if ((i.industry == null || i.industry.isEmpty())
                    && (i.company == null || i.company.isEmpty())) continue;
            String key = patternKey(i.industry, i.company, i.shift, i.hours);
            Pattern pat = map.get(key);
            if (pat == null) {
                pat = new Pattern();
                pat.industry = i.industry == null ? "" : i.industry;
                pat.company = i.company == null ? "" : i.company;
                pat.shift = i.shift == null ? "" : i.shift;
                pat.hours = i.hours;
                pat.amount = i.amount;
                pat.latestDate = i.date;
                pat.count = 0;
                map.put(key, pat);
            }
            pat.count++;
            if (i.date.compareTo(pat.latestDate) > 0) {
                pat.latestDate = i.date;
                pat.amount = i.amount;
            }
        }
        List<Pattern> list = new ArrayList<>(map.values());
        list.sort((a, b) -> Integer.compare(b.count, a.count));
        for (int i = 0; i < list.size() && i < 6; i++) patterns.add(list.get(i));
    }

    private String patternKey(String industry, String company, String shift, double hours) {
        return (industry == null ? "" : industry) + "::"
                + (company == null ? "" : company) + "::"
                + (shift == null ? "" : shift) + "::" + trimNumber(hours);
    }

    private void renderPatterns() {
        SheetHolder h = sheet;
        if (h == null) return;
        h.patternContainer.removeAllViews();

        if (patterns.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText("还没有可用的工作模板\n先到「新类型」手动记一笔，之后同样的工作会出现在这里");
            empty.setTextSize(12);
            empty.setTextColor(Color.parseColor("#6B7280"));
            empty.setGravity(Gravity.CENTER);
            empty.setLineSpacing(dp(3), 1f);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12));
            bg.setColor(Color.parseColor("#F8FAFC"));
            bg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
            empty.setBackground(bg);
            empty.setPadding(dp(18), dp(22), dp(18), dp(22));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(12);
            h.patternContainer.addView(empty, lp);
            updatePatternFooter();
            return;
        }

        for (int i = 0; i < patterns.size(); i += 3) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = dp(6);
            for (int c = 0; c < 3; c++) {
                if (i + c < patterns.size()) {
                    View card = buildPatternCard(patterns.get(i + c));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(58), 1f);
                    lp.setMargins(c == 0 ? 0 : dp(4), 0, 0, 0);
                    row.addView(card, lp);
                } else {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(58), 1f);
                    lp.setMargins(dp(4), 0, 0, 0);
                    row.addView(new View(activity), lp);
                }
            }
            h.patternContainer.addView(row, rowLp);
        }

        // 底部 spacer
        View spacer = new View(activity);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)));
        h.patternContainer.addView(spacer);

        updatePatternFooter();
    }

    private View buildPatternCard(final Pattern p) {
        final String key = patternKey(p.industry, p.company, p.shift, p.hours);
        final boolean selected = selectedKeys.contains(key);
        int color = companyColor(p.company);
        final int recordCount = countRecordedForPattern(p);

        FrameLayout card = new FrameLayout(activity);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(withAlpha(color, selected ? 0x1F : 0x0D));
        bg.setStroke(dp(1), selected ? color : withAlpha(color, 0x30));
        card.setBackground(bg);
        card.setClickable(true);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(8), dp(7), dp(8), dp(6));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        card.addView(content, clp);

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(activity);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(6), dp(6));
        dlp.rightMargin = dp(4);
        dot.setLayoutParams(dlp);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setCornerRadius(dp(2));
        dotBg.setColor(color);
        dot.setBackground(dotBg);
        titleRow.addView(dot);

        TextView company = new TextView(activity);
        company.setText(p.company);
        company.setTextSize(11);
        company.setSingleLine(true);
        company.setEllipsize(android.text.TextUtils.TruncateAt.END);
        company.setTextColor(Color.parseColor("#1F2937"));
        company.setTypeface(null, android.graphics.Typeface.BOLD);
        titleRow.addView(company);
        content.addView(titleRow);

        TextView sub = new TextView(activity);
        String subText = p.shift + " · $" + trimNumber(p.amount);
        if (recordCount > 0) subText += " · 已记";
        sub.setText(subText);
        sub.setTextSize(9);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sub.setTextColor(Color.parseColor(recordCount > 0 ? "#D97706" : "#94A3B8"));
        content.addView(sub);

        // 勾选框（可批量选择）
        FrameLayout checkWrap = new FrameLayout(activity);
        FrameLayout.LayoutParams cwlp = new FrameLayout.LayoutParams(dp(32), dp(32));
        cwlp.gravity = Gravity.END | Gravity.TOP;
        card.addView(checkWrap, cwlp);
        TextView box = new TextView(activity);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(20), dp(20));
        blp.gravity = Gravity.CENTER;
        box.setLayoutParams(blp);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setCornerRadius(dp(5));
        boxBg.setColor(selected ? color : Color.WHITE);
        boxBg.setStroke(dp(1), selected ? color : withAlpha(color, 0x66));
        box.setBackground(boxBg);
        box.setGravity(Gravity.CENTER);
        box.setText(selected ? "✓" : "");
        box.setTextColor(Color.WHITE);
        box.setTextSize(12);
        box.setTypeface(null, android.graphics.Typeface.BOLD);
        checkWrap.addView(box);
        checkWrap.setOnClickListener(v -> {
            if (quickBusy) return;
            if (selectedKeys.contains(key)) selectedKeys.remove(key);
            else selectedKeys.add(key);
            renderPatterns();
        });

        card.setOnClickListener(v -> {
            if (quickBusy) return;
            quickAddOne(p);
        });

        return card;
    }

    private int countRecordedForPattern(Pattern p) {
        int n = 0;
        for (IncomeRecord r : items) {
            if (r.date == null || r.date.length() < 10) continue;
            if (!r.date.substring(0, 10).equals(quickDate)) continue;
            if (patternKey(r.industry, r.company, r.shift, r.hours)
                    .equals(patternKey(p.industry, p.company, p.shift, p.hours))) n++;
        }
        return n;
    }

    private void updatePatternFooter() {
        SheetHolder h = sheet;
        if (h == null) return;
        List<Pattern> selected = new ArrayList<>();
        double total = 0;
        for (Pattern p : patterns) {
            if (selectedKeys.contains(patternKey(p.industry, p.company, p.shift, p.hours))) {
                selected.add(p);
                total += p.amount;
            }
        }
        if (selected.isEmpty()) {
            h.tvPatternHint.setText(R.string.income_pattern_hint);
            h.tvPatternTotal.setText(R.string.income_pattern_total_hint);
            h.btnPatternClear.setVisibility(View.GONE);
            h.btnPatternSubmit.setEnabled(false);
            h.btnPatternSubmit.setText(R.string.income_submit);
            h.btnPatternSubmit.setTextColor(Color.parseColor("#94A3B8"));
        } else {
            h.tvPatternHint.setText("已选 " + selected.size() + " 条");
            h.tvPatternTotal.setText(String.format(Locale.US, "HK$ %.0f", total));
            h.btnPatternClear.setVisibility(View.VISIBLE);
            h.btnPatternSubmit.setEnabled(true);
            h.btnPatternSubmit.setText("提交 " + selected.size() + " 条");
            h.btnPatternSubmit.setTextColor(Color.WHITE);
        }
    }

    private void quickAddOne(Pattern p) {
        if (quickBusy) return;
        List<Pattern> one = new ArrayList<>();
        one.add(p);
        quickAddPatterns(one);
    }

    private void submitSelected() {
        if (quickBusy) return;
        List<Pattern> selected = new ArrayList<>();
        for (Pattern p : patterns) {
            if (selectedKeys.contains(patternKey(p.industry, p.company, p.shift, p.hours))) selected.add(p);
        }
        if (selected.isEmpty()) return;
        quickAddPatterns(selected);
    }

    private void quickAddPatterns(final List<Pattern> list) {
        final SheetHolder h = sheet;
        if (h == null || quickBusy) return;
        quickBusy = true;
        final String date = quickDate;
        main.post(() -> {
            if (h.btnPatternSubmit != null) {
                h.btnPatternSubmit.setEnabled(false);
                h.btnPatternSubmit.setText("添加中…");
            }
        });
        io.execute(() -> {
            boolean ok = true;
            String errorMsg = "保存失败";
            for (Pattern p : list) {
                try {
                    IncomeRecord r = new IncomeRecord();
                    r.date = date;
                    r.amount = p.amount;
                    r.hours = p.hours;
                    r.note = "";
                    r.shift = p.shift;
                    r.industry = p.industry;
                    r.company = p.company;
                    JSONObject json = Api.request(activity, "POST", "/api/income", r.toBody());
                    if (!json.optBoolean("success")) {
                        ok = false;
                        errorMsg = json.optString("error", "保存失败");
                        break;
                    }
                } catch (Exception e) {
                    ok = false;
                    break;
                }
            }
            final boolean success = ok;
            final String msg = errorMsg;
            main.post(() -> {
                quickBusy = false;
                if (activity.isFinishing()) return;
                if (success) {
                    if (h.dialog.isShowing()) h.dialog.dismiss();
                    Toast.makeText(activity,
                            String.format(Locale.US, "已添加 %d 条 · %s", list.size(), dateLabel(date)),
                            Toast.LENGTH_SHORT).show();
                    selectedKeys.clear();
                    load();
                } else {
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                    updatePatternFooter();
                }
            });
        });
    }
}
