package com.suishouhk.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String BASE = "https://hongkongwork.duckdns.org";
    private static final String PREFS = "suishouhk";

    private View root;
    private EditText etUsername;
    private EditText etPassword;
    private TextView tvTogglePw;
    private TextView tvError;
    private TextView btnLogin;
    private TextView btnRegister;
    private TextView btnGuest;

    private boolean passwordVisible = false;
    private boolean loading = false;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (maybeSkipLogin()) return;

        setupWindow();
        setContentView(R.layout.activity_main);
        root = findViewById(R.id.root);
        bindViews();
        setupInsets();
        setupLoginUi();

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        etUsername.setText(prefs.getString("last_username", ""));

        View logo = findViewById(R.id.logo);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            logo.setClipToOutline(true);
        }
    }

    private boolean maybeSkipLogin() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String token = prefs.getString("token", "");
        if (token != null && !token.isEmpty()) {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
            return true;
        }
        return false;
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
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        tvTogglePw = findViewById(R.id.tvTogglePw);
        tvError = findViewById(R.id.tvError);
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);
        btnGuest = findViewById(R.id.btnGuest);
    }

    @SuppressWarnings("deprecation")
    private void setupInsets() {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = Math.max(insets.getSystemWindowInsetBottom(), 0);
            v.setPadding(0, top, 0, bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    private void setupLoginUi() {
        btnLogin.setOnClickListener(v -> doLogin());

        btnRegister.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(BASE + "/register")));
            } catch (Exception ignored) {
            }
        });

        btnGuest.setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });

        tvTogglePw.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | (passwordVisible
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            tvTogglePw.setText(passwordVisible ? R.string.hide_password : R.string.show_password);
            etPassword.setSelection(etPassword.getText().length());
        });

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                doLogin();
                return true;
            }
            return false;
        });

        TextWatcher clearError = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (tvError.getVisibility() == View.VISIBLE) {
                    tvError.setVisibility(View.GONE);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        etUsername.addTextChangedListener(clearError);
        etPassword.addTextChangedListener(clearError);
    }

    private void doLogin() {
        if (loading) return;
        final String username = etUsername.getText().toString().trim();
        final String password = etPassword.getText().toString();
        if (username.isEmpty() || password.isEmpty()) {
            showError(getString(R.string.error_empty));
            return;
        }

        setLoading(true);
        showError(null);

        io.execute(() -> {
            try {
                JSONObject req = new JSONObject();
                req.put("username", username);
                req.put("password", password);
                JSONObject resp = postJson(BASE + "/api/auth/login", req.toString());

                boolean ok = resp.optBoolean("success");
                String error = resp.optString("error", "");
                String token = "";
                if (ok) {
                    JSONObject data = resp.optJSONObject("data");
                    if (data != null) token = data.optString("token", "");
                    if (token.isEmpty()) {
                        ok = false;
                        error = "登录失败";
                    }
                }
                final boolean success = ok;
                final String fError = error.isEmpty() ? "登录失败" : error;
                final String fToken = token;
                main.post(() -> {
                    if (isFinishing()) return;
                    if (success) {
                        getSharedPreferences(PREFS, MODE_PRIVATE)
                                .edit()
                                .putString("last_username", username)
                                .putString("token", fToken)
                                .apply();
                        startActivity(new Intent(this, HomeActivity.class));
                        finish();
                    } else {
                        setLoading(false);
                        showError(fError);
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (isFinishing()) return;
                    setLoading(false);
                    showError(getString(R.string.error_network));
                });
            }
        });
    }

    private JSONObject postJson(String urlStr, String body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Accept", "application/json");
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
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
        return text.isEmpty() ? new JSONObject() : new JSONObject(text);
    }

    private void setLoading(boolean value) {
        loading = value;
        btnLogin.setEnabled(!value);
        btnLogin.setText(value ? R.string.login_loading : R.string.login);
        btnLogin.setAlpha(value ? 0.75f : 1f);
    }

    private void showError(String msg) {
        if (msg == null || msg.isEmpty()) {
            tvError.setVisibility(View.GONE);
            tvError.setText("");
            return;
        }
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
