# NIO Chat Server

基于 Java NIO 实现的高性能聊天室服务器，支持多客户端并发连接和异步数据库存储。

## How to Run

### Docker 启动（推荐）

```bash
# 构建并启动所有服务
docker compose up --build -d

# 查看服务状态
docker compose ps

# 查看服务日志
docker compose logs -f chat-server

# 停止服务
docker compose down

# 停止并清除数据
docker compose down -v
```

### 本地启动

1. 确保已安装 JDK 17+ 和 Maven 3.6+
2. 确保 MySQL 8.0 已启动并创建数据库

```bash
# 创建数据库
mysql -u root -p < init.sql

# 编译项目
cd backend
mvn clean package -DskipTests

# 启动服务器
java -jar target/nio-chat-server-1.0.0.jar

# 或指定端口
java -jar target/nio-chat-server-1.0.0.jar 9999
```

### 客户端连接测试

```bash
# 使用 telnet 连接
telnet localhost 8888

# 或使用 nc (netcat)
nc localhost 8888

# 发送登录消息
LOGIN|Alice|

# 发送聊天消息
MESSAGE|Alice|Hello World!

# 发送登出消息
LOGOUT|Alice|
```

## Services

| 服务 | 端口 | 说明 |
|------|------|------|
| chat-server | 8888 | NIO 聊天服务器 |
| mysql | 3306 | MySQL 数据库 |

## 测试账号

本项目为聊天室服务器，无需预设账号。客户端连接后发送 `LOGIN|用户名|` 即可登录。

示例用户名：
- Alice
- Bob  
- Charlie

## 题目内容

编写一款简易的高性能聊天室服务器（含数据库异步存储） 
完成下列任务 
多客户端并发连接：支持多个客户端同时连接服务器，基于Java NIO实现非阻塞IO，避免传统BIO的线程资源浪费问题。 
消息交互功能：客户端可发送登录（LOGIN）、聊天消息（MESSAGE）、登出（LOGOUT）三类消息，服务器需对消息进行解析、广播（除登录/登出通知外，聊天消息需广播给所有在线客户端）。 
异步数据持久化：聊天消息（MESSAGE类型）需异步保存到MySQL数据库，避免数据库IO阻塞NIO事件循环，登录和登出消息暂不保存。 
状态通知：客户端上线/下线时，服务器需向所有在线客户端广播系统通知（如“Alice has joined the chat!”）。 
技术约束需求 
网络模型：使用Java NIO（Channel+Selector+Buffer）实现多路复用，单线程处理多客户端连接。 
数据传输：基于TCP协议保证消息可靠传输，自定义应用层文本协议（字段用分隔，以\n结尾）。 
数据库：使用MySQL存储聊天记录，Druid连接池管理数据库连接，避免频繁创建/关闭连接的性能开销。 
异步处理：通过线程池（ExecutorService）异步执行数据库写入操作，与NIO事件循环解耦。 
代码规范：使用类、接口、泛型、Lambda表达式、注解等Java核心特性，保证代码可扩展性和可读性。 
设计 
整体架构设计 
采用Reactor事件驱动模式，核心架构分为5层，各层职责如下： 

