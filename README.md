# Shaxe

A composable paxel for **Minecraft 26.2 / NeoForge 26.2.0.63**, built with Java 25.
Pickaxe, axe and shovel heads can use different materials. They retain their own native mining rules,
durability, enchantments, names, and mod components. Exhausting one head leaves the others usable.

## Crafting and assembly

1. Craft a frame: an iron nugget above two sticks in one vertical column.
2. Craft heads from a tool material (`X`) and flint (`F`):

   ```text
   Pickaxe       Axe       Shovel
   XXX           XX        X
    F            XF        F
                           F
   ```

   Wood, stone, copper, iron, gold, diamond and netherite are supported. Netherite heads use ingots.
   Flint avoids conflicts with vanilla slabs, buttons, nuggets and flint-and-steel recipes.
3. Craft the matching template with the same pattern, replacing the material with paper. Each recipe makes
   four templates. Acquiring flint unlocks these recipes in the recipe book.
4. At a smithing table, put the template in the first slot, the frame/Shaxe in the second, and its matching
   detached head in the third. Repeat for the other heads, in any order.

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

Aetherial Enchanting integration is deliberately deferred.

## Enchanting and repairs

Enchant a detached head for a local effect, or enchant the assembled Shaxe for an effect shared by its heads.
Both routes use the normal enchanting table and anvil. Shared and local levels use the highest compatible
level. An explicit head enchantment takes priority over a conflicting shared one, such as Silk Touch versus
Fortune. Extract a head to repair it with its native material, then smith it back onto the frame.

Mending repairs eligible heads before ordinary armor, in pickaxe/axe/shovel order. Each head keeps its own
wear; breaking one never consumes the frame. A local Curse of Vanishing can affect the containing Shaxe when
that head is active. Apply curses with that scope in mind.

The three hotbar sections show pickaxe, axe and shovel wear from left to right. Tooltips give exact remaining
durability, source tools, local enchantments, and the separate shared enchantment list.

## Development

Use a Java 25 JDK and the included wrapper:

```powershell
.\gradlew.bat build runGameTestServer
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
