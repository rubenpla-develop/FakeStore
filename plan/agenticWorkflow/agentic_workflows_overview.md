# Agentic Development Workflows — Overview

This document summarizes the key concepts of agentic workflows applied to software development: subagents, token consumption, skills, tools, and permissions. It targets the OpenCode V2 configuration model and uses the FakeStore Android project as its reference.

The project-specific implementation of these concepts lives in `plan/agenticWorkflow/agentic_workflow_fakestore.md` and `opencode.json`.

---

## 1. What is an agentic workflow in development?

Instead of answering a single question, an **agent** reasons, makes decisions, executes tools (read files, run commands, edit code, search the web, etc.), and iterates until the task is resolved. An **agentic workflow** chains several of these steps with structure.

### Common patterns

| Pattern | What it does | When to use it |
|---------|--------------|----------------|
| **Single-shot** | One agent resolves a point task | Small fixes, snippet generation |
| **Sequential** | Step A → Step B → Step C, each with its own agent/context | Pipeline: analysis → implementation → tests → review |
| **Supervisor / Worker** | A "boss" agent decomposes the task and launches specialized subagents | Implementing a complete feature (UI + backend + tests) |
| **Parallel** | Several subagents work simultaneously on independent parts | Refactoring several modules at once, writing tests in parallel |
| **Human in the loop** | The agent proposes, the human approves or rejects before continuing | Critical changes, commits, merges, deployments |

---

## 2. Dedicated subagents

In OpenCode (and most modern agentic frameworks) you can **spawn subagents** from the main agent. Each subagent is a lightweight instance with a defined scope: it receives specific instructions, a bounded set of files as context, limited tools, and a clear delivery goal.

### Anatomy of a subagent

| Element | What it defines | Practical example |
|---------|-----------------|-------------------|
| **System instruction** | The role and goal of the subagent | "You are a Jetpack Compose expert. Only modify UI files and do not touch business logic." |
| **File context** | Which files it may read and edit | `ProfileScreen.kt`, `theme.xml`, `NavigationGraph.kt` |
| **Allowed tools** | Which commands or actions it may execute | Read/write files, run `./gradlew assembleDebug`, never run `git push` |
| **Expected deliverable** | What it must return to the main agent | A diff, a new file, an error report |
| **Assigned model** | Which LLM the subagent uses | Small model for simple tasks, large model for architecture |

### Advantages

- **Context isolation:** the main agent's context window is not saturated with irrelevant files.
- **Specialization:** one subagent can be optimized for writing tests, another for security review, another for documentation.
- **Parallelization:** several subagents can advance simultaneously on independent modules.
- **Easier debugging:** when something fails, you know exactly which subagent and which step failed.
- **Cost control:** each subagent can use a different model depending on task complexity.

### Usage patterns

#### Supervisor / Worker

The main agent acts as supervisor: it decomposes the task, assigns responsibilities to worker subagents, waits for their results, and integrates the changes.

```
Main agent (Supervisor)
├── Subagent A: UI / Jetpack Compose
├── Subagent B: Data / Repository + DataStore
├── Subagent C: ViewModel / presentation logic
└── Subagent D: Tests + style review
```

#### Router

The main agent analyzes the user request and decides which specialized subagent should handle it, without trying to solve it itself.

#### Sequential handoff

Each subagent receives the previous subagent's result as context and contributes its layer. Example: UI → ViewModel → Repository → Tests.

### Detailed Android example

You want to add a "User Profile" screen with Jetpack Compose and preference storage:

1. **Main agent:** reads the requirements, reviews the repository structure, creates the implementation plan, and assigns subagents.
2. **Subagent A (UI):** implements `ProfileScreen.kt` in Compose, defines the theme, navigation, and loading/error states.
3. **Subagent B (Data/Repository):** implements `UserRepository`, the remote and local data sources (DataStore/Room), and mapping to domain models.
4. **Subagent C (ViewModel):** connects the UI with the repository and manages state with `StateFlow` and a ViewModel.
5. **Subagent D (Tests):** writes unit tests for the ViewModel and repository, plus UI tests with Compose Test Rule.
6. **Subagent E (Review):** verifies there are no memory leaks, that the project style guides are followed, and that the code compiles with `./gradlew assembleDebug`.

### Defining a subagent in `opencode.json` (V2)

Agents are declared under `agents` using the OpenCode V2 shape: `description`, `mode`, `model`, `system`, and an ordered `permissions` list. Legacy V1 fields such as `instructions`, `tools`, and allow/deny maps are deprecated.