核心组件设计 
网络通信层设计 
ChatServer：服务器主类，初始化Selector和ServerSocketChannel，启动事件循环（监听OP_ACCEPT、OP_READ事件），分发事件到对应处理器。 
ClientHandler：客户端处理器，绑定单个SocketChannel，维护客户端状态（用户名、读写缓冲区），实现数据读取、消息解析和响应发送。 
协议解析层设计 
自定义协议格式：[消息类型]发送者消息内容\n（如MESSAGEAliceHello World!\n），其中消息类型由MessageType枚举定义（LOGIN、MESSAGE、LOGOUT、UNKNOWN）。 
ChatProtocol：提供静态方法encode(Message)（消息对象→协议字符串）和decode(String)（协议字符串→消息对象），解决消息粘包/拆包问题（按\n分割完整消息）。 
Message：消息模型类，封装messageType、sender、content三个属性，提供getter方法。 
业务逻辑层设计 
ChatRoom：聊天室管理器，使用ConcurrentHashMap维护在线ClientHandler集合（保证线程安全），提供addClient（添加客户端）、removeClient（移除客户端）、broadcast（广播消息）方法。 
数据持久层设计 
DataSourceFactory：Druid连接池工厂，加载db.properties配置（数据库URL、用户名、密码、连接池参数），初始化DruidDataSource，提供getConnection方法获取数据库连接。 
ChatMessageDAO：数据访问对象，封装SQL操作，通过saveMessage方法将Message对象插入chat_messages表（字段：sender、content、send_time，send_time由数据库自动填充当前时间）。 
异步服务层设计 
DatabaseService：单例类，内部维护固定大小线程池（Executors.newFixedThreadPool(5)），提供asyncSaveMessage方法，将消息保存任务提交到线程池异步执行，避免阻塞NIO事件循环。 
数据库设计 
数据库与表结构 
数据库名：nio_chat 
表名：chat_messages（聊天消息记录表） 
CREATE DATABASE IF NOT EXISTS nio_chat; USE nio_chat;  DROP TABLE IF EXISTS chat_messages; CREATE TABLE chat_messages (   id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 消息唯一ID,   sender VARCHAR(50) NOT NULL COMMENT 发送者用户名,   content TEXT NOT NULL COMMENT 消息内容,   send_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT 发送时间 ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT=聊天室消息记录表; 
连接池配置（db.properties） 
# JDBC配置 jdbc.driverClassName=com.mysql.cj.jdbc.Driver jdbc.url=jdbc:mysql://localhost:3306/nio_chat?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true jdbc.username=root jdbc.password=123456  # Druid连接池配置 druid.initialSize=5 druid.maxActive=20 druid.minIdle=10 druid.maxWait=60000 druid.timeBetweenEvictionRunsMillis=60000 druid.minEvictableIdleTimeMillis=300000 druid.validationQuery=SELECT 1 druid.testWhileIdle=true druid.testOnBorrow=false druid.testOnReturn=false

### 需求概述

编写一款简易的高性能聊天室服务器（含数据库异步存储），完成下列任务：

1. **多客户端并发连接**：支持多个客户端同时连接服务器，基于 Java NIO 实现非阻塞 IO，避免传统 BIO 的线程资源浪费问题。

2. **消息交互功能**：客户端可发送登录（LOGIN）、聊天消息（MESSAGE）、登出（LOGOUT）三类消息，服务器需对消息进行解析、广播（除登录/登出通知外，聊天消息需广播给所有在线客户端）。

3. **异步数据持久化**：聊天消息（MESSAGE 类型）需异步保存到 MySQL 数据库，避免数据库 IO 阻塞 NIO 事件循环，登录和登出消息暂不保存。

4. **状态通知**：客户端上线/下线时，服务器需向所有在线客户端广播系统通知（如"Alice has joined the chat!"）。

### 技术约束需求

- **网络模型**：使用 Java NIO（Channel+Selector+Buffer）实现多路复用，单线程处理多客户端连接
- **数据传输**：基于 TCP 协议保证消息可靠传输，自定义应用层文本协议（字段用 `|` 分隔，以 `\n` 结尾）
- **数据库**：使用 MySQL 存储聊天记录，Druid 连接池管理数据库连接
- **异步处理**：通过线程池（ExecutorService）异步执行数据库写入操作
- **代码规范**：使用类、接口、泛型、Lambda 表达式、注解等 Java 核心特性

### 整体架构设计

采用 Reactor 事件驱动模式，核心架构分为 5 层：

```
┌─────────────────────────────────────────────────────────┐
│                    网络通信层                            │
│         ChatServer / ClientHandler                      │
├─────────────────────────────────────────────────────────┤
│                    协议解析层                            │
│         ChatProtocol / Message / MessageType            │
├─────────────────────────────────────────────────────────┤
│                    业务逻辑层                            │
│                    ChatRoom                             │
├─────────────────────────────────────────────────────────┤
│                    异步服务层                            │
│                 DatabaseService                         │
├─────────────────────────────────────────────────────────┤
│                    数据持久层                            │
│         DataSourceFactory / ChatMessageDAO              │
└─────────────────────────────────────────────────────────┘
```

### 协议格式

```
[消息类型]|[发送者]|[消息内容]\n
```

示例：
- 登录：`LOGIN|Alice|\n`
- 聊天：`MESSAGE|Alice|Hello World!\n`
- 登出：`LOGOUT|Alice|\n`
- 系统：`SYSTEM|SYSTEM|Alice has joined the chat!\n`

### 数据库设计

```sql
CREATE TABLE chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '消息唯一ID',
    sender VARCHAR(50) NOT NULL COMMENT '发送者用户名',
    content TEXT NOT NULL COMMENT '消息内容',
    send_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

### 项目结构

```
.
├── backend/
│   ├── src/main/java/com/chat/
│   │   ├── server/          # 服务器主类
│   │   ├── handler/         # 客户端处理器
│   │   ├── room/            # 聊天室管理
│   │   ├── protocol/        # 协议解析
│   │   ├── service/         # 异步服务
│   │   ├── db/              # 数据访问层
│   │   └── client/          # 测试客户端
│   ├── src/main/resources/
│   │   ├── db.properties    # 数据库配置
│   │   └── logback.xml      # 日志配置
│   ├── pom.xml
│   └── Dockerfile
├── docker compose.yml
├── init.sql
├── .gitignore
└── README.md
```


## Docker 测试指南

### 环境要求

- Docker 20.10+
- Docker Compose 2.0+

### 快速启动测试

```bash
# 1. 构建并启动所有服务
docker compose up --build -d

# 2. 等待服务就绪（约 30 秒）
docker compose ps

# 3. 确认服务状态为 healthy
docker compose ps --format "table {{.Name}}\t{{.Status}}"
```

### 功能测试

#### 单客户端测试

```bash
# 连接聊天服务器
nc localhost 8888

# 依次发送以下消息测试：
LOGIN|TestUser|
MESSAGE|TestUser|Hello from Docker!
LOGOUT|TestUser|
```

#### 多客户端并发测试

打开多个终端窗口，模拟多用户同时在线：

```bash
# 终端 1 - 用户 Alice
nc localhost 8888
LOGIN|Alice|
MESSAGE|Alice|Hi everyone!

# 终端 2 - 用户 Bob
nc localhost 8888
LOGIN|Bob|
MESSAGE|Bob|Hello Alice!

# 终端 3 - 用户 Charlie
nc localhost 8888
LOGIN|Charlie|
MESSAGE|Charlie|Hey guys!
```

### 数据库验证

```bash
# 进入 MySQL 容器
docker exec -it nio-chat-mysql mysql -uroot -p123456 nio_chat

# 查询聊天记录
SELECT * FROM chat_messages ORDER BY send_time DESC LIMIT 10;

# 退出
exit
```

### 日志查看

```bash
# 查看聊天服务器日志
docker compose logs -f chat-server

# 查看 MySQL 日志
docker compose logs -f mysql

# 查看所有服务日志
docker compose logs -f
```

### 服务管理

```bash
# 重启聊天服务器
docker compose restart chat-server

# 停止所有服务
docker compose down

# 停止并清除数据卷（重置数据库）
docker compose down -v

# 重新构建镜像
docker compose build --no-cache
```

### 常见问题排查

| 问题 | 排查命令 | 解决方案 |
|------|----------|----------|
| 服务启动失败 | `docker compose logs chat-server` | 检查日志中的错误信息 |
| 数据库连接失败 | `docker compose ps` | 确认 mysql 状态为 healthy |
| 端口被占用 | `lsof -i :8888` | 停止占用端口的进程或修改端口映射 |
| 容器无法启动 | `docker compose down -v && docker compose up --build -d` | 清除数据重新构建 |
