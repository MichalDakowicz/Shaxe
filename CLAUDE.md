# Shaxe

NeoForge 26.2.0.63 / Minecraft 26.2, Java 25. A composable paxel with independent pickaxe, axe and shovel heads. Aetherial integration is out of scope for this pass.

Read C:/mc/CLAUDE.md and the shared API notebook before writing code. Verify signatures in build/mc-sources. Keep reusable logic game-free, and record API discoveries in docs/API-NOTES-26.2.md. Four spaces, final fields, this. on instance members. Comments explain decisions.

Packages: shaxe for registration and core tool behavior, shaxe.client for generated rendering, shaxe.recipe for recipes, shaxe.gametest for native server regressions.

Run gradlew build and runGameTestServer. Verify generated sprites against actual source tool sprites and resource reload behavior. Report client behavior honestly when not exercised in a live client. Work on feat/core-shaxe. The user explicitly requested a private repo; no public publication.

Do not use Computer Use for this project. Use offline generated previews and automated build/game tests;
ask the user for screenshots when an in-game visual check is needed. The user operates the client.
