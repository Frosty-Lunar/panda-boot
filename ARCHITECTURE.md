# 模块与包边界约定

> 本文描述当前已实现的 Maven 模块与包结构，而非规划中的目录。
> 当前仅提供 system 系统后台，业务 HTTP 路由统一为 `/system/**`，登录上下文统一为 `StpSystem`。
> Maven 坐标与 Java 根包统一使用 `com.panda`；业务代码按领域聚合到 `com.panda.{system,log,file,job}`。
> 已取消 plugin 聚合层与所有 `*AutoConfiguration`/`@ConditionalOnProperty` 开关，
> 存储与调度实现并入所属业务模块，由 Spring 普通 `@Configuration` 装配。

## 技术基线与工程结构

- JDK **27**：根 POM 的 `java.version`、编译器 `release` 与 Maven toolchain 版本一致。
- Spring Boot **4.2.0**：由根 POM 的父工程统一管理。
- Maven 多模块构建；数据访问使用 **MyBatis-Flex 1.11.8**，不是 MyBatis-Plus。
- `panda-modules` 是唯一的业务/实现 `pom` 聚合模块，不是独立运行的服务。
- `panda-bootstrap` 是应用装配与可执行产物所在模块。

```text
panda-boot/                         根 POM：版本、依赖管理、编译/toolchain
├─ panda-common/                    公共类型与工具层（com.panda.common.*，框架依赖 optional 不传染）
├─ panda-infrastructure/            Spring/Web/缓存/安全/WebSocket 等通用技术基座
├─ panda-modules/                   业务域、实现与契约模块（平铺，无中间聚合层）
│  ├─ panda-log-api/                日志注解/事件/契约与登录历史 VO（纯类型）
│  ├─ panda-job/                    任务调度框架、任务管理、cron 与保留期工具
│  ├─ panda-log-core/               日志采集、登录审计、查询导出、MySQL 存储与日志清理
│  ├─ panda-system-core/            用户、权限、字典、通知、认证与监控
│  └─ panda-file/                   OSS 配置、上传、FileCenter 与 local/S3 存储实现
└─ panda-bootstrap/                 启动、应用级配置、迁移、测试、最终装配
```

模块目录名即其 Maven artifactId：`com.panda:panda-*` 坐标与目录一一对应。
调度实现（db-scheduler）已并入 `panda-job`，存储实现已并入 `panda-file`，
日志存储固定为 MySQL 并已并入 `panda-log-core`，均不再作为独立模块或可插拔开关。

## 已实现的内部依赖方向

下表仅列 POM 中直接声明的内部依赖；箭头语义是“本模块依赖目标模块”。

| 模块（artifactId） | 直接内部依赖 |
| --- | --- |
| `panda-common` | 无 |
| `panda-infrastructure` | `panda-common` |
| `panda-job` | `panda-infrastructure`、`panda-log-api` |
| `panda-log-api` | `panda-common` |
| `panda-log-core` | `panda-infrastructure`、`panda-job`、`panda-log-api` |
| `panda-system-core` | `panda-infrastructure`、`panda-job`、`panda-log-api` |
| `panda-file` | `panda-common`、`panda-infrastructure`、`panda-job`、`panda-log-api` |
| `panda-bootstrap` | `panda-infrastructure`、`panda-system-core`、`panda-file`、`panda-job`、`panda-log-core` |

关键边界：`panda-job` 承载可复用的任务调度框架与任务管理，**不依赖业务域 core 模块**；
`system-core` 不依赖 `panda-file` 存储实现；`log-core` 不依赖 `system-core` 实现类。
跨模块能力通过 `com.panda.api` 命名空间下的中立契约调用（例如 dashboard 通过
`LogAnalyticsApi` 读取日志统计）。`ModuleDependencyTest` 校验这组直接依赖。

## 各模块职责

### panda-common —— 公共类型与工具层

