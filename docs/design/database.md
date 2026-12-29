# 数据库设计

[概要设计](overview.md) · [核心 ER 图源](diagrams/core.dot) · [协作与来源 ER 图源](diagrams/access.dot)

## 1. 个人计划与工作区

![任务、资料和个人安排的实体关系](diagrams/core.png)

表头下逐行列出主要属性。`PK` 表示主键，`FK` 表示外键，`PK/FK` 表示该列同时是主键的一部分和外键。多列标有 `PK` 时共同组成复合主键。字段名后的 `?` 表示可空。

图中连线按起点、终点顺序标注基数。例如 `workspace → task` 的 `0..1 : 0..*` 表示任务可独立存在，一个工作区可容纳多条任务。图底部列出 Room 对应关系，图中 FK 按服务端定义。绿色实体的数据仅本人可以读取。连线只展示主要关系，其他外键的目标见下表。

下表描述 PostgreSQL 逻辑结构。除单列或复合主键另有标注外，主键统一为 `id UUID`。箭头指向外键目标，问号表示可空。时间点为带时区时间戳，纯日期为 DATE，分钟数为整数，实体版本为从 1 递增的整数。

| 表 | 主要字段与外键 | 数据约束 |
| --- | --- | --- |
| app_user | email、password_hash、display_name、timezone、status | 邮箱规范化后唯一，保存口令摘要 |
| workspace | owner_user_id → app_user、kind、name、linked_course_id? → workspace、visibility、status、version | 仅项目可关联课程，归档后内容只读。关联不继承权限 |
| task | workspace_id? → workspace、created_by → app_user、assignee_user_id? → app_user、title、status、priority、deadline_date?、deadline_at?、estimated_minutes?、version | 标题去空白后必填。截止精度二选一或均空。状态为 TODO、IN_PROGRESS、COMPLETED |
| fixed_event | workspace_id? → workspace、owner_user_id → app_user、title、starts_at、ends_at、version | 结束晚于开始，独立事件归本人 |
| work_session | task_id? → task、owner_user_id → app_user、starts_at、ends_at、note?、cancelled_at?、detached_at?、version | 创建时必须关联可排任务。解除关联后 task_id 为空并记录脱离时间 |
| task_user_state | 主键 (task_id → task, user_id → app_user)、remaining_minutes?、version | 每人每任务至多一行。未填写与剩余 0 分钟含义不同 |
| focus_session | user_id → app_user、task_id? → task、work_session_id? → work_session、target_minutes、status、segments、result | 仅本人可关联本人时段，按有效片段结算，不改任务状态 |
| resource | workspace_id → workspace、name、kind、url?、text_content?、current_attachment_id? → resource_attachment、version | 按种类校验链接、正文或附件，当前版本须属于本资料 |
| resource_task_link | 主键 (task_id → task, resource_id → resource)、created_at | 两端工作区相同。删除引用不删除实体 |
| resource_attachment | resource_id → resource、version_no、restored_from_version_no?、created_by → app_user、file_name、size_bytes、sha256、data?、completed_at? | (resource_id, version_no) 唯一。旧版恢复产生新版本，未完成上传不能成为当前版本 |

## 2. 协作、同步与来源

![项目权限、设备会话与外部候选的实体关系](diagrams/access.png)

紫色表记录同步操作与范围版本，橙色表记录外部来源及候选。`sync_scope` 以范围键独立寻址，与操作回执没有直接外键。虚线表示邀请被接受后才建立的成员资格关联。

| 表 | 主要字段与外键 | 数据约束 |
| --- | --- | --- |
| refresh_session | user_id → app_user、device_id?、family_id、token_hash、expires_at、revoked_at? | 按设备撤销，刷新时轮换令牌 |
| workspace_member | workspace_id → workspace、user_id → app_user、role、status、joined_at、left_at? | 同一账号在同一项目最多一条有效资格。退出后保留历史 |
| project_invitation | workspace_id → workspace、inviter_user_id → app_user、token_hash、expires_at、membership_id? → workspace_member、accepted_at?、revoked_at? | 锁定邀请后检查有效期与消费状态，一次接受至多建立一条资格 |
| ownership_transfer | workspace_id → workspace、from_user_id / to_user_id → app_user、status、version | 接任者须为有效成员。接受前所有者不变 |
| operation_log | 主键 (user_id → app_user, id)、device_id?、entity_id、operation_type、base_version?、payload_hash、status、result? | id 对应 operationId。相同用户和操作号只能对应一种请求内容 |
| sync_scope | 主键 scope_key、revision、updated_at | 个人或工作区范围变化时递增。不能据此推断某一实体可写 |
| source_connection | user_id → app_user、source_type、external_account_id、scope、status、last_success_at? | (user_id, source_type, external_account_id) 唯一 |
| source_credential | 主键 source_connection_id → source_connection、ciphertext、nonce、key_version | 每个连接至多一份加密凭据，密钥单独管理 |
| intake_candidate | user_id → app_user、source_connection_id? → source_connection、external_record_id?、source_version、status、target_task_id? → task、target_event_id? → fixed_event、version | 同一候选至多指向一种正式对象。无稳定标识时由用户核对，禁止仅凭标题合并 |

