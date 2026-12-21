# Agentic Workflow for FakeStore

This document defines the agentic workflow used for developing features in the FakeStore Android project. It is based on the general workflows described in `agentic_workflows_overview.md` and adapted to FakeStore's modular architecture, git conventions, and the OpenCode V2 configuration model.

---

## 1. Overview

The workflow follows a **Supervisor / Worker** pattern:

- **Master Agent (`fakestore-master`, primary):** coordinates the work, decomposes tasks into layers, assigns specialized subagents, integrates results, and presents a consolidated diff for human approval.
- **Subagents (workers, `subagent` mode):** specialized agents responsible for a single layer (Domain, Data, ViewModel, UI, Tests, Review) plus GitHub operations (`fakestore-github`, the only agent with GitHub MCP tools).

No code is pushed or merged automatically. All changes are committed locally only after explicit user approval.

The configuration lives in `opencode.json` and uses the OpenCode V2 agent shape: `system`, `mode`, `model`, `permissions` (ordered `{ action, resource, effect }` rules), and `description`.

`fakestore-master` is registered as `default_agent`, so new sessions start with the Master Agent unless another primary agent is selected. Existing sessions keep the agent they were created with.

---

## 2. Branching Policy

FakeStore's observed git conventions:

| Element | Convention | Example |
|---------|-----------|---------|
| Base branch | `develop` (default, `origin/HEAD`) | — |
| Work branch | `feature/<name>` created from `develop` | `feature/product-detail` |
| Core changes | `core/<name>` | `core/core_modularization` |
| Tasks / cleanup | `task/<name>` | `task/clean_optimize_project_structure` |
| Commits | Conventional Commits with scope | `feat(products): Add product detail screen` |

**Rules applied by the Master Agent:**

1. Refine the requirement with the user and create a GitHub issue via `fakestore-github` before branching; reference it in the PR body with `Closes #<issue>`.
2. Create a `feature/<name>` branch from `develop` before any code changes.
3. Use Conventional Commits: `feat(scope):`, `fix:`, `docs:`, `test:`, `build:`, `chore:`.
4. Commit locally only; no `git push` or `git merge` without user approval (enforced by permissions).
5. Keep diffs small and reviewable; do not include unrelated files.
6. Optional squash + backup before integrating to `develop` (as historically done with `backup/*-before-squash-*` branches).

---

## 3. Repository Layout

Each `feature-*` module owns its own layers, alongside the shared `core-*` modules:

```
core-model/       shared domain models (e.g. Product)
core-domain/      use cases, repository contracts, entities, base classes
core-data/        shared repository implementations, mappers
core-network/     networking, DTOs, error mapping
core-database/    DAOs, entities
core-di/          DI wiring (Network, Data, Database, App modules)
core-ui/          theme, shared Compose components, BaseViewModel, test tags
core-coroutines/  dispatcher qualifiers

feature-products/
feature-favorites/
feature-profile/
  ├── data/       repository impl, remote services, DTOs, mappers
  ├── domain/     use cases, repository interfaces, models, requests
  ├── di/         feature DI module
  └── ui/
        ├── view/        Compose screens/routes
        ├── mapper/      UI mappers
        └── viewmodel/   ViewModel, State, Intent, Action, UiEvent

app/              MainActivity, App, navigation wiring, DI bootstrap
```

Tests live under `*/src/test/` and `*/src/androidTest/` of the relevant module.

---

## 4. Agents and Responsibilities

### fakestore-master (Supervisor)

- **Mode:** `primary`
- **Model:** `opencode/deepseek-v4.1-flash-free#high`
- **Responsibility:** Receives requirements, plans implementation by layer, assigns subagents, integrates changes, resolves cross-layer conflicts, presents diff for approval, creates local commits.
- **Owns cross-cutting wiring:** `app/`, `core-di/`, `feature-*/di/`, `core-coroutines/`.
- **Permissions:** shell allowlist for local git (`status`/`diff`/`log`/`fetch`, branch creation and switching, branch listing, `add`, `commit`, and `rebase` only when explicitly requested), `./gradlew*`, and `android build|install|run`. Destructive git forms (`git checkout -- *`, `git checkout * -- *`, `git switch --discard-changes *`, `git commit --amend*`, `git branch -D *`) are denied. May launch only the seven FakeStore subagents; cannot push or merge. GitHub MCP tools and MCP resource tools are denied for the master; all GitHub operations are delegated to `fakestore-github`.