```jsonc
{
  "$schema": "https://opencode.ai/config.json",
  "default_agent": "fakestore-master",
  "agents": {
    "fakestore-ui": {
      "description": "Builds Jetpack Compose screens and components in feature-*/ui",
      "mode": "subagent",
      "model": "opencode/muse-ember-1.1-free",
      "system": "You are an expert in Jetpack Compose and Material Design 3. Only modify UI files. Do not touch business logic, data layers, ViewModels, or DI.",
      "permissions": [
        { "action": "edit", "resource": "*", "effect": "deny" },
        { "action": "edit", "resource": "feature-*/ui/view/*", "effect": "allow" },
        { "action": "edit", "resource": "feature-*/ui/mapper/*", "effect": "allow" },
        { "action": "shell", "resource": "*", "effect": "deny" },
        { "action": "subagent", "resource": "*", "effect": "deny" }
      ]
    }
  }
}
```

The full FakeStore agent set (master plus Domain, Data, ViewModel, UI, Tests, and Review) is defined in `opencode.json`.

### Best practices for subagent instructions

1. **Be explicit about scope:** state clearly what it may and may not touch.
2. **Define the deliverable:** specify what it must return (diff, file, report, approval boolean).
3. **Limit dangerous tools:** a UI subagent does not need to run `git push` or delete folders.
4. **Give examples:** if you expect a specific output format, include a minimal example in the instruction.
5. **Assign the right model:** do not use a large, expensive model for a subagent that only searches text or formats code.

### When NOT to use a subagent

- Very simple single-step tasks (e.g. "rename this variable").
- When the required context is the whole repository and cannot be scoped.
- When the latency of launching another agent outweighs the specialization benefit.

### Communication between subagents and the main agent

The main agent should not receive each subagent's full history. Instead, each subagent delivers a **structured summary**:

- What was implemented or modified
- Files created or edited
- Design decisions made
- Problems found and how they were resolved
- What remains pending (if anything)

This keeps the main agent's context clean and controls token consumption.

---

## 3. Token consumption

Token usage is the most important economic and performance factor. Understand it well to avoid surprise bills and context truncation.

### Where tokens are spent

1. **System prompt and instructions** (every time an agent or subagent starts).
2. **File context:** every file read or injected consumes tokens. The larger the repository, the more expensive it gets.
3. **Conversation history:** every message, tool call, and result adds to the context.
4. **Model output:** generated tokens also count.
5. **Tool results:** if a command returns 5,000 lines of logs, that enters the context.

### Strategies to control consumption

- **Surgical context:** pass only the necessary files to the subagent, not the whole repository.
- **Intermediate summaries:** instead of passing the full history to the next agent, pass a summary of decisions and deliverables.
- **Context caching:** many providers cache the system prompt; use it for long instructions that repeat.
- **Model per task:** use small, cheap models for simple tasks (formatting, text search) and large models only for complex reasoning (architecture, hard debugging).
- **Model variants:** use `provider/model#variant` to tune reasoning effort per role (for example `#high` for planning and review, `#medium` for routine implementation). Only use variants listed in the model's catalog metadata; an unknown variant is a resolution error.
- **Token limits:** configure output limits to avoid runaway responses.

### Rule of thumb

If a subagent is going to read more than 20–30 files or generate more than 4,000 lines, consider splitting the task into more subagents or sequential steps with intermediate summaries.

---

## 4. Agent-assisted CI/CD workflows

An agent-assisted CI/CD workflow integrates autonomous agents into the continuous integration and continuous delivery pipeline. Instead of the pipeline only running static scripts (tests, builds, lints), agents can **review pull requests, diagnose failures, propose fixes, and decide whether a change is ready to merge or deploy**.

### What an agent adds to traditional CI/CD

| Traditional (static) task | Agent-assisted task |
|---------------------------|---------------------|
| Run `./gradlew test` and report PASS/FAIL | Run tests, analyze what failed, read the stack trace, propose a fix, and open a PR with the correction |
| Review code with fixed lint rules | Review the intent of the change, detect logic bugs, suggest refactors, and validate against project style guides |
| Merge if tests pass | Evaluate the impact of the change, verify it does not break existing functionality, and recommend approval or rejection |
| Deploy if the build is green | Evaluate deployment risks, review dependency changes, and generate release notes automatically |

### Workflow architecture

The main agent acts as the **pipeline supervisor** and launches specialized subagents according to the event that triggers CI:

```
Event (push / PR / merge)
        │
        ▼
Main agent (CI/CD Supervisor)
├── Subagent A: PR reviewer (change analysis, style, security)
├── Subagent B: Test runner (failure diagnosis, fix proposal)
├── Subagent C: Build manager (Gradle optimization, compilation issues)
└── Subagent D: Deployer (risk assessment, release notes)
```

