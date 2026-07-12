package com.YunLuo.AIassistant;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

public class ApiClient {
    private String apiKey;
    private String model;
    private String baseUrl;
    private Handler mainHandler;

    public ApiClient(String apiKey, String model, String baseUrl) {
        this.apiKey = apiKey;
        this.model = model;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    /**
     * 流式聊天接口（支持深度思考）
     * @param history 历史消息
     * @param newUserMessage 新用户消息
     * @param deepThinking 是否开启深度思考模式
     * @param streamCallback 流式回调
     */
    public void chatStream(final List<Message> history, final String newUserMessage,
                           final boolean deepThinking, final DeepStreamCallback streamCallback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    JSONArray messagesArray = new JSONArray();

                    // 深度思考模式：添加系统提示词
                    if (deepThinking) {
                        JSONObject sysMsg = new JSONObject();
                        sysMsg.put("role", "system");
                        sysMsg.put("content", "你是一个深度思考助手。在回答每个问题之前，请先进行深入的分析和推理，展示你的思考过程，然后再给出最终答案。思考过程应该包含：问题分析、关键因素、推理步骤、可能的方案对比。思考过程用【思考】标记，最终答案用【回答】标记。");
                        messagesArray.put(sysMsg);
                    }

                    for (Message msg : history) {
                        JSONObject obj = new JSONObject();
                        obj.put("role", msg.getRole());
                        obj.put("content", msg.getContent());
                        messagesArray.put(obj);
                    }
                    JSONObject userMsg = new JSONObject();
                    userMsg.put("role", "user");
                    userMsg.put("content", newUserMessage);
                    messagesArray.put(userMsg);

                    JSONObject requestBody = new JSONObject();
                    requestBody.put("model", model);
                    requestBody.put("messages", messagesArray);
                    requestBody.put("temperature", 0.7);
                    requestBody.put("stream", true);

                    URL url = new URL(baseUrl + "chat/completions");
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setDoOutput(true);
                    conn.setConnectTimeout(30000);
                    conn.setReadTimeout(120000);

                    OutputStream os = conn.getOutputStream();
                    os.write(requestBody.toString().getBytes("UTF-8"));
                    os.close();

                    int responseCode = conn.getResponseCode();
                    if (responseCode == HttpURLConnection.HTTP_OK) {
                        InputStream is = conn.getInputStream();
                        BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"));
                        String line;
                        final StringBuilder currentContent = new StringBuilder();
                        final StringBuilder currentThinking = new StringBuilder();
                        while ((line = reader.readLine()) != null) {
                            if (line.startsWith("data: ")) {
                                String data = line.substring(6).trim();
                                if (data.equals("[DONE]")) {
                                    break;
                                }
                                try {
                                    JSONObject json = new JSONObject(data);
                                    JSONArray choices = json.getJSONArray("choices");
                                    if (choices.length() > 0) {
                                        JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                                        if (delta != null) {
                                            // 解析 reasoning_content（DeepSeek 深度思考）
                                            if (delta.has("reasoning_content")) {
                                                String reasoning = delta.getString("reasoning_content");
                                                if (reasoning != null && !reasoning.isEmpty()) {
                                                    currentThinking.append(reasoning);
                                                }
                                            }
                                            // 解析 content
                                            if (delta.has("content")) {
                                                String chunk = delta.getString("content");
                                                if (chunk != null && !chunk.isEmpty()) {
                                                    currentContent.append(chunk);
                                                }
                                            }
                                            // 通知UI更新
                                            final String newText = currentContent.toString();
                                            final String newThinking = currentThinking.toString();
                                            mainHandler.post(new Runnable() {
                                                @Override
                                                public void run() {
                                                    streamCallback.onChunk(newText, newThinking);
                                                }
                                            });
                                        }
                                    }
                                } catch (Exception e) {
                                    // 忽略解析错误
                                }
                            }
                        }
                        reader.close();
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                streamCallback.onComplete();
                            }
                        });
                    } else {
                        InputStream errorStream = conn.getErrorStream();
                        final StringBuilder errorMsg = new StringBuilder();
                        if (errorStream != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(errorStream, "UTF-8"));
                            String errLine;
                            while ((errLine = br.readLine()) != null) {
                                errorMsg.append(errLine);
                            }
                            br.close();
                        }
                        final String err = "HTTP " + responseCode + " : " + errorMsg.toString();
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                streamCallback.onError(err);
                            }
                        });
                    }
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            streamCallback.onError("网络错误: " + e.getMessage());
                        }
                    });
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    // 深度思考流式回调接口
    public interface DeepStreamCallback {
        void onChunk(String partialText, String partialThinking);
        void onComplete();
        void onError(String error);
    }

    // 保留原有接口（向后兼容）
    public interface StreamCallback {
        void onChunk(String partialText);
        void onComplete();
        void onError(String error);
    }

    public interface Callback {
        void onSuccess(String reply);
        void onError(String error);
    }
}