# 校园 AI 推荐设计说明

## 1. 项目背景

学生找店常同时受预算、距离、课程时间、人数、口味和社交场景影响。传统按分类或热度排序无法表达“下课后四个人、人均 60、不吃辣、两公里以内”这样的复合需求；公开探店内容又分散在不同平台，信息新鲜度和真实性需要用户自行核实。

校园搭子把问题拆成三层：食堂窗口目录负责校内菜品，本地商户库负责校外候选与排序，公开网页检索负责补充近期探店线索。AI 不直接虚构商户，也不替代业务规则。

## 2. 推荐链路

```mermaid
flowchart LR
    A[学生自然语言需求] --> B[AI 结构化解析]
    B --> C[规则解析降级]
    C --> D[合并 Redis 匿名偏好]
    D --> L[食堂窗口与菜品目录]
    D --> E[MySQL 校外候选商户]
    L --> M[菜品预算/忌口过滤]
    E --> F[预算与距离硬过滤]
    F --> G[评分/销量/场景加权排序]
    B --> H[公开网页搜索]
    M --> I[推荐结果与可解释理由]
    G --> I
    H --> I
    I --> J[曝光行为事件]
    J --> K[校园运营分析]
```

## 3. 边界与可信度

- DeepSeek 用于需求 JSON 解析；未配置或调用失败时继续尝试 OpenAI，最后自动降级为规则解析，不影响本地推荐主链路。
- 普通 DeepSeek Chat Completions 接入不承担公开网页搜索；网页探店补充仍由独立搜索通道完成。
- 联网搜索只访问公开网页，不绕过登录、验证码、反爬限制或付费墙。
- 网页摘要必须配合可点击来源展示；价格、营业时间和优惠信息提示用户二次核实。
- 排序由确定性规则完成，预算过高、距离过远和明确忌口优先过滤，便于解释与测试。
- 偏好按用户或匿名设备标识存入 Redis，默认 30 天，可继续补充用户清除与隐私设置。
- 当前食堂窗口目录使用明确标记的模拟数据，`campusDataMode` 为 `SIMULATED`；不得将其当成真实学校菜单。
- 用户投稿保存为 `PENDING_REVIEW`，审核通过前不会进入推荐结果。演示版投稿暂存内存，服务重启后清空。

## 4. 接口示例

```http
POST /ai/campus/recommendations
Content-Type: application/json
X-Device-Id: campus-web-demo

{
  "campusName": "示例大学",
  "city": "杭州",
  "query": "下课后四个人聚餐，不吃辣，人均60，学校附近2公里内",
  "limit": 6,
  "includeCampus": true,
  "includeWeb": true
}
```

响应还包含 `campusWorkflowMode`、`campusGraphStats` 和 `campusReasoningTrace`。其中 `campusRecommendations` 给出食堂、窗口、推荐菜品、价格、可信度与匹配理由；推理轨迹记录数据加载、图谱安全过滤、排序和解释四个确定性节点。

查询模拟食堂目录：

```http
GET /ai/campus/canteens?campusName=示例大学
```

提交学生采集的窗口信息：

```http
POST /ai/campus/contributions
Content-Type: application/json
X-Device-Id: campus-web-demo

{
  "campusName": "示例大学",
  "canteenName": "第一食堂",
  "floor": "一楼",
  "stallName": "暖心套餐窗口",
  "businessHours": "10:30-19:30",
  "dishes": [
    { "name": "番茄炒蛋套餐", "price": 12, "tags": ["清淡"] }
  ],
  "note": "价格来自当天窗口价目表"
}
```

投稿接口返回审核单号和 `PENDING_REVIEW` 状态。

## 5. 下一阶段

- 扩展活动、二手交易、跑腿、自习空间等校园服务类型；
- 增加推荐点击、收藏、到店与负反馈事件，构建离线评估指标；
- 将模拟目录与内存投稿替换为 MySQL 持久化和管理员审核流；
- 接入菜单照片上传、OCR 和 AI 结构化抽取；
- 用真实校园 POI 与用户授权位置替换演示数据；
- 加入主动采集白名单、商户纠错和来源失效巡检。

## 6. 校园菜品模拟数据集

开发环境使用 `src/main/resources/demo/` 下的外部化模拟数据，不再把菜单写死在 Java 代码中：

- `campus-food-catalog.json`：6 个窗口、24 道菜，包含别名、价格、食材、过敏原、热量、蛋白质、供应状态、更新时间和来源可信度；
- `campus-food-dedup-candidates.json`：4 组实体去重样本，覆盖同义名称、OCR 价格冲突、跨食堂误合并和校内外同名实体；
- `campus-food-evaluation-cases.json`：8 个带预期包含/排除菜品的离线评估场景；
- `campus-recommendation-events-demo.json`：20 条匿名曝光、点击、选择、收藏、负反馈和信息纠错事件。

所有记录都标记为模拟数据，只用于推荐开发、知识图谱建模和测试。菜品 ID 可作为后续 Neo4j `Dish` 节点与 MySQL 菜品记录之间的稳定业务键。

## 7. Neo4j 与工作流

本地开发使用 Neo4j 5.26 LTS 容器。首次推荐会幂等同步以下图结构：

```text
(Campus)-[:HAS_CANTEEN]->(Canteen)-[:HAS_STALL]->(Stall)
(Stall)-[:SERVES]->(Dish)-[:CONTAINS]->(Ingredient)
(Dish)-[:HAS_ALLERGEN]->(Allergen)
(Stall|Dish)-[:HAS_TAG]->(Tag)
```

启动命令：

```bash
docker compose -f docker-compose.neo4j.yml up -d
```

Neo4j Browser 地址为 `http://127.0.0.1:7474`，开发账号为 `neo4j`，密码为 `campus-food-demo`。生产环境必须通过环境变量替换密码。应用会优先执行 Bolt 图查询；连接失败时自动回退到内存图，并在 `campusWorkflowMode` 中返回 `IN_MEMORY_GRAPH_FALLBACK`。

当前工程使用 Java 17、Spring Boot 2.7.18 和 LangGraph4j 1.8.20。`CampusRecommendationWorkflow` 会在 Spring 初始化时编译以下状态图：

```text
START → load_catalog → graph_safety_filter → rank_candidates → explain_results → END
```

每个节点读取 `CampusRecommendationState` 并返回局部状态更新；最终响应中的 `campusReasoningTrace` 来自实际节点执行结果，`campusWorkflowMode` 返回 `NEO4J_BOLT+LANGGRAPH4J_1_8_20`。图谱不可用时仍由相同 LangGraph4j 工作流执行，只将图查询节点切换为内存容灾模式。
