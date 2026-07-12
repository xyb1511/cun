package com.YunLuo.AIassistant;

public class Message {
    private String role;
    private String content;
    private String thinking; // 深度思考过程

    public Message(String role, String content) {
        this.role = role;
        this.content = content;
        this.thinking = "";
    }

    public Message(String role, String content, String thinking) {
        this.role = role;
        this.content = content;
        this.thinking = thinking;
    }

    public String getRole() { return role; }
    public String getContent() { return content; }
    public String getThinking() { return thinking; }
    public boolean hasThinking() { return thinking != null && !thinking.isEmpty(); }

    // 用于流式更新内容
    public void setContent(String content) {
        this.content = content;
    }

    // 用于流式更新思考过程
    public void setThinking(String thinking) {
        this.thinking = thinking;
    }
}