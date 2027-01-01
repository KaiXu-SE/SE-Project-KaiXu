# KaiXu 需求与设计变更登记表

**2026-12-31 评审稿** · [迭代计划](iteration-plan.md) · [开发任务分解](development-backlog.md) · [需求追溯矩阵](../requirements/traceability-matrix.md)

本表把 12 项变更按目标版本归类。7 项已有 Issue，其中 6 项待评审，1 项已关闭但结论待补。其余 5 项仅登记拟讨论的问题。日期为本次汇总时间，各项提出、审批和合入时间以 GitHub 记录为准。

## 如何核对一项变更

以 **D02** 为例，[#94](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/94) 记录待评审的规则，[现有数据库设计](../design/database.md)已定义系列与原日期的匹配关系。本次需确认单次例外对日程、冲突和提醒的影响。评审人可以从下表打开相关用例，再查看 [T09](development-backlog.md#t09) 的联调依赖。共享事件、课表导入分别在 M2、M3 复验。

- **编号**：D 加两位数字表示变更，例如 D02。原迭代计划的 D2 指 D 轮第 2 项工作。编号一经引用就保留，按实际需要建单，后续变更顺延。
- **责任**：主责人整理方案和影响范围。未建单项为建议分工。评审人按[变更模板](../../.github/ISSUE_TEMPLATE/04-change-request.md)在 Issue 中记录决定、理由、确认人和适用版本。
- **范围**：变更获批前，仍以现行 [SRS](../requirements/srs.md) 和[架构设计](../design/architecture.md)为验收依据。表中只列代表任务，完整依赖见开发任务分解的「变更前置」列。

## M1 · Windows 本地工作区与日程

| 编号与主题 | 需要确认的规则 | 主责 | 需求与用例 | 关联任务举例 | Issue 与进展 |
| --- | --- | --- | --- | --- | --- |
| <a name="d01"></a>**D01** 本地数据模型与升级 | 升级后如何保留任务、估时、工作区的关联？升级中断后从哪里恢复？ | CAPTCHA-Ma | FR-W01、FR-T01、NFR-R06<br>[UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | [T02](development-backlog.md#t02)、[T04](development-backlog.md#t04)、[T05](development-backlog.md#t05) | [#93](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/93) 已关闭，[#104](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/104) 已合入，结论待补 |
| <a name="d02"></a>**D02** 周期事件的单次改期与取消 | 沿用系列和原定日期定位课次。跨周改期、取消和修改后续时，哪些课次参与展示、冲突计算和提醒？ | 2637321927 | FR-S01、FR-S02、FR-S05、FR-S11<br>[UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期)、[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表) | [T09](development-backlog.md#t09)、[T11](development-backlog.md#t11)、[T23](development-backlog.md#t23)、[T31](development-backlog.md#t31) | [#94](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/94) 待评审 |

**D01 的记录差异**　[#93](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/93) 正文仍写「待评审」，关联的 [#104](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/104) 已获批准并合入。请主责人核对原始评审依据，补充决定和合入记录。缺少原始决定时标明待复核。

## M2 · 账号、同步与项目协作

| 编号与主题 | 需要确认的规则 | 主责 | 需求与用例 | 关联任务举例 | Issue 与进展 |
| --- | --- | --- | --- | --- | --- |
| <a name="d03"></a>**D03** 完成任务与同步回执 | 客户端如何区分请求未送达、已写入但响应丢失、版本冲突，避免重试产生重复记录？ | 2637321927 | FR-C08、FR-S07、FR-X03–06、NFR-R03<br>[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | [T14](development-backlog.md#t14)、[T18](development-backlog.md#t18)、[T19](development-backlog.md#t19) | [#95](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/95) 待评审 |
| <a name="d04"></a>**D04** 访客数据导入 | 登录切换空间时，怎样防止误传本机记录？M2 保留显式导入还是申请延期？ | CNnx686 | FR-X01、NFR-R06<br>[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | [T15](development-backlog.md#t15)、[T16](development-backlog.md#t16)、[T17](development-backlog.md#t17)、[T28](development-backlog.md#t28) | 未建单 |
| <a name="d05"></a>**D05** Android 离线权限 | 断网后能否临时编辑本人任务？若允许，如何处理过期、换号、撤权及重连？ | 2637321927 | FR-X02–06、NFR-S05、NFR-U04<br>[UC-14](../requirements/srs.md#uc-14-处理-android-在线日常操作)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数) | [T26](development-backlog.md#t26)、[T28](development-backlog.md#t28)、[T35](development-backlog.md#t35) | [#96](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/96) 待评审 |

**两项会影响 M2 验收的决定**　[当前 M2](https://github.com/KaiXu-SE/SE-Project-KaiXu/milestone/2)要求确认后导入访客数据，Android 断网后收起业务视图。D04 若保留导入，[#37](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/37) 与 T17 应验证预览、取消、关联保留和中断重试。若批准延期，记录复审时间并同步修改验收条目。D05 提出的 7 天离线窗口尚待评审，T26 以最终批准范围为准。

## M3 · 外部接入、资料与全量验收

| 编号与主题 | 需要确认的规则 | 主责 | 需求与用例 | 关联任务举例 | Issue 与进展 |
| --- | --- | --- | --- | --- | --- |
| <a name="d06"></a>**D06** 被引用资料的删除 | 删除资料会影响其他任务。能否在不泄露无权查看的引用时阻止删除？ | CAPTCHA-Ma | BR10、FR-R02/03<br>[UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | [T32](development-backlog.md#t32)、[T37](development-backlog.md#t37) | 未建单 |
| <a name="d07"></a>**D07** 附件与版本存储 | 附件正文与版本指针分开存储时，上传中断和备份恢复如何保证版本一致？ | CNnx686 | FR-R04–06、NFR-R04<br>[UC-16](../requirements/srs.md#uc-16-管理附件版本与授权下载)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | [T33](development-backlog.md#t33) | 未建单 |
| <a name="d08"></a>**D08** 工作区与多来源绑定 | 同一课程或群组关联多个工作区时，更新、提醒与未读状态如何隔离？ | CNnx686 | FR-I01–06、NFR-P05<br>[UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业) | [T29](development-backlog.md#t29)、[T41](development-backlog.md#t41)、[T30](development-backlog.md#t30) | 未建单 |
| <a name="d09"></a>**D09** 群消息读取和 AI 提取 | 读取消息与向模型发送内容如何分别授权？撤回授权后如何处理在途结果？ | CAPTCHA-Ma | FR-I07、NFR-S04、NFR-A01/02/04/05<br>[UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | [T36](development-backlog.md#t36) | 未建单 |
| <a name="d10"></a>**D10** 课表格式与导入预览 | 如何映射周次、时区和课次标识，防止重复导入时再次建课？ | tewrabbit | FR-I08、FR-S11<br>[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表) | [T31](development-backlog.md#t31)、[T42](development-backlog.md#t42)、[T34](development-backlog.md#t34) | [#100](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/100) 待评审 |
| <a name="d11"></a>**D11** 专注会话与达标计算 | 是否允许直接从任务启动及手动暂停？如何排除断线和暂停时间，避免重复结算？ | 2637321927 | FR-X07、NFR-U04<br>[UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数) | [T35](development-backlog.md#t35) | [#97](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/97) 待评审 |
| <a name="d12"></a>**D12** 周排程调整与重算 | 怎样保留用户锁定的时段，并在确认草案前识别新冲突？ | tewrabbit | FR-S09/10<br>[UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案) | [T34](development-backlog.md#t34) | [#101](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/101) 待评审 |

**候选范围**　[#61](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/61) 跟踪 Android 快速录入、手动暂停等候选功能。已批准的课表导入和在线计时仍按原用例验收。未获确认的扩展不得计入已交付功能。

## 如何更新记录

1. 主责人先检查同一事项是否已有 Issue。需变更基线时，用 `type:change` 提出原约定、调整理由、影响范围和验收样例，回填真实链接。
2. 按评审结论更新本表。部分接受时分开列出保留项和延期项。未接受的部分保留理由并调整相关 T 的范围。
3. 按批准范围更新规约、模型、故事、测试和追溯关系。在 Issue 中关联 PR、合入提交与未完成事项。每次关闭前核对实施检查，后续实测记录随对应版本归档。
