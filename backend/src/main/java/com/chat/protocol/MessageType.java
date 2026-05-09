package com.chat.protocol;

/**
 * 消息类型枚举
 * 定义聊天室支持的所有消息类型
 */
public enum MessageType {
    LOGIN,      // 登录消息
    MESSAGE,    // 聊天消息
    LOGOUT,     // 登出消息
    SYSTEM,     // 系统通知消息
    UNKNOWN;    // 未知消息类型

    /**
     * 从字符串解析消息类型
     * @param type 消息类型字符串
     * @return 对应的MessageType枚举值
     */
    public static MessageType fromString(String type) {
        if (type == null || type.isEmpty()) {
            return UNKNOWN;
        }
        try {
            return valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            return UNKNOWN;
        }
    }
}
