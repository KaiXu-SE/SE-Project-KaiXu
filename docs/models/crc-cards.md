# KaiXu 分析类 CRC 卡

每张卡记录类名、职责和协作者，并链接到对应的 SRS 需求、用例和领域类图。跨图出现的同名类共用一张卡。

[分析模型索引](analysis-draft.md) · [SRS](../requirements/srs.md) · [需求追溯矩阵](../requirements/traceability-matrix.md)

涉及 Android 快速录入、课表输入规范、番茄钟手动暂停、Canvas 自动拉取和群消息自动接收的候选方案，沿用 [Issue #61 的评审状态](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/61)。CRC 卡按现行 SRS 记录已确认的职责。

## CRC 卡索引

| 领域 | 分析类 |
| --- | --- |
| 个人任务与排期 | [工作区](#工作区)、[任务](#任务)、[固定事件](#固定事件)、[学生用户](#学生用户)、[个人工作时段](#个人工作时段)、[个人剩余估时](#个人剩余估时)、[个人可用时段](#个人可用时段)、[排程草案](#排程草案)、[建议时段](#建议时段)、[私人专注记录](#私人专注记录) |
| 项目与成员资格 | [课程工作区](#课程工作区)、[项目工作区](#项目工作区)、[KaiXu 账号](#kaixu-账号)、[桌面本地数据空间](#桌面本地数据空间)、[同步变更](#同步变更)、[项目成员关系](#项目成员关系)、[项目邀请](#项目邀请) |
| 资料、引用与附件 | [工作区资料](#工作区资料)、[资料引用](#资料引用)、[附件版本](#附件版本) |
| 外部事项与课表导入 | [来源授权](#来源授权)、[来源记录](#来源记录)、[待确认候选](#待确认候选)、[课表导入批次](#课表导入批次)、[课表预览项](#课表预览项) |

## 个人任务与排期

### 工作区

- **职责**　管理名称和归档状态，归集任务和固定事件，提供概览与恢复入口。
- **协作者**　[任务](#任务)、[固定事件](#固定事件)、[工作区资料](#工作区资料)、[课程工作区](#课程工作区)、[项目工作区](#项目工作区)
- **需求**　[FR-W01](../requirements/srs.md#fr-w01)、[FR-W03](../requirements/srs.md#fr-w03)、[FR-W05](../requirements/srs.md#fr-w05)、[FR-W06](../requirements/srs.md#fr-w06)
- **用例**　[UC-01](../requirements/srs.md#uc-01-管理课程与项目工作区)、[UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)、[项目与成员资格](analysis/project-membership.mmd)、[资料、引用与附件](analysis/workspace-resources.mmd)

### 任务

- **职责**　保存标题、可选归属、截止项和估时。管理状态、前置依赖及共享任务的负责人和阻碍。
- **协作者**　[工作区](#工作区)、[个人工作时段](#个人工作时段)、[个人剩余估时](#个人剩余估时)、[项目成员关系](#项目成员关系)、[资料引用](#资料引用)、[待确认候选](#待确认候选)
- **需求**　[FR-T01](../requirements/srs.md#fr-t01)、[FR-T02](../requirements/srs.md#fr-t02)、[FR-T04](../requirements/srs.md#fr-t04)、[FR-C04](../requirements/srs.md#fr-c04)、[FR-S09](../requirements/srs.md#fr-s09)
- **用例**　[UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-06](../requirements/srs.md#uc-06-将任务安排到多个私人时段)、[UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案)、[UC-25](../requirements/srs.md#uc-25-查看和汇报共享进度)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)、[项目与成员资格](analysis/project-membership.mmd)、[资料、引用与附件](analysis/workspace-resources.mmd)、[外部事项与课表导入](analysis/external-intake.mmd)

### 固定事件

- **职责**　记录不可随任务排期移动的事件及其起止时间。共同事件记录修改信息和版本。
- **协作者**　[工作区](#工作区)、[学生用户](#学生用户)、[项目工作区](#项目工作区)、[课表预览项](#课表预览项)、[待确认候选](#待确认候选)
- **需求**　[FR-S01](../requirements/srs.md#fr-s01)、[FR-S02](../requirements/srs.md#fr-s02)、[FR-C05](../requirements/srs.md#fr-c05)、[FR-C07](../requirements/srs.md#fr-c07)、[FR-S11](../requirements/srs.md#fr-s11)
- **用例**　[UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)、[项目与成员资格](analysis/project-membership.mmd)、[外部事项与课表导入](analysis/external-intake.mmd)

### 学生用户

- **职责**　设置本人时区，查看和管理自己的日程，并在获授权的工作区内协作。
- **协作者**　[KaiXu 账号](#kaixu-账号)、[个人工作时段](#个人工作时段)、[个人剩余估时](#个人剩余估时)、[项目成员关系](#项目成员关系)、[课表导入批次](#课表导入批次)
- **需求**　[FR-S02](../requirements/srs.md#fr-s02)、[FR-C06](../requirements/srs.md#fr-c06)、[FR-X01](../requirements/srs.md#fr-x01)、[FR-I08](../requirements/srs.md#fr-i08)
- **用例**　[UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)、[项目与成员资格](analysis/project-membership.mmd)、[外部事项与课表导入](analysis/external-intake.mmd)

### 个人工作时段

- **职责**　管理本人的安排起止和备注。可调整或取消单个时段，完成时按规则截短执行中时段。
- **协作者**　[学生用户](#学生用户)、[任务](#任务)、[私人专注记录](#私人专注记录)、[建议时段](#建议时段)
- **需求**　[FR-S03](../requirements/srs.md#fr-s03)、[FR-S04](../requirements/srs.md#fr-s04)、[FR-S07](../requirements/srs.md#fr-s07)、[FR-C11](../requirements/srs.md#fr-c11)
- **用例**　[UC-06](../requirements/srs.md#uc-06-将任务安排到多个私人时段)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期)、[UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)

### 个人剩余估时

- **职责**　按学生与任务保存剩余分钟，供用户修改后续排期和生成建议。
- **协作者**　[学生用户](#学生用户)、[任务](#任务)、[排程草案](#排程草案)
- **需求**　[FR-S08](../requirements/srs.md#fr-s08)、[FR-S09](../requirements/srs.md#fr-s09)
- **用例**　[UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)

### 个人可用时段

- **职责**　保存本人可用于执行任务的起止时间，供规则排程筛选。
- **协作者**　[学生用户](#学生用户)、[排程草案](#排程草案)
- **需求**　[FR-S09](../requirements/srs.md#fr-s09)
- **用例**　[UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)

### 排程草案

- **职责**　根据可用时间、固定事件、剩余估时及任务依赖生成建议，记录无法安排的原因与差异，接受确认或取消。
- **协作者**　[学生用户](#学生用户)、[任务](#任务)、[固定事件](#固定事件)、[个人剩余估时](#个人剩余估时)、[个人可用时段](#个人可用时段)、[建议时段](#建议时段)
- **需求**　[FR-S09](../requirements/srs.md#fr-s09)、[FR-S10](../requirements/srs.md#fr-s10)
- **用例**　[UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)

### 建议时段

- **职责**　表示草案建议的起止时间与任务，需要改排时定位原工作时段，供用户选定。
- **协作者**　[排程草案](#排程草案)、[任务](#任务)、[个人工作时段](#个人工作时段)
- **需求**　[FR-S09](../requirements/srs.md#fr-s09)、[FR-S10](../requirements/srs.md#fr-s10)
- **用例**　[UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)

### 私人专注记录

- **职责**　记录本人的计时会话、有效时长和达标结果。断网暂停累计，重连核对原会话。手动暂停、继续及暂停时结算属于 #61 待评审分支。
- **协作者**　[学生用户](#学生用户)、[个人工作时段](#个人工作时段)
- **需求**　[FR-X07](../requirements/srs.md#fr-x07)、[NFR-S03](../requirements/srs.md#nfr-s03)
- **用例**　[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟)
- **类图**　[个人任务与排期](analysis/personal-planning.mmd)

## 项目与成员资格

### 课程工作区

- **职责**　归集一门课的事项，按当前访问权限展示其关联项目，并支持课表课程匹配。
- **协作者**　[工作区](#工作区)、[项目工作区](#项目工作区)、[课表预览项](#课表预览项)
- **需求**　[FR-W02](../requirements/srs.md#fr-w02)、[FR-W05](../requirements/srs.md#fr-w05)、[FR-I08](../requirements/srs.md#fr-i08)
- **用例**　[UC-01](../requirements/srs.md#uc-01-管理课程与项目工作区)、[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)、[外部事项与课表导入](analysis/external-intake.mmd)

### 项目工作区

- **职责**　设置共享范围，管理项目所有权、成员关系及邀请，维护项目与课程的可选关联。
- **协作者**　[工作区](#工作区)、[课程工作区](#课程工作区)、[学生用户](#学生用户)、[项目成员关系](#项目成员关系)、[项目邀请](#项目邀请)
- **需求**　[FR-W02](../requirements/srs.md#fr-w02)、[FR-C03](../requirements/srs.md#fr-c03)、[FR-C10](../requirements/srs.md#fr-c10)
- **用例**　[UC-01](../requirements/srs.md#uc-01-管理课程与项目工作区)、[UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问)、[UC-18](../requirements/srs.md#uc-18-交接所有权并管理项目生命周期)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)

### KaiXu 账号

- **职责**　提供登录身份和退出入口，使各账号只访问自身数据空间及获授权的记录。
- **协作者**　[学生用户](#学生用户)、[桌面本地数据空间](#桌面本地数据空间)
- **需求**　[FR-X01](../requirements/srs.md#fr-x01)、[FR-X06](../requirements/srs.md#fr-x06)
- **用例**　[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-14](../requirements/srs.md#uc-14-处理-android-在线日常操作)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)

### 桌面本地数据空间

- **职责**　按访客或账号隔离桌面数据、缓存和草稿，经确认后导入访客数据。保存所属账号的待同步操作。
- **协作者**　[KaiXu 账号](#kaixu-账号)、[同步变更](#同步变更)
- **需求**　[FR-X01](../requirements/srs.md#fr-x01)、[FR-X04](../requirements/srs.md#fr-x04)、[FR-X05](../requirements/srs.md#fr-x05)、[FR-X06](../requirements/srs.md#fr-x06)
- **用例**　[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)

### 同步变更

- **职责**　记录操作标识、基准版本、变更内容和同步状态，支持重试与冲突核对。
- **协作者**　[桌面本地数据空间](#桌面本地数据空间)、[任务](#任务)、[固定事件](#固定事件)、[项目成员关系](#项目成员关系)
- **需求**　[FR-X04](../requirements/srs.md#fr-x04)、[FR-X05](../requirements/srs.md#fr-x05)、[FR-X06](../requirements/srs.md#fr-x06)、[FR-C08](../requirements/srs.md#fr-c08)、[NFR-R03](../requirements/srs.md#nfr-r03)
- **用例**　[UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)

### 项目成员关系

- **职责**　记录项目中的角色和资格状态，参与共享访问校验、指派、退出与撤权。
- **协作者**　[学生用户](#学生用户)、[项目工作区](#项目工作区)、[项目邀请](#项目邀请)、[任务](#任务)
- **需求**　[FR-C01](../requirements/srs.md#fr-c01)、[FR-C02](../requirements/srs.md#fr-c02)、[FR-C04](../requirements/srs.md#fr-c04)、[FR-C09](../requirements/srs.md#fr-c09)、[FR-C10](../requirements/srs.md#fr-c10)
- **用例**　[UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问)、[UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-18](../requirements/srs.md#uc-18-交接所有权并管理项目生命周期)、[UC-25](../requirements/srs.md#uc-25-查看和汇报共享进度)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)

### 项目邀请

- **职责**　记录有效期与接受状态。处理接受、撤销和过期，成功时建立或复用有效成员关系。
- **协作者**　[项目工作区](#项目工作区)、[项目成员关系](#项目成员关系)、[学生用户](#学生用户)
- **需求**　[FR-C01](../requirements/srs.md#fr-c01)、[FR-C09](../requirements/srs.md#fr-c09)
- **用例**　[UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问)
- **类图**　[项目与成员资格](analysis/project-membership.mmd)

## 资料、引用与附件

### 工作区资料

- **职责**　管理工作区内的链接、正文及可访问的附件版本，删除前展示受影响的引用。
- **协作者**　[工作区](#工作区)、[资料引用](#资料引用)、[附件版本](#附件版本)
- **需求**　[FR-R01](../requirements/srs.md#fr-r01)、[FR-R02](../requirements/srs.md#fr-r02)、[FR-R03](../requirements/srs.md#fr-r03)
- **用例**　[UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-16](../requirements/srs.md#uc-16-管理附件版本与授权下载)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览)
- **类图**　[资料、引用与附件](analysis/workspace-resources.mmd)

### 资料引用

- **职责**　建立或解除任务与同工作区资料之间的关联。解除引用后，任务和资料仍可独立访问。
- **协作者**　[任务](#任务)、[工作区资料](#工作区资料)
- **需求**　[FR-R02](../requirements/srs.md#fr-r02)、[FR-R03](../requirements/srs.md#fr-r03)
- **用例**　[UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)
- **类图**　[资料、引用与附件](analysis/workspace-resources.mmd)

### 附件版本

- **职责**　记录版本号、上传者和时间，供有权用户下载。从历史内容恢复时创建一个新版本。
- **协作者**　[工作区资料](#工作区资料)、[学生用户](#学生用户)
- **需求**　[FR-R03](../requirements/srs.md#fr-r03)、[FR-R04](../requirements/srs.md#fr-r04)、[FR-R05](../requirements/srs.md#fr-r05)、[FR-R06](../requirements/srs.md#fr-r06)
- **用例**　[UC-16](../requirements/srs.md#uc-16-管理附件版本与授权下载)
- **类图**　[资料、引用与附件](analysis/workspace-resources.mmd)

## 外部事项与课表导入

### 来源授权

- **职责**　记录外部账号与获准读取范围，并处理授权撤销和重新授权。
- **协作者**　[学生用户](#学生用户)、[来源记录](#来源记录)
- **需求**　[FR-I01](../requirements/srs.md#fr-i01)、[FR-I06](../requirements/srs.md#fr-i06)、[NFR-S04](../requirements/srs.md#nfr-s04)
- **用例**　[UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)
- **类图**　[外部事项与课表导入](analysis/external-intake.mmd)

### 来源记录

- **职责**　保留来源类型、作用域、稳定标识、链接与版本，供候选去重和来源变化核对。
- **协作者**　[来源授权](#来源授权)、[待确认候选](#待确认候选)
- **需求**　[FR-I02](../requirements/srs.md#fr-i02)、[FR-I04](../requirements/srs.md#fr-i04)、[FR-I05](../requirements/srs.md#fr-i05)、[FR-I06](../requirements/srs.md#fr-i06)
- **用例**　[UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)
- **类图**　[外部事项与课表导入](analysis/external-intake.mmd)

### 待确认候选

- **职责**　暂存候选字段与核对状态，供用户比较、确认或忽略。确认后按核定类型生成或更新正式记录。
- **协作者**　[来源记录](#来源记录)、[任务](#任务)、[固定事件](#固定事件)、[学生用户](#学生用户)
- **需求**　[FR-I02](../requirements/srs.md#fr-i02)、[FR-I03](../requirements/srs.md#fr-i03)、[FR-I04](../requirements/srs.md#fr-i04)、[FR-I05](../requirements/srs.md#fr-i05)
- **用例**　[UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)
- **类图**　[外部事项与课表导入](analysis/external-intake.mmd)

### 课表导入批次

- **职责**　组织一次导入的预览项，经确认一起写入课程与固定事件，保存失败时保留预览以供重试。
- **协作者**　[学生用户](#学生用户)、[课表预览项](#课表预览项)、[课程工作区](#课程工作区)、[固定事件](#固定事件)
- **需求**　[FR-I08](../requirements/srs.md#fr-i08)、[FR-S11](../requirements/srs.md#fr-s11)
- **用例**　[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表)
- **类图**　[外部事项与课表导入](analysis/external-intake.mmd)

### 课表预览项

- **职责**　展示课程匹配、上课起止和周期日期，确认后将该条安排关联到相应课程及实际固定事件。
- **协作者**　[课表导入批次](#课表导入批次)、[课程工作区](#课程工作区)、[固定事件](#固定事件)
- **需求**　[FR-I08](../requirements/srs.md#fr-i08)、[FR-S11](../requirements/srs.md#fr-s11)
- **用例**　[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表)
- **类图**　[外部事项与课表导入](analysis/external-intake.mmd)
