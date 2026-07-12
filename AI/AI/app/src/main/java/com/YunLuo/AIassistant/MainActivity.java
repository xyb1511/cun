package com.YunLuo.AIassistant;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private ListView chatListView;
    private EditText inputMessage;
    private Button sendButton;
    private ImageButton settingsButton;
    private ImageButton clearButton;
    private ImageButton searchButton;
    private ImageButton thinkingButton;
    private ChatListAdapter adapter;
    private List<Message> messageList = new ArrayList<>();
    private ApiClient apiClient;
    private ChatDatabaseHelper dbHelper;

    private SharedPreferences sharedPreferences;
    private static final String PREFS_NAME = "AIChatPrefs";
    private static final String KEY_API_KEY = "api_key";
    private static final String KEY_MODEL = "model";
    private static final String KEY_BASE_URL = "base_url";
    private static final String KEY_DEEP_THINKING = "deep_thinking";

    private View loadingContainer;
    private TextView dot1, dot2, dot3;
    private Handler dotHandler = new Handler();
    private boolean isAnimating = false;
    private boolean deepThinkingEnabled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        chatListView = findViewById(R.id.chatListView);
        inputMessage = findViewById(R.id.inputMessage);
        sendButton = findViewById(R.id.sendButton);
        settingsButton = findViewById(R.id.settingsButton);
        clearButton = findViewById(R.id.clearButton);
        searchButton = findViewById(R.id.searchButton);
        thinkingButton = findViewById(R.id.thinkingButton);

        loadingContainer = findViewById(R.id.loadingContainer);
        dot1 = findViewById(R.id.dot1);
        dot2 = findViewById(R.id.dot2);
        dot3 = findViewById(R.id.dot3);

        dbHelper = new ChatDatabaseHelper(this);
        loadChatHistory();

        adapter = new ChatListAdapter(this, messageList);
        chatListView.setAdapter(adapter);

        sharedPreferences = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        loadSettings();

        sendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMessage();
            }
        });

        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            }
        });

        clearButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("清空记录")
                        .setMessage("确定要删除所有聊天记录吗？")
                        .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                dbHelper.clearAllMessages();
                                messageList.clear();
                                adapter.notifyDataSetChanged();
                                Toast.makeText(MainActivity.this, "聊天记录已清空", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        searchButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSearchDialog();
            }
        });

        thinkingButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                deepThinkingEnabled = !deepThinkingEnabled;
                sharedPreferences.edit().putBoolean(KEY_DEEP_THINKING, deepThinkingEnabled).apply();
                updateThinkingButton();
                String msg = deepThinkingEnabled ? "深度思考已开启" : "深度思考已关闭";
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });

        chatListView.setTranscriptMode(AbsListView.TRANSCRIPT_MODE_ALWAYS_SCROLL);
    }

    // ------------------- 智能搜索功能 -------------------
    private void showSearchDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.search_title);

        final EditText input = new EditText(this);
        input.setHint(R.string.search_hint);
        builder.setView(input);

        builder.setPositiveButton("搜索", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String keyword = input.getText().toString().trim();
                if (!keyword.isEmpty()) {
                    performSearch(keyword);
                } else {
                    Toast.makeText(MainActivity.this, "请输入关键词", Toast.LENGTH_SHORT).show();
                }
            }
        });
        builder.setNegativeButton("取消", null);
        builder.show();
    }

    private void performSearch(String keyword) {
        final List<Integer> matchedPositions = new ArrayList<>();
        final List<String> matchedPreviews = new ArrayList<>();

        for (int i = 0; i < messageList.size(); i++) {
            Message msg = messageList.get(i);
            String content = msg.getContent();
            if (content != null && content.toLowerCase().contains(keyword.toLowerCase())) {
                matchedPositions.add(i);
                String role = msg.getRole().equals("user") ? "用户" : "AI";
                String preview = content.length() > 30 ? content.substring(0, 30) + "…" : content;
                matchedPreviews.add(role + "：" + preview);
            }
        }

        if (matchedPositions.isEmpty()) {
            Toast.makeText(this, R.string.no_search_results, Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder resultBuilder = new AlertDialog.Builder(this);
        resultBuilder.setTitle("找到 " + matchedPositions.size() + " 条结果");
        resultBuilder.setItems(matchedPreviews.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                int targetPosition = matchedPositions.get(which);
                chatListView.smoothScrollToPosition(targetPosition);
                Toast.makeText(MainActivity.this, "已跳转到该消息", Toast.LENGTH_SHORT).show();
            }
        });
        resultBuilder.setNegativeButton("关闭", null);
        resultBuilder.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadSettings();
        if (adapter != null) {
            adapter.refreshAvatars();
        }
    }

    private void loadChatHistory() {
        List<ChatRecord> records = dbHelper.getAllMessages();
        messageList.clear();
        for (ChatRecord record : records) {
            Message msg = new Message(record.getRole(), record.getContent(), record.getThinking());
            messageList.add(msg);
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    private void loadSettings() {
        String apiKey = sharedPreferences.getString(KEY_API_KEY, "");
        String model = sharedPreferences.getString(KEY_MODEL, "llama3-70b-8192");
        String baseUrl = sharedPreferences.getString(KEY_BASE_URL, "https://api.groq.com/openai/v1");
        deepThinkingEnabled = sharedPreferences.getBoolean(KEY_DEEP_THINKING, false);
        apiClient = new ApiClient(apiKey, model, baseUrl);
        updateThinkingButton();
    }

    private void updateThinkingButton() {
        if (thinkingButton != null) {
            if (deepThinkingEnabled) {
                thinkingButton.setColorFilter(0xFFFFD700);
            } else {
                thinkingButton.setColorFilter(0xFFFFFFFF);
            }
        }
    }

    private void startThinkingAnimation() {
        if (isAnimating) return;
        isAnimating = true;
        loadingContainer.setVisibility(View.VISIBLE);
        animateDot(dot1, 0);
        animateDot(dot2, 200);
        animateDot(dot3, 400);
    }

    private void animateDot(final TextView dot, final int delay) {
        dotHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isAnimating) return;
                ObjectAnimator scaleX = ObjectAnimator.ofFloat(dot, "scaleX", 1.0f, 1.5f, 1.0f);
                ObjectAnimator scaleY = ObjectAnimator.ofFloat(dot, "scaleY", 1.0f, 1.5f, 1.0f);
                scaleX.setDuration(500);
                scaleY.setDuration(500);
                scaleX.setRepeatCount(ValueAnimator.INFINITE);
                scaleY.setRepeatCount(ValueAnimator.INFINITE);
                scaleX.start();
                scaleY.start();
            }
        }, delay);
    }

    private void stopThinkingAnimation() {
        isAnimating = false;
        loadingContainer.setVisibility(View.GONE);
        dot1.animate().cancel();
        dot2.animate().cancel();
        dot3.animate().cancel();
        dot1.setScaleX(1.0f);
        dot1.setScaleY(1.0f);
        dot2.setScaleX(1.0f);
        dot2.setScaleY(1.0f);
        dot3.setScaleX(1.0f);
        dot3.setScaleY(1.0f);
    }

    private void sendMessage() {
        final String userText = inputMessage.getText().toString().trim();
        if (userText.isEmpty()) return;

        // 检查是否为系统控制指令
        if (isControlCommand(userText)) {
            AccessibilityHelper helper = AccessibilityHelper.getInstance();
            CommandExecutor executor = new CommandExecutor(this);
            String result = executor.execute(userText, helper);
            Message sysMsg = new Message("assistant", result, "");
            messageList.add(sysMsg);
            adapter.notifyDataSetChanged();
            dbHelper.insertMessage("assistant", result, "");
            inputMessage.setText("");
            return;
        }

        // 正常 AI 对话流程
        dbHelper.insertMessage("user", userText, "");
        Message userMsg = new Message("user", userText, "");
        messageList.add(userMsg);
        adapter.notifyDataSetChanged();
        inputMessage.setText("");

        final Message aiMsg = new Message("assistant", "", "");
        messageList.add(aiMsg);
        adapter.notifyDataSetChanged();
        chatListView.setSelection(adapter.getCount() - 1);

        startThinkingAnimation();

        final List<Message> history = new ArrayList<>();
        int start = Math.max(0, messageList.size() - 11);
        for (int i = start; i < messageList.size() - 1; i++) {
            history.add(messageList.get(i));
        }

        apiClient.chatStream(history, userText, deepThinkingEnabled, new ApiClient.DeepStreamCallback() {
            @Override
            public void onChunk(final String partialText, final String partialThinking) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        aiMsg.setContent(partialText);
                        if (partialThinking != null && !partialThinking.isEmpty()) {
                            aiMsg.setThinking(partialThinking);
                        }
                        adapter.notifyDataSetChanged();
                        chatListView.setSelection(adapter.getCount() - 1);
                    }
                });
            }

            @Override
            public void onComplete() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        stopThinkingAnimation();
                        String finalReply = aiMsg.getContent();
                        String finalThinking = aiMsg.getThinking();
                        if (!finalReply.isEmpty()) {
                            dbHelper.insertMessage("assistant", finalReply,
                                    finalThinking != null ? finalThinking : "");
                        } else {
                            messageList.remove(aiMsg);
                            adapter.notifyDataSetChanged();
                        }
                    }
                });
            }

            @Override
            public void onError(final String error) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        stopThinkingAnimation();
                        messageList.remove(aiMsg);
                        String errMsg = "错误: " + error;
                        dbHelper.insertMessage("assistant", errMsg, "");
                        Message errorMsgObj = new Message("assistant", errMsg, "");
                        messageList.add(errorMsgObj);
                        adapter.notifyDataSetChanged();
                        chatListView.setSelection(adapter.getCount() - 1);
                    }
                });
            }
        });
    }

    private boolean isControlCommand(String text) {
        String lower = text.toLowerCase();
        return lower.startsWith("打开") || lower.startsWith("启动") ||
                lower.startsWith("返回") || lower.startsWith("主页") ||
                lower.startsWith("多任务") || lower.startsWith("关闭") ||
                lower.contains("通知栏") || lower.contains("点击");
    }
}