放：`com.panda.common.*` 包族——`exception`、`constant`、`entity`、`result`、`enums`、
`annotations`、`jackson`、`namespace`、`util`、`validation`、`query`、`mapper`（跨业务模块复用的
MapStruct 映射约定）。日志注解归 `panda-log-api`（`com.panda.api.log`），任务处理器契约与
cron/保留期工具归 `panda-job`（`com.panda.job.framework`）。
第三方框架依赖一律 `optional`，不向依赖方传递。

不放依赖基础设施内部组件的类型（`GlobalExceptionHandler`、`GlobalUserHolder`、审计字段监听器）、
HTTP 接口或业务 Mapper——这些归 `panda-infrastructure`。

### panda-infrastructure —— 通用技术基座

仅依赖 `panda-common`。承载 Spring/Web、校验、统一返回与异常处理、序列化、缓存抽象、
通用 WebSocket 基座（`AuthenticatedWebSocketHandler`）、`StpSystem` 单后台登录上下文、
`SystemSessionManager` 与会话存储适配器 `JdbcSystemSessionStore`、`ClientIpResolver`、
`TraceIdFilter` 等。
不放具体领域实体/Mapper、业务实现或管理端监控接口。

### panda-modules/panda-system-core —— 系统领域与后台接口

- 用户、角色、菜单、权限、字典、通知等系统领域实体、Mapper 与服务，统一在
  `com.panda.system.*`（`controller`、`domain`、`mapper`、`service`、`security`、`websocket`、`support`）。
- 后台入口在 `com.panda.system.controller`（`auth`、`dashboard`、`monitor` 子包），路由仍为 `/system/**`。
- 认证应用逻辑 `SystemAuthService` 在 `com.panda.system.service.auth`。
- 系统缓存业务实现 `SystemCacheService` 实现 `SystemCacheManagementApi`（契约在同模块）。
- 系统与缓存监控、WebSocket 推送通道在 `com.panda.system.websocket.push`。
- 账号版本身份校验适配器 `SystemSessionAccountValidatorImpl` 在 `com.panda.system.security.session`，
  实现 infrastructure 的 `SystemSessionAccountValidator` 契约。
- 通过 `com.panda.api.log` 契约与日志域协作：`LogActorProvider`、`LogPermissionRecorder`、
  `LoginLogRecorder`、`LoginLogQueryApi`、`LogAnalyticsApi`；dashboard 通过 `LogAnalyticsApi`
  读取审计统计，不依赖日志实现或 Mapper。
- 系统业务库表归 `system-core`；文件与任务库表分别随各自模块归属。

### panda-modules/panda-job —— 任务调度框架与任务管理

放：任务处理器契约与注册表（`SystemJobHandler`、`SystemJobHandlerDefinition`、
`SystemJobHandlerRegistry`）、`CronSupport`，以及任务管理业务（实体、Mapper、DTO/VO、
服务、执行编排 `SystemJobRunner`、启动同步 `SystemJobRegistrar`、后台接口
`SystemJobController`，均在 `com.panda.job.*`）。基于 db-scheduler 的实现
（`DbSystemJobScheduler`、`SchedulerConfig`、`SystemJobTaskNames`）也在本模块。

`DbSystemJobScheduler` 通过 `SchedulerClient` 以 `jobId` 为实例标识注册/重排/取消周期任务，
并以一次性任务实现「手动立即执行」。它直接依赖底层 `Scheduler`（通过 `ObjectProvider`
懒获取以打破构造期循环依赖），任务下次触发时间由 `CronSupport`（Hutool）计算。
调度引擎不可用时手动执行明确返回业务错误，周期注册/取消为空操作。
API/登录日志清理处理器归 `panda-log-core`，OSS 健康检查处理器归 `panda-file`。

### panda-modules/panda-file —— 文件与对象存储业务

