package com.chat.protocol;

import java.time.LocalDateTime;

/**
 * 消息模型类
 * 封装聊天消息的所有属性
 */
public class Message {
    private final MessageType messageType;
    private final String sender;
    private final String content;
    private final LocalDateTime timestamp;

    public Message(MessageType messageType, String sender, String content) {
        this.messageType = messageType;
        this.sender = sender;
        this.content = content;
        this.timestamp = LocalDateTime.now();
    }

    public MessageType getMessageType() {
        return messageType;
    }

    public String getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return String.format("Message{type=%s, sender='%s', content='%s', time=%s}",
                messageType, sender, content, timestamp);
    }
}
