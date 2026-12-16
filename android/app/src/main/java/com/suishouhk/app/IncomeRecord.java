package com.suishouhk.app;

import org.json.JSONObject;

/** 一条收入记录 */
public class IncomeRecord {
    public String id;
    public String date;
    public double amount;
    public String note;
    public String shift;
    public double hours;
    public String industry;
    public String company;

    public static IncomeRecord fromJson(JSONObject o) {
        IncomeRecord r = new IncomeRecord();
        r.id = o.optString("_id", o.optString("id", ""));
        r.date = o.optString("date", "");
        r.amount = o.optDouble("amount", 0);
        r.note = o.optString("note", "");
        r.shift = o.optString("shift", "");
        r.hours = o.optDouble("hours", 0);
        r.industry = o.optString("industry", "");
        r.company = o.optString("company", "");
        return r;
    }

    public JSONObject toBody() throws Exception {
        JSONObject o = new JSONObject();
        o.put("date", date == null ? "" : date);
        o.put("amount", amount);
        o.put("note", note == null ? "" : note);
        o.put("shift", shift == null ? "" : shift);
        o.put("hours", hours);
        o.put("industry", industry == null ? "" : industry);
        o.put("company", company == null ? "" : company);
        return o;
    }
}
