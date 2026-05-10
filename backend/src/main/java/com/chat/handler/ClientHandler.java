package com.chat.handler;

import com.chat.protocol.ChatProtocol;
import com.chat.protocol.Message;
import com.chat.protocol.MessageType;
import com.chat.room.ChatRoom;
import com.chat.service.DatabaseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 客户端处理器
 * 处理单个客户端的连接、消息读写
 */
public class ClientHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(ClientHandler.class);
    private static final int BUFFER_SIZE = 1024;
    
    private final SocketChannel channel;
    private final SelectionKey key;
    private final ChatRoom chatRoom;
    private ByteBuffer readBuffer;
    private final Queue<ByteBuffer> writeQueue;
    
    private String username;
    private StringBuilder messageBuffer;
    private boolean loggedIn;
    
    public ClientHandler(SocketChannel channel, SelectionKey key, ChatRoom chatRoom) {
        this.channel = channel;
        this.key = key;
        this.chatRoom = chatRoom;
        this.readBuffer = ByteBuffer.allocate(BUFFER_SIZE);
        this.writeQueue = new ConcurrentLinkedQueue<>();
        this.messageBuffer = new StringBuilder();
        this.loggedIn = false;
    }
    
    /**
     * 读取客户端数据
     * @return 是否继续保持连接
     */
    public boolean read() {
        try {
            readBuffer.clear();
            
            while (true) {
                if (!readBuffer.hasRemaining()) {
                    ByteBuffer newBuffer = ByteBuffer.allocate(readBuffer.capacity() * 2);
                    readBuffer.flip();
                    newBuffer.put(readBuffer);
                    readBuffer = newBuffer;
                }
                
                int bytesRead = channel.read(readBuffer);
                
                if (bytesRead == -1) {
                    if (readBuffer.position() > 0) {
                        readBuffer.flip();
                        String data = StandardCharsets.UTF_8.decode(readBuffer).toString();
                        messageBuffer.append(data);
                        processMessages();
                    }
                    return false;
                }
                
                if (bytesRead == 0) {
                    break;
                }
            }
            
            if (readBuffer.position() > 0) {
                readBuffer.flip();
                String data = StandardCharsets.UTF_8.decode(readBuffer).toString();
                messageBuffer.append(data);
                processMessages();
            }
            return true;
        } catch (IOException e) {
            logger.error("Read error for {}: {}", username, e.getMessage());
            return false;
        }
    }
    
    /**
     * 处理接收到的消息
     */
    private void processMessages() {
        ChatProtocol.ParseResult result = ChatProtocol.extractMessages(messageBuffer.toString());
        messageBuffer = new StringBuilder(result.getRemaining());
        
        for (String msgStr : result.getMessages()) {
            Message message = ChatProtocol.decode(msgStr);
            if (message != null) {
                handleMessage(message);
            }
        }
    }
    
    /**
     * 处理单条消息
     * @param message 消息对象
     */
    private void handleMessage(Message message) {
        switch (message.getMessageType()) {
            case LOGIN -> handleLogin(message);
            case MESSAGE -> handleChatMessage(message);
            case LOGOUT -> handleLogout();
            default -> logger.warn("Unknown message type from {}: {}", username, message);
        }
    }
    
    /**
     * 处理登录消息
     */
    private void handleLogin(Message message) {
        String requestedUsername = message.getSender();
        
        if (chatRoom.isUserExists(requestedUsername)) {
            send(ChatProtocol.encode(new Message(MessageType.SYSTEM, "SYSTEM", 
                    "Username already taken. Please choose another.")));
            return;
        }
        
        this.username = requestedUsername;
        this.loggedIn = true;
        chatRoom.addClient(this);
        
        logger.info("User logged in: {}", username);
    }
    
    /**
     * 处理聊天消息
     */
    private void handleChatMessage(Message message) {
        if (!loggedIn) {
            send(ChatProtocol.encode(new Message(MessageType.SYSTEM, "SYSTEM", 
                    "Please login first.")));
            return;
        }
        
        // 创建带有正确发送者的消息
        Message chatMsg = new Message(MessageType.MESSAGE, username, message.getContent());
        
        // 广播消息
        chatRoom.broadcast(chatMsg);
        
        // 异步保存到数据库
        DatabaseService.getInstance().asyncSaveMessage(chatMsg);
    }
    
    /**
     * 处理登出消息
     */
    private void handleLogout() {
        if (loggedIn) {
            chatRoom.removeClient(this);
            loggedIn = false;
            logger.info("User logged out: {}", username);
        }
    }
    
    /**
     * 发送消息到客户端
     * @param message 消息字符串
     */
    public void send(String message) {
        ByteBuffer buffer = ByteBuffer.wrap(message.getBytes(StandardCharsets.UTF_8));
        writeQueue.offer(buffer);
        key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
        key.selector().wakeup();
    }
    
    /**
     * 写入待发送数据
     * @return 是否还有数据待写入
     */
    public boolean write() {
        try {
            while (!writeQueue.isEmpty()) {
                ByteBuffer buffer = writeQueue.peek();
                channel.write(buffer);
                
                if (buffer.hasRemaining()) {
                    return true; // 还有数据未写完
                }
                writeQueue.poll();
            }
            
            // 所有数据写完，取消写事件监听
            key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE);
            return false;
        } catch (IOException e) {
            logger.error("Write error for {}: {}", username, e.getMessage());
            return false;
        }
    }
    
    /**
     * 关闭连接
     */
    public void close() {
        if (loggedIn) {
            chatRoom.removeClient(this);
        }
        try {
            channel.close();
        } catch (IOException e) {
            logger.error("Error closing channel for {}: {}", username, e.getMessage());
        }
        logger.info("Connection closed for: {}", username != null ? username : "unknown");
    }
    
    public String getUsername() {
        return username;
    }
    
    public boolean isLoggedIn() {
        return loggedIn;
    }
}