## 3. Windows 本地库

<a name="local-storage"></a>

### 本地数据模型与事务

Windows 客户端拟使用 Room 管理 SQLite，每个空间独占一个数据库文件。M1 支持游客空间，M2 启用账号空间及同步事务。首次建库按下表直接创建完整结构，随首个实现提交导出的结构文件，作为后续升级的比对基准。离线创建的对象在上传、重启和升级后沿用原 ID。下表列出拟建的 13 张业务表及其对应的 9 个 DAO，最后一列给出一次提交的边界。同一操作跨行时使用同一个 Room 事务。成员资格、来源凭据和附件授权由服务端维护。

| Room 实体 | 表与主键（按列顺序） | DAO | 写入与约束 |
| --- | --- | --- | --- |
| WorkspaceEntity | `workspaces(id)` | WorkspaceDao | 一起保存所有者、类型、名称、可见性、详情和归档状态。项目的 `linked_course_id` 自引用工作区，校验目标类型为课程 |
| TaskEntity | `tasks(id)` | TaskDao | 标题、描述、负责人、优先级、截止项、总估时、状态及 `stages_json` 整体保存。按当前空间校验可空的 `workspace_id` |
| FixedEventEntity | `fixed_events(id)` | FixedEventDao | 校验可选工作区，保存起止时间、系列与原日期。保留本机 `local_notes` |
| WorkSessionEntity | `work_sessions(id)` | WorkSessionDao | `task_id` 可空，外键限制物理删除。写入时核验本人、起止时间与阶段。脱离时清空任务和阶段，记录时间和原因 |
| ResourceEntity | `resources(id)` | ResourceDao | 工作区外键，按种类保存名称及链接、正文或文件内容与摘要 |
| ResourceTaskLink | `resource_task_link(task_id, resource_id)` | ResourceDao | 两列分别引用任务和资料。校验同工作区后写入，解除引用只删关联行 |
| ResourceEventLink | `resource_event_link(event_id, file_id)` | ResourceDao | 事件外键必填。工作区资料用 `resource_id` 外键，独立事件保留文件标识与私有名称 |
| FocusSessionEntity | `focus_sessions(id)` | FocusSessionDao | 校验本人及关联时段，结算时一并更新会话和片段 |
| FocusSegmentEntity | `focus_segments(id)` | FocusSegmentDao | `session_id` 引用专注会话，保留客户端片段号、模式与起止时间 |
| PersonalEstimateEntity | `personal_estimates(owner_id, task_id)` | SyncDao | 按本人和任务保存 `minutes`、`revision`、`state`、`version` 与远端值。空值与零分钟分开处理，不覆盖任务总估时 |
| SyncOutboxEntity | `sync_outbox(operation_id)` | SyncDao | 账号可同步变更与操作号、范围、实体、基准版本、本地修订、载荷、依赖和状态共同提交。重试复用操作号 |
| SyncScopeStateEntity | `sync_scope_state(scope_key)` | SyncDao | 同一页数据全部落库后，在事务内更新该范围的 `revision` 与 `updated_at` |
| RoutineWindowEntity | `weekly_routine_windows(owner_id, weekday, start_minute)` | WeeklyRoutineDao | 按本人和星期校验时段，批量替换时一并写入结束分钟 |

任务的 `stages_json` 为空表示无阶段。有阶段时按顺序保存数组，每项含 `id`、`name`、`estimatedMinutes`、`status` 和有序的 `steps`。步骤保存 `id`、`text`、`done`。重排不重建标识。时段的 `stage_id` 必须在该时段关联的任务内解析。任务和事件的工作区归属、个人估时的任务引用及阶段引用由仓储核验，SQLite 外键检查无法覆盖这些关系。

### 分空间打开与恢复

以 Windows 的 `%LOCALAPPDATA%/KaiXu` 为数据根目录。未设置该环境变量时使用用户主目录下的 `.local/share/KaiXu`。切换前停止旧空间的写入和同步，取消订阅并关闭连接。只对选定文件执行以下流程。

