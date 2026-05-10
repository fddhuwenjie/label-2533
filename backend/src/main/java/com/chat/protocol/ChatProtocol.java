package com.chat.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * 聊天协议解析器
 * 自定义协议格式：[消息类型]|[发送者]|[消息内容]\n
 * 例如：MESSAGE|Alice|Hello World!\n
 */
public class ChatProtocol {
    
    public static final String DELIMITER = "|";
    public static final String LINE_END = "\n";
    public static final String NEWLINE_ESCAPE = "\\n";
    public static final String BACKSLASH_ESCAPE = "\\\\";
    
    /**
     * 将Message对象编码为协议字符串
     * @param message 消息对象
     * @return 协议格式字符串
     */
    public static String encode(Message message) {
        String escapedContent = message.getContent()
                .replace("\\", BACKSLASH_ESCAPE)
                .replace("\n", NEWLINE_ESCAPE);
        return String.join(DELIMITER,
                message.getMessageType().name(),
                message.getSender(),
                escapedContent) + LINE_END;
    }
    
    /**
     * 将协议字符串解码为Message对象
     * @param data 协议格式字符串
     * @return 消息对象，解析失败返回null
     */
    public static Message decode(String data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        
        String trimmed = data.trim();
        String[] parts = trimmed.split("\\|", 3);
        
        if (parts.length < 2) {
            return null;
        }
        
        MessageType type = MessageType.fromString(parts[0]);
        String sender = parts[1];
        String content = parts.length > 2 ? parts[2] : "";
        content = content.replace(NEWLINE_ESCAPE, "\n")
                         .replace(BACKSLASH_ESCAPE, "\\");
        
        return new Message(type, sender, content);
    }
    
    /**
     * 从缓冲区数据中提取完整消息
     * 处理TCP粘包/拆包问题
     * @param buffer 缓冲区字符串
     * @return 包含完整消息列表和剩余数据的结果
     */
    public static ParseResult extractMessages(String buffer) {
        List<String> messages = new ArrayList<>();
        int lastIndex = 0;
        int index;
        
        while ((index = buffer.indexOf(LINE_END, lastIndex)) != -1) {
            String message = buffer.substring(lastIndex, index);
            if (!message.isEmpty()) {
                messages.add(message);
            }
            lastIndex = index + LINE_END.length();
        }
        
        String remaining = buffer.substring(lastIndex);
        return new ParseResult(messages, remaining);
    }
    
    /**
     * 消息解析结果
     */
    public static class ParseResult {
        private final List<String> messages;
        private final String remaining;
        
        public ParseResult(List<String> messages, String remaining) {
            this.messages = messages;
            this.remaining = remaining;
        }
        
        public List<String> getMessages() {
            return messages;
        }
        
        public String getRemaining() {
            return remaining;
        }
    }
}