### fakestore-domain (Domain)

- **Mode:** `subagent`
- **Model:** `opencode/muse-ember-1.1-free#high`
- **Scope:** `core-domain/`, `core-model/`, `feature-*/domain/`.
- **Responsibility:** Domain models, use cases, repository contracts. No data, UI, DI, or app wiring.
- **Permissions:** write only the scope above; no shell; cannot launch subagents.

### fakestore-data (Data)

- **Mode:** `subagent`
- **Model:** `opencode/muse-ember-1.1-free#medium`
- **Scope:** `core-data/`, `core-network/`, `core-database/`, `feature-*/data/`.
- **Responsibility:** Repository implementations, data sources (remote/local), DTOs, mappers. No UI, domain contracts, DI, or app wiring.
- **Permissions:** write only the scope above; shell limited to Gradle `assembleDebug`/`test` (in `./gradlew`, `.\gradlew`, and `gradlew` forms) plus `cd`; cannot launch subagents.

### fakestore-viewmodel (ViewModel / Presentation)

- **Mode:** `subagent`
- **Model:** `opencode/muse-ember-1.1-free#medium`
- **Scope:** `feature-*/ui/viewmodel/` and the shared `BaseViewModel` in `core-ui/.../view/viewmodel/`.
- **Responsibility:** Connects UI with Domain via ViewModels; manages state with `StateFlow`, UI events, and navigation. No screens, data, or domain code.
- **Permissions:** write only the scope above; no shell; cannot launch subagents.

### fakestore-ui (UI / Jetpack Compose)

- **Mode:** `subagent`
- **Model:** `opencode/muse-ember-1.1-free#medium`
- **Scope:** `feature-*/ui/view/`, `feature-*/ui/mapper/`, `core-ui/` (excluding `core-ui/.../view/viewmodel/`), and module resources `*/src/main/res/`.
- **Responsibility:** Screens, components, themes, UI mappers, navigation, loading/error states. No business logic, data layers, ViewModels, or DI.
- **Permissions:** write only the scope above; shell limited to `android preview*` and `android studio *`; cannot launch subagents.

### fakestore-tests (Tests)

- **Mode:** `subagent`
- **Model:** `opencode/muse-ember-1.1-free#high`
- **Scope:** `*/src/test/`, `*/src/androidTest/`.
- **Responsibility:** Unit tests (JUnit 5, MockK) and UI tests (Compose Test Rule) covering success, error, and edge cases.
- **Permissions:** write only test paths; shell limited to Gradle `test`/`connectedAndroidTest` (in `./gradlew`, `.\gradlew`, and `gradlew` forms), Android CLI `emulator`/`journeys`/`profiler`, and `cd`; cannot launch subagents.

### fakestore-review (Review / QA)

- **Mode:** `subagent`
- **Model:** `opencode/flint-v1.1-free`
- **Scope:** whole repo, read-only.
- **Responsibility:** Reviews changes for memory leaks, style violations, performance issues, and security risks. Returns findings with severity (blocking / important / minor) and `file:line`.
- **Permissions:** no writes; shell limited to Gradle `assembleDebug`/`lint`/`test` (in `./gradlew`, `.\gradlew`, and `gradlew` forms), `android analyze*`, `android signals*`, and `cd`; cannot launch subagents.

### fakestore-github (GitHub Operations)

