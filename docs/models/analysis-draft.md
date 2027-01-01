# KaiXu 分析模型

学生可以只填标题创建任务，也可以把同一项任务安排到几天里执行。项目成员共享任务进度，各自管理自己的工作时段。课堂走查围绕一个问题展开：一名成员完成共享任务时，谁的日程会发生什么变化？

第 4 课分析模型已通过[组内评审](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/49#issuecomment-7831548636)并定稿。原定稿共 18 张图，包括 4 张领域类图、3 张状态图、8 张顺序图和 3 张活动图。D02 补充图按变更单独评审。[任务完成与恢复的走查结论](#第-4-课走查结论)已由项目组确认。类图合计有 25 个分析类，同名类跨图只计一次。类图中，`0..1` 表示可选且至多一个，`0..*` 表示零个或多个。

[用例图与关键场景](use-cases.md) · [SRS 业务规则](../requirements/srs.md#业务规则) · [需求追溯矩阵 v1](../requirements/traceability-matrix.md) · [分析类 CRC 卡索引](crc-cards.md#crc-卡索引)

## 图源与预览

| 类型 | 模型 | 核对的用例和要点 | 可编辑源文件 | 预览 |
| --- | --- | --- | --- | --- |
| 类图 | [个人任务与排期](#个人任务与排期) | `UC-02`、`UC-05/06`、`UC-08`、`UC-12`。任务和事件可独立归属，个人时段和剩余估时各自归本人。 | [Mermaid](analysis/personal-planning.mmd) | [PNG](analysis/previews/personal-planning.png) |
| 类图 | [项目与成员资格](#项目与成员资格) | `UC-10/11`、`UC-13`、`UC-18`、`UC-25`。项目所有者、有效成员资格、共享记录版本及账号空间隔离。 | [Mermaid](analysis/project-membership.mmd) | [PNG](analysis/previews/project-membership.png) |
| 类图 | [资料、引用与附件](#资料引用与附件) | `UC-09`、`UC-16`。同工作区的任务与资料通过引用关联，恢复附件追加新版本。 | [Mermaid](analysis/workspace-resources.mmd) | [PNG](analysis/previews/workspace-resources.png) |
| 类图 | [外部事项与课表导入](#外部事项与课表导入) | `UC-03/04`、`UC-19`。来源记录、待确认候选与正式事项，以及课表批次与预览项。 | [Mermaid](analysis/external-intake.mmd) | [PNG](analysis/previews/external-intake.png) |
| 状态图 | [任务状态](#任务状态) | `UC-02`、`UC-08`。待办、进行中、已完成；恢复成功回到待办，删除后时段脱离原任务。 | [Mermaid](analysis/task-state.mmd) | [PNG](analysis/previews/task-state.png) |
| 状态图 | [项目邀请状态](#项目邀请状态) | `UC-10`。接受、失败重试、撤销、过期，已使用邀请重试时复核成员资格。 | [Mermaid](analysis/invitation-state.mmd) | [PNG](analysis/previews/invitation-state.png) |
| 状态图 | [Android 在线番茄钟状态](#android-在线番茄钟状态) | `UC-17`。开始、断网恢复、结束判定，以及待评审的手动暂停、继续和结算。 | [Mermaid](analysis/focus-session-state.mmd) | [PNG](analysis/previews/focus-session-state.png) |
| 顺序图 | [单次课次改期与取消](#单次课次改期与取消) | [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)。复用原课次键，处理重复取消、失败回滚与提交后的提醒。 | [Mermaid](analysis/uc05-occurrence-sequence.mmd) | [PNG](analysis/previews/uc05-occurrence-sequence.png) |
| 顺序图 | [为同一任务安排私人时段](#为同一任务安排私人时段) | `UC-06/07`。新增、编辑或单独取消。编辑时排除原时段自身，重叠与超期可同时提示。 | [Mermaid](analysis/schedule-sequence.mmd) | [PNG](analysis/previews/schedule-sequence.png) |
| 顺序图 | [完成任务并处理本人时段](#完成任务并处理本人时段) | `UC-08`、`UC-12`、`UC-22`。执行中时段截短、未来时段处置、权限和版本复核及重试。 | [Mermaid](analysis/completion-sequence.mmd) | [PNG](analysis/previews/completion-sequence.png) |
| 顺序图 | [更新本人剩余估时](#更新本人剩余估时) | `UC-08`、`UC-12`。保存本人的剩余分钟，需要调整时只改选中的本人时段。 | [Mermaid](analysis/remaining-estimate-sequence.mmd) | [PNG](analysis/previews/remaining-estimate-sequence.png) |
| 顺序图 | [外部候选核对与确认](#外部候选核对与确认) | `UC-03/04`。授权范围、人工确认、重复识别和来源变化。 | [Mermaid](analysis/intake-confirmation-sequence.mmd) | [PNG](analysis/previews/intake-confirmation-sequence.png) |
| 顺序图 | [成员撤权与个人时段保留](#成员撤权与个人时段保留) | `UC-10/12`。立即收回访问权、旧入口拒绝及桌面失权清理。 | [Mermaid](analysis/membership-revocation-sequence.mmd) | [PNG](analysis/previews/membership-revocation-sequence.png) |
| 顺序图 | [桌面离线保存与重连同步](#桌面离线保存与重连同步) | `UC-13/14/22`。待同步恢复、权限和版本校验、响应丢失与跨端刷新。 | [Mermaid](analysis/offline-sync-sequence.mmd) | [PNG](analysis/previews/offline-sync-sequence.png) |
| 顺序图 | [资料访问与附件版本](#资料访问与附件版本) | `UC-09/16`。资料授权读取、上传中断保护和恢复历史版本。 | [Mermaid](analysis/attachment-version-sequence.mmd) | [PNG](analysis/previews/attachment-version-sequence.png) |
| 顺序图 | [工作区概览与日程查询](#工作区概览与日程查询) | `UC-05/24`。按权限聚合原记录、筛选和关联课程隐私。 | [Mermaid](analysis/workspace-overview-sequence.mmd) | [PNG](analysis/previews/workspace-overview-sequence.png) |
| 活动图 | [周期课次修改](#周期课次修改) | [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)。按原定日期保护已有改期及取消，处理单次修改、切分和重叠确认。 | [Mermaid](analysis/uc05-series-activity.mmd) | [PNG](analysis/previews/uc05-series-activity.png) |
| 活动图 | [手动创建任务](#手动创建任务) | [UC-02](../requirements/srs.md#uc-02-创建和维护任务)。本地录入、工作区归属、取消与保存失败。 | [Mermaid](analysis/create-task-activity.mmd) | [PNG](analysis/previews/create-task-activity.png) |
| 活动图 | [安排多个个人时段](#安排多个个人时段) | [UC-06](../requirements/srs.md#uc-06-将任务安排到多个私人时段)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期)。新增、调整、取消和排期校验。 | [Mermaid](analysis/schedule-session-activity.mmd) | [PNG](analysis/previews/schedule-session-activity.png) |
| 活动图 | [完成个人任务与处理本人时段](#完成个人任务与处理本人时段) | [UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-02](../requirements/srs.md#uc-02-创建和维护任务)。完成时截短执行中时段，恢复成功回到待办。 | [Mermaid](analysis/complete-personal-task-activity.mmd) | [PNG](analysis/previews/complete-personal-task-activity.png) |

## 关键用例活动图

活动图按 [Issue #62](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/62) 核对现行 SRS。关联模型里的候选分支按 [Issue #61](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/61) 所列状态评审，相关走查与定稿由 [Issue #49](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/49) 跟踪。

### 周期课次修改

按 [D02 评审结论](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/94#issuecomment-8274457517)，切分系列时只比较系列时区的原定日期。以 2027 年 1 月 4 日为切点，以下场景分别从每周一上课的原始系列开始。

| 走查场景 | 预期结果 |
| --- | --- |
| D · 2026 年 12 月 28 日的课已移至 1 月 5 日 | 不因此阻止切分。5 日的课保留在旧系列，新系列继承原时区 |
| E · 1 月 11 日的课改至 12 日，18 日的课已取消 | 列出 11 日的改期详情与 18 日的取消状态，整批不写入 |
| H · 1 月 11 日的课提前到 3 日 | 列出这次改期并拒绝整批修改，即使实际时间早于切点 |
| I · 1 月 4 日的课已改期或取消 | 两种情况都拒绝，原系列、例外及提醒不变。已取消时可通过系列 ID 和原定日期验证 |
| 本次改期与其他有效课次重叠 | 列出冲突，学生可调整或确认后重提。冲突确认不能覆盖已有例外 |

### 手动创建任务

| 走查场景 | 预期结果 |
| --- | --- |
| Windows 本地模式下只填有效标题，直接保存 | 创建一项待办的独立任务，无工作区。全局列表打开该任务。 |
| 粘贴标题，选择课程工作区后保存 | 只创建一条任务，两个列表打开的是同一任务标识。重启后仍能按原归属打开。 |
| 提交空标题，另走一次中途取消 | 空标题提示补全并保留已填字段。取消录入结束流程。两种情况均没有新增正式任务。 |
| 模拟本地保存未写入，再从原输入重试成功 | 失败时提示原因并保留输入。重试成功后只出现一项任务。 |
| 选择课程工作区并填写截止日期。确认本地保存未写入后，回到原表单清空标题并保存，再填入新标题保存 | 重新校验标题，提示补全空标题且不新增任务。工作区和截止日期等未修改的字段保持不变。保存成功后只新增一项待办，从全局列表和工作区列表打开的任务标识相同，均显示新标题。 |
| 确认本地保存未写入后选择取消 | 结束录入，不再尝试保存，正式任务数量保持原值。 |

### 安排多个个人时段

| 走查场景 | 预期结果 |
| --- | --- |
| 同一任务新增周二、周四两个时段，尝试将周四结束写成早于或等于开始 | 保留错误输入供修正。合法保存后，可在任务详情和日程核对两条时段。 |
| 周二、周四各有一段。归档工作区后，本人从日程选中周四时段，分别走查调整和取消，再尝试继续新增（[BR03、BR11](../requirements/srs.md#业务规则)） | 只更新或移除周四时段。周二时段仍在，归档任务及截止项保持只读。首次新增和继续新增都受阻。 |
| 新增时段时，在确认例外或保存失败重试前归档工作区，另走一次将任务设为已完成 | 写入前重新检查待排资格。归档或已完成的任务不能新增时段，原日程不因本次新增而改变。 |
| 调整周四原时段，分别让新时间与原时段、其他时段或固定事件重叠 | 校验排除正在编辑的原时段。与其他安排重叠会提示，首尾相接可以直接保存。 |
| 截止日期为周五，调整到用户时区的周六 | 提示超期。改期或确认本次例外后按当前日程复核，再更新原时段，原截止日期保持周五。 |
| 新增和调整各模拟一次保存明确未写入，分别选择直接重试或退出（[NFR-U05](../requirements/srs.md#nfr-u05)） | 说明失败原因，保留原输入和原日程。直接重试按当前日程和截止项重新校验，成功只新增一条或按原标识更新一条。退出不写入。 |
| 新增和调整首次保存均未写入。把 14:00–15:00 改成 14:00–13:00，再修正为 14:00–16:00 | 拦截无效起止，保留输入，原日程不变。修正后重新检查重叠和超期，调整时排除原时段自身。无冲突时保存成功。 |
| 周五截止，周六有固定课。确认重叠和超期后保存未写入，改填仍与该课重叠的周六时段 | 改时间即清除原例外确认，再次同时列出重叠对象和超期原因。重新确认后复核当前日程，新增冲突仍需提示。 |
| 取消周四时段，分别模拟明确未写入和已保存但响应丢失 | 未写入保留原时段，可重试或放弃。未收到响应时保留待确认状态，由本人选择暂不重试或沿用原操作标识和时段标识重试。复用原回执，只取消周四一次，任务与周二时段仍在。 |

### 完成个人任务与处理本人时段

| 走查场景 | 预期结果 |
| --- | --- |
| 本人有历史、14:00–15:00 执行中、两条未来时段，在 14:30 确认完成 | 执行中的时段保存为 14:00–14:30，未来时段按选择保留或取消，历史时段仍可查，任务状态与时段变更一并保存。 |
| 无本人未来时段时确认完成 | 可直接确认。若仍有执行中的时段，保存时照常截短。 |
| 关闭完成确认，另模拟一次完成确认未写入 | 两种路径均保留原任务状态和时段。确认未写入时保留本次选择供重试。 |
| 对已完成任务模拟恢复确认未写入，再重试成功 | 未写入时仍为已完成。成功后回到待办并可重新排期（任务未归档时），保留已截短的时段，不重建已取消的时段。 |

## 课堂走查

**起点**　成员甲在共享项目中创建任务“整理实验报告”，截止日期为周五。甲有一条该任务的历史时段，周二 14:00–15:00 另有固定课。成员乙已为同一任务安排自己的时段。以下时间按甲的用户时区读取。

**连续走查**　按第 1、2 步排期并确认保留周六时段，再将周二时段改到周三 14:00–15:00。甲开始执行并将任务设为“进行中”，按第 11 步在 14:30 确认完成，同时取消周六时段。随后按第 8 步恢复任务。第 12 步从第 2 步完成后的安排单独开始。

| 步骤 | 操作 | 请评审者从图中指出预期结果 |
| --- | --- | --- |
| 1 | 甲先排周二 15:00–16:00。再试填周二 14:30–15:30，看到提示后把第二段改到周四 10:00–11:00 并保存。 | 第一段与固定课首尾相接。试填的第二段同时重叠固定课和第一段。改期完成后，甲在任务详情可见两条未来时段，截止日仍是周五。 |
| 2 | 甲选中周四的第二段，先把开始时间改为 10:15，保存后再把该段移至周六 10:00–11:00。分别走查退出和确认超期。 | 第一次修改与原时段重合的部分不触发提示。第二次若退出，时段仍在周四；若确认，原时段移到周六。两次编辑后甲都只有两条未来时段。确认分支中两段分别在周二和周六，任务截止日仍是周五。 |
| 3 | 甲发起完成，查看清单后关闭确认框。再次发起完成，分别推演“保留”和“取消”两种选择。 | 关闭时任务仍未完成。保留成功后甲的两段未来安排仍可见；取消成功后这两段释放。两条成功路径均保留甲的历史时段和乙的私人时段。 |
| 4 | 从未完成的起点选择取消未来时段。分别模拟整次保存失败，以及保存成功但客户端未收到响应，再用原操作重试。 | 确认未写入时，任务仍未完成，两条未来时段仍在，重试可重新保存。若已写入，重试返回首次保存的结果；连续重试三次也只完成一次。恢复后任务回到待办，可重新排期，已取消的时段不会自动重建。 |
| 5 | 在甲打开完成确认后，分别让所有者撤回甲的权限，或让乙先修改任务。 | 撤权后甲提交被拒绝。若甲仍有权限，乙的修改导致版本冲突，甲能看到差异且保有原选择；放弃时保留乙的版本，核对并确认后才能按当前版本重新提交。 |
| 6 | 用两个未完成任务分别走查。甲在一项共享任务上提交本人剩余估时，再选一条本人未来时段改期。另一项任务只有已结束的时段，甲发起完成。 | 第一项仅更新甲的剩余估时和选定时段，保留任务状态、总估时、历史时段和乙的安排。第二项的清单为空，甲确认后只保存完成状态。 |
| 7 | 另用一项有历史和未来工作时段的任务，确认删除并保存。 | 任务从活动列表移除，不能再新增关联时段。已有个人时段解除任务关联，各自保留起止时间和本人备注，并清理共享标题、来源和资料关联。 |
| 8 | 一项原为“进行中”的任务已完成，完成时取消了本人未来时段。先模拟恢复未写入，再重试成功。 | 第一次任务仍为“已完成”。成功后状态为“待办”，未归档任务可重新排期。已截短的时段保留原结果，已取消的时段不重建。 |
| 9 | 用一个有效的未使用邀请，模拟首次接受确认未写入成员关系，再用原邀请重试。分别对已撤销和已过期的邀请尝试接受。 | 首次失败时邀请仍待接受，原邀请重试成功后只建立一条成员关系。已撤销、已过期的邀请保持各自状态，并拒绝建立成员关系。 |
| 10 | 让甲提交完成及取消本人未来时段的决定。首个请求仍在服务端处理中时，用相同操作标识、内容和版本再次提交。再用另一个操作标识提交同一旧版本。 | 同一操作的重试等待并取回首次保存的结果，两次请求返回同一结果，任务状态和本人未来时段只变更一次。另一个操作按当前版本校验，旧版本进入冲突处理。 |
| 11 | 甲在 14:30 完成任务，本人在该任务上有一段 14:00–15:00 的安排。分别走查关闭清单、保存失败、确认成功，以及成功后响应丢失再重试。 | 清单列出 14:00–15:00。关闭或确认未写入时原时段完整保留。成功后，任务详情和日程都显示 14:00–14:30。用原操作重试仍返回 14:30 的结束时间。乙的时段保持原值。 |
| 12 | 回到第 2 步确认超期后的安排。甲从日程单独取消周六时段，分别走查保存成功和确认未写入。 | 成功时，日程和任务详情只移除周六时段。原任务及截止日期、周二时段、历史记录和乙的安排都保留。确认未写入时，周六时段仍在。 |
| 13 | 从同一起点取消周六时段。模拟 [FR-S04](../requirements/srs.md#fr-s04) 的取消已保存、客户端却未收到响应，再从「结果待确认」用同一次操作重试。 | 收到回执前显示待确认。重试取回原结果，日程和任务详情都只移除周六时段一次。原任务、周五截止日期、周二时段、历史记录及乙的安排仍可读取。 |

## 需求、用例与图中元素

| 用例 | 需求 | 图源 | 定位到的元素或交互 |
| --- | --- | --- | --- |
| [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期) | [FR-S01](../requirements/srs.md#fr-s01)、[FR-S02](../requirements/srs.md#fr-s02)、[FR-S05](../requirements/srs.md#fr-s05) | [周期课次修改](analysis/uc05-series-activity.mmd) | 按原定日期检查切点及以后全部例外，区分批量拒绝与本人重叠确认，写入失败时保留原安排 |
| [UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程) | [FR-W05](../requirements/srs.md#fr-w05)、[FR-T01](../requirements/srs.md#fr-t01) | [个人任务与排期](analysis/personal-planning.mmd) | 任务和固定事件的可选工作区归属（FR-W05）。创建任务时标题必填，描述和优先级可选（FR-T01、UC-02）。 |
| [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-06](../requirements/srs.md#uc-06-将任务安排到多个私人时段)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排) | [FR-S02](../requirements/srs.md#fr-s02)、[FR-S03](../requirements/srs.md#fr-s03)、[FR-S04](../requirements/srs.md#fr-s04)、[FR-C06](../requirements/srs.md#fr-c06) | [个人任务与排期](analysis/personal-planning.mmd) | 固定事件、任务、时段所有者和个人剩余估时 |
| [UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时) | [FR-S08](../requirements/srs.md#fr-s08) | [个人任务与排期](analysis/personal-planning.mmd) | 「个人剩余估时」按本人和任务记录分钟数，与任务总估时独立 |
| [UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问)、[UC-18](../requirements/srs.md#uc-18-交接所有权并管理项目生命周期) | [FR-C02](../requirements/srs.md#fr-c02)、[FR-C03](../requirements/srs.md#fr-c03)、[FR-C10](../requirements/srs.md#fr-c10) | [项目与成员资格](analysis/project-membership.mmd) | 工作区类型、项目所有者、项目成员关系 |
| [UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-16](../requirements/srs.md#uc-16-管理附件版本与授权下载) | [FR-R02](../requirements/srs.md#fr-r02)、[FR-R05](../requirements/srs.md#fr-r05)、[FR-R06](../requirements/srs.md#fr-r06) | [资料、引用与附件](analysis/workspace-resources.mmd) | 同工作区资料引用、追加附件版本 |
| [UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业) | [FR-I02](../requirements/srs.md#fr-i02)、[FR-I03](../requirements/srs.md#fr-i03)、[FR-I04](../requirements/srs.md#fr-i04)、[FR-I05](../requirements/srs.md#fr-i05) | [外部事项的核对](analysis/external-intake.mmd) | 来源记录、候选、确认后的任务或固定事件 |
| [UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时) | [FR-T02](../requirements/srs.md#fr-t02)、[FR-T04](../requirements/srs.md#fr-t04)、[FR-S07](../requirements/srs.md#fr-s07) | [任务状态](analysis/task-state.mmd) | 完成、按 BR15 删除与解除时段关联、恢复成功回到待办或未写入时保持已完成、逾期标记 |
| [UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问) | [FR-C01](../requirements/srs.md#fr-c01)、[FR-C09](../requirements/srs.md#fr-c09) | [项目邀请状态](analysis/invitation-state.mmd) | 首次接受确认未写入后的重试、撤销与过期时拒绝加入、重复接受时检查成员资格 |
| [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期) | [FR-S01](../requirements/srs.md#fr-s01)、[FR-S02](../requirements/srs.md#fr-s02)、[FR-S05](../requirements/srs.md#fr-s05) | [单次课次改期与取消](analysis/uc05-occurrence-sequence.mmd) | 单次操作复用原课次键。权限、版本或冲突校验失败不更新日程，提交成功后才调整提醒 |
| [UC-06](../requirements/srs.md#uc-06-将任务安排到多个私人时段)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期) | [FR-S03](../requirements/srs.md#fr-s03)、[FR-S04](../requirements/srs.md#fr-s04)、[FR-S05](../requirements/srs.md#fr-s05)、[FR-S06](../requirements/srs.md#fr-s06) | [为同一任务安排私人时段](analysis/schedule-sequence.mmd) | 新增、编辑或单独取消本人时段。编辑时排除原时段自身，保存前复核冲突和超期 |
| [UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | [FR-S07](../requirements/srs.md#fr-s07)、[FR-C06](../requirements/srs.md#fr-c06)、[FR-C08](../requirements/srs.md#fr-c08)、[NFR-R03](../requirements/srs.md#nfr-r03) | [完成任务并处理本人时段](analysis/completion-sequence.mmd) | 清单列出执行中和未来的时段，前者截到完成时刻，后者按选择处置。共享任务复核权限和版本，同一操作重试复用首次结果 |
| [UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排) | [FR-S08](../requirements/srs.md#fr-s08) | [更新本人剩余估时](analysis/remaining-estimate-sequence.mmd) | 未完成时单独提交本人剩余估时，可按 UC-06/07 调整选中的本人时段 |

### 类图覆盖范围

以下补充领域类图与协作、跨端、排程和外部接入用例的对应关系。

| 用例 | 需求 | 图源 | 定位到的元素 |
| --- | --- | --- | --- |
| [UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-25](../requirements/srs.md#uc-25-查看和汇报共享进度) | [FR-C04](../requirements/srs.md#fr-c04)、[FR-C05](../requirements/srs.md#fr-c05)、[FR-C07](../requirements/srs.md#fr-c07)、[FR-C08](../requirements/srs.md#fr-c08) | [项目与成员资格](analysis/project-membership.mmd) | 负责人关联同项目的有效成员关系，任务阻碍，任务与共同事件的最近修改人、时间和版本 |
| [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-14](../requirements/srs.md#uc-14-处理-android-在线日常操作) | [FR-X01](../requirements/srs.md#fr-x01)、[FR-X04](../requirements/srs.md#fr-x04)、[FR-X05](../requirements/srs.md#fr-x05)、[FR-X06](../requirements/srs.md#fr-x06) | [项目与成员资格](analysis/project-membership.mmd) | 登录账号、按归属隔离的桌面数据空间、同步变更及其基准版本和状态 |
| [UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案) | [FR-S09](../requirements/srs.md#fr-s09)、[FR-S10](../requirements/srs.md#fr-s10) | [个人任务与排期](analysis/personal-planning.mmd) | 任务前置依赖、个人可用时段、排程草案和建议时段 |
| [UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟) | [FR-X07](../requirements/srs.md#fr-x07)、[NFR-S03](../requirements/srs.md#nfr-s03) | [个人任务与排期](analysis/personal-planning.mmd) | 私人专注记录归本人，计时从本人时段启动，记录累计有效时长和达标结果 |
| [UC-19](../requirements/srs.md#uc-19-预览并导入标准课表) | [FR-I08](../requirements/srs.md#fr-i08)、[FR-S11](../requirements/srs.md#fr-s11) | [外部事项与课表导入](analysis/external-intake.mmd) | 导入批次、包含上课周期的预览项、课程匹配及生成的固定事件 |

| 覆盖方式 | 用例 | 核对内容 |
| --- | --- | --- |
| 复用现有类 | [UC-14](../requirements/srs.md#uc-14-处理-android-在线日常操作)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览) | Android 的查看与编辑沿用任务、固定事件和个人时段。工作区概览汇总原任务、日程和资料。 |
| 由行为图表达 | [UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | 排期顺序图表达冲突和超期校验。完成顺序图表达该操作的失败重试、结果复用及版本冲突。 |
| 按非功能用例验收 | [UC-20](../requirements/srs.md#uc-20-测量常用操作性能)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | 以 SRS 的性能、权限与隐私、操作步数、升级与回退场景验收。 |

## 领域类图

### 个人任务与排期

同一任务可属于零或一个工作区。新建时段必须选中任务；任务删除或成员撤权后，时段可解除关联，保留起止时间和本人备注。每名用户对同一任务至多有一份当前剩余估时。

规则排程使用本人可用时段、固定事件、剩余估时和任务的前置依赖生成草案，用户确认后保存所选建议。私人专注记录记下从本人工作时段启动的计时状态、目标时长、累计有效时长和达标结果。

![个人任务与排期](analysis/previews/personal-planning.png)

[打开 Mermaid 图源](analysis/personal-planning.mmd)

### 项目与成员资格

每个项目始终有一位所有者。共享项目中的有效成员关系决定访问权限；项目关联的课程单独校验权限。成员退出后，曾经接受过的邀请仍记为已使用。

共享任务可指派给同一项目的有效成员。共享任务与共同事件记录最近修改人、时间和版本。桌面将访客与各账号的数据隔离，已登录用户的离线变更随所属账号保存，重连后根据当前权限与版本同步。

![项目与成员资格](analysis/previews/project-membership.png)

[打开 Mermaid 图源](analysis/project-membership.mmd)

### 资料、引用与附件

每条引用只连接同一工作区的一项任务和一份资料。一本课程讲义可供两项任务引用；解除其中一条引用后，另一项任务仍能打开讲义。恢复历史附件会产生一个新版本。

![资料、引用与附件](analysis/previews/workspace-resources.png)

[打开 Mermaid 图源](analysis/workspace-resources.mmd)

### 外部事项与课表导入

一条群消息可拆出多个候选。每个候选确认后只对应一种正式事项，Canvas 作业对应任务。重复确认同一来源版本和内容时复用结果；来源变化时逐字段比较上次核对值、本地值与新源值。

课表导入批次汇总课程匹配、上课日期、起止时间和周期。用户确认后，课程工作区与对应固定事件整批生效。保存失败时可从保留的预览重试。

![外部事项与课表导入](analysis/previews/external-intake.png)

[打开 Mermaid 图源](analysis/external-intake.mmd)

## 关键类状态图

### 任务状态

待办和进行中均可发起完成。取消确认或确认未写入时，保留发起前的任务状态和时段。完成保存成功时进入已完成。响应丢失时，客户端显示结果待确认，并可用同一操作查询保存结果。

待办、进行中和已完成都可以在确认删除且保存成功后进入已删除。已有个人时段按 BR15 解除任务关联并保留起止时间和本人备注。恢复操作确认未写入时，任务仍为已完成。恢复保存成功后，任务统一回到待办，未归档任务重新获得待排资格。已截短的时段保留，已取消的时段不会重建。逾期和是否排期是可同时显示的标记。

![任务状态](analysis/previews/task-state.png)

[打开 Mermaid 图源](analysis/task-state.mmd)

### 项目邀请状态

首次接受确认未写入成员关系且邀请仍有效时，保持待接受，可用原邀请重试。沿“已接受”分支走查时，应同时检查成员资格。原成员有效时返回原关系，退出后重放同一邀请则拒绝。已撤销或已过期的邀请收到接受请求时，拒绝建立成员关系并保持原状态。撤销与接受发生竞争时只采纳先成功的有效操作。

![项目邀请状态](analysis/previews/invitation-state.png)

[打开 Mermaid 图源](analysis/invitation-state.mmd)

### Android 在线番茄钟状态

[UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟) 从本人已有工作时段开始计时。断网暂停累计，重连后核对原会话和已确认时长再继续。专注记录仅本人可见，有效时长达到目标的 70% 即达标。走查目标为 20 分钟的两次会话，13 分钟未达标，14 分钟达标，两次的任务状态均保留原值。

按[手动暂停评审方案](../requirements/review-proposals.md#android-番茄钟手动暂停与继续)，计时中点「暂停」保留已累计时长，点「继续」核对并恢复同一会话。暂停时可确认结束，按已累计时长结算。走查时先计 13 分钟、暂停 5 分钟，暂停中结束仍按 13 分钟结算。单独再走「继续 1 分钟后结束」，预期累计 14 分钟并达标。

另走查 [UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟) 的重连核对失败。目标 20 分钟，先计 13 分钟再断网。重连后让首次核对超时，在提示重试时等待 5 分钟。已累计时长仍为 13 分钟。点「重试」并核对同一会话成功后，再计 1 分钟结束。累计值应为 14 分钟，断网和等待核对的时间均不计入。

若在手动暂停期间断网，重连后核对原会话并保持手动暂停；核对失败进入等待重试时保留本次核对原因，重试成功后仍不自动恢复计时，直到用户主动点「继续」并核对通过才恢复累计。按目标 20 分钟走查「先计 13 分钟、手动暂停、断网重连且首次核对失败」：重试核对成功后仍保持手动暂停且已累计时长为 13 分钟，主动继续 1 分钟后结束才达到 14 分钟并达标，断网、等待重试和手动暂停时间均不计入。

![Android 在线番茄钟状态](analysis/previews/focus-session-state.png)

[打开 Mermaid 图源](analysis/focus-session-state.mmd)

## 用例顺序图

### 单次课次改期与取消

按 [D02 评审结论](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/94#issuecomment-8274457517)，单次改期和取消都用系列 ID 与系列时区的原定日期定位。以下场景从同一节每周一 08:00–09:00、提前 10 分钟提醒的数学课开始，时间均按北京时间核对。

| 走查场景 | 预期结果 |
| --- | --- |
| A · 把 2026 年 12 月 28 日的课改到 2027 年 1 月 5 日 10:00 | 旧时段释放。5 日只显示一次，09:50 提醒 |
| B · 接 A，再移至 6 日 14:00 | 仍按原定 12 月 28 日定位并更新同一例外，5 日旧提醒撤销，6 日 13:50 提醒 |
| C · 接 B，连续取消两次 | 第一次保留取消标记并撤销提醒，第二次复用已有结果，其他课次照常显示 |
| G · 从 A 开始，在再次改期的事务提交前模拟写入失败 | 日程返回失败，不更新提醒。重启后 5 日的课和 09:50 提醒保留 |

### 为同一任务安排私人时段

新增时段时关联所选任务。编辑时按原标识更新，只把其他已排时段和固定事件纳入重叠检查。两条路径都以半开区间判断重叠，起止无效时须修正。重叠和超期可以同时提示，保存前重新检查当前日程。单独取消时按所选时段校验归属。保存成功后日程与任务详情同步移除该时段，未写入时保留原安排。

![为同一任务安排私人时段](analysis/previews/schedule-sequence.png)

[打开 Mermaid 图源](analysis/schedule-sequence.mmd)

### 完成任务并处理本人时段

在 UC-08 的完成路径中，清单列出操作者在该任务上正在执行和未来的时段。正在执行的时段保留开始时间，确认完成后将结束时间改为任务完成时刻。未来时段由操作者选择保留或取消。清单为空时只需确认完成。任务状态与时段变更一起保存。共享任务在服务端按 BR09 复核当前写权限和任务版本。仍有权限的成员遇到版本冲突时可以查看差异，核对后按当前版本重新提交。

若确认未写入，保留原选择以便重试。若客户端只知道响应超时，用同一操作标识和原内容重试。服务端按操作者、任务和操作标识串行处理结果查询与首次保存。重复请求等待同一操作处理完毕，权限仍有效且已有保存结果时直接返回该结果。仍需写入的请求才校验基准版本，另一个操作提交旧版本时进入冲突处理。

![完成任务并处理本人时段](analysis/previews/completion-sequence.png)

[打开 Mermaid 图源](analysis/completion-sequence.mmd)

### 更新本人剩余估时

在 UC-08 的另一条路径中，任务仍未完成且本人有权访问时，只保存本人对该任务的剩余分钟。需要调整后续时段时，沿用 [UC-06/07 的排期流程](#为同一任务安排私人时段)，仅更新选中的本人时段。

![更新本人剩余估时](analysis/previews/remaining-estimate-sequence.png)

[打开 Mermaid 图源](analysis/remaining-estimate-sequence.mmd)

### 外部候选核对与确认

[UC-03](../requirements/srs.md#uc-03-核对群消息提取候选) 只处理用户核对后的已选消息文本，[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业) 在授权范围内只读获取作业。按[自动获取评审方案](../requirements/review-proposals.md#外部来源自动获取)，首次配置 Canvas Token 和授权课程后由软件按同步时机读取变更。授权群聊的新消息由接收组件送入绑定工作区，软件在本地初筛。发送给外部 AI 前仍要展示接收方和拟发送文本并由用户确认。两条入口均接回原候选核对流程。

走查时，只做一次配置，之后在选定课程发布作业并修改截止日期，再在已绑定群中分别发送一条作业通知和一条闲聊。全程不点手动拉取，核对新作业出现待核对候选、改期出现字段差异、作业通知进入候选而闲聊不生成候选。比较群消息收到时与用户确认发送后的外部 AI 请求记录。重复确认同一 Canvas 作业只产生一条正式任务，来源撤回时仍可使用原任务及其状态。

补走查 [UC-03](../requirements/srs.md#uc-03-核对群消息提取候选) 的异步取消。先记下候选列表和正式任务，再选一条已授权消息并确认发送。确认请求已经发出，在 AI 返回前取消这次提取，然后让该请求返回结果。软件应丢弃迟到结果，候选列表和已有候选字段保持原值，正式任务数量和内容保持原值。

![外部候选核对与确认](analysis/previews/intake-confirmation-sequence.png)

[打开 Mermaid 图源](analysis/intake-confirmation-sequence.mmd)

### 成员撤权与个人时段保留

[UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问) 撤回项目读写和附件访问权限后，相关个人时段按 [UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排) 和 BR12 脱链。走查成员离线时被移除的情况：原会话立即失去在线访问权，Windows 重连明确获知撤权后清理项目数据，本人时段仅保留起止时间和本人备注。

Android 走查时，让成员打开项目详情，所有者将其移除。成员刷新并收到明确失权结果后，原项目内容收起，页面显示「你已无权访问此项目」和「返回工作区列表」。返回后可打开其他已授权工作区。另走查断网和请求超时，预期先看到连接提示，待恢复连接并确认失权后才显示撤权提示。

补走查 [UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排) 的双项目场景。让同一成员在 A、B 两个项目各保存一条待同步操作和一个本人时段，离线期间只撤回 A 的权限。Windows 重连确认 A 失权后，检查队列只清理 A 的待同步操作，A 的本人时段仍保留起止和个人备注，并解除项目关联。B 的操作仍可补传，B 的时段仍保有原任务关联，个人日程也可正常打开。

![成员撤权与个人时段保留](analysis/previews/membership-revocation-sequence.png)

[打开 Mermaid 图源](analysis/membership-revocation-sequence.mmd)

### 桌面离线保存与重连同步

[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步) 区分权限暂不可核实、版本冲突和明确撤权。[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) 可用同一操作重试验证一次生效。走查桌面已保存但响应丢失的场景，恢复后补传或重试原操作，同账号 Android 按 [UC-14](../requirements/srs.md#uc-14-处理-android-在线日常操作) 在线刷新已确认版本。

- **放弃或确认合并** B 基于共享任务的旧版本离线修改，A 先在线保存。B 重连看到差异后，从同一初始状态分别走两条路径。放弃时采用 A 已保存的版本，队列只移除 B 的这次操作，下次重连也不再提交它。确认合并时，核对新操作以 B 刚看到的服务端版本为基准。模拟合并保存成功但响应丢失，沿用该次合并的标识和内容重试三次，最终仅增加一个已确认版本。若从核对到提交期间服务端又保存了新版本，重新展示差异供 B 核对。
- **权限未确认** B 第一次重连时让权限查询超时，检查队列仍保留原标识、内容和基准版本，服务端未收到这次写入。分别模拟下次明确有权和明确撤权。有权时按原操作补传并继续校验版本，确认撤权时只停止补传并清理受限项目的记录。

![桌面离线保存与重连同步](analysis/previews/offline-sync-sequence.png)

[打开 Mermaid 图源](analysis/offline-sync-sequence.mmd)

### 资料访问与附件版本

[UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务) 的关联资料及 [UC-16](../requirements/srs.md#uc-16-管理附件版本与授权下载) 的版本读取和写入均受当前权限约束。上传 B 中断时从原入口下载 A；B 成功后恢复 A，核对当前版本内容与 A 相同且原 A、B 都留在历史中。撤权后用原入口再次请求，核对服务端拒绝返回附件。

按 [FR-R03](../requirements/srs.md#fr-r03) 和 [FR-R05](../requirements/srs.md#fr-r05) 检查上传期间的权限变化。先确认 A 为当前版本，让有编辑权限的成员开始上传 B，传输期间撤回该成员的权限。B 传输完成后，服务端应在发布前复核权限并拒绝发布 B。使用另一名仍有权的成员刷新，确认当前版本仍为 A，历史列表没有增加 B，原有历史版本可正常读取。

![资料访问与附件版本](analysis/previews/attachment-version-sequence.png)

[打开 Mermaid 图源](analysis/attachment-version-sequence.mmd)

### 工作区概览与日程查询

[UC-24](../requirements/srs.md#uc-24-查看工作区概览) 从概览、日程和全局列表打开同一记录，[UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程) 按用户时区显示日、周视图。从概览改一项任务的状态，再从全局列表打开核对。

按 [FR-W02](../requirements/srs.md#fr-w02) 用只有项目权限的账号打开已关联私有课程的项目。检查概览响应中的课程部分只有占位，课程标识、名称、简介和链接均未返回。再检查界面只显示不可点击的「私有课程」，键盘或鼠标均无法从占位进入课程，仍有权访问的项目记录可正常打开。

![工作区概览与日程查询](analysis/previews/workspace-overview-sequence.png)

[打开 Mermaid 图源](analysis/workspace-overview-sequence.mmd)

## 第 4 课走查结论

2026 年 12 月 4 日，项目组全体成员参加走查并确认以下两项规则。[归档任务 #47](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/47)

| 走查事项 | 确认结论与理由 | 场景预期 |
| --- | --- | --- |
| FR-S07 · 完成清单中的执行中时段 | 清单列出本人在该任务上正在执行的时段，保存时保留已执行的部分，释放完成后的时间。保留或取消的选择适用于未来时段。 | 本人安排为 14:00–15:00，14:30 完成任务后保留 14:00–14:30。若关闭确认框或整次保存失败，仍为 14:00–15:00。 |
| FR-T02 · 恢复已完成任务 | 恢复成功统一回到“待办”，表示任务可以重新安排。再次开始执行时再切换到“进行中”。 | 原为“进行中”的任务完成后再恢复，显示“待办”。若恢复未写入，仍显示“已完成”。 |
