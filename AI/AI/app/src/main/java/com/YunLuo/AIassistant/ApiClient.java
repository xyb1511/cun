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
     * 流式聊天接口
     * @param history 历史消息
     * @param newUserMessage 新用户消息
     * @param streamCallback 流式回调（onChunk 收到部分内容，onComplete 全部结束，onError 错误）
     */
    public void chatStream(final List<Message> history, final String newUserMessage, final StreamCallback streamCallback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    // 构建请求体，开启 stream
                    JSONArray messagesArray = new JSONArray();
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
                    requestBody.put("stream", true);  // 关键：开启流式

                    URL url = new URL(baseUrl + "chat/completions");
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setDoOutput(true);
                    conn.setConnectTimeout(30000);
                    conn.setReadTimeout(60000); // 流式读取需要更长的超时

                    OutputStream os = conn.getOutputStream();
                    os.write(requestBody.toString().getBytes("UTF-8"));
                    os.close();

                    int responseCode = conn.getResponseCode();
                    if (responseCode == HttpURLConnection.HTTP_OK) {
                        // 解析流式数据
                        InputStream is = conn.getInputStream();
                        BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"));
                        String line;
                        StringBuilder currentContent = new StringBuilder();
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
                                        if (delta != null && delta.has("content")) {
                                            String chunk = delta.getString("content");
                                            if (chunk != null && !chunk.isEmpty()) {
                                                currentContent.append(chunk);
                                                // 每次收到一个片段，通知UI更新
                                                final String newText = currentContent.toString();
                                                mainHandler.post(new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        streamCallback.onChunk(newText);
                                                    }
                                                });
                                            }
                                        }
                                    }
                                } catch (Exception e) {
                                    // 忽略解析错误，可能是不完整的行
                                }
                            }
                        }
                        reader.close();
                        // 流结束
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                streamCallback.onComplete();
                            }
                        });
                    } else {
                        // 读取错误流
                        InputStream errorStream = conn.getErrorStream();
                        StringBuilder errorMsg = new StringBuilder();
                        if (errorStream != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(errorStream, "UTF-8"));
                            String line;
                            while ((line = br.readLine()) != null) {
                                errorMsg.append(line);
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

    // 流式回调接口
    public interface StreamCallback {
        void onChunk(String partialText);   // 每次收到部分内容时调用，参数是已累积的完整文本
        void onComplete();                  // 流式传输完成
        void onError(String error);
    }

    // 保留原有的非流式接口（向后兼容，但不再使用）
    public interface Callback {
        void onSuccess(String reply);
        void onError(String error);
    }
}