放：OSS 配置、激活存储选择、健康检查、上传与 FileCenter 的控制器、实体、Mapper、
DTO/VO、服务与存储实现，统一在 `com.panda.file.*`。
`com.panda.file.storage` 是供应商中立契约与共用策略包，`com.panda.file.storage.local` 与
`.s3` 分别提供 `LocalFilesystemStorageProvider` 与 `S3CompatibleStorageProvider`；
厂商类型不泄漏到 SPI 签名。`StorageProviderRegistry` 按 `storageType()` 路由，
配置与实现由普通 `@Configuration` 装配，bootstrap 只依赖本模块一个坐标。

### panda-bootstrap —— 应用装配层

放：Spring Boot 入口、`SaTokenConfigure` 路由守卫、Redis、MyBatis-Flex、WebSocket、
Flyway 迁移与 `application*.yaml`。测试集中在 `panda-bootstrap/src/test`。

MyBatis-Flex 在应用级以 `@MapperScan(basePackages = "com.panda", annotationClass = Mapper.class)`
扫描各领域 Mapper；Mapper XML 与 Mapper 接口同包同名，位于 `src/main/resources/com/panda/**`。

### 日志边界：采集、业务查询与 MySQL 存储

参考 Panis 的职责分层，不引入租户，也不复制其 PostgreSQL 触发器/分区：

- `log-api`：不可变 `record` 事件、封闭的 `LogEvent` 类型集合、`LogAuditApi`、
  数据变更历史与登录/统计等跨模块契约，`@ApiLog`/`@OperationLog` 注解，以及登录历史
  VO `com.panda.api.log.LoginLogVO`；不暴露 MyBatis、Spring、Servlet 或实体。
- `log-core` 采集层（`com.panda.log.capture`）：结构化脱敏、操作/异常/API 采集
  （`ApiLogAspect`、`OperationLogAspect`、`ApiLogCompletionFilter`）、缓冲、虚拟消费者和降级；
  异常审计由 `ExceptionAuditListener` 订阅 `RequestExceptionEvent`（由 `panda-infrastructure`
  的 `GlobalExceptionHandler` 发布，基础设施不引用日志模块）完成。API 快照在请求线程
  完成脱敏后发布，不将 Method、Throwable、请求/响应或可变实体入队。
- `log-core` 登录审计（`com.panda.log.login`）：`LoginLogAsyncWriter` 保留有界执行器、
  REQUIRES_NEW、token SHA-256 指纹与登出/踢下线顺序；`LoginLogEventListener` 订阅
  `SystemSessionEstablishedEvent`/`SystemSessionTerminatedEvent`，`system-core` 只提供
  `LogActorProvider`、`LogPermissionRecorder`、`LoginLogRecorder` 契约适配。
- `log-core` 查询与维护（`com.panda.log.query` / `impl`）：旧 API/登录日志 CRUD、导出和权限，
  以及新增审计查询、清理契约实现；通过 `LoginLogEnrichment` 等契约适配登录在线状态/字典。
- `log-api` 中的中立契约（`com.panda.api.log`）：事件、查询、分页、统计与 `LogAnalyticsApi`；
  单次 `writeAll` 原子写入，默认 REQUIRED，存在业务事务时加入同一事务，失败必须传播。
- 日志存储（位于 `panda-log-core`）：原有 `system_api_log` / `system_login_log` 表的实体、Mapper 与
  新增 append-only `system_audit_log`。表名及审计序列化约定保持不变；后台 HTTP 路径统一迁入 `/system/**`。

`com.panda.log.store.mysql` 包通过普通 `@Configuration` 创建 `MysqlLogStorage`、
`MysqlAuditLogStore` 与配置属性，并显式声明日志 Mapper 扫描范围。
`MysqlLogStorage` 是唯一的日志存储实现，实现窄契约 `LogAnalyticsApi` 供 dashboard 调用；
采集、审计与查询组件直接注入该具体类，不存在“存储缺席/多实现选择”的降级分支。
日志 Mapper 与审计 Mapper 由应用级 `@MapperScan` 统一注册，XML 与接口同包。
Flyway 迁移仍由 bootstrap 统一管理。

