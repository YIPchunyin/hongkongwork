package com.suishouhk.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 收入月历：像网页版一样用公司颜色的堆叠色条展示每天收入 */
public class IncomeCalendarView extends View {

    public interface OnDayClickListener {
        void onDayClick(int day);
    }

    private static class Bar {
        String company;
        double amount;
        int color1;
        int color2;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();

    private int year = 2000;
    private int month = 1;
    private int daysInMonth = 30;
    private int leading = 0;
    private int rows = 5;
    private float density = 1f;
    private float scaledDensity = 1f;
    private boolean showAmount = false;
    private boolean hasData = false;

    private final Map<Integer, List<IncomeRecord>> dayRecords = new HashMap<>();
    private final Map<Integer, Double> dayTotals = new HashMap<>();
    private final Map<Integer, List<Bar>> dayBars = new HashMap<>();
    private double maxDayTotal = 1;

    private OnDayClickListener listener;

    public IncomeCalendarView(Context context) {
        this(context, null);
    }

    public IncomeCalendarView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        scaledDensity = getResources().getDisplayMetrics().scaledDensity;
        setClickable(true);
    }

    public void setOnDayClickListener(OnDayClickListener l) {
        this.listener = l;
    }

    public void setMonth(int year, int month, List<IncomeRecord> records, boolean showAmount) {
        this.year = year;
        this.month = month;
        this.showAmount = showAmount;
        this.dayRecords.clear();
        this.dayTotals.clear();
        this.dayBars.clear();
        this.maxDayTotal = 1;

        Calendar cal = Calendar.getInstance();
        cal.set(year, month - 1, 1);
        daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        leading = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        rows = (int) Math.ceil((leading + daysInMonth) / 7.0);

        if (records != null) {
            for (IncomeRecord r : records) {
                int d = dayOfMonth(r.date);
                if (d < 1 || d > daysInMonth) continue;
                List<IncomeRecord> list = dayRecords.get(d);
                if (list == null) {
                    list = new ArrayList<>();
                    dayRecords.put(d, list);
                }
                list.add(r);
                Double total = dayTotals.get(d);
                dayTotals.put(d, (total == null ? 0 : total) + r.amount);
            }
        }
        for (Double total : dayTotals.values()) {
            if (total > maxDayTotal) maxDayTotal = total;
        }
        for (Map.Entry<Integer, List<IncomeRecord>> e : dayRecords.entrySet()) {
            dayBars.put(e.getKey(), buildBars(e.getValue()));
        }
        hasData = !dayRecords.isEmpty();
        requestLayout();
        invalidate();
    }

    public void setShowAmount(boolean showAmount) {
        this.showAmount = showAmount;
        invalidate();
    }

    private int dayOfMonth(String date) {
        if (date == null || date.length() < 10) return -1;
        try {
            return Integer.parseInt(date.substring(8, 10));
        } catch (Exception e) {
            return -1;
        }
    }

    private static int shiftGroup(String shift) {
        if ("早班".equals(shift) || "日班".equals(shift)) return 0;
        if ("晚班".equals(shift)) return 1;
        return 2;
    }

    private List<Bar> buildBars(List<IncomeRecord> recs) {
        List<Bar> bars = new ArrayList<>();
        for (int group = 0; group < 3; group++) {
            Map<String, Double> sums = new LinkedHashMap<>();
            for (IncomeRecord r : recs) {
                if (shiftGroup(r.shift) != group) continue;
                String company = r.company == null || r.company.isEmpty() ? "其他" : r.company;
                Double old = sums.get(company);
                sums.put(company, (old == null ? 0 : old) + r.amount);
            }
            List<Map.Entry<String, Double>> entries = new ArrayList<>(sums.entrySet());
            entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            for (Map.Entry<String, Double> e : entries) {
                Bar bar = new Bar();
                bar.company = e.getKey();
                bar.amount = e.getValue();
                int c1 = colorFor(e.getKey(), false);
                int c2 = colorFor(e.getKey(), true);
                bar.color1 = c1;
                bar.color2 = c2;
                bars.add(bar);
            }
        }
        return bars;
    }