- **Mode:** `subagent`
- **Model:** `opencode/muse-ember-1.1-free#high`
- **Scope:** GitHub via MCP only (Actions, pull requests, issues); no file edits, no shell, no subagents.
- **Responsibility:** Executes all GitHub operations delegated by the master: creates issues from refined requirements using the issue template (Context, Scope by layer, Acceptance criteria, Validation and definition of done, Links), reads issues, reads CI run/job/step logs and PR status, creates PRs with title, body (including `Closes #<issue>` when an issue exists), reviewers and assignee, updates PR descriptions with validation evidence while preserving `Closes #<issue>`, and re-runs only existing `pr.yml` runs or their failed jobs after approval. Never merges, closes PRs or issues, pushes, dispatches workflows, re-runs `deploy-beta`, or accesses secrets. GitHub closes linked issues automatically via `Closes #<issue>` when the human merges the PR. Issues are created without labels, milestone or assignee unless the user explicitly requests them; taxonomy remains an open item in the evaluation doc.
- **Permissions:** `edit`, `shell`, `subagent`, `github_*`, `opencode_list_mcp_resources` and `opencode_read_mcp_resource` denied by default; GitHub read tools `allow`; write tools `ask`; `github_merge_pull_request` and `github_update_pull_request_branch` `deny`.
- **MCP integration details:** `plan/agenticWorkflow/github_mcp_evaluation.md`.

---

## 5. Execution Flow (End-to-End)

```
1. User request: "Add product detail screen"

2. Refinement and issue:
   - Master Agent refines requirements with the user
   - Delegates issue creation to fakestore-github using the issue template (approval required)
   - Issue becomes the requirement source; the PR will reference it with `Closes #<issue>`

3. Master Agent:
   - Creates branch feature/product-detail from develop
   - Decomposes: Domain -> Data -> ViewModel -> UI -> Tests -> Review

4. Subagents execute (sequential with handoffs; parallel where no strong dependency):
   - fakestore-domain: Product model/use case/repository contract (core-model, core-domain, feature-*/domain)
   - fakestore-data: repository impl, remote data source, DTOs, mappers (core-data, core-network, feature-*/data)
   - fakestore-viewmodel: ProductViewModel, ProductListState/Intent/Action, StateFlow (feature-*/ui/viewmodel)
   - fakestore-ui: ProductDetailScreen, UI mapper, navigation, loading/error states (feature-*/ui, core-ui)
   - fakestore-tests: ViewModel, Repository, use case, and UI tests (src/test)
   - Master Agent: wires DI (feature-*/di, core-di) and app navigation if needed

5. fakestore-review:
   - Verifies style, memory leaks, build with ./gradlew assembleDebug
   - Returns findings report

6. Master Agent:
   - Presents consolidated diff to user for approval
   - If approved: git add + git commit (local only, no push)

7. User:
   - Reviews commit, decides when to push and open PR / merge to develop
```

After the local commit, the human decides when to push. All GitHub operations (CI status, PR creation/update, issue creation/read, re-runs) are delegated to `fakestore-github` after explicit approval; the master never calls GitHub MCP tools directly. PR bodies include `Closes #<issue>` so GitHub closes the linked issue automatically when the human merges the PR; the agent never closes issues directly. See `github_mcp_evaluation.md` for the validated integration, permissions, and open items.

---

## 6. Permissions Model (OpenCode V2)

Permissions are an **ordered list** of `{ action, resource, effect }` rules. The last matching rule wins, so broad rules come first and exceptions after.

| Action | Meaning |
|--------|---------|
| `shell` | Shell command string (e.g. `git push *`, `./gradlew test*`, `android build *`) |
| `edit` | Path targeted by edit/write/patch |
| `subagent` | Target agent ID that may be launched |
| `skill` | Skill ID that may be loaded |
| `external_directory` | Paths outside the active project location |
| `read`, `glob`, `grep` | Local discovery tools |
| `github_*` | GitHub MCP tool action (`<server>_<tool>`, e.g. `github_create_pull_request`) |

Key properties:

- The base policy allows everything, so each subagent starts by denying `edit`, `shell`, and `subagent` broadly, then re-allows only its scope. Every agent without GitHub duties also denies `github_*` and the MCP resource tools; only `fakestore-github` allows the GitHub MCP tools it needs.
- A top-level `external_directory` rule set to `ask` keeps reads and edits outside the repository under explicit approval.
- `shell` resources are raw command text; a pattern ending in ` *` also matches the command without arguments.
- Path resources are normalized; `*` matches any characters including `/`.
- Destructive git operations are denied after the allow rules, so the last match wins.
- Each agent has a `steps` cap to avoid runaway loops: master 40, layer workers 25, review 15, github 15.
- Config changes apply live; no restart is required, except changes to an environment variable referenced by an MCP header (for example `{env:GITHUB_MCP_TOKEN}`), which is resolved at process start: restart the OpenCode processes when the token value changes.

