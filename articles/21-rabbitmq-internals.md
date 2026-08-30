# RabbitMQ 原理：交换机模型、可靠性三段式、死信与延迟，及项目社交通知实现

> 摘要：RabbitMQ 是业务消息队列的代表，核心模型是"生产者 → 交换机 → 队列 → 消费者"，交换机按路由规则把消息投递到队列。本文讲清四种交换机类型、消息可靠性的三段式保障（生产确认 / Broker 持久化 / 消费 ACK）、死信队列与延迟队列的实现，最后落到本项目社交通知链路的真实代码（durable 拓扑 + afterCommit + AUTO ACK）与已声明的可靠性缺口。

## 一、为什么要这样做（业务背景与痛点）

本项目点赞、评论、关注产生通知。如果同步处理通知逻辑，主链路变长、耦合升高：一个点赞接口既要改点赞状态，又要写通知表、处理已读未读，每加一种通知类型都要改业务方法。用 RabbitMQ 把通知异步化：业务方法只发一条消息，消费者统一落库通知表。

但"异步化"带来新的问题：消息发出去可能丢失（网络、Broker 重启、消费者宕机）、可能重复（至少一次投递）、可能一直失败（毒消息）。所以用 RabbitMQ 的核心不是"会发消息"，而是**把可靠性想清楚**——这就是本文的主题。

## 二、用什么方法解决（方案对比）

RabbitMQ 的核心模型：**生产者不直接发消息到队列，而是发到交换机（Exchange），由交换机按路由规则投递到队列**。

```
生产者 → Exchange（交换机）--binding/routing key--> Queue（队列）→ 消费者
```

四种交换机类型：

| 类型 | 路由规则 | 典型场景 |
|---|---|---|
| Direct | routing key 精确匹配 | 单 key 单队列（本项目社交通知） |
| Topic | 通配符匹配（`*` 一个词、`#` 多个词） | 按业务域订阅 |
| Fanout | 忽略 key，广播给所有绑定队列 | 全局广播 |
| Headers | 按消息头匹配 | 少用 |

## 三、为什么需要这个技术（原理深入）

### 3.1 本项目社交通知链路（真实代码）

交换机与队列配置（RabbitMqConfig）：DirectExchange（durable）+ durable queue + binding 绑定 routing key：

```java
@Bean
public DirectExchange socialNotificationExchange() {
    return new DirectExchange("social.notification.exchange", true, false); // durable
}

@Bean
public Queue socialNotificationQueue() {
    return QueueBuilder.durable("social.notification.queue").build(); // durable
}
```

生产者：事务提交后发送（afterCommit）：

```java
public void publishAfterCommit(SocialNotificationMessage message) {
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send(message); // 事务提交后才发，回滚不误发
            }
        });
        return;
    }
    send(message);
}
```

消费者：统一落库通知表：

```java
@RabbitListener(queues = "social.notification.queue")
public void handleSocialNotification(SocialNotificationMessage message) {
    // 构造 Notification 并 save
}
```

### 3.2 消息可靠性：三段式保障（面试必考）

```
生产端 ──▶ Broker ──▶ 消费端
①生产确认  ②持久化   ③消费确认
```

**第 1 段：生产端可靠（Publisher Confirm + Return）**

- **Confirm**：消息到达交换机后 Broker 回执 ack/nack，生产者确认"消息发出去了"；
- **Mandatory + Return**：消息到了交换机但没有队列可路由（routing key 不匹配）时，Return 回调把消息退回生产者；
- Spring AMQP 配置：`publisher-confirm-type: correlated` + `publisher-returns: true` + `Mandatory`。

**第 2 段：Broker 持久化**

- durable exchange + durable queue：交换机/队列重启后还在（本项目已配置）；
- persistent 消息：消息标记持久化写入磁盘（Spring AMQP 默认 persistent）；
- 三层都 durable，Broker 重启不丢。

**第 3 段：消费端确认（ACK）**

- 自动 ACK（AUTO）：消费者拿到消息就确认，不管处理成功没有——处理中宕机会**丢消息**；
- 手动 ACK（MANUAL）：处理成功后才 `basicAck`；失败 `basicNack`（重回队列或进死信）。

### 3.3 为什么"至少一次投递"会重复

手动 ACK 也有窗口：消费者处理成功、ACK 发出前宕机 → Broker 重投 → 消费者再处理一次 = **重复**。所以 MQ 的投递语义天然是**至少一次**，业务层必须**幂等**（唯一索引/幂等表/状态机）把重复收敛为一次。

### 3.4 死信队列、延迟队列、重试

- **死信队列（DLX/DLQ）**：消息重试 N 次仍失败 → 进死信队列隔离 + 告警，不阻塞主队列；
- **延迟队列**：RabbitMQ 无原生延迟，用"TTL + 死信交换机"实现——消息设 TTL，过期后进入死信交换机 → 路由到真正处理的队列；
- **重试分类**：可恢复异常（网络抖动）延迟重试；不可恢复异常（参数错误/毒消息）直接进死信。

### 3.5 事务消息与 Outbox

RabbitMQ 的"事务"能力（`txSelect`）性能差且不解决"数据库事务 + 发消息"的一致性问题。经典方案是 **Outbox**：在同一个数据库事务里写业务数据和 outbox 事件表，独立投递器（或 CDC）读取未发送事件投递 MQ、确认后更新发送状态。即使投递器宕机，事件记录仍可重试——形成最终一致闭环。

## 四、不用这个技术怎么办（替代方案与当前边界）

- **不用 MQ**：同步写通知表，主链路变长、耦合升高；
- **用线程池异步**：缓解响应时间，但无持久化，进程重启消息丢失；
- **用 Kafka 替代**：技术上可以，但 Kafka 是事件日志模型，业务通知需要的路由、ACK、重试、死信都要自己搭，职责错位；
- **用 RocketMQ**：事务消息、延迟队列更内建，但引入成本高，本项目规模用不上。

**当前边界（本地学习项目，诚实口径）**：社交通知链路目前是 durable exchange/queue + persistent 消息 + `afterCommit` 发送 + 消费者 AUTO ACK。**没有** publisher confirm/return、消费幂等判断、重试队列、死信队列、outbox；点赞和关注方法并非都在事务中，有些通知在数据库操作后直接发送；重复消息可能插入重复通知（通知表只有普通索引）。这些缺口面试时必须主动说明。

**生产升级路径**：投递侧加 Outbox（业务提交 + 事件记录同事务）+ confirm/return；消费侧改手动 ACK，通知表加"接收人 + 类型 + 业务 ID"唯一约束或幂等表；可恢复异常进延迟重试队列（TTL + DLX），超过阈值进死信队列并告警。

## 小结

1. RabbitMQ 模型：生产者 → 交换机（Direct/Topic/Fanout/Headers）→ 队列 → 消费者。
2. 可靠性三段式：生产 confirm/return、Broker durable + persistent、消费手动 ACK。
3. 至少一次投递必然可能重复，业务幂等（唯一索引/幂等表）是配套必答题。
4. 死信队列隔离失败消息；延迟队列用 TTL + DLX 模拟。
5. 数据库事务 + 发消息的一致性问题用 Outbox 解决：同事务写事件表，独立投递器发送。
6. 本项目社交通知链路有 durable 拓扑 + afterCommit，但 confirm/幂等/死信/outbox 均未落地——是已声明的边界。