### Step-by-step: pull request review

1. **Event:** a PR is opened in GitHub/GitLab/Azure DevOps.
2. **Main agent:** receives the webhook, reads the diff, identifies touched files, and assigns subagents.
3. **Subagent A (PR reviewer):**
   - Analyzes the full diff.
   - Verifies it follows the project style guides.
   - Detects potential bugs, memory leaks, or security risks.
   - Comments on the PR with findings (approval, requested changes, or warnings).
4. **Subagent B (Test runner):**
   - Runs the affected test suite (`./gradlew test --tests *Feature*`).
   - If there are failures, reads the logs, identifies the root cause, and proposes a patch.
   - May create a commit or branch with the suggested correction.
5. **Main agent:** integrates A and B reports, decides whether the PR is ready to merge, and communicates it to the human reviewer or the automatic merge system.
6. **Human in the loop:** approves or rejects before merge (optional, configurable).

### Step-by-step: automated tests and failure diagnosis

1. **Event:** pipeline test failure after a push.
2. **Main agent:** detects the failure and checks out the repository at the failing commit.
3. **Diagnosis subagent:**
   - Reads Gradle output, test reports (XML/HTML), and ADB/emulator logs.
   - Reproduces the failure locally when possible.
   - Identifies whether it is a test failure (flaky test), a code failure, or an environment failure.
4. **Main agent:**
   - Code failure: proposes a fix and opens an automatic PR.
   - Environment failure: notifies the team and suggests clearing the cache or updating dependencies.
   - Flaky test: flags the test for review and optionally isolates it.

### Configuration example (`opencode.json`)

The `ci-*` agents below are illustrative CI roles, separate from the FakeStore development agents defined in the project's `opencode.json`.

```jsonc
{
  "$schema": "https://opencode.ai/config.json",
  "agents": {
    "ci-pr-reviewer": {
      "description": "Reviews pull requests for style, bugs, memory leaks, and security",
      "mode": "subagent",
      "model": "opencode/subq-savant-1.4-free",
      "system": "You are a PR reviewer expert in Android. Analyze the diff, verify style guides (Kotlin, Compose), detect memory leaks, performance issues, and security risks. Report findings grouped by severity: blocking, important, minor. Do not modify code directly.",
      "permissions": [
        { "action": "edit", "resource": "*", "effect": "deny" },
        { "action": "shell", "resource": "*", "effect": "deny" },
        { "action": "shell", "resource": "./gradlew lint*", "effect": "allow" }
      ]
    },
    "ci-test-diagnostic": {
      "description": "Diagnoses Android test failures and proposes patches",
      "mode": "subagent",
      "model": "opencode/muse-ember-1.1-free",
      "system": "You are an expert at diagnosing Android test failures (JUnit 5, Robolectric, Compose Test Rule). Read Gradle logs and test reports, identify the root cause, and propose a concrete patch. Only modify test files or the source code needed to fix the failing test.",
      "permissions": [
        { "action": "edit", "resource": "*", "effect": "deny" },
        { "action": "edit", "resource": "*/src/test/*", "effect": "allow" },
        { "action": "shell", "resource": "*", "effect": "deny" },
        { "action": "shell", "resource": "./gradlew test*", "effect": "allow" }
      ]
    },
    "ci-build-manager": {
      "description": "Diagnoses Gradle build, dependency, and signing failures",
      "mode": "subagent",
      "model": "opencode/muse-ember-1.1-free",
      "system": "You are an expert in Android builds with Gradle. Diagnose compilation failures, dependency problems, and APK signing errors. Propose solutions such as updating versions, excluding modules, or clearing the Gradle cache.",
      "permissions": [
        { "action": "edit", "resource": "*", "effect": "deny" },
        { "action": "shell", "resource": "*", "effect": "deny" },
        { "action": "shell", "resource": "./gradlew*", "effect": "allow" }
      ]
    },
    "ci-deployer": {
      "description": "Assesses deployment risk and generates release notes",
      "mode": "subagent",
      "model": "opencode/deepseek-v4.1-flash-free",
      "system": "You are an expert in deploying Android applications to stores (Google Play, Firebase App Distribution). Assess the risk of a deployment based on release changes, verify versionCode and versionName, and generate release notes. Never deploy without human approval.",
      "permissions": [
        { "action": "edit", "resource": "*", "effect": "deny" },
        { "action": "edit", "resource": "release-notes.md", "effect": "allow" },
        { "action": "shell", "resource": "*", "effect": "deny" }
      ]
    }
  }
}
```

### Integration with CI platforms

