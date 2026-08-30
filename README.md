# 校园搭子：AI 校园生活服务平台

这是一个从“黑马点评”学习代码继续演进的校园生活服务平台。项目围绕学生真实场景组织业务：食堂平替、宿舍夜宵、社团聚餐、自习咖啡、周末探店与校园周边服务，并通过行为数据和 AI 生成更符合预算、距离、口味与场景的个性化推荐。

## Codex 协作开发说明

本仓库的功能扩展与重构采用人机协作方式完成：项目需求、学习目标和验收方向由仓库维护者提出，新增功能的主要代码由 **OpenAI Codex** 根据需求编写，并由仓库维护者确认与使用。

其中，React 前端重构、校园 AI 推荐、公开网页探店检索、实时运营分析看板、页面交互、演示数据回退、构建配置及相关展示文档主要由 Codex 实现。

## 学习代码来源

本项目的基础学习代码来源于 [guojianwang/redis](https://gitee.com/guojianwang/redis)，并在学习过程中进行了功能扩展、实验验证与文档整理。

原项目及相关内容的权利归原作者所有。如需使用，请同时遵循原项目的许可与说明。

## 核心业务闭环

1. 学生用自然语言描述需求，例如“社团聚餐、不吃辣、人均 60、学校 2 公里内”；
2. 系统提取预算、距离、菜系、忌口和使用场景，并与 Redis 中的匿名偏好画像合并；
3. 校内食堂窗口按菜品价格、忌口和场景排序，校外商户按评分、销量、距离和偏好匹配度排序；
4. 学生可以补充食堂窗口与菜品，投稿审核通过前不会参与推荐；
5. 配置 OpenAI 后，可检索公开可访问的探店网页，将摘要和可点击来源作为补充信息；
6. 推荐曝光进入现有行为事件链路，后续可用于推荐效果与校园运营分析。

详见 [AI 推荐设计说明](docs/campus-ai-recommendation.md)。

## 后端运行环境

- Java 17 或更高版本；
- Spring Boot 2.7.18；
- LangGraph4j 1.8.20；
- MySQL、Redis；Neo4j 由 `docker-compose.neo4j.yml` 提供，无法连接时推荐服务自动使用内存图。

```bash
docker compose -f docker-compose.neo4j.yml up -d
mvn spring-boot:run
```

## React 前端

新前端位于 `frontend/`，使用 React 与 Vite 构建，包含：

- 校园生活发现首页：AI 找店、校园服务分类、同学探店情报与运营看板入口；
- AI 推荐工作台：自然语言需求、偏好标签、可解释商户排序和公开网页来源；
- 校园运营分析页：核心指标、小时趋势、商户热度、优惠券漏斗和数据质量监控；
- 校园账号页：手机号验证码登录/自动注册、Access Token + Refresh Token 自动续期、新版个人中心；
- 原有社区能力入口：个人资料、发布笔记、关注 Feed、消息通知、商户详情与优惠券；
- 接口不可用时自动使用演示数据，方便独立预览界面。

```bash
cd frontend
npm install
npm run build
```

构建结果会输出到 `doc/nginx-1.18.0/html/hmdp/`，可由项目内现有 Nginx 直接托管。

开发环境页面：主页 `http://127.0.0.1:5173/`，登录页 `http://127.0.0.1:5173/login.html`，个人中心 `http://127.0.0.1:5173/account.html`。当前后端认证只实现手机验证码校验，因此新版页面未展示无效的密码登录入口。

## AI 配置

AI 能力是可选增强，未配置时仍可使用规则解析和商户排序。DeepSeek 用于理解用户需求；OpenAI 是公开网页搜索的可选通道：

```bash
DEEPSEEK_API_KEY=your_deepseek_api_key
DEEPSEEK_MODEL=deepseek-v4-flash

# 只有需要公开网页探店补充时才配置
OPENAI_API_KEY=your_api_key
OPENAI_MODEL=gpt-5.6-luna
CAMPUS_NAME=你的学校
CAMPUS_CITY=所在城市
```

推荐接口：`POST /ai/campus/recommendations`。食堂目录接口：`GET /ai/campus/canteens`。窗口投稿接口：`POST /ai/campus/contributions`。当前食堂数据明确标记为模拟数据，投稿暂存在内存待审核；解析优先级为 DeepSeek → OpenAI → 本地规则。服务只检索公开可访问网页，不绕过登录、验证码或站点访问限制；营业时间与价格仍应以现场最新信息为准。

## 页面效果

![校园搭子首页](docs/screenshots/home-page.png)

![AI 校园推荐工作台](docs/screenshots/ai-campus-recommendation.png)

![校园实时运营分析看板](docs/screenshots/analytics-dashboard.png)
