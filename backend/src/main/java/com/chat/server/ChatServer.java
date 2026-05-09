package com.chat.server;

import com.chat.db.DataSourceFactory;
import com.chat.handler.ClientHandler;
import com.chat.room.ChatRoom;
import com.chat.service.DatabaseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Iterator;
import java.util.Set;

/**
 * NIO聊天服务器主类
 * 基于Reactor模式实现的高性能聊天服务器
 */
public class ChatServer {
    
    private static final Logger logger = LoggerFactory.getLogger(ChatServer.class);
    private static final int DEFAULT_PORT = 8888;
    
    private final int port;
    private final ChatRoom chatRoom;
    private Selector selector;
    private ServerSocketChannel serverChannel;
    private volatile boolean running;
    
    public ChatServer(int port) {
        this.port = port;
        this.chatRoom = new ChatRoom();
    }
    
    /**
     * 启动服务器
     */
    public void start() {
        try {
            initServer();
            running = true;
            logger.info("Chat Server started on port {}", port);
            
            // 注册关闭钩子
            Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
            
            // 启动事件循环
            eventLoop();
        } catch (IOException e) {
            logger.error("Failed to start server", e);
            shutdown();
        }
    }
    
    /**
     * 初始化服务器
     */
    private void initServer() throws IOException {
        selector = Selector.open();
        serverChannel = ServerSocketChannel.open();
        serverChannel.configureBlocking(false);
        serverChannel.socket().bind(new InetSocketAddress(port));
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);
        
        // 预热数据库连接池
        DatabaseService.getInstance();
        logger.info("Server initialized, waiting for connections...");
    }
    
    /**
     * 事件循环 - Reactor核心
     */
    private void eventLoop() {
        while (running) {
            try {
                int readyChannels = selector.select(1000);
                if (readyChannels == 0) {
                    continue;
                }
                
                Set<SelectionKey> selectedKeys = selector.selectedKeys();
                Iterator<SelectionKey> iterator = selectedKeys.iterator();
                
                while (iterator.hasNext()) {
                    SelectionKey key = iterator.next();
                    iterator.remove();
                    
                    if (!key.isValid()) {
                        continue;
                    }
                    
                    try {
                        if (key.isAcceptable()) {
                            handleAccept();
                        } else if (key.isReadable()) {
                            handleRead(key);
                        } else if (key.isWritable()) {
                            handleWrite(key);
                        }
                    } catch (Exception e) {
                        logger.error("Error handling key: {}", e.getMessage());
                        closeClient(key);
                    }
                }
            } catch (IOException e) {
                logger.error("Event loop error", e);
            }
        }
    }
    
    /**
     * 处理新连接
     */
    private void handleAccept() throws IOException {
        SocketChannel clientChannel = serverChannel.accept();
        if (clientChannel != null) {
            clientChannel.configureBlocking(false);
            SelectionKey clientKey = clientChannel.register(selector, SelectionKey.OP_READ);
            
            ClientHandler handler = new ClientHandler(clientChannel, clientKey, chatRoom);
            clientKey.attach(handler);
            
            logger.info("New connection from: {}", clientChannel.getRemoteAddress());
        }
    }
    
    /**
     * 处理读事件
     */
    private void handleRead(SelectionKey key) {
        ClientHandler handler = (ClientHandler) key.attachment();
        if (handler != null) {
            boolean keepConnection = handler.read();
            if (!keepConnection) {
                closeClient(key);
            }
        }
    }
    
    /**
     * 处理写事件
     */
    private void handleWrite(SelectionKey key) {
        ClientHandler handler = (ClientHandler) key.attachment();
        if (handler != null) {
            handler.write();
        }
    }
    
    /**
     * 关闭客户端连接
     */
    private void closeClient(SelectionKey key) {
        ClientHandler handler = (ClientHandler) key.attachment();
        if (handler != null) {
            handler.close();
        }
        key.cancel();
    }
    
    /**
     * 关闭服务器
     */
    public void shutdown() {
        logger.info("Shutting down server...");
        running = false;
        
        try {
            if (serverChannel != null) {
                serverChannel.close();
            }
            if (selector != null) {
                selector.close();
            }
        } catch (IOException e) {
            logger.error("Error during shutdown", e);
        }
        
        DatabaseService.getInstance().shutdown();
        DataSourceFactory.close();
        logger.info("Server shutdown complete");
    }
    
    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        
        // 从环境变量或命令行参数获取端口
        String envPort = System.getenv("SERVER_PORT");
        if (envPort != null && !envPort.isEmpty()) {
            port = Integer.parseInt(envPort);
        } else if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        
        ChatServer server = new ChatServer(port);
        server.start();
    }
}
