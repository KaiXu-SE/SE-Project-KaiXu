# 数据库设计

[概要设计](overview.md) · [核心 ER 图源](diagrams/core.dot) · [协作与来源 ER 图源](diagrams/access.dot)

## 1. 个人计划与工作区

![任务、资料和个人安排的实体关系](diagrams/core.png)

表头下逐行列出主要属性。`PK` 表示主键，`FK` 表示外键，`PK/FK` 表示该列同时是主键的一部分和外键。多列标有 `PK` 时共同组成复合主键。字段名后的 `?` 表示可空。

图中连线按起点、终点顺序标注基数。例如 `workspace → task` 的 `0..1 : 0..*` 表示任务可独立存在，一个工作区可容纳多条任务。绿色实体的数据仅本人可以读取。连线只展示主要关系，其他外键的目标见下表。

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

Room 管理 SQLite 表。游客库与各账号库独立，业务主键在离线创建时生成，上传后继续使用。共享成员、来源凭据、附件授权与完整操作日志由服务端维护。

| 本地表 | 保存内容与同步方式 |
| --- | --- |
| workspaces、tasks、fixed_events、resources | 本地工作区、任务、事件和资料。保留对象标识与版本，按授权范围刷新 |
| work_sessions、personal_estimates | 本人时段与本人估时。单独同步，禁止写入共享任务正文 |
| sync_outbox | operation_id 主键，记录 scope_key、对象、操作类型、基础版本、本地修订、依赖、载荷与状态。按状态和创建时间取待处理项 |
| sync_scope_state | 以 scope_key 区分同步范围。分页应用成功后才推进对应进度 |
| guest_import | 目标账号库内以 import_id 标识一次确认，保存清单总数、下一批起点和状态 |
| guest_import_item | 主键 (import_id, seq)，保存来源类型、游客记录标识、确认时的内容快照、目标标识、操作号及确认状态。同一清单内来源类型与游客记录标识组合唯一 |

升级前关闭写入并创建一致性备份。迁移后核验表结构、外键和抽样任务关联，成功后才启用新库。失败则恢复备份并用旧版本打开，保留诊断信息。验收包含离线未补传的操作。

### 游客导入与发件箱

下图只展示 Windows 账号库中的导入关系。实线表示任务与清单条目的主外键关系，虚线表示按操作号匹配的逻辑关联。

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