| 空间 | 打开 | 升级 | 回退 |
| --- | --- | --- | --- |
| 游客 | 打开 `local/kaixu.db`，首次使用按初始设计建库 | 后续升级前备份游客库，校验独立事项、工作区关系及本人记录。全程不启动补传 | 从游客目录恢复，旧版以游客身份重开，账号文件保持原样 |
| 账号 | 核实账号 UUID 后打开 `accounts/<UUID>/kaixu.db`，新账号单独建库 | 暂停该账号队列，另核对操作号、依赖、状态及范围进度。重开通过后才恢复同步 | 校验备份所属 UUID，恢复到同一目录。旧版离线核对后再允许重试，禁止切到其他库代替恢复 |

1. **启动检查。** 打开空间前先检查升级标记。存在标记时进入第 5 步。首次使用且目录内没有旧库或待恢复文件时直接建库，校验结构后启用。已有库读取 `user_version`，与客户端声明一致时直接校验。仅当版本较低且有完整迁移路径时进入第 2 步。版本未知、路径不完整或库版本较高时停止打开，禁止清库重建。
2. **备份。** 独占当前空间，停止所有写入，使用 SQLite 在线备份生成包含已提交 WAL 内容的一致快照。关闭连接，校验快照可读、版本与完整性。备份失败保留原库并终止。持久化空间、原版本、快照位置和升级阶段，再从快照生成工作副本。
3. **迁移副本。** 后续变更表结构时，对照上一次发布的结构文件确定迁移路径。在工作副本上执行已注册的 Room 迁移。涉及字段拆分、数据转换或引用重建时，显式定义旧值映射和缺失值处理规则。迁移失败时进入第 5 步。
4. **验证与启用。** Room 结构验证通过，库版本与客户端声明一致，`integrity_check` 返回 ok，`foreign_key_check` 无行，再按下表比对业务数据。完成 WAL 检查点并关闭连接，隔离旧库的 WAL、SHM 文件，同目录原子替换主文件。重开复核后清除标记，再放开写入。
5. **中断恢复入口。** 首次打开空间时发现未完成标记，或任一验证失败，保持写入与同步暂停。原库未替换且校验通过时沿用原库，已替换或状态不明时隔离故障文件及其旁文件，从已验证快照恢复整库。用匹配原版本的客户端核对样例，成功后解除标记。若快照不可读，保留现场和错误信息，提示选择同空间有效备份。

<a name="room-samples"></a>

### 新建与升级验收样例

样例 A 验证首次建库。样例 B 用临时构造的旧结构演练升级，待首次发布后再用实际发布库做回归。W1、P1 等为固定 ID 的简写。两组均在游客与账号 A 各运行一次，用账号 B 的独立记录验证隔离。账号队列断言适用于 M2。

| 样例 | 准备与动作 | 重开后的断言 |
| --- | --- | --- |
| A · 空目录新建 | 新建课程 W1、关联项目 P1、项目任务 T1（总估时 60）、阶段 S1、已完成步骤 K1、指向 S1 的时段 H1、资料 R1 和本人估时 0。关联 T1 与 R1，写入 H1 本机备注，再创建独立任务 T2 | 建库结构与设计一致。P1 仍指向 W1，项目与全局列表返回同一 T1，T2 无归属。H1 能定位 T1/S1，K1 完成状态与顺序不变。资料引用仅一条，两个估时分别为 60 和 0，本机备注可读 |
| B · 模拟升级 | 构造缺少 `work_sessions.local_notes` 的测试库，迁移时新增该可空文本列。准备同组记录，H1 只写原备注，另备事件 E1 的本机备注及文件 F1 指向 R1。账号 A 保留待发操作 O1 和范围进度。分别正常升级、在副本迁移时中断、在替换后重开前中断 | 成功时复核样例 A 的 ID 和关系，H1 原备注不变且新列为 NULL，E1/F1 仍指向 R1，事件备注保留。两处中断均从启动检查恢复到测试库的原始结构和数据。O1 的载荷、依赖、状态与范围进度不变，账号 B 的记录不变 |

### 游客导入与发件箱

导入清单属于后续扩展，以下两表不纳入首次建库范围。发件箱沿用上表的 `sync_outbox`。

| 扩展表 | 保存内容与同步方式 |
| --- | --- |
| guest_import | 目标账号库内以 import_id 标识一次确认，保存清单总数、下一批起点和状态 |
| guest_import_item | 主键 (import_id, seq)，保存来源类型、游客记录标识、确认时的内容快照、目标标识、操作号及确认状态。同一清单内来源类型与游客记录标识组合唯一 |

