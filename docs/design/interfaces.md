# 接口设计

[概要设计](overview.md) · [OpenAPI 3.1 核心路径](openapi.yaml) · [表结构](database.md)

M1 用户动作调用本地接口，断网也能完成。M2 起账号模式开放 HTTP 接口。下表列出模块间的逻辑契约，方法名用于设计讨论。网络契约覆盖创建、排期检查、完成、恢复、估时和补传，其他路径在本文约定业务输入与结果。

## 1. 内部接口

| 调用方 → 提供方 | 操作和输入 | 返回与失败语义 |
| --- | --- | --- |
| 首页 → 工作区 | overview(workspaceId, dateRange) | 返回当前有权查看的任务、事件与资料摘要。关联课程独立过滤，拒绝访问时清空旧视图 |
| 任务编辑器 → 任务 | createTask(id, title, workspaceId?, deadline?) | 返回任务与保存状态。标题去首尾空白后按 UTF-16 计 1–120 单元。独立任务允许工作区为空 |
| 日历 → 固定事件 | [单次改期、取消与后续修改](#d02-api) | 按原定日期定位，返回保存结果、冲突或受影响的例外明细 |
| 日历 → 排期 | checkConflicts(taskId, startsAt, endsAt, excludeSessionId?) | 返回重叠项和截止警告。结束不晚于开始则拒绝。修改时排除原时段 |
| 日历 → 排期 | saveSession(session, baseVersion?, confirmedOverlaps?, confirmedDeadline?) | 调整时校验本人时段版本。写入前复查两类例外，未确认时保留输入并返回最新检查结果 |
| 排程 → 日历 | acceptDraft(sessions) | 生成时将后续阶段安排在前置阶段结束后。确认时复查任务依赖和日程，若新增会议占用建议时段则暂停写入，保留原日程并提示重新排程。通过后只保存选定时段 |
| 任务 → 排期 | complete(taskId, baseVersion, sessionPolicy) | 同一事务返回新任务和本人时段处理计数。失败全部回滚 |
| 资料 → 权限与任务 | linkResource(resourceId, taskId) | 校验资格和工作区一致性。返回引用，拒绝跨区关联 |
| 同步 → 协作 | reconcileScopes(knownScopes) | 返回仍可见范围、变化版本及失效范围。核验超时只暂停，明确撤权才清除 |
| 来源 → 任务或事件 | accept(candidateId, candidateVersion, targetType, fields, workspaceId?, targetId?, targetVersion?) | 更新时同时校验候选和已核对的目标，返回确认结果和正式对象标识。仅写入选定字段 |

重叠判定为 `a.start < b.end && b.start < a.end`。只给日期时按用户时区比较自然日，次日才逾期。有偏移量的时间先还原为时间点再显示。外部时间含义不明确时交给用户核对。

<a name="d02-api"></a>

### D02 固定事件操作

下表是 M1 本地逻辑契约。新建系列保存 `seriesTimezone`，读回时返回系列时区和原定日期。用 `seriesId` 和 `originalDate` 定位课次，`versions` 携带系列和已读取例外的版本。有权访问的重复取消请求先返回已有结果。其余写入复核当前版本，遇到新增或变化的例外时不得覆盖。

| 操作 | 成功结果 | 边界与失败 |
| --- | --- | --- |
| `moveOne(seriesId, originalDate, start, end, versions, confirmedOverlaps?)` | 返回例外 ID、原定日期、实际起止和新版本。再次改期沿用例外 ID | 取消后拒绝改期。排除本次课次后仍有未确认重叠时，返回最新冲突供核对 |
| `cancelOne(seriesId, originalDate, versions)` | 返回例外 ID、版本和已取消状态 | 确认权限和归属后，已取消的课次直接返回原结果，无需再次写入或安排提醒 |
| `rescheduleFrom(seriesId, originalDate, rule, versions, confirmedOverlaps?)` | 旧系列截断与后续系列创建一同提交，返回两个系列的 ID 和版本 | 用原定日期指定切点，即使当天课次已取消也可校验。原定日期大于或等于切点的例外全部返回，整批不写入 |

批量拒绝结果按 `originalDate` 升序列出原定日期和状态。改期项附实际起止时间，取消项显示“已取消”。界面逐项显示，不提供确认覆盖。例如[场景 H、I](d02-event-exceptions.md#d02-cases)分别返回原定 1 月 11 日和 1 月 4 日的例外。时间重叠允许核对后重提，不能用重叠确认绕过例外保护。

写入前在事务内复查权限、版本、切点和冲突。写入失败则回滚，日程和提醒均保留原值。成功提交后再刷新日程、撤销旧提醒并按有效课次重建。

### 游客导入进度

确认前展示目标账号、各类记录数和总数。取消时不写入账号库。确认后，桌面按导入任务标识读取总数、本地已提交数、服务端已确认数及当前状态。

| 事件 | 桌面反馈与后续操作 |
| --- | --- |
| 本地提交或收到回执 | 例如“本地已导入 200/250，服务端已确认 100/250”。前者只计已提交记录，后者只计已确认记录。全部确认后显示“导入完成” |
| 本地写入失败 | 回滚本批，进度不变。显示原因并提供“重试本批” |
| 断网或回执丢失 | 断网时显示“等待联网”，本地导入可继续。联网后按第 3 节查询回执，未确认时复用原操作号和原请求 |
| 切换账号或重启 | 切换前暂停旧账号任务并隐藏进度。重启或切回后仅恢复当前账号的任务，按已提交位置继续 |

## 2. 客户端与服务端

基址为 `/api/v1`，使用 HTTPS 和 JSON，字段采用 lowerCamelCase。登录后使用 `Authorization: Bearer <accessToken>`。当前账号由会话确定。标识采用 UUID，时间点使用带偏移量的 RFC 3339，纯日期使用 YYYY-MM-DD。

| 方法与相对路径 | 关键输入 | 成功结果与边界 |
| --- | --- | --- |
| POST /auth/login | email、password、deviceId | 账号与会话令牌。刷新走 /auth/refresh，退出走 /auth/logout |
| GET /workspaces | 当前会话及分页条件 | 可见工作区。归档项按条件回查 |
| POST /workspaces/{workspaceId}:confirm-sharing | 项目标识、所有者确认 | 记录共享确认，之后才开放邀请 |
| POST /workspaces/{workspaceId}/invitations、POST /invitations:accept | 项目标识或邀请令牌 | 生成邀请或返回成员资格。过期、已撤销的邀请不能授权 |
| DELETE /workspaces/{workspaceId}/members/{userId} | 目标成员 | 撤销资格并推进范围版本。旧邀请不能复用 |
| POST /ownership-transfers/{transferId}:accept | 交接标识、当前接任人 | 原子切换所有者，过期申请拒绝 |
| POST /tasks | id、title，可选 workspaceId 和截止 | 201，返回带版本的任务。共享响应排除本人估时、时段与专注信息 |
| POST /tasks/{taskId}:complete、:reopen | baseVersion，完成时另传 sessionPolicy | 200，完成返回任务和处理计数，恢复返回待办任务 |
| PUT /tasks/{taskId}/my-state | 请求头 Idempotency-Key，正文必传 remainingMinutes、baseVersion | 返回本人剩余分钟和新版本。首次填写传空版本，更新与清空须匹配本人估时版本 |
| GET /events、GET /work-sessions | 日期范围 | 分别返回可见固定事件和本人时段。客户端按时间合并 |
| POST /work-sessions:check-conflicts | 起止时间，可选 taskId、excludeSessionId | 仅预览。conflicts 非空或 deadlineWarning 非空时 requiresConfirmation 为 true |
| POST /work-sessions、PATCH /work-sessions/{sessionId} | 创建传 id、taskId、startsAt、endsAt，调整传 baseVersion 与变更字段。按需附 confirmedOverlaps、confirmedDeadline | 复查后保存本人时段，保留原任务截止项。Android 仅调整已有时段 |
| POST /work-sessions:accept-draft | sessions，1–100 个不同 ID 的时段 | 按草案批量确认，重复 ID 需修正 |
| POST /resources/{resourceId}/links | taskId | 同区且有权访问时建立引用 |
| POST /resources/{resourceId}/attachments:presign | 文件名、长度、摘要等元数据 | 分配上传目标。上传后调用 /resources/{resourceId}/attachments/{versionNo}:complete 发布 |
| POST /resources/{resourceId}/attachments/{versionNo}:restore | 历史版本编号 | 创建新版本。下载时通过 /attachments/{attachmentId}/download-url 获取授权 |
| POST /focus-sessions、POST /focus-sessions/{sessionId}:stop | 客户端会话号、目标分钟或待结算会话 | 记录专注状态并结算本人有效时间，不改变任务完成状态 |
| POST /sources/{sourceId}:retrieve、POST /timetable:import | 已授权来源或课表数据 | 返回读取进度或候选，未确认前不写正式日历 |
| POST /candidates/{candidateId}:accept | candidateVersion、targetType、fields、可选 workspaceId。更新另传 targetId 和 targetVersion | 目标为 TASK 或 EVENT。核对后返回正式对象标识，冲突时重新比较 |

### 候选确认（FR-I03、FR-I04）

核对页展示候选版本。已有目标时同时读取目标类型、标识和版本。新建时省略 `targetId` 和 `targetVersion`，只允许在没有关联目标时创建。更新时两项必须成对传入核对时的值，缺一项返回 422。

保存前复核权限、必填字段、工作区归属和来源关联。同一来源版本、同一确认内容的重试复用原结果。若候选版本、目标标识或目标版本已变，或另一端已确认不同内容，返回 409，保持候选与正式记录原值。客户端保留仍有权访问的输入，重新展示差异供用户核对。

### 排期例外（FR-S05、FR-S06）

对同一任务、时段和起止时间，用户确认重叠后用 `confirmedOverlaps` 逐项回传 `conflicts` 中的 `kind`、`entityId` 和 `version`。确认超期后用 `confirmedDeadline` 回传 `deadlineWarning` 中的截止项。仅超期时只传后者，两类同时出现时分别确认。修改排期输入后重新检查，不能沿用原确认。

创建、调整、确认草案及离线补传都在写入前按当前数据逐段复查。只检查本人日程，调整时排除原时段。结束时间晚于截止时刻才算超期，纯日期以用户时区次日零点为界。新增或发生变化的重叠、尚未确认的超期或变更后仍超期的截止项均阻止写入。在线保存返回 409 和最新检查结果，保留输入供改期或重新确认。保留超期时段不改任务截止项。

### 本人剩余估时（FR-S08、NFR-R03）

任务须未完成且本人仍有访问权。首次填写传 `baseVersion: null` 和 0–100000 的整数分钟，仅在本人尚无该任务的估时记录时创建版本 1。更新或清空传当前本人估时的正整数版本。`remainingMinutes: null` 表示清空，保留记录并递增版本，0 表示剩余零分钟。漏传任一字段或首次即清空返回 422。

同一操作号与相同请求重试复用回执。不同操作并发首次填写，或两端基于同一版本修改、清空时，只有先提交的操作成功。后者收到 409，保留输入并读取本人最新估时供比较。补传沿用相同规则，`baseVersion` 必须放在操作外层。

### 完成任务示例

桌面与手机都读到版本 7。手机在 14:35 对一条有一个执行中时段和一个未来时段的任务发出以下请求。

```http
POST /api/v1/tasks/8a1a2b71-501e-4d15-a26b-e55e854a8363:complete HTTP/1.1
Authorization: Bearer <accessToken>
Idempotency-Key: cec31f02-117b-47ab-bccf-3cce9eea3253
Content-Type: application/json

{"baseVersion":7,"sessionPolicy":"CANCEL_FUTURE"}
```

成功时核对 `task.status = COMPLETED`、`task.version = 8`、`sessions.cancelled = 1`，并从本人日历验证第一段止于 14:35。若选 KEEP_FUTURE 则未来时段保留。随后桌面以版本 7 继续修改时应进入冲突处理。

## 3. 离线同步协议

1. Windows 先 POST /sync/scopes 核对授权及范围版本。账号切换后只能读取当前账号队列。
2. POST /sync/push 每批发送 1–100 条 operations。每项包含 operationId、type、entityId、payload，按需携带 baseVersion 与 dependsOn。任务创建成功后才能提交引用它的时段。
3. HTTP 200 只说明收到了批量结果。逐项处理 APPLIED（确认）、CONFLICT（比较版本）、REJECTED（需修正或清理）、SKIPPED（等待依赖）和 RETRYABLE（稍后重试）。
4. 响应丢失时 GET /sync/operations/{operationId} 查询回执，未确认时复用原操作号和原请求。内容变化使用新操作号。冲突核对后通过 POST /sync/resolve 提交选择。
5. GET /sync/pull 传 scopeKey、revision 和可选 cursor、limit。每页数据与进度共同保存。重复拉取按实体 ID 和版本合并，未解决的本地输入单独保留。

错误响应采用 `application/problem+json`。客户端按 status 和 code 分支，并记录请求标识。400/422 提示修正请求或字段，401 重新核验会话，403 停止当前无权操作，404 处理不可见或已删除对象，409 重新读取并比较，503 显示暂不可用。收到单次网络异常不能推断用户已被撤权。

## 4. 外部系统与文件

| 输入边界 | 读取与转换 | 异常处置 |
| --- | --- | --- |
| Canvas | 读取授权课程中的作业标识、标题、截止、链接与来源版本。外部提交状态独立保存 | 连接撤销后停止拉取。来源撤回只提示，保留已导入任务 |
| [标准课表样本](../requirements/examples/timetable-sample.csv) | 按 term_id、course_id、course_name、date、start_time、end_time 六列校验，逐行预览将生成的固定事件 | 标出错误行与重复项，取消不写入，修正后重新预览 |
| AI 提取（扩展） | 发送前展示接收方与所选文本，返回标题、日期候选及待核对项 | 缺失或歧义字段交给用户。取消后丢弃迟到结果，超时允许改为手动录入 |
| 附件上传（M3） | 上传前检查文件大小，单文件暂按 [20 MB 候选值](../requirements/review-proposals.md)试配。服务端接收时复核实际字节数和摘要 | 超限时停止接收并提示上限。传输中断或摘要不符时提示重试，保留原版本。详见[附件发布与清理](database.md#附件发布与清理) |