### Operational notes for the shell allowlist

`shell` permissions compare the raw command string against each pattern, so anything that is not
an allowlisted form is denied. In practice:

- Every command in a chain is matched separately. A single non-allowlisted segment (for example
  a trailing `echo` or `;`) denies the whole call. Pass **one allowlisted command per call** and
  avoid `;`, `&&`, `|`, and PowerShell conditionals or loops.
- Prefer the built-in `read`, `glob`, and `grep` tools over `Get-ChildItem`, `Get-Content`, or
  `Select-String`: inspection commands are intentionally not in the allowlist.
- `git add --dry-run <path>` is a safe way to confirm a path is stageable before committing.
- If a command is denied, split it into allowlisted calls. Do not widen the permission set to work
  around a denial.

---

## 7. Android CLI and MobiAI Integration

Android CLI is documented in `ANDROID_CLI.md`. The workflow uses it where it adds value:

| Agent | Android CLI commands |
|-------|----------------------|
| `fakestore-master` | `android build`, `android install`, `android run` |
| `fakestore-ui` | `android preview`, `android studio` |
| `fakestore-tests` | `android emulator`, `android journeys`, `android profiler` |
| `fakestore-review` | `android analyze`, `android signals` |
| `fakestore-github` | — (no shell; GitHub MCP only) |

MobiAI provides project-aware skills that agents load through the `skill` tool:

| Skill | Use |
|-------|-----|
| `mobiai-brain` | Per-project living memory at `.mobiai/brain/` (past decisions, bugfixes, testing patterns) |
| `mobiai-graph` | Call-graph / impact queries via `.mobiai/graph/` |
| `mobiai-android-architecture` | Project structure and conventions |
| `mobiai-write-tests`, `mobiai-android-testing` | Test patterns |
| `mobiai-review-code` | Mobile-specific review checks |

Skills are not globally restricted; the relevant IDs are explicitly allowed and referenced in each agent's `system` prompt.

---

## 8. Communication Between Subagents and Master Agent

Each subagent delivers a **structured summary** instead of full history:

- What was implemented or modified
- Files created or edited
- Design decisions made
- Problems found and how they were resolved
- What remains pending (if any)

This keeps the Master Agent's context clean and controls token consumption.

---

## 9. Token Control Strategies

- **Surgical context:** pass only necessary files to each subagent, not the whole repo.
- **Intermediate summaries:** pass decisions and deliverables, not full conversation history.
- **Model by task:** DeepSeek `#high` for orchestration; Muse Ember `#medium` for data/viewmodel/UI and `#high` for domain/tests; Flint v1.1 for review.
- **Rule of thumb:** if a subagent reads more than 20–30 files or generates more than 4000 lines, split the task into more subagents or sequential steps with intermediate summaries.

---

## 10. Files

| File | Purpose |
|------|---------|
| `opencode.json` | Agent declarations (V2: system, mode, model, permissions, description) |
| `.opencode/commands/feature.md` | `/feature` command that starts the workflow with the Master Agent |
| `plan/agenticWorkflow/agentic_workflow_fakestore.md` | This document: workflow definition for FakeStore |
| `plan/agenticWorkflow/agentic_workflows_overview.md` | General agentic workflow concepts (reference) |
| `plan/agenticWorkflow/github_mcp_evaluation.md` | GitHub MCP integration evaluation and adoption plan |
| `ANDROID_CLI.md` | Android CLI integration guide |

---

## 11. Anti-patterns to Avoid

| Anti-pattern | Why it fails | Alternative |
|-------------|-------------|-------------|
| One giant agent doing everything | Saturated context, loses track, expensive | Specialized subagents |
| Passing the whole repo as context to each step | Massive token spend | Surgical context + summaries |
| No human in the loop for destructive changes | Risk of breaking production | Approval before commit/deploy |
| Using the most expensive model for everything | Unnecessary cost | Model by task (see above) |
| Outdated skills | Agent gives obsolete advice | Review skills periodically |
| Mixing layer scopes (e.g. UI editing ViewModels) | Breaks boundaries | Permissions per layer |