#### 在线会话与审计隔离

系统后台以 `SystemSessionManager` 管理的**数据库会话表** `system_user_session` 为权威状态；
会话状态跨重启存活，不依赖 Redis，也不依赖进程内存；Sa-Token 登录态
本身不足以证明请求仍有效。HTTP 守卫先调用 `StpSystem.checkLogin()`，再用当前 access token
调用 `requireActive()`，校验会话状态、账号及认证版本。会话已撤销或校验依赖不可用时拒绝请求，
不得降级为仅相信 Token 仍能解析。

在线会话入口固定为 `/system/monitor/online-session`：`GET /page`、`GET /statistics`、
`POST /revoke`（JSON `{sessionId}`）与 `POST /revoke-all`（JSON `{userId}`）。请求和响应
不以登录端选择器、真实 access/refresh token 或 Token 指纹作为撤销凭据；单会话撤销使用
稳定 `sessionId`，账号级撤销使用后台账号 ID，并保留现有在线管理权限校验。

- SID 在刷新时不变；refresh 只保存 SHA-256 摘要。轮换采用先消费、再发布的 CAS，
  未发布候选不能认证；上一代 access 最多重叠 30 秒且不超过原到期时间，撤销立即覆盖重叠。
- access 默认 7200 秒，refresh 滑动期限 30 天，会话绝对期限 90 天；刷新不延长绝对期限。
  账号安全变更在数据库事务内推进 `auth_version`，校验使用独立只读事务，避免旧事务快照
  重新接受已经撤销的凭证。提交后广播或资源清理失败不能恢复认证资格。
- 在线统计是**精确计数**：`COUNT(*)` 与 `COUNT(DISTINCT user_id)` 直接作用于权威会话行，
  `approximate` 恒为 false，不再有采样估算。它仍不代表浏览器、TCP 或 WebSocket 连接数。
  姓名过滤先限定最多 500 个账号；单次筛选匹配最多 5000 行，超限明确要求缩小范围。
  分页最多每页 200 条、偏移 100000，不用返回行数伪造总数；IP 精确匹配。
- 主数据即索引：`state/expires_at`、`user_id`、`client_ip` 三个索引列分别承担原先
  `/online`、`/user:{id}`、`/ip:{hash}` 三套 ZSET 投影的职责。会话写入与查询路径同源，
  不存在「投影与权威状态分叉」这一故障类，因此不再需要脏账号队列、修复游标与有界修复任务。
- 并发互斥由行级 CAS 承担：`UPDATE ... WHERE revision = ? AND state = 'ACTIVE'`，影响行数为 0
  等价于原 Lua 脚本返回 0。设备维度由 `UNIQUE(user_id, device_id)` 表达；顶替旧会话时
  把旧行 `device_id` 置 NULL 让出唯一槽位（NULL 不参与唯一性比较），旧行保留供审计。
- 会话行只增不删，过期行由运维按 `expires_at` 归档或清理；查询与统计始终过滤
  `state = 'ACTIVE' AND expires_at > now`，因此历史行不影响在线口径。

登录审计记录缺失、异步写入延迟或清理均不改变会话有效性。终端元数据
来自实时会话，而非历史日志。撤销由会话权威完成，审计交由独立事件监听器处理；
不在在线会话服务中同步写日志。在线服务不得依赖日志契约、存储或日志 Mapper，
不能为迁移 URL 而放宽该边界。

#### 事件、事务与可靠性

- **API / 异常 / 操作**：不可变快照进入 `ArrayBlockingQueue`，单个虚拟线程按批写入；
  默认容量 10000、批量 500、空队列轮询 200ms、停机等待 5s。
  配置位于 `panda.log.buffer`，显式零值、负值与批次超过容量会被拒绝。
