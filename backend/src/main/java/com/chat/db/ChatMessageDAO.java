package com.chat.db;

import com.chat.protocol.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * 聊天消息数据访问对象
 * 负责消息的数据库持久化操作
 */
public class ChatMessageDAO {
    
    private static final Logger logger = LoggerFactory.getLogger(ChatMessageDAO.class);
    
    private static final String INSERT_SQL = 
            "INSERT INTO chat_messages (sender, content) VALUES (?, ?)";
    
    /**
     * 保存聊天消息到数据库
     * @param message 消息对象
     * @return 是否保存成功
     */
    public boolean saveMessage(Message message) {
        try (Connection conn = DataSourceFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
            
            ps.setString(1, message.getSender());
            ps.setString(2, message.getContent());
            
            int rows = ps.executeUpdate();
            if (rows > 0) {
                logger.debug("Message saved: sender={}, content={}", 
                        message.getSender(), message.getContent());
                return true;
            }
        } catch (SQLException e) {
            logger.error("Failed to save message: {}", message, e);
        }
        return false;
    }
}
