---
description: Start the FakeStore agentic feature workflow
agent: fakestore-master
---

Start the FakeStore agentic feature workflow for: $ARGUMENTS

Follow `AGENTS.md` and `plan/agenticWorkflow/agentic_workflow_fakestore.md`:

1. Read the relevant code and confirm the scope with the user before changing files.
2. Create a `feature/<name>` branch from `develop`. Do not push.
3. Decompose the work by layer and launch the matching FakeStore subagents.
4. Run `fakestore-review` and resolve blocking findings.
5. Validate with the relevant unit tests and `./gradlew assembleDebug`.
6. Present the consolidated diff and a Conventional Commit message for approval. Do not commit until the user explicitly approves.
