# Contributing to VeloChatX

Thanks for your interest in improving VeloChatX! Bug reports, feature ideas, documentation fixes, and pull requests are all welcome.

[简体中文](CONTRIBUTING.zh-CN.md)

## Reporting Issues

Before opening an issue, please search the [existing issues](https://github.com/Danburen/VeloChatX/issues) to avoid duplicates.

Use a title prefix so issues are easy to filter:

- `[Bug]` for bugs and crashes
- `[Feature]` for new features and enhancements
- `[Docs]` for documentation issues
- `[Question]` for usage questions

Examples:

```text
[Bug] Color codes are stripped from private messages
[Feature] Add Discord webhook support
```

### Bug reports

```markdown
**Describe the bug**
A clear and concise description of the bug.

**To Reproduce**
Steps to reproduce the behavior:
1. Join the Velocity proxy with '...'
2. Run '...'
3. See error

**Expected behavior**
A clear and concise description of what you expected to happen.

**Screenshots and logs**
If applicable, please add screenshots or paste relevant logs. Remove any sensitive information first.

**Additional context**
Add any other context about the problem here, such as the VeloChatX version, Velocity version, config snippets, or other installed plugins.
```

### Feature requests

```markdown
**Is your feature request related to a problem? Please describe.**
A clear and concise description of the problem. For example: I am always frustrated when [...].

**Describe the solution you'd like**
A clear and concise description of what you want to happen.

**Describe alternatives you've considered**
A clear and concise description of any alternative solutions or features you've considered.

**Additional context**
Add any other context or screenshots about the feature request here.
```

## Development

VeloChatX requires **Java 25**.

1. Fork the repository and clone your fork.
2. Create a branch from `main`.
3. Make your changes.
4. Build and test your changes:

   ```bash
   ./gradlew test
   ./gradlew build
   ```

   On Windows:

   ```powershell
   .\gradlew.bat test
   .\gradlew.bat build
   ```

The plugin jar is generated in `build/libs/`.

When you change shipped config templates semantically (keys, structure, types, or defaults), also bump the matching `config-version`. Comment-only or formatting changes do not require a bump. `./gradlew verifyConfigVersions` checks this against the previous release tag (fetching tags from the remote when possible, falling back to local tags) and is also included in `./gradlew build`.

## Branch Naming

Name branches with the same type prefixes used for commits, followed by a short kebab-case description:

```text
feat/chat-placeholders
fix/color-code-parsing
docs/build-instructions
refactor/rpc-services
chore/update-dependencies
```

## Commit Messages

VeloChatX follows the [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) specification:

```text
<type>(<scope>): <description>
```

Common types:

- `feat` - a new feature
- `fix` - a bug fix
- `docs` - documentation changes
- `refactor` - code changes that neither fix a bug nor add a feature
- `test` - adding or updating tests
- `chore` - maintenance tasks
- `perf` - performance improvements
- `build` - build system or dependency changes

The scope is optional and should describe the affected area, such as `chat`, `config`, `i18n`, `remote`, `server`, or `build`.

Examples:

```text
feat(i18n): add Spanish translation
fix(config): handle missing channel in legacy server bindings
docs(readme): update build instructions
refactor(remote): simplify RPC service registration
```

Keep the description short, use the imperative mood, and do not end it with a period. Use `!` or a `BREAKING CHANGE:` footer for breaking changes:

```text
feat(config)!: remove deprecated server binding format
```

## Pull Requests

- Keep pull requests focused on a single change.
- **Language:** write PR titles and descriptions in English when possible. Chinese is acceptable when necessary, but English is preferred.
- **Link an existing Issue:** for bug fixes and new features, search for or open an Issue before submitting the PR. Link it in the PR description with `Fixes #123` (bug fix) or `Closes #123` (feature), and briefly describe the feature added or bug fixed. PRs without a related Issue for fixes/features may not be merged.
- **Reference documentation:** link or mention the relevant documentation, config sections, or screenshots. If behavior, configuration, or platform capabilities change, update both the Chinese and English docs in the same effort.
- **Local verification is required:** test locally before submitting and include a verification table in the PR description. At minimum, `compileJava`, `test`, and `build` must pass. Add extra checks relevant to your change (for example `./gradlew verifyConfigVersions` or the docs build).

  Use the PR template and fill in actual commands and results:

  ```markdown
  # Verification
  | Check | Result |
  | --- | --- |
  | `./gradlew compileJava` | PASS |
  | `./gradlew test` | PASS |
  | `./gradlew build` | PASS |
  ```

  On Windows, use `.\gradlew.bat` instead of `./gradlew`. Do not leave failed checks unexplained.
- Include screenshots, config snippets, or command output when relevant.
