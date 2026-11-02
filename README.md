# Shaxe

A composable paxel for **Minecraft 26.2 / NeoForge 26.2.0.63**, built with Java 25.
Pickaxe, axe and shovel heads can use different materials. They retain their native mining rules,
enchantments, names, and mod components, with **half the normal durability** as the tradeoff for combining
three tools. Exhausting one head leaves the others usable.

## Crafting and upgrades

Craft a complete Shaxe at an ordinary crafting table:

```text
HPP
AS.
.S.
```

`H` is the shovel material, the two matching `P` ingredients set the pickaxe material, and `A` is the axe
material. `S` is a stick and `.` is empty. The exact shape is `XXX / XS. / .S.`; it is not mirrored.
Wood, stone, copper, iron, gold and diamond can be mixed independently across the three heads.
Picking up a stick unlocks all material variants in the recipe book.

Put the Shaxe in a smithing table's base slot to open **Shaxe Upgrades**. Click one of its three head slots,
add one upgrade material, then press the hammer. The upgrade changes that head in place and consumes one
material. Higher tiers can be reached directly; downgrades and same-tier replacements are rejected. The
progression is wood, stone/gold, copper, iron, diamond, netherite. Gold is an early alternative rather than
an upgrade over iron.

A selected diamond head exposes the netherite smithing template slot. Netherite requires one ingot and one
Netherite Upgrade Smithing Template, both consumed. An inserted template remains visible until removed,
even if you select another head. Netherite cannot be crafted directly from ingots.

Upgrades preserve local and shared enchantments, names, wear and custom data, while giving the upgraded head
its new native mining rules, repair material and durability. The other heads are unchanged. Unused materials
and the Shaxe return to your inventory when the menu closes. Ordinary smithing still works for other items.

### Detached heads and existing templates

You can also craft detached heads from a tool material (`X`) and flint (`F`):

   ```text
   Pickaxe       Axe       Shovel
   XXX           XX        X
    F            XF        F
                           F
   ```

   Wood, stone, copper, iron, gold and diamond are supported. Netherite heads can be detached from existing
   netherite tools, which already require vanilla smithing.
   Flint avoids conflicts with vanilla slabs, buttons, nuggets and flint-and-steel recipes.
Craft the matching template with the same pattern, replacing the material with paper. Each recipe makes
   four templates. Acquiring flint unlocks these recipes in the recipe book.
At a smithing table, put the template in the first slot **before** inserting the frame/Shaxe in the second,
then put its matching detached head in the third. This keeps the original smithing interface active.
Repeat for the other heads, in any order. The former smithing crafting grid has been removed.

Put any recognized native tool by itself in a crafting grid to detach its head. Put the head by itself in the
grid to restore that exact tool, including wear and custom data. This is also the route for modded materials.

To extract an installed head, craft the Shaxe with its matching template. The detached head is the output;
the frame with its other heads remains in the crafting grid. The template is consumed. Extract an occupied
head before installing a replacement, so an upgrade cannot silently discard the original.

Mining uses the appropriate intact native head and its harvest tier. Axe stripping, scraping and wax removal,
shovel path creation and campfire extinguishing delegate to the original tool. Combat uses the axe, with an
intact pickaxe or shovel as fallback.

The item sprite is generated from a shared pixel stencil matching the supplied texture reference.
Each head uses its own material palette, extracted automatically for modded tools and resource packs.
Resource reload rebuilds the models. Templates use the
standard Minecraft upgrade-template texture. See [generated sprite details](docs/GENERATED-SPRITES.md).

Aetherial Enchanting is optional. When installed, action-specific enchantments resolve from the active head,
while the Shaxe owns one shared integrity pool. Imported pools use the largest capacity and its current points
(higher current points break equal-capacity ties), without summing or refilling. Renewal uses the highest
available level once for that shared pool. Existing per-head pools migrate automatically.

## Enchanting and repairs

Insert a Shaxe into an anvil to open its workshop. Select **Whole Shaxe** or one of the three head icons.
The whole-tool target edits shared enchantments and the frame name; a head target repairs, combines or
renames only that head. Add an enchanted book, matching native tool/detached head, or the head's native repair
material, then press the hammer. Normal anvil XP charges, prior-work costs, incompatibilities, material counts,
survival limits and anvil wear still apply. The result stays in the work slot for the next operation.

**Use this head** installs a donor tool's exact enchantments, name, metadata and wear for one level, returning
the replaced head to your inventory (or dropping it if full). **Combine / Repair** instead uses normal anvil
combination rules and consumes the donor. Imported over-cap levels are preserved even when a later lower-level
book is applied. There is no enchantment extraction into books.

The scrollable inspection panel separates shared enchantments, local head enchantments and proposed changes.
Equal enchantments are grouped by head scope without moving or spreading them. Different levels remain
separate. Effective head effects and shared effects blocked by local choices are shown explicitly. Hover an
entry for its full text and a description when the installed language resources provide one.

The ordinary enchanting table also supports detached heads and assembled Shaxes. Shared and local levels use the highest compatible
level. An explicit head enchantment takes priority over a conflicting shared one, such as Silk Touch versus
Fortune. Head durability is half native capacity, rounded down with a minimum of one. Imports retain their
wear proportion; detaching restores native capacity and accounts for wear/repairs while installed. Reinstalling
does not halve capacity again or round away existing wear.

Mending repairs eligible heads before ordinary armor, in pickaxe/axe/shovel order. Each head keeps its own
wear; breaking one never consumes the frame. A local Curse of Vanishing can affect the containing Shaxe when
that head is active. Apply curses with that scope in mind.

The three equal-width hotbar sections show pickaxe, axe and shovel wear from left to right. All three stay
visible while any head is damaged or missing; the whole display hides only when all three are full.
Integrity has one separate continuous bar. Tooltips group repeated head enchantments and retain exact
durability, source tools and the separate shared enchantment list.

When a pooled head is removed, it receives a proportional share of current integrity; reinstalling that
owned share returns its points. Swapping/extracting cannot duplicate the shared balance or grant a fresh refill.

## Development

Use a Java 25 JDK and the included wrapper:

```powershell
.\gradlew.bat build runGameTestServer
.\gradlew.bat runGameTestServer -PshaxeAetherialJar=C:/mc/AetherialEnchanting/build/libs/aetherial-0.1.0.jar
.\gradlew.bat runClient -PshaxeClientCheck
```

After joining a test world, the optional client check opens a grid of actual baked item models, including
detached heads, mixed materials, templates, broken heads and glint. F3+T reloads the assets. Normal client
runs do not open this screen. Minecraft 26.2 binds item components when connecting to a world, so this check
deliberately waits for that connection.

On this workspace's migrated Windows installation, the isolated build environment is:

```powershell
$env:JAVA_HOME='C:\mc\.tooling\java25\jdk-25.0.5+8'
$env:GRADLE_USER_HOME='C:\mc\.tooling\gradle-home'
.\gradlew.bat build runGameTestServer
```

The isolation avoids the user's unrelated Android Gradle JVM setting. Build dependencies remain outside this
repository. Native server test fixtures register only when the gametest run sets `shaxe.tests=true`.

API discoveries and verification details are recorded in [the API notes](docs/API-NOTES-CORE.md).
