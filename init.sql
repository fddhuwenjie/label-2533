-- NIO Chat Database Initialization Script

CREATE DATABASE IF NOT EXISTS nio_chat;
USE nio_chat;

-- Drop existing table if exists
DROP TABLE IF EXISTS chat_messages;

-- Create chat messages table
CREATE TABLE chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '消息唯一ID',
    sender VARCHAR(50) NOT NULL COMMENT '发送者用户名',
    content TEXT NOT NULL COMMENT '消息内容',
    send_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    INDEX idx_sender (sender),
    INDEX idx_send_time (send_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天室消息记录表';

-- Insert some test data
INSERT INTO chat_messages (sender, content) VALUES 
    ('System', 'Welcome to NIO Chat Server!'),
    ('Alice', 'Hello everyone!'),
    ('Bob', 'Hi Alice, nice to meet you!');
