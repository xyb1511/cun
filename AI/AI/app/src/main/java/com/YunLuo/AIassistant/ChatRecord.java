package com.YunLuo.AIassistant;

public class ChatRecord {
    private int id;
    private String role;    // "user" 或 "assistant"
    private String content;
    private long timestamp; // 用于排序

    public ChatRecord(int id, String role, String content, long timestamp) {
        this.id = id;
        this.role = role;
        this.content = content;
        this.timestamp = timestamp;
    }

    public int getId() { return id; }
    public String getRole() { return role; }
    public String getContent() { return content; }
    public long getTimestamp() { return timestamp; }
}