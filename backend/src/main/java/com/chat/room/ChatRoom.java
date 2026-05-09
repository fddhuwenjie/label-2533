package com.chat.room;

import com.chat.handler.ClientHandler;
import com.chat.protocol.ChatProtocol;
import com.chat.protocol.Message;
import com.chat.protocol.MessageType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 聊天室管理器
 * 管理所有在线客户端，处理消息广播
 */
public class ChatRoom {
    
    private static final Logger logger = LoggerFactory.getLogger(ChatRoom.class);
    
    // 使用ConcurrentHashMap保证线程安全，key为用户名
    private final ConcurrentHashMap<String, ClientHandler> clients = new ConcurrentHashMap<>();
    
    /**
     * 添加客户端到聊天室
     * @param handler 客户端处理器
     */
    public void addClient(ClientHandler handler) {
        String username = handler.getUsername();
        if (username != null && !username.isEmpty()) {
            clients.put(username, handler);
            logger.info("Client joined: {}, total clients: {}", username, clients.size());
            
            // 广播上线通知
            broadcastSystemMessage(username + " has joined the chat!");
        }
    }
    
    /**
     * 从聊天室移除客户端
     * @param handler 客户端处理器
     */
    public void removeClient(ClientHandler handler) {
        String username = handler.getUsername();
        if (username != null && clients.remove(username) != null) {
            logger.info("Client left: {}, total clients: {}", username, clients.size());
            
            // 广播下线通知
            broadcastSystemMessage(username + " has left the chat.");
        }
    }
    
    /**
     * 广播聊天消息给所有在线客户端
     * @param message 消息对象
     */
    public void broadcast(Message message) {
        String encoded = ChatProtocol.encode(message);
        forEachClient(handler -> handler.send(encoded));
        logger.debug("Broadcast message from {}: {}", message.getSender(), message.getContent());
    }
    
    /**
     * 广播系统消息
     * @param content 消息内容
     */
    public void broadcastSystemMessage(String content) {
        Message sysMsg = new Message(MessageType.SYSTEM, "SYSTEM", content);
        broadcast(sysMsg);
    }
    
    /**
     * 遍历所有在线客户端执行操作
     * @param action 要执行的操作
     */
    private void forEachClient(Consumer<ClientHandler> action) {
        clients.values().forEach(handler -> {
            try {
                action.accept(handler);
            } catch (Exception e) {
                logger.error("Error processing client {}: {}", handler.getUsername(), e.getMessage());
            }
        });
    }
    
    /**
     * 检查用户名是否已存在
     * @param username 用户名
     * @return 是否存在
     */
    public boolean isUserExists(String username) {
        return clients.containsKey(username);
    }
    
    /**
     * 获取在线用户数量
     * @return 在线用户数
     */
    public int getOnlineCount() {
        return clients.size();
    }
}
