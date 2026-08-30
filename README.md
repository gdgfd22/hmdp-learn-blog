# 黑马点评学习博客（hmdp-learn-blog）

> 一个 Java 后端学习项目的完整学习记录与思考整理。
> 项目从黑马点评课程项目出发，逐步改造出认证、缓存治理、高并发秒杀、异步解耦、链路追踪与实时数仓等能力。本仓库把这些学习记录整理成面向读者的技术博客，每篇都围绕四个问题展开：**为什么要这样做（业务背景）→ 用什么方法解决（方案对比）→ 为什么需要这个技术（原理）→ 不用这个技术怎么办（替代方案与边界）**。

> ⚠️ **诚实声明**：这是个人学习项目，全部功能在本地单机 / Docker Compose 环境验证，不属于生产系统；文中的压测数据均为固定环境实测结果，不代表生产容量。

> 🤖 **Codex 协作说明**：本仓库采用人机协作方式开发。项目需求、学习目标与验收方向由仓库维护者提出；功能扩展与重构的主要代码由 **OpenAI Codex** 根据需求编写，并由仓库维护者确认与使用。React 前端、实时运营分析看板、页面交互、演示数据回退、构建配置及相关展示文档主要由 Codex 实现。

## ✨ 校园生活平台、AI 推荐与实时分析看板

项目已从通用点评学习案例继续演进为“校园搭子”生活服务平台，围绕食堂平替、宿舍夜宵、社团聚餐、自习咖啡和校园周边探店等学生场景组织业务。React + Vite 前端保留 Spring Boot 业务接口，并为数据服务不可用的场景提供演示数据回退。

