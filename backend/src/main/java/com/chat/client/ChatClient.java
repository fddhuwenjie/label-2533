package com.chat.client;

import com.chat.protocol.ChatProtocol;
import com.chat.protocol.Message;
import com.chat.protocol.MessageType;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/**
 * 聊天客户端
 * 用于测试聊天服务器
 */
public class ChatClient {
    
    private static final int BUFFER_SIZE = 1024;
    
    private final String host;
    private final int port;
    private SocketChannel channel;
    private Selector selector;
    private String username;
    private volatile boolean running;
    
    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
    }
    
    /**
     * 连接服务器
     */
    public void connect() throws IOException {
        selector = Selector.open();
        channel = SocketChannel.open();
        channel.configureBlocking(false);
        channel.connect(new InetSocketAddress(host, port));
        channel.register(selector, SelectionKey.OP_CONNECT);
        
        running = true;
        
        // 启动接收消息线程
        new Thread(this::receiveMessages, "Receiver").start();
        
        // 等待连接完成
        while (!channel.finishConnect()) {
            Thread.yield();
        }
        
        System.out.println("Connected to server " + host + ":" + port);
        
        // 处理用户输入
        handleUserInput();
    }
    
    /**
     * 接收服务器消息
     */
    private void receiveMessages() {
        ByteBuffer buffer = ByteBuffer.allocate(BUFFER_SIZE);
        StringBuilder messageBuffer = new StringBuilder();
        
        while (running) {
            try {
                int readyChannels = selector.select(100);
                if (readyChannels == 0) continue;
                
                Iterator<SelectionKey> iterator = selector.selectedKeys().iterator();
                while (iterator.hasNext()) {
                    SelectionKey key = iterator.next();
                    iterator.remove();
                    
                    if (key.isConnectable()) {
                        channel.finishConnect();
                        key.interestOps(SelectionKey.OP_READ);
                    } else if (key.isReadable()) {
                        buffer.clear();
                        int bytesRead = channel.read(buffer);
                        
                        if (bytesRead == -1) {
                            System.out.println("Server disconnected");
                            running = false;
                            break;
                        }
                        
                        if (bytesRead > 0) {
                            buffer.flip();
                            messageBuffer.append(StandardCharsets.UTF_8.decode(buffer));
                            
                            ChatProtocol.ParseResult result = 
                                    ChatProtocol.extractMessages(messageBuffer.toString());
                            messageBuffer = new StringBuilder(result.getRemaining());
                            
                            for (String msgStr : result.getMessages()) {
                                Message msg = ChatProtocol.decode(msgStr);
                                if (msg != null) {
                                    displayMessage(msg);
                                }
                            }
                        }
                    }
                }
            } catch (IOException e) {
                if (running) {
                    System.err.println("Error receiving message: " + e.getMessage());
                }
            }
        }
    }
    
    /**
     * 显示接收到的消息
     */
    private void displayMessage(Message message) {
        switch (message.getMessageType()) {
            case SYSTEM -> System.out.println("[SYSTEM] " + message.getContent());
            case MESSAGE -> System.out.println("[" + message.getSender() + "] " + message.getContent());
            default -> System.out.println(message);
        }
    }
    
    /**
     * 处理用户输入
     */
    private void handleUserInput() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            System.out.print("Enter username: ");
            username = reader.readLine().trim();
            
            // 发送登录消息
            sendMessage(new Message(MessageType.LOGIN, username, ""));
            System.out.println("Logged in as: " + username);
            System.out.println("Commands: /quit to exit, or type message to chat");
            
            String line;
            while (running && (line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                
                if ("/quit".equalsIgnoreCase(line)) {
                    sendMessage(new Message(MessageType.LOGOUT, username, ""));
                    running = false;
                } else {
                    sendMessage(new Message(MessageType.MESSAGE, username, line));
                }
            }
        } catch (IOException e) {
            System.err.println("Input error: " + e.getMessage());
        } finally {
            disconnect();
        }
    }
    
    /**
     * 发送消息
     */
    private void sendMessage(Message message) throws IOException {
        String encoded = ChatProtocol.encode(message);
        ByteBuffer buffer = ByteBuffer.wrap(encoded.getBytes(StandardCharsets.UTF_8));
        while (buffer.hasRemaining()) {
            channel.write(buffer);
        }
    }
    
    /**
     * 断开连接
     */
    private void disconnect() {
        running = false;
        try {
            if (channel != null) channel.close();
            if (selector != null) selector.close();
        } catch (IOException e) {
            System.err.println("Error disconnecting: " + e.getMessage());
        }
        System.out.println("Disconnected");
    }
    
    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 8888;
        
        ChatClient client = new ChatClient(host, port);
        try {
            client.connect();
        } catch (IOException e) {
            System.err.println("Failed to connect: " + e.getMessage());
        }
    }
}
