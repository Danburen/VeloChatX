# 为 VeloChatX 做贡献

感谢你有兴趣改进 VeloChatX！欢迎提交 Bug 报告、功能建议、文档修正和 Pull Request。

[English](CONTRIBUTING.md)

## 提交 Issue

在创建 Issue 之前，请先搜索[已有 Issue](https://github.com/Danburen/VeloChatX/issues)，避免重复提交。

请在标题中添加前缀，方便分类和筛选：

- `[Bug]`：Bug 和崩溃问题
- `[Feature]`：新功能和改进建议
- `[Docs]`：文档问题
- `[Question]`：使用问题

示例：

```text
[Bug] 私聊消息中的颜色代码被移除
[Feature] 支持 Discord Webhook 通知
```

### Bug 报告

```markdown
**Bug 描述**
请清晰简洁地描述这个 Bug。

**复现步骤**
1. 使用 '...' 加入 Velocity 代理服务器
2. 执行 '...'
3. 出现错误

**期望行为**
请清晰简洁地描述你期望发生的结果。

**截图与日志**
如果适用，请添加截图或粘贴相关日志。请先移除敏感信息。

**补充信息**
请添加关于该问题的其他信息，例如 VeloChatX 版本、Velocity 版本、相关配置片段或其他已安装的插件。
```

### 功能建议

```markdown
**这个功能请求是否与某个问题有关？请描述。**
请清晰简洁地描述问题所在，例如：我总是在 [...] 时感到很困扰。

**你希望如何解决？**
请清晰简洁地描述你希望实现的效果。

**你考虑过哪些替代方案？**
请清晰简洁地描述你考虑过的其他解决方案或功能。

**补充信息**
请在此添加关于功能请求的其他信息或截图。
```

## 开发

VeloChatX 需要 **Java 25**。

1. Fork 本仓库并克隆你的 Fork。
2. 从 `main` 分支创建新的分支。
3. 修改代码。
4. 构建并测试你的修改：

   ```bash
   ./gradlew test
   ./gradlew build
   ```

   Windows：

   ```powershell
   .\gradlew.bat test
   .\gradlew.bat build
   ```

插件 jar 会生成在 `build/libs/` 目录下。

如果修改了出厂配置模板的语义内容（键、结构、类型或默认值），需要同时递增对应的 `config-version`；仅注释或格式变化无需递增。`./gradlew verifyConfigVersions` 会对比上一个发布 tag 检查这一点（会尽量从远程拉取最新 tag，失败时回退到本地 tag），`./gradlew build` 也会自动执行该检查。

## 分支命名

分支命名与提交信息使用相同的前缀类型，后面接简短的 kebab-case 描述：

```text
feat/chat-placeholders
fix/color-code-parsing
docs/build-instructions
refactor/rpc-services
chore/update-dependencies
```

## 提交信息

VeloChatX 遵循 [Conventional Commits](https://www.conventionalcommits.org/zh-hans/v1.0.0/) 规范：

```text
<type>(<scope>): <description>
```

常用类型：

- `feat`：新功能
- `fix`：Bug 修复
- `docs`：文档修改
- `refactor`：既不修复 Bug 也不添加新功能的代码重构
- `test`：添加或更新测试
- `chore`：维护性工作
- `perf`：性能优化
- `build`：构建系统或依赖变更

`scope` 为可选部分，用于说明受影响的模块，例如 `chat`、`config`、`i18n`、`remote`、`server` 或 `build`。

示例：

```text
feat(i18n): add Spanish translation
fix(config): handle missing channel in legacy server bindings
docs(readme): update build instructions
refactor(remote): simplify RPC service registration
```

描述应简短，使用祈使语气，结尾不加句号。破坏性变更请使用 `!` 或 `BREAKING CHANGE:` footer：

```text
feat(config)!: remove deprecated server binding format
```

## Pull Request

- 每个 Pull Request 尽量只聚焦一项修改。
- **语言：** PR 标题和描述建议优先使用英文；确需使用中文时请保持描述清晰完整。
- **必须关联已有 Issue：** 修复 Bug 或增加功能前，请先查找或创建对应的 Issue，并在 PR 描述中使用 `Fixes #123`（Bug 修复）或 `Closes #123`（新功能）关联该 Issue，同时简要说明新增了什么功能或修复了什么问题。没有对应 Issue 的修复/功能 PR 可能不会被合并。
- **参考文档：** 在描述中链接或说明相关文档、配置段落或截图；如果改变了行为、配置或平台能力，请同步更新中英文文档。
- **必须本地验证：** 提交 PR 前必须在本地测试，并在 PR 描述中包含验证表格。至少保证 `compileJava`、`test`、`build` 全部通过；如与本次修改相关，可补充其他检查（例如 `./gradlew verifyConfigVersions` 或文档构建）。

  请使用 PR 模板并填写实际执行的命令和结果：

  ```markdown
  # Verification
  | Check | Result |
  | --- | --- |
  | `./gradlew compileJava` | PASS |
  | `./gradlew test` | PASS |
  | `./gradlew build` | PASS |
  ```

  Windows 请将 `./gradlew` 替换为 `.\gradlew.bat`。不要遗漏未通过的检查或不做说明。
- 如有需要，附上截图、配置示例或命令输出。
- 中文 PR 模板位于 `.github/PULL_REQUEST_TEMPLATE.zh-CN.md`，也可以在创建 PR 时通过 `?template=PULL_REQUEST_TEMPLATE.zh-CN.md` 选择使用。