下图展示扩展后的 Windows 账号库导入关系。实线表示任务与清单条目的主外键关系，虚线表示按操作号匹配的逻辑关联。

```mermaid
erDiagram
    guest_import ||--|{ guest_import_item : "包含"
    guest_import_item |o..o| sync_outbox : "按操作号匹配"
    guest_import {
        text import_id PK
        int total
        int next_seq
        text status
    }
    guest_import_item {
        text import_id PK, FK
        int seq PK
        text source_type
        text source_id
        text snapshot
        text target_id
        text operation_id UK
        text status
    }
    sync_outbox {
        text operation_id PK
        text scope_key
        text payload
        text status
    }
```

尚未处理的条目没有发件箱操作。写入时分配唯一操作号，确认后可移除对应的发件箱记录，条目仍保留确认状态。普通同步操作无需关联导入条目。

导入时按清单顺序分批处理。每批的业务记录、标识映射、发件箱操作和下一批起点在同一 SQLite 事务中提交。收到回执后按操作号更新对应条目，按已确认条目数统计进度，重复回执不重复计数。完成后清除临时快照，保留标识映射。

## 4. 事务与查询设计

- **完成任务（BR03）。** 校验写权限和任务版本，同一事务更新任务、截短本人执行中时段并按选择处理未来时段。历史及其他人时段不变。恢复只将任务改为待办。
- **撤权与删除（BR08、12、15）。** 失效资格和范围版本一起提交。成员退出或被移除时，只解除该成员在该项目中的时段关联。删除共享任务时，解除所有成员与该任务及其阶段的关联。受影响的时段保留起止时间和本人备注，清除共享标题、来源及资料摘录。归档仍允许本人处理已有时段，禁止给归档任务新增时段。
- **接受来源变更（BR04、05）。** 按用户、来源类型、外部账号、作用域及稳定记录号核对来源关联，相同来源版本和确认内容复用原结果。同一群消息按稳定事项标识分别去重，不能只用消息号。缺少可靠标识时提示疑似重复，由用户核对后决定是否创建。写入事务内校验 `intake_candidate.version`。新建时确认尚无目标，更新时再核对目标类型、关联标识及对应 `task` 或 `fixed_event` 的版本。任一不符则不写入，保留输入供重新比较。通过后一起提交用户选定字段、来源关联与已核对版本，保留私人安排、负责人和引用。
- **保存时段（BR02、13）。** 在写入事务内重查本人固定事件、其他有效时段与任务截止项。按对象类型、标识和版本核对重叠确认，另核对超期确认对应的截止项。发现未经确认的例外则不写入。保留超期时段不更新任务截止项。
- **本人估时（FR-S08、NFR-R03）。** 按 `(task_id, user_id)` 唯一键首次插入版本 1，禁止冲突时覆盖。修改和清空仅更新本人版本匹配的行，版本加一。清空将 `remaining_minutes` 置为 NULL，保留行和新版本。首次插入冲突或条件更新未命中均报告冲突。估时与操作回执同事务提交，不改共享任务或他人估时。
- **查询路径。** 工作时段按 (owner_user_id, starts_at)、任务按 (workspace_id, status)、资料按 (workspace_id, name) 建索引。日周视图筛选“开始早于窗口结束且结束晚于窗口开始”，覆盖跨午夜的记录。先按权限缩小范围，再拼装概览。

### 附件发布与清理

- **附件发布（NFR-R04）。** 先分配版本并接收正文，核对大小与摘要后再切换当前指针。失败仍指向原版，恢复历史版本同样经过发布流程。已发布的当前版与历史版均不按天数清理。
- **中断上传清理。** 上传服务在临时目录按上传标识暂存接收内容，连续 24 小时无写入后才进入清理范围。清理与发布互斥，清理前再次核对上传已停止且对应版本的 `completed_at` 为空，才可回收过期暂存内容及未完成记录。发布成功后由上传服务释放临时文件。

## 5. 第三范式检查

账号资料只由账号 ID 决定，成员资格只存关联及角色，避免在每个项目重复邮箱。任务与资料的多对多关系拆成关联表，引用时间依赖整个组合键。个人估时由任务和用户共同决定，任务名、用户姓名均不随估时重复保存。附件文件名、摘要属于具体版本，当前版本指针不复制文件内容。

需单独检查的字段有专注片段集合与操作回执快照。它们按整个会话或命令读写，不能用上述关系表的检查替代对嵌套数据的审查。如果需要按单个片段跨会话统计，应拆为以会话 ID 和片段序号为键的明细表。当前版本指针与所有者角色通过事务保持一致，评审时检查失败回滚。
