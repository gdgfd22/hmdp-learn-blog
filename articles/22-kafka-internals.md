# Kafka 原理：Topic/Partition/ISR/消费组、高吞吐来源、有序性与 Lag 排查

> 摘要：Kafka 是高吞吐事件流的事实标准，它的设计哲学是"日志"而非"消息队列"：消息不消费即删，而是按保留时间/大小清理，因此可回放。本文讲清核心模型（Topic/Partition/Replica/Consumer Group）、高吞吐的四个来源（顺序写、零拷贝、批量、分区并行）、分区与有序性的关系、ISR 与 acks 的可靠性语义，最后落到本项目行为埋点链路的真实代码（acks=all、key 按用户/设备选择）与 Lag 排查方法。

## 一、为什么要这样做（业务背景与痛点）

本项目的实时数仓需要行为事件流：浏览、曝光、点赞、秒杀请求由业务应用写入 Kafka，Flink 多组作业独立消费。这类场景对 MQ 的要求和社交通知完全不同：

- **吞吐要求高**：埋点事件量大，一条用户会话可能产生几十条行为；
- **多消费者组**：DWD 清洗、DWS 聚合、质量检测要各自完整读取同一份数据；
- **可回放**：作业逻辑修改或故障恢复后，要能从指定位置重新消费。

Kafka 的设计目标恰好匹配：**高吞吐 + 多消费组 + 可回放**。它是"事件日志"，不是"业务消息队列"——理解这个定位，就理解它为什么和 RabbitMQ 如此不同。

## 二、用什么方法解决（方案对比）

| 概念 | 含义 | 本项目用法 |
|---|---|---|
| **Topic** | 消息的逻辑分类 | `ods_behavior_event` |
| **Partition** | 分区的并行单元，**区内有序** | 3 分区 |
| **Replica** | 分区副本（Leader/Follower） | 单 Broker 副本 1 |
| **Consumer Group** | 一组消费者协作消费，**同组一个分区只给一个消费者** | Flink 各作业独立组 |

Kafka 与 RabbitMQ 最大的不同：**Kafka 是"日志"，消息不消费即删，而是按保留时间/大小清理**——所以能回放，新消费组可以从头读。RabbitMQ 是"队列"，消息消费即删（默认）。这就是"事件流"和"业务消息"的形态差异。

## 三、为什么需要这个技术（原理深入）

### 3.1 高吞吐的四个来源

**顺序写磁盘**：消息追加写日志文件（append-only），顺序写磁盘吞吐接近内存（约 600MB/s），这是 Kafka 吞吐神话的根基。

**零拷贝（sendfile）**：数据从磁盘直接到网卡，绕过用户态拷贝——`sendfile` 系统调用让 Kafka 的消费吞吐极高。

**批量 + 压缩**：生产者批量发送、批量拉取、批量压缩，一次网络包带 N 条消息，减少往返次数。

**分区并行**：多分区多消费者并行读写，吞吐随分区数扩展。

### 3.2 分区与有序性

- **分区内有序**：同一分区消息按序追加，消费者按序读；
- **全局无序**：不同分区之间没有顺序保证；
- **Key 决定分区**：`key % 分区数` → 同一 key 进同一分区 → 用户维度局部有序。本项目埋点 `key = userId`（未登录用 deviceId，都没有用 eventId）就是这个目的；
- **分区数决定并行度上限**：一个分区同一时刻只给组内一个消费者，消费者数 > 分区数时多余消费者闲置。

### 3.3 本项目行为埋点（真实代码）

```java
// KafkaBehaviorEventPublisher（ConditionalOnProperty 控制开关）
String key = event.getUserId() == null ? event.getDeviceId() : event.getUserId().toString();
kafkaTemplate.send(topic, key == null ? event.getEventId() : key, objectMapper.writeValueAsString(event))
        .addCallback(
                result -> log.debug("published, type={}", event.getEventType()),
                ex -> log.error("publish failed, type={}", event.getEventType(), ex));
```

