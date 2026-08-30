# Redis 底层数据结构：SDS、跳表、渐进式 rehash 与紧凑编码

> 摘要：Redis 的 5 种对外类型（String/Hash/List/Set/ZSet）背后是 8 种底层编码，同一个类型在数据量小时用紧凑编码省内存，数据量大时自动升级为高效结构。本文讲清四个核心设计：SDS（O(1) 长度、二进制安全）、跳表（ZSet 的 O(logN) 范围查询）、渐进式 rehash（大表扩容不阻塞）、intset/quicklist/listpack（紧凑存储），并逐一对应本项目里 Feed 的 ZSet、关注关系的 Set、Token 的 Hash 等真实用法。

## 一、为什么要这样做（业务背景与痛点）

直接暴露"底层数据结构"给使用者会带来两个问题：一是内存浪费——小数据用大结构（比如 10 个整数的集合用哈希表，指针开销巨大）；二是使用者要关心优化细节。Redis 的做法是**类型与编码分离**：对外统一 5 种类型 API，内部根据数据规模自动选择编码。

本项目是这套机制的典型使用者：Feed 时间线用 ZSet（score=时间戳，按时间排序分页）、关注关系用 Set（去重 + SINTER 求交）、Token 用户摘要用 Hash（字段级读写）、商户缓存用 String（JSON 整串存储）。理解底层编码，才能回答"为什么选 ZSet 不选 List""为什么 SINTER 大集合有风险"这类问题。

## 二、用什么方法解决（方案对比）

对外类型 → 底层编码的对应关系：

| 对外类型 | 小数据编码 | 大数据编码 | 切换触发 |
|---|---|---|---|
| String | int / embstr / raw | — | 按值类型和长度 |
| Hash | listpack | hashtable | 字段数/长度超阈值 |
| List | listpack | quicklist | — |
| Set | intset | hashtable | 非整数或数量超 512 |
| ZSet | listpack | skiplist + hashtable | 数量超阈值 |

**为什么小数据用紧凑编码**：listpack/intset 是连续内存、无指针，比 hashtable 省 50% 以上内存；代价是插入可能触发内存搬移（但数据小，搬移成本可忽略）。**为什么大数据升级**：listpack 是 O(N) 查找，数据大了要用 O(1) 的 hashtable 或 O(logN) 的跳表。

## 三、为什么需要这个技术（原理深入）

### 3.1 SDS（Simple Dynamic String）：String 的底层

C 字符串有三个致命问题，SDS 全部解决：

| 问题 | C 字符串 | SDS |
|---|---|---|
| 取长度 | O(N) 遍历 | **O(1)**（len 字段） |
| 拼接/追加 | 手动管理内存易溢出 | 自动扩容（预分配） |
| 二进制安全 | `\0` 截断 | 靠 len 判断结束，可存任意二进制 |

```c
struct sdshdr {
    int len;    // 已用长度
    int alloc;  // 分配容量
    char buf[]; // 字节数组
};
```

**预分配 + 惰性释放**：追加时容量够就直接用；不够按规则多分配冗余，避免频繁 realloc。项目里商户 JSON 缓存、验证码都是 SDS 存储；`increment("icr:order:日期")` 走 int 编码直接用 long 存。

### 3.2 跳表（skiplist）：ZSet 的 O(logN) 范围查询

ZSet 需要同时支持：按 member 精确查（哈希表 O(1)）和按 score 范围查（跳表 O(logN)）。**为什么用跳表不用平衡树**：实现简单（无旋转调整）、范围遍历天然有序（底层是有序链表）、性能与平衡树同量级。

跳表的本质是"有序链表 + 多级索引"：

```
level 2: ──▶1───────────▶9──────────▶
level 1: ──▶1────▶5────▶9──────────▶
level 0: ──▶1─▶2─▶3─▶4─▶5─▶6─▶7─▶8─▶9─▶10─▶11─▶
```

