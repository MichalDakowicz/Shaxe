# Shaxe

NeoForge 26.2.0.63 / Minecraft 26.2, Java 25. A composable paxel with independent half-durability pickaxe, axe and shovel heads. Optional Aetherial integration provides active-head effects and one shared integrity pool.

Read C:/mc/CLAUDE.md and the shared API notebook before writing code. Verify signatures in build/mc-sources. Keep reusable logic game-free, and record API discoveries in docs/API-NOTES-26.2.md. Four spaces, final fields, this. on instance members. Comments explain decisions.

Packages: shaxe for registration and core tool behavior, shaxe.client for generated rendering, shaxe.recipe for recipes, shaxe.gametest for native server regressions.

Run gradlew build and runGameTestServer. Verify generated sprites against actual source tool sprites and resource reload behavior. Report client behavior honestly when not exercised in a live client. Work on feat/core-shaxe. The user explicitly requested a private repo; no public publication.

Do not use Computer Use for this project. Use offline generated previews and automated build/game tests;
ask the user for screenshots when an in-game visual check is needed. The user operates the client.

## Workspace rules, scoped to this repo

Distilled from `C:\mc\CLAUDE.md`; this file wins where they differ.

- **Version pin:** Minecraft 26.2, NeoForge 26.2.0.63, Java 25. Never mix versions with the sibling mods.
- **Stay inside this repo.** Aetherial integration is optional and one-way: never edit `../AetherialEnchanting`
  from here. Reading it for the integrity-pool contract is fine.
- **Test jars:** reuse `../VanillaStorage/mods/` rather than fetching fresh builds.
- **Never run datagen while a dev client is open** (new data, old classes: nothing can be mined).
- **Questions go to the user in chat, with a/b/c/d options** via the question tool, git steps included.
- **Delegation:** Sol subagents at high reasoning or lower for code changes; Luna for docs and research only.
- **Git:** user is `Michu`; no `Co-Authored-By` trailer or "Generated with Claude Code" line on commits or PRs.
  No standing authorisation to commit, merge or open PRs is granted here: ask until this file says otherwise.
  Force-push, hard reset and history rewriting always need asking. The repo stays private.
- **Claude has no client.** Anything needing a live world goes back as a test row, not a claim it works.