- **操作**：事务内调用 `LogAuditApi.operation` 时仅在提交后发布，回滚不产生成功操作日志；
  事务外成功执行后立即发布。`@OperationLog` 只捕获显式元数据/可选标量 ID，
  不反射业务 DTO；当前角色增删改接入该注解，未自动生成 before/after。
- **数据变更**：业务代码必须在真实事务中显式调用 `dataChanged`；存储同步加入该事务，
  审计写入失败使业务事务失败，不静默丢失严格审计。
  目前提供接入 API，不自动拦截所有 Mapper/SQL，也不覆盖直接改库、迁移或未接入的业务写入。
  同事务保证以当前 MyBatis-Flex 事务管理器与其管理的 Mapper 写入为前提；
  不应将普通 `JdbcTemplate` 写入误认为已自动加入 Flex 事务。集成测试使用真实 Mapper 验证原子性。
- **登录**：认证适配器保留既有有界执行器、REQUIRES_NEW、token SHA-256 指纹、登出/踢下线顺序
  和在线会话关联。日志存储写入失败或执行器拒绝时，
  不可变登录快照降级到 JSONL，登出/踢下线则降级为仅含指纹的操作元数据。
  事务异常在回滚后隔离，即使 CallerRuns 反压也不向认证请求传播。
  登录生命周期的数据库查询/关闭操作不能由 JSONL 代替或无序重试；不自动回放这些事件。
- 批量写失败先回滚，再逐条重试隔离坏记录；队列满、单条失败等写入
  `logs/log-fallback.jsonl`。独立 Logback logger 只输出 JSON，不附应用日志前缀。
  文件按天/100MB 滚动，保留 30 天、总量上限 2GB；不保证磁盘满或进程崩溃时仍可写入。
- 队列是进程内内存，不是持久消息队列：崩溃可能丢失待写事件，停机超时的在途数据库写入
  存在不确定性；不承诺 exactly-once。降级文件**不会自动回放**，也不直接进入查询中心。
- 结构化详情递归脱敏并限制深度/条数/UTF-8 字节数；未知类型不调用 `toString()`。
  异常审计只保留类型、堆栈位置与 SHA-256 指纹，不保存 Throwable.message/causes。
  脱敏针对结构化键，不能承诺识别任意自由文本中的秘密；调用方不得主动传入敏感原文。
- `ScopedValue` 传递词法作用域内的操作者快照，嵌套/异常自动恢复，不依赖可泄漏的 ThreadLocal。
  异步事件显式携带身份；使用稳定的 record、sealed、模式 switch、虚拟线程、
  Duration、HexFormat 等 JDK API，不开启预览特性，不宣称它们都首次出现于 JDK 27。

审计入口 `/system/monitor/audit-log/page`、`/detail/{id}` 分别要求
`monitor:auditLog:page`、`monitor:auditLog:detail`（system 登录上下文）。未新增前端页面或自动授权菜单；
权限需按部署的角色策略显式配置。`LogHistoryApi` 是 Java 调用契约，调用方必须校验具体业务记录权限。
新审计表目前默认保留，尚未接入定时清理/分区；旧 API/登录清理策略仍保留。

