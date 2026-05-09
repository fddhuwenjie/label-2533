package com.chat.service;

import com.chat.db.ChatMessageDAO;
import com.chat.protocol.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 数据库异步服务
 * 单例模式，使用线程池异步执行数据库写入操作
 */
public class DatabaseService {
    
    private static final Logger logger = LoggerFactory.getLogger(DatabaseService.class);
    private static final int THREAD_POOL_SIZE = 5;
    
    private static volatile DatabaseService instance;
    private final ExecutorService executorService;
    private final ChatMessageDAO messageDAO;
    
    private DatabaseService() {
        this.executorService = Executors.newFixedThreadPool(THREAD_POOL_SIZE, r -> {
            Thread t = new Thread(r, "DB-Worker");
            t.setDaemon(true);
            return t;
        });
        this.messageDAO = new ChatMessageDAO();
        logger.info("DatabaseService initialized with {} worker threads", THREAD_POOL_SIZE);
    }
    
    /**
     * 获取单例实例
     * @return DatabaseService实例
     */
    public static DatabaseService getInstance() {
        if (instance == null) {
            synchronized (DatabaseService.class) {
                if (instance == null) {
                    instance = new DatabaseService();
                }
            }
        }
        return instance;
    }
    
    /**
     * 异步保存消息到数据库
     * @param message 消息对象
     */
    public void asyncSaveMessage(Message message) {
        executorService.submit(() -> {
            try {
                messageDAO.saveMessage(message);
            } catch (Exception e) {
                logger.error("Async save message failed: {}", message, e);
            }
        });
    }
    
    /**
     * 关闭服务
     */
    public void shutdown() {
        logger.info("Shutting down DatabaseService...");
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.info("DatabaseService shutdown complete");
    }
}