查找从高层开始，每层跳过一半节点，复杂度 O(logN)；层数由随机函数决定（概率 1/2 升一层），期望层数 logN。

**ZSet = 跳表（score 排序 + 范围查询）+ 哈希表（member→score 的 O(1) 映射）**。项目里 Feed 写入 `add(key, blogId, currentTimeMillis())`、查询 `range(key, 0, 4)` 就是跳表定位起点后顺序遍历——这就是 Feed 读取快的原因。

### 3.3 渐进式 rehash：大表扩容不阻塞

dict 有两张哈希表 ht[0] 和 ht[1]，扩容/缩容时**分多次**把数据从旧表搬到新表：

```c
struct dict {
    dictht ht[2];   // ht[0] 在用，ht[1] 扩容用的新表
    int rehashidx;  // -1 表示不在 rehash
};
```

```
1. 触发扩容 → 分配 ht[1]
2. rehashidx = 0 开始
3. 每次增删改查时顺带搬一个桶，rehashidx++
4. 搬完释放 ht[0]，rehashidx = -1
```

好处：rehash 的 CPU 开销**分摊到每次操作**，不会出现一次性大停顿——这是"Redis 快且稳定"的又一个细节。

**大 Key 风险**：即使渐进式 rehash，`HGETALL`、`SMEMBERS`、`SINTER` 这类一次取全部的命令仍会阻塞 Redis。项目 Feed 的 `SINTER`（共同关注求交）就标注了这个风险——大集合求交要限制规模或改离线预计算，不能放在请求链路里无界返回。

### 3.4 intset / quicklist / listpack：紧凑存储家族

- **intset（整数集合）**：小 Set 用有序整数连续数组，无指针、二分查找（O(logN)）；元素全为整数且数量 < 512 时启用，否则升级 hashtable。项目里"谁点赞了博客"的 Set 在数据量小时就是 intset；
- **listpack**：替代旧 ziplist 的紧凑顺序存储，元素紧挨、无指针，小 Hash/小 ZSet/小 List 用它省内存；
- **quicklist**：List 的底层 = 双向链表 + 每节点一个 listpack 的组合，两端 O(1) 插入 + 节点内紧凑存储。

## 四、不用这个技术怎么办（替代方案与当前边界）

- **不用跳表**：用平衡树（红黑树）实现 ZSet——功能等价但实现复杂；用 List 替代 ZSet——无法按 score 范围分页（List 只能按下标）；
- **不用渐进式 rehash**：一次性扩容大哈希表，Redis 会卡顿数秒，违背"低延迟"承诺；
- **不用紧凑编码**：所有小数据都用 hashtable，内存开销放大，Redis 容量更快耗尽。

**当前边界（本地学习项目）**：项目实际用到 String/Hash/Set/ZSet 四类；List 用得少（秒杀队列用 JVM 内存不占 Redis）；编码切换阈值使用默认配置未调优；`SINTER` 大集合风险已识别但未做生产级治理（限规模/离线预计算）。

**工程建议**：优先用 ZSet 而非 List 做时间线（支持范围分页）；小数据集合 Redis 自动用 intset/listpack，无需手工干预；监控大 Key（`redis-cli --bigkeys`）、慢查询，避免全量命令。

## 小结

1. 类型与编码分离：5 种对外类型、8 种底层编码，小数据紧凑、大数据高效。
2. SDS 解决 C 字符串三大问题：O(1) 长度、自动扩容、二进制安全。
3. 跳表 = 有序链表 + 多级索引，ZSet 用它做 O(logN) 范围查询，配哈希表做 O(1) 精确查。
4. 渐进式 rehash 把扩容开销分摊到每次操作，避免一次性大停顿。
5. intset/listpack/quicklist 是紧凑存储家族，小数据省内存。
6. 大 Key 全量命令（SINTER/HGETALL/SMEMBERS）仍会阻塞 Redis，必须限制规模。
