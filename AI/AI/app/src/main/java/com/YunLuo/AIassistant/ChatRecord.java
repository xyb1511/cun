package com.YunLuo.AIassistant;

public class ChatRecord {
    private int id;
    private String role;    // "user" 或 "assistant"
    private String content;
    private String thinking; // 深度思考过程
    private long timestamp; // 用于排序

    public ChatRecord(int id, String role, String content, String thinking, long timestamp) {
        this.id = id;
        this.role = role;
        this.content = content;
        this.thinking = thinking;
        this.timestamp = timestamp;
    }

    public int getId() { return id; }
    public String getRole() { return role; }
    public String getContent() { return content; }
    public String getThinking() { return thinking; }
    public long getTimestamp() { return timestamp; }
}