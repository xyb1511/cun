package com.YunLuo.AIassistant;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {

    private EditText etApiKey, etModel, etBaseUrl;
    private Button btnSave;
    private ImageView userAvatarPreview, aiAvatarPreview;
    private Switch accessibilitySwitch;
    private Switch deepThinkingSwitch;
    private TextView statusText;
    private SharedPreferences prefs;

    private static final String[] AVATAR_NAMES = {"ic_default_user", "ic_default_ai", "ic_avatar1", "ic_avatar2", "ic_avatar3"};
    private static final int[] AVATAR_RES = {
            R.drawable.ic_default_user,
            R.drawable.ic_default_ai,
            R.drawable.ic_avatar1,
            R.drawable.ic_avatar2,
            R.drawable.ic_avatar3
    };
    private static final String[] AVATAR_DISPLAY = {"默认用户", "默认AI", "星星", "爱心", "笑脸"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        etApiKey = findViewById(R.id.etApiKey);
        etModel = findViewById(R.id.etModel);
        etBaseUrl = findViewById(R.id.etBaseUrl);
        btnSave = findViewById(R.id.btnSave);
        userAvatarPreview = findViewById(R.id.userAvatarPreview);
        aiAvatarPreview = findViewById(R.id.aiAvatarPreview);
        accessibilitySwitch = findViewById(R.id.accessibilitySwitch);
        deepThinkingSwitch = findViewById(R.id.deepThinkingSwitch);
        statusText = findViewById(R.id.accessibilityStatus);

        prefs = getSharedPreferences("AIChatPrefs", Context.MODE_PRIVATE);

        // 加载 API 设置
        etApiKey.setText(prefs.getString("api_key", ""));
        etModel.setText(prefs.getString("model", "llama3-70b-8192"));
        etBaseUrl.setText(prefs.getString("base_url", "https://api.groq.com/openai/v1"));

        // 加载头像
        String userAvatar = prefs.getString("user_avatar", "ic_default_user");
        int userRes = getAvatarRes(userAvatar);
        userAvatarPreview.setImageResource(userRes);
        String aiAvatar = prefs.getString("ai_avatar", "ic_default_ai");
        int aiRes = getAvatarRes(aiAvatar);
        aiAvatarPreview.setImageResource(aiRes);

        // 加载深度思考开关
        deepThinkingSwitch.setChecked(prefs.getBoolean("deep_thinking", false));

        // 头像点击事件
        findViewById(R.id.userAvatarContainer).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAvatarPicker(true);
            }
        });
        findViewById(R.id.aiAvatarContainer).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAvatarPicker(false);
            }
        });

        // 无障碍开关
        boolean isEnabled = isAccessibilityServiceEnabled();
        accessibilitySwitch.setChecked(isEnabled);
        statusText.setText(isEnabled ? getString(R.string.accessibility_enabled) : getString(R.string.accessibility_disabled));
        accessibilitySwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                    startActivity(intent);
                    Toast.makeText(SettingsActivity.this, "请在列表中找到并开启“AI助手”服务", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(SettingsActivity.this, "请前往系统设置手动关闭无障碍服务", Toast.LENGTH_LONG).show();
                }
                new Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        boolean now = isAccessibilityServiceEnabled();
                        accessibilitySwitch.setChecked(now);
                        statusText.setText(now ? getString(R.string.accessibility_enabled) : getString(R.string.accessibility_disabled));
                    }
                }, 1000);
            }
        });

        // 保存按钮
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String apiKey = etApiKey.getText().toString().trim();
                String model = etModel.getText().toString().trim();
                String baseUrl = etBaseUrl.getText().toString().trim();
                boolean deepThinking = deepThinkingSwitch.isChecked();

                prefs.edit()
                        .putString("api_key", apiKey)
                        .putString("model", model)
                        .putString("base_url", baseUrl)
                        .putBoolean("deep_thinking", deepThinking)
                        .apply();

                Toast.makeText(SettingsActivity.this, "设置已保存", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void showAvatarPicker(final boolean isUser) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isUser ? "选择用户头像" : "选择 AI 头像");
        builder.setItems(AVATAR_DISPLAY, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String selectedName = AVATAR_NAMES[which];
                int selectedRes = AVATAR_RES[which];
                if (isUser) {
                    prefs.edit().putString("user_avatar", selectedName).apply();
                    userAvatarPreview.setImageResource(selectedRes);
                } else {
                    prefs.edit().putString("ai_avatar", selectedName).apply();
                    aiAvatarPreview.setImageResource(selectedRes);
                }
                Toast.makeText(SettingsActivity.this, "头像已更换", Toast.LENGTH_SHORT).show();
            }
        });
        builder.show();
    }

    private int getAvatarRes(String name) {
        for (int i = 0; i < AVATAR_NAMES.length; i++) {
            if (AVATAR_NAMES[i].equals(name)) {
                return AVATAR_RES[i];
            }
        }
        return R.drawable.ic_default_user;
    }

    private boolean isAccessibilityServiceEnabled() {
        String service = getPackageName() + "/" + AccessibilityHelper.class.getCanonicalName();
        try {
            String enabledServices = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return enabledServices != null && enabledServices.contains(service);
        } catch (Exception e) {
            return false;
        }
    }
}