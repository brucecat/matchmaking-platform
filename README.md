# 网易游戏智能匹配与对局编排平台（Demo 还原）

> 基于网易游戏核心系统「智能匹配与对局编排平台」的项目经历还原，**去掉公司中台技术栈**（Dubbo、Nacos、Etcd、Flink、网易轻舟、Kubernetes），核心用 **Java 21 + Spring Boot 3 + Maven 多模块** 重建，实现完整的前后端 Demo。

## 项目定位

面向多人竞技、派对及 MMO 玩法的统一匹配与对局编排能力：玩家入池 → 候选召回 → 多目标队伍组合 → 战斗服分配 → 确认补位 → 决策回放。

## 核心能力（还原 8 项技术攻坚）

| # | 能力 | 实现 | 说明 |
|---|---|---|---|
| 1 | 匹配规则 DSL | `mm-rule` | 硬/软约束 + 权重 + 版本灰度 |
| 2 | 多目标候选组合 | `mm-match/MinCostFlow` | 最小费用流，费用=MMR差+组队补偿+角色缺口+RTT |
| 3 | 动态约束放宽 | `mm-match/ConstraintRelaxer` | 段位→区域→跨区分阶段曲线 |
| 4 | 分布式匹配池 | `mm-pool/ConsistentHashSharder` | 一致性哈希分片 + 本地跳表候选池 |
| 5 | 固定队原子预占 | `mm-match/TeamReservationManager` | reservation_id + 租约 + CAS |
| 6 | 战斗服智能编排 | `mm-server/BattleServerScheduler` | Best-Fit Decreasing 装箱 |
| 7 | 匹配决策回放 | `mm-replay/MatchReplayRecorder` | 候选集+规则版本+评分明细 |
| 8 | 风险玩家隔离 | `mm-risk/RiskIsolationService` | 风险标签作为不可跨越约束 |

## 模块结构

```
matchmaking-platform/
├── mm-common      # 领域模型、枚举（Player/Team/MatchRequest/BattleServer...）
├── mm-rule        # 规则 DSL 解析编译、过滤器、评分函数
├── mm-pool        # 匹配池、一致性哈希分片、候选召回
├── mm-match       # 最小费用流组队、约束放宽、固定队预占
├── mm-server      # 战斗服装箱调度
├── mm-replay      # 决策回放
├── mm-risk        # 风险隔离
├── mm-bootstrap   # Spring Boot 启动 + REST API + 定时任务
└── mm-ui          # Vue3 + Element Plus 管理台
```

## 快速启动

### 后端（端口 8081）

```bash
mvn -pl mm-bootstrap -am package -DskipTests
java -jar mm-bootstrap/target/mm-bootstrap-1.0.0.jar
```

> 默认连接远程中间件（MySQL/Redis/Kafka），连接失败时可通过排除自动配置降级为纯内存运行：
> ```bash
> java -jar mm-bootstrap/target/mm-bootstrap-1.0.0.jar \
>   --spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration,org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration
> ```

### 前端（端口 5173）

```bash
cd mm-ui
npm install
npm run dev
```

### 运行测试

```bash
mvn test
```

## REST API

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/v1/match/request` | 发起匹配 |
| POST | `/api/v1/match/cancel?requestId=` | 取消匹配 |
| GET | `/api/v1/match/pool` | 匹配池分片状态 |
| POST | `/api/v1/match/tick` | 触发一轮调度 |
| GET | `/api/v1/match/tickets` | 对局票列表 |
| GET | `/api/v1/match/tickets/{id}/decision` | 决策明细 |
| GET | `/api/v1/servers` | 战斗服列表 |
| POST | `/api/v1/rules` | 上传规则 DSL |
| POST | `/api/v1/risk/mark` | 标记风险玩家 |
| GET | `/api/v1/replay/events` | 回放事件 |

## 技术栈

- Java 21、Spring Boot 3.3.6、Maven 多模块
- Lombok、JUnit 5、SpringDoc OpenAPI
- 可选中间件：MySQL、Redis、Kafka（可降级为内存实现）
- 前端：Vue3、Element Plus、Vite、Axios

## License

Apache-2.0