参考：[Panis 日志设计](https://panis-docs.izpan.com/docs/design/logging/)、
[日志存储设计参考](https://panis-docs.izpan.com/docs/plugins/log-storage/)。

### panda-bootstrap —— 应用装配层

放：Spring Boot 入口、`SaTokenConfigure` 路由守卫、Redis、MyBatis-Flex、
WebSocket 等应用级配置；`application*.yaml`、日志配置、Flyway 迁移与最终依赖组合。
当前测试集中在 `panda-bootstrap/src/test`，包括服务/控制器、架构边界与集成测试。
通用可复用配置仍可在 `panda-infrastructure`，不能将所有配置都视为启动层专属。

日志目录固定为工作目录下的 `logs/`，不提供目录与环境变量覆盖配置。约定所有启动方式
的工作目录统一为后端工程根目录：IDE 运行配置把 working directory 设为 `panda-boot`
根目录；Surefire 在启动模块 POM 中把测试工作目录对齐到根目录
（`${project.parent.basedir}`），因此日志固定落到 `panda-boot/logs`。
日志级别仍可通过 `panda.log.biz-level`、`panda.log.sql-level` 及其环境变量覆盖。

## SQL 与持久化约定

- 所有承载新增、修改或删除的业务持久化实体必须继承
  `com.panda.common.entity.BaseEntity`，不得自行重复声明 `id`、`creator`、
  `createTime`、`updater`、`updateTime` 及其注解。
- 创建人、创建时间、更新人、更新时间由 `MybatisInsertListener` /
  `MybatisUpdateListener` 统一填充。业务 Service 与 Mapper 不得逐个手工赋值，
  也不得另建 `updatedAt` 等平行更新时间列。
- 对应业务表必须包含 `id BIGINT`、`creator BIGINT`、`create_time DATETIME`、
  `updater BIGINT`、`update_time DATETIME` 五列。`id` 使用 `BaseEntity` 的雪花 ID
  生成策略，`create_time`、`update_time` 为 `NOT NULL` 并提供数据库默认值兜底。
- 业务实体表使用单一 `id` 主键，用户、通知等业务组合关系通过独立的 `UNIQUE KEY`
  表达。关系明细表同样继承 `BaseEntity`，不得为沿用复合主键而排除关系实体。
- 新增业务表时必须同时提交实体继承和标准列迁移。只有无业务 CRUD 的框架内建表、
  临时表或不可变外部结构可以按各自框架要求建表，并须在该表所属模块说明原因。
- SQL 语句不得写在 `@Select`、`@Insert`、`@Update`、`@Delete` 或对应
  `@SelectProvider`、`@InsertProvider`、`@UpdateProvider`、`@DeleteProvider` 注解中。
- 基础 CRUD、批量操作、单表过滤及乐观锁更新使用 MyBatis-Flex 的 `BaseMapper`、
  `QueryWrapper`、`UpdateChain` 等代码 API，不为这些操作单独编写 XML。
  XML 保留给跨表聚合、多表删除、MySQL 批量 upsert 等复杂或数据库专属 SQL，
  使用绑定参数，不拼接不可信输入。用户界面偏好与页面视图模板通过雪花 `id`
  更新，用户和页面等业务组合关系由唯一键约束。
- `@Mapper`、`@Table`、`@Id`、`@Param` 等非 SQL 注解可保留；该规则限制项目源码中的
  SQL 声明方式，不要求改写 MyBatis-Flex 第三方依赖的内部实现。
- 转换声明方式必须保持既有 SQL 行为、绑定参数、结果映射及分页语义，不改变 HTTP/API 契约，
  不借机替换 MyBatis-Flex、Maven 或 Flyway。
- XML 放在所属模块的 `src/main/resources`，与 Mapper 全限定类名保持同路径、同名，
  由应用级 MapperScan 与 MyBatis 按 namespace 自动加载。
- 项目代码不得依赖上述 SQL/Provider 注解及其重复注解容器、`@SelectKey`；
  `MapperXmlContractTest` 校验存量 SQL 迁移后的 XML 自动加载、动态 SQL 和参数绑定。

### Flyway 迁移版本约定

- 迁移文件位于 `panda-bootstrap/src/main/resources/db/migration`，命名
  `V{yyyymmdd}_{序号}__描述.sql`；版本解析时单下划线等同于点分隔，
  `V20261117_002` 即版本 `20261117.002`。
- 新增迁移必须取**数据库中已应用最大版本之后**的编号（以迁移目录与
  `flyway_schema_history` 中已应用的最大版本为准）。禁止把新迁移插入到已应用版本之前：
  out-of-order 迁移会被 Flyway validate 拒绝（`Detected resolved migration not applied
  to database`），导致应用启动失败。例如数据库已应用 `V20261117_001` 时，
  新迁移应编号为 `V20261117_002` 或更晚。
- 不以 `spring.flyway.out-of-order=true`、`-ignoreMigrationPatterns` 等方式放宽校验
  来变相支持插队编号。
- 已应用过的迁移文件不可修改（checksum 校验会失败），修正性变更一律新增迁移；
  尚未应用的迁移若发现编号插队，直接重命名文件到最大已应用版本之后（如本次
  通知告警迁移由 `V20261114_001` 重命名为 `V20261117_002`）。

## system 单后台规则与红线

- 仅提供 system 后台：业务 HTTP 路由统一为 `/system/**`，控制器归入
  `com.panda.{system,log,file,job}.controller` 领域包，不提供 `/admin/**`、`/user/**` 兼容入口。
- 控制器按领域归入 `com.panda.{system,log,file,job}.controller`，system 下再分 `auth`、`dashboard`、`monitor` 子包；子包层级不代表 URL 可以
  出现 `/system/system` 之类重复段。原 `/admin/system/<resource>` 映射为 `/system/<resource>`。
- 所有后台权限注解使用 `StpSystem.LOGIN_TYPE`。权限来自启用角色关联的、启用的按钮菜单权限码；
  未知认证域、无角色/菜单或查询异常不得获得默认个人资料权限。迁移包名不改变业务权限码。
- HTTP 守卫仅公开 system 登录/刷新、两个指定 WebSocket 握手入口与既有文档资源白名单；
  登出不在白名单中。未知业务路由直接拒绝，现有 CORS origin/header/method 约束保持不变。
- springdoc 仅保留系统后台分组，扫描 `com.panda.**.controller` 与 `/system/**`。
- 控制器是调用入口，不得直接依赖 Mapper；core 的非 controller 包不得反向 import
  `controller.**`。保留领域所有权与模块依赖方向，不因 URL 前缀新增 Maven 模块。
- `SystemControllerRouteTest` 检查控制器归属与 `/system/**` 路由；控制器不得依赖 Mapper、
  SQL 注解禁用及在线会话/日志隔离等规则依靠代码 review 与集成测试约束，
  不宣称全部已由自动化测试覆盖。

### 共享服务的纪律

可复用领域服务应由控制器/应用服务取得当前账号 ID 后**以参数传入**，不要把隐式的
“当前登录”读取散落在共享领域逻辑中。个人通知收件箱显式接收后台 `userId`，不再接受
`loginType` 或目标登录端选择器；通知受众与角色分配均使用系统后台角色和账号。
`GlobalUserHolder` 仅从 `StpSystem` 读取 `dal.vo.system.auth.LoginUserVO`，无请求上下文时
安全返回空值，不再提供双端识别或独立用户端回退。

### 通知推送的部署限制

通知 WebSocket 的连接与在线用户保存在**单实例进程内存**中；当前没有跨实例
广播/fanout，不能声称通知推送已支持水平扩容。共享数据库中的会话权威不会
自动使另一实例的 WebSocket 收到推送。横向部署前必须补齐跨实例投递机制
（Redis 广播或等效方案）并验证多实例行为，否则跨实例实时推送会丢失。

注意区分两件事：**认证权威已随会话落库而天然多实例可用**（任一实例读同一张
`system_user_session` 即可校验），但**实时推送**仍是单实例。因此横向扩容的
阻塞点已从「登录态」转移到「通知投递」与「本地缓存 L1 失效广播」两处。

## 新代码归位判定

1. 无运行时框架依赖的通用值类型/异常？→ `panda-common`。
   该模块的 POM **不得**引入 mybatis-flex、Spring MVC 等运行时框架；分页值类型
   `PageResult` 与高级查询条件 `AdvancedQuery/Group/Condition` 属纯值类型，留在本模块。
2. 通用 Web、缓存、安全或框架适配？→ `panda-infrastructure`。
   依赖 mybatis-flex 的 `BaseEntity`（雪花 ID 主键与审计字段）、`AdvancedQueryBuilder`
   （值类型 → `QueryWrapper`）以及 `AdvancedQueryConverter`（Spring `Converter`）
   属框架适配，归本模块 `com.panda.framework.*`。
3. 跨模块系统能力？→ 在 `core` 模块的 `com.panda.api` 包定义中立契约并在同模块实现；
   出现第二个消费模块时再拆分独立的 `-api` 模块（当前 `SystemCacheManagementApi` 在
   `system-core` 内）。
4. 用户/权限/字典/通知等系统领域与后台接口？→ `system-core`，控制器按 system 下的业务子包归位。
5. 任务调度契约/注册表/cron 与任务管理、任务日志、后台接口？→ 均归 `panda-job`。
6. 文件配置、上传、FileCenter 与存储实现？→ `panda-file`；系统与缓存监控？→ `system-core`。
7. 存储契约/共用策略/具体 I/O（local/S3）？→ 统一归 `panda-file` 模块，按包区分接口与实现。
8. 启动装配、环境配置、迁移或当前测试？→ `panda-bootstrap`。

判定原则：**接口统一归 system 后台并保留业务子包，领域按所有权归 core，跨模块只依赖契约，
调度框架与任务管理合并在 panda-job，业务处理器统一落 service.job，通用类型与框架适配分开，
存储实现由启动层组合。**

## 根包迁移与部署兼容性

Java 根包统一为 `com.panda`，源码目录、测试、扫描配置、日志分类与 Sa-Token
JSON 类型白名单同步迁移。本次明确迁移后台路由为 `/system/**`，不保留旧 HTTP 入口；
数据库表名、既有部署配置前缀及历史 SQL 备份不因控制器/DTO 包名变化而重写。
系统会话状态由会话存储适配器拥有（当前实现落 `system_user_session` 表），
不以保留旧端的登录态作为兼容目标。

Sa-Token 会话中存储的 `LoginUserVO` 使用 JSON 多态类型信息，已有 Sa-Token 会话
可能包含旧的全限定类名。此次迁移不提供旧类型别名；部署前需要安排旧会话定向失效
并通知用户重新登录，不可假定旧登录态可直接跨包名版本复用。

## 当前状态与验证

后端按领域分为 `system-core`（用户、权限、字典、通知、认证与监控）、`log-core`（日志采集、
查询与 MySQL 存储）、`panda-job`（调度框架、任务管理与 db-scheduler 实现）与 `panda-file`
（文件业务与 local/S3 存储实现）。跨模块只依赖 `com.panda.api` 下的中立契约；
存储与调度实现已并入所属模块，不再有 plugin 聚合层、SPI 可插拔机制或条件装配开关。

全量回归：`mvn -pl panda-bootstrap -am test`。

## 构建与验证

在 `panda-boot` 根目录执行，使用可用的 JDK 27 toolchain 与 Maven：

```bash
# 构建应用及其 reactor 依赖（默认运行测试）
mvn -pl panda-bootstrap -am clean package

# 运行当前集中在启动模块的测试
mvn -pl panda-bootstrap -am test

# 仅验证模块依赖边界；上游模块没有对应测试时不失败
mvn -pl panda-bootstrap -am -Dtest=ModuleDependencyTest,SystemControllerRouteTest,MapperXmlContractTest -Dsurefire.failIfNoSpecifiedTests=false test

# 运行打包后的应用；数据库/Redis 等环境需事先配置
java -jar panda-bootstrap/target/panda-bootstrap-0.0.1-SNAPSHOT.jar
```

`-pl panda-bootstrap -am` 确保同时构建当前源码中的依赖模块；不要依赖本地仓库里
旧的 SNAPSHOT 产物代替 reactor 构建。测试或启动若使用外部数据库/Redis，
应使用相应测试/本地环境配置，不把文档命令视为无外部依赖的运行保证。