- **最新 AI 推荐分支**：[codex/java17-langgraph-upgrade](https://github.com/gdgfd22/hmdp-learn-blog/tree/codex/java17-langgraph-upgrade)
- **查看改动 / 合并代码**：[创建 Pull Request](https://github.com/gdgfd22/hmdp-learn-blog/compare/main...codex/java17-langgraph-upgrade)
- **业务范围**：校园生活发现、自然语言找店、匿名偏好画像、可解释商户排序、公开网页探店补充与推荐行为埋点
- **页面范围**：校园生活首页、手机号验证码登录、个人中心、AI 推荐工作台、小时级活跃趋势、商户热度排行、优惠券转化漏斗与数据质量监控
- **视觉体验**：统一校园杂志风设计语言，补充渐变层次、卡片深度、悬停反馈与轻量入场动效，并对 Edge/Chromium 与移动端响应式布局做了实际渲染检查
- **学习代码来源**：[guojianwang/redis](https://gitee.com/guojianwang/redis)，本仓库在其基础上进行了学习实践；后续主要扩展与重构代码由 OpenAI Codex 协作编写

### 校园生活发现首页

![校园搭子 React 首页](assets/previews/home-page.png)

### AI 校园推荐工作台

![AI 校园推荐工作台](assets/previews/ai-campus-recommendation.png)

### 登录与个人中心

登录页接回原有手机号验证码认证，个人中心继续提供发布笔记、关注动态、消息通知、商户优惠和 AI 找店等入口。页面与首页使用同一套颜色、卡片、动效和响应式规则。

![校园搭子个人中心](assets/previews/account-center.png)

### 校园实时运营分析看板

![校园实时运营分析看板](assets/previews/analytics-dashboard.png)

### 推荐链路

学生输入“社团聚餐、不吃辣、人均 60、学校 2 公里内”后，系统优先使用 DeepSeek 将自然语言解析成预算、距离、菜系、忌口和场景，再用规则护栏补齐明确条件。校内支路通过 Neo4j 处理窗口、菜品、食材和过敏原关系，并由 LangGraph4j 编排目录加载、图谱过滤、候选排序和解释；校外支路从 MySQL 商户库执行硬条件过滤与可解释排序。配置独立搜索通道后，还可补充公开探店网页来源；外部能力失败时自动降级，不影响本地推荐主链路。详细设计见[第 24 篇：校园 AI 推荐链路](articles/24-campus-ai-recommendation-chain.md)。

## 📚 文章目录

| 序号 | 文章 | 主题 |
|---|---|---|
| 01 | [项目总览：从黑马点评到个人改造的学习项目](articles/01-project-overview.md) | 全项目架构、技术栈、改造路线 |
| 02 | [登录认证：从 Session 到 JWT + Redis 双 Token](articles/02-login-auth-jwt-redis.md) | Session 共享问题、JWT、refreshToken、ThreadLocal |
| 03 | [请求链路追踪：TraceID + MDC + AOP 接口耗时埋点](articles/03-traceid-mdc-aop.md) | 日志串联、MDC 原理、AOP 切面 |
| 04 | [商户缓存治理：穿透、击穿、雪崩与二级缓存](articles/04-cache-penetration-breakdown.md) | Cache Aside、缓存空值、互斥锁、逻辑过期、Caffeine |
| 05 | [业务 ID 生成：为什么不用数据库自增](articles/05-business-id-generator.md) | 雪花思想、Redis 自增、全局唯一趋势递增 ID |
| 06 | [优惠券秒杀：从超卖问题到 Lua + Redisson + 异步削峰](articles/06-seckill-lua-redisson.md) | 超卖、一人一单、Lua 原子校验、分布式锁、异步队列 |
| 07 | [社交模块：Feed 流与 RabbitMQ 异步通知](articles/07-social-notification-rabbitmq.md) | 推模式 Feed、滚动分页、RabbitMQ 通知中心 |
| 08 | [实时数仓：Kafka + Flink + Doris 行为事件链路](articles/08-realtime-warehouse-pipeline.md) | 埋点、Flink CDC、ODS/DWD/DWS/ADS、指标口径、数据质量 |
| 09 | [实时数仓压测与故障恢复](articles/09-realtime-benchmark-recovery.md) | 30s vs 10s Checkpoint、故障演练、MySQL-Doris 对账 |
| 10 | [高频面试问答精选](articles/10-interview-qa-selected.md) | 认证/缓存/秒杀/消息/数仓/Java 八股精选问答 |
| 11 | [MySQL 一条查询的执行流程与 JOIN 复杂度](articles/11-mysql-query-execution.md) | 连接器→存储引擎、INLJ/BNL/Hash Join |
| 12 | [MySQL 索引原理：B+树、聚簇与二级、回表与覆盖、最左前缀与失效](articles/12-mysql-index.md) | 索引树结构、覆盖索引、8 种失效场景 |
| 13 | [MySQL 三大日志：redo/undo/binlog 与两阶段提交](articles/13-mysql-log.md) | WAL、崩溃恢复、主从复制 |
| 14 | [MySQL MVCC：版本链、ReadView 与隔离级别](articles/14-mysql-mvcc.md) | 快照读/当前读、读已提交 vs 可重复读 |
| 15 | [Redis 为什么快：内存、单线程、I/O 多路复用与高效数据结构](articles/15-redis-why-fast.md) | 四层快的原因、单线程代价 |
| 16 | [Redis Lua 脚本底层原理](articles/16-redis-lua-internals.md) | 内嵌解释器、原子性来源、无回滚、EVALSHA、效果复制 |
| 17 | [Redis 底层数据结构：SDS、跳表、渐进式 rehash 与紧凑编码](articles/17-redis-data-structures.md) | 类型与编码分离、ZSet 跳表、大 Key 风险 |
| 18 | [Redis 持久化与高可用：RDB/AOF/混合、主从/Sentinel/Cluster](articles/18-redis-persistence-ha.md) | WAL、fork+COW、异步复制丢尾、哨兵投票 |
| 19 | [缓存一致性：Cache Aside、先更新再删、延迟双删与多级缓存失效](articles/19-redis-cache-consistency.md) | 缓存更新策略、二级缓存失效链路 |
| 20 | [消息队列总览：为什么需要 MQ、三大 MQ 选型与吞吐量级认知](articles/20-mq-overview.md) | 异步解耦/削峰/分发、RabbitMQ vs Kafka vs RocketMQ |
| 21 | [RabbitMQ 原理：交换机模型、可靠性三段式、死信与延迟](articles/21-rabbitmq-internals.md) | 四种交换机、confirm/ACK、DLX/TTL、Outbox、项目社交通知 |
| 22 | [Kafka 原理：Topic/Partition/ISR/消费组、高吞吐与有序性](articles/22-kafka-internals.md) | 顺序写/零拷贝/批量、分区有序、acks/ISR、Lag 排查、项目埋点 |
| 23 | [如何设计一个消息队列：模型、存储、可靠性、顺序、高可用与幂等](articles/23-mq-system-design.md) | 七层设计框架、日志存储、exactly-once 分层实现 |
| 24 | [校园 AI 推荐链路：为什么不能让大模型直接推荐一家店](articles/24-campus-ai-recommendation-chain.md) | 混合解析、硬过滤、知识图谱、LangGraph4j、可解释排序与反馈闭环 |

## 🗺️ 推荐阅读顺序

- **想了解整体**：01 → 02 → 03 → 04 → 06 → 08
- **备战面试**：10 为主，配合 02/04/06/08 的追问细节
- **关注高并发**：04 → 06 → 07
- **关注实时数仓**：08 → 09
- **关注 AI 推荐与知识图谱**：24 → 01 → 08

## 🛠️ 项目技术栈

- **业务侧**：Java 17、Spring Boot 2.7.18、MySQL、Redis、Caffeine、Redisson、RabbitMQ、Spring Kafka、MyBatis-Plus、Hutool
- **AI 推荐侧**：DeepSeek、OpenAI（可选公开网页搜索）、Neo4j 5.26、LangGraph4j 1.8.20、确定性规则排序
- **分析侧**：Kafka 3.8.1、Flink 1.20.1、Flink CDC 3.4.0、Flink Doris Connector 25.1.0、Doris 2.1.9
- **部署环境**：Docker Compose（本地学习环境）

## ⚖️ 内容说明

- 所有文章由个人学习记录整理而来，来源笔记包括项目梳理、秒杀问题专项、面试精简回答与实时数仓文档。
- 文中代码片段为学习实现，可能经过精简以突出重点。
- 欢迎通过 Issues / PR 指正内容错误或补充更好的方案讨论。