    private static int colorFor(String company, boolean light) {
        switch (company == null ? "" : company) {
            case "国益":
                return Color.parseColor(light ? "#E8839A" : "#D4536A");
            case "煌府":
                return Color.parseColor(light ? "#6BA3E8" : "#3B7DD8");
            case "益哥":
                return Color.parseColor(light ? "#7ACC82" : "#44A64D");
            case "司":
                return Color.parseColor(light ? "#E8A86A" : "#D97A2E");
            default:
                return Color.parseColor(light ? "#B794F4" : "#8B5CF6");
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int cellH = Math.round(60 * density);
        int gap = Math.round(3 * density);
        int height = rows * cellH + Math.max(0, rows) * gap;
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float gap = 3 * density;
        int cellH = Math.round(60 * density);
        float cellW = (getWidth() - gap * 6) / 7f;
        if (cellW <= 0) return;
        float radius = 8 * density;

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < 7; c++) {
                int idx = r * 7 + c;
                int dayNum = idx - leading + 1;
                if (dayNum < 1 || dayNum > daysInMonth) continue;
                float left = c * (cellW + gap);
                float top = r * (cellH + gap);
                rect.set(left, top, left + cellW, top + cellH);

                boolean has = dayTotals.containsKey(dayNum);
                if (!has) {
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
                    paint.setColor(Color.parseColor("#F1F5F9"));
                    canvas.drawRoundRect(rect, radius, radius, paint);
                    paint.setColor(Color.parseColor("#CBD5E1"));
                    paint.setTextSize(13 * scaledDensity);
                    paint.setTextAlign(Paint.Align.LEFT);
                    paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    paint.setShadowLayer(0, 0, 0, 0);
                    canvas.drawText(String.valueOf(dayNum), left + 6 * density, top + 18 * density, paint);
                } else {
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.WHITE);
                    canvas.drawRoundRect(rect, radius, radius, paint);

                    clip.reset();
                    clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
                    canvas.save();
                    canvas.clipPath(clip);

                    List<Bar> bars = dayBars.get(dayNum);
                    float y = top;
                    if (bars != null) {
                        int barIndex = 0;
                        for (Bar b : bars) {
                            float h = (float) (b.amount / maxDayTotal * cellH);
                            if (h < 4 * density) h = 4 * density;
                            if (y + h > top + cellH) h = top + cellH - y;
                            if (h <= 0) break;
                            paint.setShader(new LinearGradient(left, y, left + cellW, y + h,
                                    b.color1, b.color2, Shader.TileMode.CLAMP));
                            canvas.drawRect(left, y, left + cellW, y + h, paint);
                            paint.setShader(null);
                            if (h >= 9 * density) {
                                String text = showAmount
                                        ? "+" + Math.round(b.amount)
                                        : b.company;
                                paint.setTextAlign(Paint.Align.CENTER);
                                paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                                paint.setColor(Color.WHITE);
                                paint.setShadowLayer(2 * density, 0, 1 * density, 0x99000000);
                                float cx = left + cellW / 2f;
                                float maxTextWidth = cellW - 6 * density;
                                if (barIndex == 0) {
                                    // 第一块要给左上角日期让位
                                    cx += 8 * density;
                                    maxTextWidth = cellW - 20 * density;
                                }
                                float ts = Math.min(11 * scaledDensity, h * 0.62f);
                                ts = Math.max(ts, 7.5f * scaledDensity);
                                paint.setTextSize(ts);
                                float measured = paint.measureText(text);
                                int guard = 0;
                                while (measured > maxTextWidth && ts > 6.5f * scaledDensity && guard < 6) {
                                    ts *= 0.9f;
                                    paint.setTextSize(ts);
                                    measured = paint.measureText(text);
                                    guard++;
                                }
                                if (measured <= cellW - 4 * density) {
                                    Paint.FontMetrics fm = paint.getFontMetrics();
                                    float baseline = y + h / 2f - (fm.ascent + fm.descent) / 2f;
                                    canvas.drawText(text, cx, baseline, paint);
                                }
                                paint.setShadowLayer(0, 0, 0, 0);
                            }
                            y += h;
                            barIndex++;
                        }
                    }
                    canvas.restore();

                    // 日期做成白色小胶囊，压在色条上也看得清
                    paint.setTextAlign(Paint.Align.LEFT);
                    paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    paint.setTextSize(11 * scaledDensity);
                    paint.setShadowLayer(0, 0, 0, 0);
                    String dayStr = String.valueOf(dayNum);
                    float tw = paint.measureText(dayStr);
                    float chipLeft = left + 3 * density;
                    float chipTop = top + 3 * density;
                    float chipH = 15 * density;
                    float chipPad = 4 * density;
                    paint.setColor(0xE6FFFFFF);
                    canvas.drawRoundRect(chipLeft, chipTop, chipLeft + tw + chipPad * 2, chipTop + chipH,
                            5 * density, 5 * density, paint);
                    paint.setColor(Color.parseColor("#0F172A"));
                    canvas.drawText(dayStr, chipLeft + chipPad, chipTop + 11 * density, paint);
                }
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            performClick();
            float gap = 3 * density;
            int cellH = Math.round(60 * density);
            float cellW = (getWidth() - gap * 6) / 7f;
            int col = (int) (event.getX() / (cellW + gap));
            int row = (int) (event.getY() / (cellH + gap));
            if (col >= 0 && col < 7 && row >= 0 && row < rows) {
                int dayNum = row * 7 + col - leading + 1;
                if (dayNum >= 1 && dayNum <= daysInMonth
                        && dayTotals.containsKey(dayNum) && listener != null) {
                    listener.onDayClick(dayNum);
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
