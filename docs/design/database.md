# 数据库设计

[概要设计](overview.md) · [核心 ER 图源](diagrams/core.dot) · [协作与来源 ER 图源](diagrams/access.dot)

## 1. 个人计划与工作区

![任务、资料和个人安排的实体关系](diagrams/core.png)

表头下逐行列出主要属性。`PK` 表示主键，`FK` 表示外键，`PK/FK` 表示该列同时是主键的一部分和外键。多列标有 `PK` 时共同组成复合主键。字段名后的 `?` 表示可空。

图中连线按起点、终点顺序标注基数。例如 `workspace → task` 的 `0..1 : 0..*` 表示任务可独立存在，一个工作区可容纳多条任务。图下方的 Windows 区块单独列出 Room 表和本地外键，其余实体按服务端模型定义。个人时段、本人估时和专注会话仅本人可读。连线只展示主要关系，其他外键的目标见下表。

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

Windows 客户端拟使用 Room 管理 SQLite，每个空间独占一个数据库文件。M1 支持游客空间，M2 启用账号空间及同步事务。首次建库按下表直接创建完整结构，随首个实现提交导出的结构文件，作为后续升级的比对基准。离线创建的对象在上传、重启和升级后沿用原 ID。下表列出拟建的 14 张业务表及其对应的 10 个 DAO，最后一列给出一次提交的边界。同一操作跨行时使用同一个 Room 事务。成员资格、来源凭据和附件授权由服务端维护。

| Room 实体 | 表与主键（按列顺序） | DAO | 写入与约束 |
| --- | --- | --- | --- |
| WorkspaceEntity | `workspaces(id)` | WorkspaceDao | 一起保存所有者、类型、名称、可见性、详情和归档状态。项目的 `linked_course_id` 自引用工作区，校验目标类型为课程 |
| TaskEntity | `tasks(id)` | TaskDao | 标题、描述、负责人、优先级、截止项、总估时、状态及 `stages_json` 整体保存。按当前空间校验可空的 `workspace_id` |
| FixedEventEntity | `fixed_events(id)` | FixedEventDao | 校验可选工作区，按系列与原日期唯一定位课次。保存重复规则、例外标记与提醒偏移，保留本机 `local_notes` |
| WorkSessionEntity | `work_sessions(id)` | WorkSessionDao | `task_id` 可空，外键限制物理删除。写入时核验本人、起止时间与冲突确认。脱离时清空任务、阶段及全部关联行，记录时间和原因 |
| WorkSessionMilestoneEntity | `work_session_milestones(session_id, target_kind, target_id)` | WorkSessionMilestoneDao | `session_id`、`task_id` 分别引用时段和任务。按 `sort_order` 保存目标顺序，随时段一起提交 |
| ResourceEntity | `resources(id)` | ResourceDao | 工作区外键。按种类保存链接、正文或文件元数据，`file_bytes` 记录字节数，`file_sha256` 记录摘要 |
| ResourceTaskLink | `resource_task_link(task_id, resource_id)` | ResourceDao | 两列分别引用任务和资料。校验同工作区后写入，解除引用只删关联行 |
| ResourceEventLink | `resource_event_link(event_id, file_id)` | ResourceDao | 事件外键必填。工作区资料用 `resource_id` 外键，独立事件保留文件标识与私有名称 |
| FocusSessionEntity | `focus_sessions(id)` | FocusSessionDao | 校验本人及关联时段，目标时长取自时段的 `focus_target_seconds`，结算时一并更新会话、反馈和片段 |
| FocusSegmentEntity | `focus_segments(id)` | FocusSegmentDao | `session_id` 引用专注会话，保留客户端片段号、模式与起止时间 |
| PersonalEstimateEntity | `personal_estimates(owner_id, task_id)` | SyncDao | 按本人和任务保存 `minutes`、`revision`、`state`、`version` 与远端值 `remoteMinutes`、`remoteVersion`。空值与零分钟分开处理，不覆盖任务总估时 |
| SyncOutboxEntity | `sync_outbox(operation_id)` | SyncDao | 账号可同步变更与操作号、范围、实体、基准版本、本地修订、载荷、依赖和状态共同提交。重试复用操作号 |
| SyncScopeStateEntity | `sync_scope_state(scope_key)` | SyncDao | 同一页数据全部落库后，在事务内更新该范围的文本进度标识 `revision` 与 `updated_at` |
| RoutineWindowEntity | `weekly_routine_windows(owner_id, weekday, start_minute)` | WeeklyRoutineDao | 按本人和星期校验时段，批量替换时一并写入结束分钟 |

工作区、任务、固定事件、个人时段及资料分别维护创建时间、更新时间、更新人、本地修订号、服务端版本和同步状态。工作区使用归档状态，其余四类记录可用 `deleted_at` 标识删除。任务和事件的工作区归属、个人估时的任务引用均需在当前空间内校验。

<a name="d02-storage"></a>

### 重复固定事件与单次例外

[D02](d02-event-exceptions.md) 沿用 [Room v1 结构](../../apps/client/shared/schemas/com.kaixu.storage.KaiXuDatabase/1.json) 中 `fixed_events` 的唯一索引 `(series_id, original_date)`。以下为 M1 目标结构。`series_timezone` 是本次新增的可空 TEXT 列，v1 尚无此列。

