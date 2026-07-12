package com.YunLuo.AIassistant;

public class Message {
    private String role;
    private String content;

    public Message(String role, String content) {
        this.role = role;
        this.content = content;
    }

    public String getRole() { return role; }
    public String getContent() { return content; }

    // 新增方法：用于流式更新内容
    public void setContent(String content) {
        this.content = content;
    }
}