| Platform | How the agent integrates |
|----------|--------------------------|
| **GitHub Actions** | Workflow `.yml` that runs `opencode run --agent ci-pr-reviewer "..."` on `pull_request` events. The agent publishes PR comments through the GitHub API or `gh` CLI. |
| **GitLab CI** | Job in `.gitlab-ci.yml` that invokes the agent on `merge_request` and `pipeline`. Uses `glab` or the GitLab API to comment. |
| **Azure DevOps** | Pipeline task that runs the agent and publishes PR comments through the Azure DevOps API. |
| **Bitbucket Pipelines** | Step that calls the agent and uses the Bitbucket API to report build status and comments. |

### GitHub Actions workflow example

```yaml
name: Agentic PR Review

on:
  pull_request:
    types: [opened, synchronize, reopened]

jobs:
  agentic-review:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Run agentic PR reviewer
        run: |
          opencode run --agent ci-pr-reviewer \
            "Review PR #${{ github.event.pull_request.number }}: ${{ github.event.pull_request.html_url }}" \
            > review-output.md
        env:
          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
      - name: Post comment to PR
        run: |
          gh pr comment ${{ github.event.pull_request.number }} --body-file review-output.md
        env:
          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
```

### Best practices for agent-assisted CI/CD

1. **Human in the loop for critical changes:** never let an agent merge to `main` or `master` without human approval, unless the team has high confidence in the agent.
2. **Permission isolation:** the review subagent must not have write permissions; the diagnosis subagent may write only to test files or bounded source code.
3. **Do not overload CI:** run the agent only on files touched by the PR, not the whole repository.
4. **Result caching:** if the agent already reviewed a commit and nothing changed, reuse the report to save tokens and time.
5. **Traceable logs:** store agent reports as pipeline artifacts for later auditing.
6. **Model per task:** use large models for architecture review and small models for build-log diagnosis.

### Metrics to track

- **PR review time:** how long the agent takes to issue its verdict.
- **Suggestion acceptance rate:** % of agent-proposed corrections the developer applies.
- **False positives:** how many agent warnings were dismissed as irrelevant.
- **Mean time to diagnosis (MTTR):** how long the agent takes to identify the root cause of a build/test failure.
- **Tokens per CI run:** consumption associated with each pipeline event.

---

## 5. Skills

A **skill** is a reusable instruction package that an agent can load on demand instead of carrying every rule in its system prompt. Skills keep prompts small, encode project conventions once, and let several agents share the same knowledge.

### Structure

```
.opencode/skills/
└── android-testing/
    ├── SKILL.md
    ├── references/
    │   └── testing-policy.md
    └── scripts/
        └── run-tests.sh
```

- The directory name is the skill ID (`android-testing`).
- `SKILL.md` contains the instructions and YAML frontmatter.
- Supporting files are loaded only when the skill tells the agent to read them.

### Frontmatter

```markdown
---
name: Android Testing
description: Write unit and UI tests for Android modules
---

Write tests under src/test and src/androidTest. Cover success, error, and edge cases.
Use JUnit 5, MockK, and Compose Test Rule. Run ./gradlew test.
```

| Field | Behavior |
|-------|----------|
| `name` | Display name; defaults to the path-derived ID |
| `description` | Summary shown to the model; skills without one are not advertised |
| `metadata.opencode/autoinvoke` | Set to `false` to hide the skill from the automatic list while keeping it loadable by ID |

### Discovery and loading

OpenCode discovers skills from `.opencode/skills`, `~/.config/opencode/skills`, and the compatibility folders `.claude/skills` and `.agents/skills`. At each model step it advertises only permitted skills that have a description, including the ID, name, and description. The model loads one by calling the `skill` tool with its exact ID; OpenCode then checks the `skill` permission and injects the Markdown body.

### Permissions

```jsonc
{
  "permissions": [
    { "action": "skill", "resource": "*", "effect": "allow" },
    { "action": "skill", "resource": "internal-*", "effect": "deny" }
  ]
}
```

The same rules can be scoped per agent under `agents.<id>.permissions`. Rules run in order and the last matching rule wins.

### Skills used in FakeStore

| Skill | Use |
|-------|-----|
| `android-cli` | Build, install, run, preview, analyze, and profile the app from the terminal |
| `mobiai-brain` | Per-project living memory at `.mobiai/brain/` (past decisions, bugfixes, testing patterns) |
| `mobiai-graph` | Call-graph and impact queries through `.mobiai/graph/` |
| `mobiai-android-architecture` | Project structure and conventions |
| `mobiai-write-tests`, `mobiai-android-testing` | Test patterns and tooling |
| `mobiai-android-device` | Device and emulator interaction |
| `mobiai-review-code` | Mobile-specific review checks |