| 记录 | 定位与保存 | 读取规则 |
| --- | --- | --- |
| 系列主行 | 以 `id` 定位，`is_override=0`。保存重复星期、截止日期、起止时间和 IANA 时区标识，如 `Asia/Shanghai`。新系列必须写入时区 | 按系列时区生成每天至多一次的默认课次。后续系列继承时区 |
| 单次改期 | `is_override=1`，`series_id` 指向主行，`original_date` 为该时区的原定日期（YYYY-MM-DD），两者必填。`deleted_at` 为空，起止字段保存实际时间 | 屏蔽默认课次。再次改期更新同一行，保留 ID 和原定日期 |
| 单次取消 | 沿用同一例外键及 `is_override=1`，写入 `deleted_at`。首次直接取消时补建例外，沿用原课次的标题和起止时间。取消已改期课次时更新已有例外 | 保留该行以阻止默认课次再生，重复取消不新增行。日程、占用和提醒排除该次，切分检查仍要读取 |
| 非重复事件 | 按 `id` 定位，`is_override=0`，不填系列外键、原定日期或系列时区 | 按保存的实际区间查询，不生成课次 |

**旧库迁移。** 按下文“分空间打开与恢复”对备份副本执行 Room 迁移。增加可空列 `series_timezone TEXT`，保留现有唯一索引。只对时区可核实的系列主行回填。例外通过主行读取时区，不把设备当前时区当作历史时区。

无法核实时，保留原值并提示用户核对。用户取消确认时，时区仍为空，重开后继续提示。确认后只补写主行时区，沿用原始课次键。迁移前后比对系列和例外 ID、原定日期、起止时间、提醒偏移、取消标记及唯一索引。验证失败时按既有流程恢复原库。

M2 在共享日程复验相同的课次标识与取消语义，个人提醒按成员隔离。

<a name="session-targets"></a>

### 任务拆解与时段关联

任务的 `stages_json` 为空表示无阶段。有阶段时按顺序保存数组，每项含稳定标识 `id`、名称 `name`、估时 `estimatedMinutes`、状态 `status`、可选目标 `goal`、前置阶段标识列表 `dependsOn` 和步骤列表 `steps`。缺省的前置列表和步骤列表按空列表读取。步骤保存 `id`、`text`、`done`。同一任务中阶段标识和步骤标识各自唯一。重排只改变顺序，前置关系和时段引用仍按标识解析。

一个时段可引用所属任务的多个阶段或步骤。每条关联以 `target_kind` 区分阶段（STAGE）与步骤（STEP），以 `target_id` 标识具体目标。按 `session_id, sort_order` 读取完整列表，按 `task_id, target_kind, target_id` 反查受影响的时段。外键只保证任务和时段存在，写入和升级验证还须检查两者归属一致、目标能在该任务内按类型解析。

`work_sessions.stage_id` 仅保存列表中唯一的阶段标识。统计阶段数时不计步骤。下表中 S1、S2 表示阶段，K1 表示步骤。

| 时段关联顺序 | `stage_id` | 重开后的结果 |
| --- | --- | --- |
| S1、K1 | S1 | 保留阶段与步骤两条关联 |
| S2、S1、K1 | NULL | 按原顺序返回三条关联 |
| K1 | NULL | 保留步骤，不推断其所属阶段 |
| 空列表 | NULL | 清除关联，时段仍属于原任务 |

替换列表时，保留未移除目标的 `created_at`，新目标以本次写入时间登记，`sort_order` 从 0 连续编号。同步更新时段的 `stage_id`、`updated_at` 和 `local_revision`。目标重复、跨任务、已失效或任一行写入失败时，整笔事务回滚。物理删除时段或任务时外键级联清理关联行。软删除、撤权和脱离必须显式清理，保留时段的起止时间和本人备注。

### 分空间打开与恢复

以 Windows 的 `%LOCALAPPDATA%/KaiXu` 为数据根目录。未设置该环境变量时使用用户主目录下的 `.local/share/KaiXu`。开发或验收时可用绝对路径 `KAIXU_DATA_ROOT` 指定独立数据根目录，其下仍按空间分目录。切换前停止旧空间的写入和同步，取消订阅并关闭连接。只对选定文件执行以下流程。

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

W1、P1 等为固定 ID 的简写。首次建库和升级均先验证游客空间。M2 再对账号 A 执行相同操作，另以账号 B 的独立记录检查隔离。以下是验收条件，测试时分别记录已执行的路径。

| 样例 | 准备与动作 | 重开后的断言 |
| --- | --- | --- |
| A · 空目录新建 | 新建课程 W1、关联项目 P1、项目任务 T1（总估时 60）和独立任务 T2。为 T1 保存阶段 S1、S2，S1 有目标和已完成步骤 K1，S2 依赖 S1。H1 依次关联 S2、S1、K1 并写入本机备注。关联资料 R1，设置本人剩余估时为 0 | P1 仍指向 W1，项目与全局列表返回同一 T1，T2 无归属。按原 ID 读取目标、前置关系和步骤完成状态。H1 的三条关联顺序不变，`stage_id` 为空，备注可读。资料引用仅一条，两个估时分别为 60 和 0 |
| B · 模拟升级 | 用首版结构和样例 A 的数据创建测试副本。只在测试版本中新增探针表，分别验证迁移成功、迁移事务内写入后抛错及旧客户端打开较新库 | 成功后按样例 A 逐项比对。事务失败时，记录与结构一同回滚，原版可继续读写并重试升级。旧客户端拒绝降级，较新版本仍能读到原记录 |

**文件替换与恢复。** 在支持跨版本发布的构建中，另用两份旧库分别在副本迁移中、替换后首次重开前模拟进程中断。再次启动从[空间恢复流程](#分空间打开与恢复)第 5 步进入，检查恢复后的文件版本和样例 A 的关联。同时核对固定事件 E1 的本机备注，以及事件 E1 与文件 F1 组成的引用仍指向资料 R1。账号 A 的待发操作 O1、载荷、依赖、状态及范围进度保持原值，账号 B 的文件不变。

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
