package com.suishouhk.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** 站点 API 的简单客户端，登录后请求带 Authorization: Bearer token */
public class Api {
    public static final String BASE = "https://hongkongwork.duckdns.org";
    public static final String PREFS = "suishouhk";

    public static String token(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return p.getString("token", "");
    }

    public static JSONObject request(Context c, String method, String path, JSONObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        conn.setRequestProperty("Accept", "application/json");
        String token = token(c);
        boolean sentToken = !token.isEmpty();
        if (sentToken) {
            conn.setRequestProperty("Authorization", "Bearer " + token);
        }
        if (body != null) {
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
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
        conn.disconnect();
        String text = sb.toString();
        if (code == 401 && sentToken
                && !path.startsWith("/api/auth/login")
                && !path.startsWith("/api/auth/register")) {
            AuthSession.INSTANCE.expire(c, token);
            throw new AuthException("登录已过期");
        }
        if (text.isEmpty()) {
            if (code == 401) throw new AuthException("登录已过期");
            JSONObject empty = new JSONObject();
            empty.put("success", false);
            empty.put("error", "服务器无响应 (" + code + ")");
            return empty;
        }
        JSONObject json = new JSONObject(text);
        if (code == 401 && json.optBoolean("success", false) == false) {
            throw new AuthException(json.optString("error", "登录已过期"));
        }
        return json;
    }

    public static class AuthException extends Exception {
        public AuthException(String message) {
            super(message);
        }
    }
}