- 事件含 `event_id`（UUID）、`event_time`、`ingest_time`（接入时间）、`properties` 扩展字段；
- `acks=all` + 3 次重试（Producer 配置）；
- 埋点默认关闭，`ConditionalOnProperty` 控制开关，未开启时注入 Noop Publisher 不真发 Kafka。

### 3.4 ISR、acks 与副本

- **ISR（In-Sync Replicas）**：与 Leader 保持同步的副本集合，只有 ISR 里的副本才能接任 Leader；
- **acks**：`0`（不等确认，可能丢）、`1`（Leader 确认）、`all`（ISR 全部确认，最稳）——本项目配置 `acks=all`；
- **min.insync.replicas**：至少几个 ISR 才允许写入；
- 本项目**单 Broker 副本 1**：能验证功能，不能抵御节点级丢失（已声明边界）。

### 3.5 消费语义与 Lag

- **Offset**：分区内消费位置；**Lag** = 最新 offset − 已消费 offset；
- **至少一次**：处理成功但提交 offset 前宕机 → 重投 → 重复；Flink 靠 Checkpoint 管理位点，下游仍需幂等；
- **Lag 上涨排查顺序**（本项目实时数仓篇已详述）：消费者是否存活 → 是否有反压 → 各分区是否均匀 → Checkpoint 是否失败 → 下游 Doris 是否变慢。少数分区高 Lag 先查 Key 倾斜；所有分区一起涨查整体消费能力。

### 3.6 幂等生产者与事务

- **幂等生产者**：Producer ID + 序列号，避免网络重试在同一分区产生重复；
- **事务**：支持跨分区的原子写（一组 Kafka 写入原子提交）；
- **边界**：它们不能自动把 MySQL 事务包含进来，跨 MySQL 与 Kafka 仍需 Outbox、CDC 或业务补偿。

## 四、不用这个技术怎么办（替代方案与当前边界）

- **不用 Kafka 用 RabbitMQ**：技术可行，但 RabbitMQ 逐条路由、逐条 ACK，高吞吐事件流下会成为瓶颈，且多消费组、回放能力要自己搭；
- **不用 Kafka 用数据库表**：行为事件逐条落 MySQL，写放大 + 延迟高，分析查询干扰 OLTP；
- **用 Kafka 做业务命令**（秒杀下单）：职责错位——异步下单需要 ACK、重试、死信、补偿，这些 Kafka 都要自己实现；本项目把 Kafka 留给事件流，秒杀仍用本地队列（见秒杀篇）。

**当前边界（本地学习项目，诚实口径）**：单 Broker、副本 1、3 分区、Flink 并行度 2，只验证功能与吞吐；`KafkaTemplate.send()` 获取元数据或等待缓冲空间时可能同步阻塞并抛运行时异常，而当前发布器只捕获 JSON 序列化异常，Kafka 故障可能拖慢或打断请求；回调失败只有日志，没有 outbox、本地缓冲或补发。

**生产升级路径**：多 Broker 与副本、`min.insync.replicas`、隔离发布异常（发布器捕获全部异常不拖请求）、outbox/本地持久缓冲补可靠投递、监控 Lag 与容量、按峰值压测确定分区数与并行度。

## 小结

1. Kafka 是事件日志不是消息队列：消息按保留期清理、可回放、多消费组独立消费。
2. 高吞吐四来源：顺序写磁盘、零拷贝、批量压缩、分区并行。
3. 分区内有序、全局无序；key 哈希决定分区，保证用户维度局部有序；分区数决定并行度上限。
4. ISR + acks=all 降低丢失风险；本项目单 Broker 副本 1，不能抵御节点级丢失。
5. 至少一次投递必然可能重复，Flink 靠 Checkpoint 管位点、下游靠幂等收敛。
6. 本项目埋点 key 按 userId/deviceId 选择、acks=all、默认关闭；发布异常隔离与 outbox 未落地，是已声明边界。