Each FakeStore agent lists only the skill IDs it needs, and the corresponding `skill` permission is explicitly allowed in `opencode.json`.

### Best practices

- Keep one skill focused on one subject.
- Write a clear `description`; that is what the model sees before loading.
- Put long reference material in `references/` and read it from the skill.
- Review skills periodically; outdated skills produce outdated advice.
- Prefer skills over duplicating the same instructions in several agent prompts.

---

## 6. Tools and permissions

An agent is only as useful as the tools it has. In development, the most common ones are:

- Read/write/edit files
- Run terminal commands (`gradle`, `adb`, `git`, `npm`, etc.)
- Search the code (grep, glob)
- Browse the web (documentation, Stack Overflow)
- Call external APIs

**Permissions** are critical to limit what each agent or subagent can do. You do not want a "documentation-only" subagent to run `git push --force` or delete the `build/` folder.

### OpenCode V2 permission model

Permissions are an ordered list of `{ action, resource, effect }` rules. The last matching rule wins, so broad rules come first and exceptions after.

| Field | Meaning |
|-------|---------|
| `action` | Tool or permission action (`shell`, `edit`, `subagent`, `skill`, `read`, `glob`, `grep`, `webfetch`, `websearch`, `*`) |
| `resource` | Path, command, agent ID, skill ID, or other value matched by the action |
| `effect` | `allow`, `ask`, or `deny` |

Example: a UI agent that can only edit UI files and cannot launch subagents.

```jsonc
{
  "permissions": [
    { "action": "edit", "resource": "*", "effect": "deny" },
    { "action": "edit", "resource": "feature-*/ui/view/*", "effect": "allow" },
    { "action": "shell", "resource": "*", "effect": "deny" },
    { "action": "subagent", "resource": "*", "effect": "deny" }
  ]
}
```

### Principles

- Deny broadly, then allow only the required scope.
- Give write access per layer, not global.
- Keep review agents read-only.
- Grant shell access by command pattern, not unrestricted.
- Never grant `git push`, `git merge`, or destructive commands without human approval.

---

## 7. Recommended end-to-end workflow

```
1. User asks: "Add a settings screen with dark theme"

2. Main agent:
   - Reads requirements and existing files
   - Creates the plan: UI (Compose), ViewModel, Repository, Preferences, Tests

3. Launches subagents (they may run in parallel):
   - UI subagent → creates SettingsScreen.kt + dark theme
   - Data subagent → implements SettingsRepository with DataStore
   - ViewModel subagent → connects UI with Repository

4. Waits for results, integrates changes, resolves conflicts

5. Launches the review subagent:
   - Verifies style, memory leaks, and that the build is not broken

6. Runs tests and local build

7. Presents the diff to the user for approval before committing
```

---

## 8. Anti-patterns to avoid

| Anti-pattern | Why it fails | Alternative |
|--------------|--------------|-------------|
| One giant agent doing everything | Saturated context, loses track, expensive | Specialized subagents |
| Passing the whole repository as context to each step | Massive token spend | Surgical context + summaries |
| No human in the loop for destructive changes | Risk of breaking production | Approval before commit/deploy |
| Using the most expensive model for everything | Unnecessary cost | Model per task |
| Outdated skills | The agent gives obsolete advice | Review skills periodically |
| Mixing layer scopes (e.g. UI editing ViewModels) | Breaks module boundaries | Permissions per layer |

---

## 9. Metrics to track

- **Tokens per task:** the cost of implementing a typical feature.
- **Resolution time:** how long the workflow takes end to end.
- **Acceptance rate:** % of proposed changes the user approves without edits.
- **Errors per subagent:** which type of task fails most often.

---

## 10. Next steps

- [x] **Point 2:** Go deeper on dedicated subagents (how to define them, instructions, `opencode.json` example).
- [x] **Point 4:** Go deeper on agent-assisted CI/CD workflows (PR review, automated tests).
- [x] **Point 5:** Go deeper on skills (how to create an Android skill, example file, integration with the development workflow).
- [ ] Review the general document periodically against the OpenCode V2 documentation.
- [ ] Add project-specific examples as new FakeStore modules are created.

---

## References

- OpenCode documentation: https://opencode.ai/docs/
- OpenCode configuration: https://opencode.ai/docs/config
- OpenCode agents: https://opencode.ai/docs/agents
- OpenCode skills: https://opencode.ai/docs/skills
- FakeStore workflow: `plan/agenticWorkflow/agentic_workflow_fakestore.md`
