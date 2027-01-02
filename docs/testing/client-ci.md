# Windows 客户端测试 · T03

[任务 #124](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/124) · [工作流](../../.github/workflows/client-ci.yml) · [A 轮记录](../iterations/m1-a.md)

推送与发往 main 的 PR 分别触发检查。Windows 环境使用 Temurin 21 和仓内 Gradle Wrapper，首次运行需联网。两个作业独立执行，任一失败不会取消另一项。现有 `docs-check` 继续独立运行。

| 检查名 | 在 apps/client 执行 | JUnit 结果目录 |
| --- | --- | --- |
| shared-jvm | `.\gradlew.bat :shared:jvmTest --no-daemon --stacktrace` | shared/build/test-results/jvmTest |
| desktop-jvm | `.\gradlew.bat :desktopApp:test --no-daemon --stacktrace` | desktopApp/build/test-results/test |

在 Actions 中打开相应事件的运行记录，核对检查名、被测提交与测试数量。PR 事件可能测试临时合并提交，应分别保存 PR 头提交与运行 SHA。测试失败后仍尝试收集 XML 和 HTML。缺少测试结果、全部跳过或存在失败均不能通过。编译或环境失败时查看对应步骤日志。报告名称包含检查名、运行 SHA 和重跑序号，保留 14 天，签收前及时归档。

## 复验步骤

1. 在一次测试 PR 上分别记录推送与 PR 的两项结果，下载报告并对照摘要。
2. 仅在验证分支让一项测试断言失败。检查对应任务标红、失败报告可读、另一模块仍执行。观察合并区是否明确列为必需检查。
3. 同一 PR 恢复断言，核对新提交通过并保留旧运行证据。未配置必需检查时记录待管理员核实，不以红灯代替阻断证明。

## 工具与许可

维护人 CNnx686。以下 GitHub Actions 按 MIT 许可直接调用，不修改或随客户端分发。工作流只申请仓库内容读取权限。JDK 仅用于构建和测试，发行包另按[组件许可清单](../governance/components-and-dependencies.md)核实。

- [checkout v7.0.1](https://github.com/actions/checkout/blob/3d3c42e5aac5ba805825da76410c181273ba90b1/LICENSE) 检出被测版本，不持久化 Git 凭据。
- [setup-java v6.3.0](https://github.com/actions/setup-java/blob/d1374f8ac74474200d16ef8ecee22c7ae7a51880/LICENSE) 配置 JDK 与 Gradle 依赖缓存。
- [upload-artifact v7.0.2](https://github.com/actions/upload-artifact/blob/cf430e030ddbb5b0abf93d22962f4752f3646cd9/LICENSE) 归档模块测试报告。
