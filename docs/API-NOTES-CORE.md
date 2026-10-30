# Core tool API notes — verified against 26.2 sources

This is Shaxe's holding notebook for discoveries made while implementing its core. Shared background is in
`VanillaStorage/docs/API-NOTES-26.2.md`; no sibling repository was changed.

## Public Shaxe interfaces

- `Shaxe.SHAXE`: `DeferredItem<ShaxeItem>`; `.get()` supplies the registered item.
- `Shaxe.HEADS`: registered custom `DataComponentType<ItemContainerContents>` (`shaxe:heads`). Slots follow
  `HeadKind` ordinal order: `PICKAXE`, `AXE`, `SHOVEL`. The enum order is a persistence contract.
- `Heads.get(ItemStack shaxe, HeadKind kind)`: detached mutable source stack copy, or `ItemStack.EMPTY`.
- `Heads.set(ItemStack shaxe, HeadKind kind, ItemStack head)`: installs one copied source tool, validates its
  kind, and updates outer combat attributes. Empty removes a head. It never consumes the supplied stack.
- `Heads.create(pickaxe, axe, shovel)`: new assembled stack; empty slots are supported.
- `Heads.intact(head)`: present and not `ItemStack.isBroken()`.
- `HeadKind.accepts(stack)`: accepts arbitrary namespaces/materials through `minecraft:pickaxes`, `axes`,
  `shovels`; native axe/shovel subclasses additionally work without an item tag. Nested shaxes are rejected.
- `Heads.miningHead(stack,state)`: selects an intact head by native drop correctness, then native mining
  speed. Ties retain enum order. This uses native tool behavior/components, never material names or tiers.
- `Heads.combatHead(stack)`: intact axe, otherwise pickaxe, otherwise shovel, otherwise null.
- `Heads.refreshCombat(stack)`: updates copied outer attribute and zero-cost weapon components after a head
  change. Normal callers should use `set` instead of writing `Shaxe.HEADS` directly.

Heads preserve the entire tool stack (components, damage, names, enchantments, mod components), normalized to
count one. `ItemContainerContents` internally stores immutable `ItemStackTemplate`s and its own codec and
stream codec, avoiding mutable data component equality/hash bugs. A broken source remains present at
`damage == maxDamage` for rendering and future repair/replacement; it is excluded from every active path.

## Native signatures and delegation

Verified in extracted patched sources in `build/mc-sources`:

- Vanilla pickaxes are plain `Item` with `.pickaxe(ToolMaterial,float,float)` properties; **there is no
  `PickaxeItem` class**. Axes and shovels remain `AxeItem`/`ShovelItem`.
- `Item#getDestroySpeed(ItemStack,BlockState)` / `isCorrectToolForDrops(ItemStack,BlockState)` read the
  `DataComponents.TOOL` rules by default and remain overridable. Shaxe calls the full native stack methods.
- `Item#mineBlock(ItemStack,Level,BlockState,BlockPos,LivingEntity)` returns boolean. Its native default
  applies `Tool.damagePerBlock()` only server-side and only for nonzero block hardness.
- `ItemStack#hurtAndBreak(int,LivingEntity,EquipmentSlot)` calls native item damage hooks, creative checks,
  and `EnchantmentHelper.processDurabilityChange`, then shrinks the source and emits the equipment break event.
  Shaxe invokes native behavior on a detached head, retaining an exhausted source afterward so only that
  head stops working.
- `UseOnContext(Level,@Nullable Player,InteractionHand,ItemStack,BlockHitResult)` publicly permits a nested
  source stack. Reconstruct the hit with its original position, face, location and `isInside`.
- `AxeItem#useOn` calls patched `BlockState#getToolModifiedState` for AXE_STRIP, AXE_SCRAPE, AXE_WAX_OFF;
  shovel calls SHOVEL_FLATTEN/DOUSE. Delegating the source item preserves native sounds/events/datamaps and
  custom item overrides. Shaxe calls the item method inside the outer use pipeline to avoid posting a second
  NeoForge use event/world-placement transaction.
- `Item#canPerformAction(ItemInstance,ItemAbility)` is the 26.2 NeoForge signature (not ItemStack). Shaxe
  forwards each intact head's abilities for live ItemStacks.
- `Item#hurtEnemy` and `postHurtEnemy` are void callbacks. `ItemStack#postHurtEnemy` additionally consumes
  `WEAPON.itemDamagePerAttack()` after calling the item callback. The outer weapon cost is zero because
  the chosen native head's full `postHurtEnemy` already charges its own wear.
- `Weapon(int itemDamagePerAttack,float disableBlockingForSeconds)` retains the native axe shield-disable
  setting while avoiding outer durability. Attack attributes are copied from the currently selected combat
  head and automatically switch after it breaks.
- NeoForge's `ItemStack#getAttributeModifiers()` extension uses the component, then
  `Item#getDefaultAttributeModifiers(ItemStack)` when empty, then `ItemAttributeModifierEvent`. Core copies
  the resolved native modifiers so custom source item attribute overrides are included.
- `ServerPlayerGameMode#destroyBlock(BlockPos)` asks `adjustedState.canHarvestBlock(level,pos,player)`
  before applying native wear, and copies the source into `destroyedWith` before wear. The final-durability
  pickaxe therefore still earns that block's drops; the broken pickaxe only stops the next block's harvest.
  `BlockBehaviour#getDestroyProgress` calls `Player#getDestroySpeed(state,pos)`, which asks the selected
  stack's override. Neither path requires an outer `TOOL` component. The survival gametest exercises the
  actual `gameMode.destroyBlock` path and spawned item entities.
- `ItemStack.CODEC` and `STREAM_CODEC` can round-trip through registry-aware NBT/buffers.
  `registryAccess().createSerializationContext(NbtOps.INSTANCE)` supplies NBT registry context;
  `new RegistryFriendlyByteBuf(Unpooled.buffer(), registryAccess())` supplies wire context.
- Native gametests register `Consumer<GameTestHelper>` in `Registries.TEST_FUNCTION` with a matching
  `data/shaxe/test_instance/*.json` (`minecraft:function`, `minecraft:empty`, `minecraft:default`).

## Scope and verification limits

Seven native test functions cover mixed native mining speed/harvest tier, detached getters, isolated breakage,
full stack persistence/network round-trips, native strip/path behavior, combat wear and fallback attributes,
actual survival breaking/drop eligibility across the last pickaxe use, and a synthetic foreign tool/material.
Execution status is reported by the parent after Gradle dependency bootstrap; these notes alone do not claim
they passed.

The foreign fixture (`MaterialFixture`) registers a plain `Item`, custom material, and custom persistent/
network string component only under `-Dshaxe.tests=true`, set by the Gradle gametest run. Its optional item-tag
reference is harmless when that fixture is absent. The material has 73 durability and 17.25 mining speed,
and an intentionally nonstandard deny tag (diamond ore denied, obsidian allowed), proving no native-material
ID or guessed tier lookup drives Shaxe. Tests preserve its arbitrary component through mining and NBT.

Nested enchantments persist and native durability uses them. World mining efficiency, loot enchantments and
attack enchantment effects normally inspect the equipped outer stack; the later enchantment layer below
adds that redirection. Source items whose custom implementation requires `player.getMainHandItem()` to be
their own source item may need explicit integration. Component/tag-driven tools and ordinary overridden
item callbacks work without enumerating materials. The later detached-head layer below adds crafting and
editable wrapper state; assembled-head extraction and enchantment-combining policy remain separate work.

## Detached heads and crafting (verified native server tests)

`HeadItem.create(HeadKind, ItemStack)` creates one of `Shaxe.PICKAXE_HEAD`, `AXE_HEAD`, `SHOVEL_HEAD`.
`HeadItem.unwrap(ItemStack)` returns a native stack copy or EMPTY for an invalid/non-head wrapper.
`HeadItem#kind()` identifies the wrapper kind. Original native stacks are stored immutably in the separate
`shaxe:source_tool` container component; assembled `shaxe:heads` continues to store native tools directly.

ENCHANTABLE, MAX_DAMAGE, DAMAGE, ENCHANTMENTS, REPAIRABLE, REPAIR_COST, CUSTOM_NAME and UNBREAKABLE mirror
onto a detached head when created. Unwrapping applies those editable wrapper components back onto the
original source, including removal, while preserving all source-only mod components. Vanilla item
enchantment eligibility hooks `supportsEnchantment(ItemStack,Holder<Enchantment>)` and
`isPrimaryItemFor(ItemStack,Holder<Enchantment>)` delegate to that effective source. Repair eligibility is
`ItemStack#isValidRepairItem(ItemStack)` and reads REPAIRABLE directly; there is no needed item override.

Vanilla `RepairItemRecipe` rebuilds a bare output of the first item's registry type and loses its components.
Therefore generic detached heads deliberately return false from `isCombineRepairable(ItemStack)` to prevent
crafting-grid repair erasing their source. Native anvil combining copies the source-bearing wrapper and does
not have this loss, but same-kind heads from different materials share one registry item and will need an
explicit cross-material guard in a later repair/enchantment pass.

The registered `shaxe:head_conversion` special crafting recipe converts exactly one recognized native tool
to a head and exactly one valid head back to its effective original tool. No kind/material whitelist is used.
It deliberately returns no crafting remainder: the output already contains the original source, so a source
item's native remainder would otherwise duplicate value. Foreign fixture tools have a native stick remainder
specifically to exercise this regression through the actual `CraftingMenu`/`ResultSlot` consumption path.

`shaxe:head_crafting` is a data-driven `NormalCraftingRecipe` with native `ShapedRecipePattern` and a
`source_tool` ItemStackTemplate plus serialized `kind`. Source data may name any registered tagged tool and
include its components. Its display exposes the actual detached result for native recipe books/viewers.
The 21 material recipes cover wooden, stone, copper, iron, golden, diamond and netherite heads. Native
material tags are used for all except direct netherite ingots. Pickaxe uses `XXX / <space>F<space>`; axe
uses `XX / XF`; shovel uses `X / F / F`, where X is material and F is consumed flint. Flint distinguishes
the material recipes from native slabs/buttons/nuggets. The second shovel flint fixes a collision found by
the first native test run: iron plus one flint matched vanilla shapeless flint-and-steel regardless of layout.
All three native recipe families remain unchanged. Recipe unlock advancements expose all 21 on acquiring
flint, and the creative tab offers all vanilla head variants plus a mixed shaxe.

26.2 recipe signatures verified:

- `RecipeSerializer<T>` is a record constructed from `MapCodec<T>` and `StreamCodec<RegistryFriendlyByteBuf,T>`.
- `Recipe#assemble(CraftingInput)` has no registry argument. `CustomRecipe` supplies special/hidden-book
  behavior; `NormalCraftingRecipe` supplies category/group/placement support.
- `ShapedRecipePattern.MAP_CODEC` embeds normal `pattern` and `key`; `STREAM_CODEC` preserves native width,
  height and ingredients. `pattern.matches(input)` handles trim and mirroring.
- `CraftingMenu(int,Inventory,ContainerLevelAccess)` computes real server recipe-manager outputs and
  `getSlot(0).safeTake(1,1,player)` executes `ResultSlot.onTake` and real ingredient/remainder consumption.
- A mock player needs a connected packet sink for CraftingMenu's result update; the framework's current
  `makeMockServerPlayerInLevel()` supplies this, although it is deprecated for removal.

Verified at 2026-10-29 22:00 Warsaw: `gradlew build runGameTestServer` succeeds; all 11 required tests
(10 Shaxe plus Minecraft's built-in) pass. New tests select all 21 actual recipe-manager outputs, preserve
native conflicting recipes, perform foreign-tool native-menu roundtrips without duplicated remainders, and
check effective wrapper durability, repair ingredient, enchantments, repair cost, names and mod components.

## Native smithing installation and lossless extraction

Three `SmithingTemplateItem`s are registered at `Shaxe.PICKAXE_TEMPLATE`, `AXE_TEMPLATE`, `SHOVEL_TEMPLATE`.
`HeadTemplates.item(kind)` returns their item; `HeadTemplates.kind(stack)` identifies one or returns null.
Each uses the native constructor with applies-to/ingredient/slot descriptions and native slot sprites, so
the vanilla smithing screen can explain the base and addition instead of treating them as ordinary items.

The blank frame is the same `shaxe:shaxe` item with empty heads; recipe `shaxe:shaxe_frame` consumes one iron
nugget over two sticks. Templates cost paper/flint in pickaxe (`PPP / <space>F<space>`), axe (`PP / PF`) and
shovel (`P / F / F`) silhouettes and return four templates. The creative tab exposes the blank frame and
templates. Crafting recipe unlock advancements trigger from sticks for the frame and flint for templates.

`shaxe:head_installation` is a `SimpleSmithingRecipe` with serialized `kind`, one datapack recipe per kind.
It requires the matching template, a Shaxe, and a valid detached head of that exact wrapper kind. The target
slot must be empty, including rejecting a present broken head, so no installed source is silently discarded.
The output copies the entire base and installs the effective unwrapped source, preserving wrapper anvil/
enchantment edits, other heads, and all unrelated base components. Matching/assembly operate on copies.

The ingredient methods are functional, not cosmetic: `RecipeManager` collects every SmithingRecipe's
`templateIngredient`, `baseIngredient`, and `additionIngredient` into the native SMITHING_TEMPLATE/BASE/
ADDITION `RecipePropertySet`s. `SmithingMenu` uses those synchronized sets for actual slot admission.
`placementInfo` uses the same three ingredients; `SmithingRecipeDisplay` shows a real component-bearing
head and a representative installed iron head result, avoiding a bare generic output that lacks its source.

`shaxe:head_extraction` is a special crafting recipe requiring exactly a Shaxe plus one matching template.
The result is the exact installed native head wrapped as a detached item. Its crafting remainder is one copy
of the frame with only that source slot removed, placed in the original Shaxe input slot; the template is
consumed. Every unrelated installed source and global component survives. This deliberately makes replacing
a head a lossless extract-then-install flow. Empty/malformed slots do not match.

Verified 26.2 signatures:

- `SimpleSmithingRecipe(Recipe.CommonInfo)` provides group/notification/placement caching.
- `SmithingRecipeInput` is a record of `(template, base, addition)` ItemStacks.
- `SmithingRecipe` exposes `Optional<Ingredient> templateIngredient()`, `Ingredient baseIngredient()`,
  `Optional<Ingredient> additionIngredient()`.
- `SmithingMenu(int,Inventory,ContainerLevelAccess)` uses input slots 0/1/2 and result slot 3;
  `onTake` shrinks each input by one and lets the ordinary native menu award the recipe and play its effect.
- `SmithingTemplateItem` takes four Components, base/addition sprite lists, and Item.Properties.

Verified at 2026-10-29 22:04 Warsaw: `gradlew build runGameTestServer` passes all 14 required tests
(13 Shaxe plus Minecraft's built-in). Actual native SmithingMenu tests verify ingredient property sets,
previews without input mutation, exact source/global component retention, and one-unit native consumption
for all three kinds. Invalid template/base/material/wrapper and occupied slots are rejected. Native crafting
extraction verifies its precise remainder and unrelated heads, template count, and an empty output afterward
that prevents repeated extraction. Actual recipe-manager tests verify frame and all template recipe outputs.

## Independent and global enchantments (verified native gameplay)

Raw outer `DataComponents.ENCHANTMENTS` stores only global enchantments added to the assembled Shaxe.
Native head stacks retain only their own enchantments. `ShaxeEnchantments.effective(stack,kind)` makes a
detached native source copy with gameplay enchantments merged: identical keys use the maximum level;
an explicit local head enchantment wins over an incompatible global one. Global enchantments apply only
where the native source supports them. Thus a Silk Touch pickaxe and Fortune shovel coexist, including
when a global conflicting enchantment exists. Native callbacks use the effective copy; writing wear back
restores the original local enchantment component, so globals never become permanent head enchantments.

`Shaxe.ACTIVE_HEAD` is a persistent/network enum bookkeeping component. `getDestroySpeed` selects mining
context; NeoForge `event.level.block.BreakBlockEvent` selects it before ServerPlayerGameMode's pre-wear loot
copy, and `AttackEntityEvent` selects the combat head before Player reads enchanted damage. Item overrides
`getAllEnchantments(ItemStack,RegistryLookup<Enchantment>)` and
`getEnchantmentLevel(ItemInstance,Holder<Enchantment>)` expose the same effective source to native gameplay.
When no intact active head exists, raw globals remain visible so a global Curse of Vanishing still works.
Raw local and global maps remain untouched. NeoForge's patched `EnchantmentsPredicate.Enchantments#matches`
also calls `stack.getAllEnchantments`, which is why native Silk Touch loot predicates see selected locals.

Native Efficiency is an attribute effect (`MINING_EFFICIENCY`, level squared plus one), not part of Tool
mining speed. Equipment effects can describe the previous active head until the next player tick.
`PlayerEvent.BreakSpeed` therefore creates an isolated copy of that player's efficiency attribute, removes
native enchantment modifiers for MAINHAND (identified from loaded enchantment effects) and current source
hand modifiers, then adds the selected effective native tool's modifiers. It corrects the final speed by
the ratio `(base + desiredEfficiency) / (base + actualEquippedEfficiency)`. This preserves existing haste,
fatigue, water and airborne multipliers and unrelated modifiers, and never modifies player attributes.
Native source attack/Unbreaking callbacks receive the same maximum-level effective enchantments.

The assembled item's native enchantability is the maximum ENCHANTABLE value of its installed sources.
Its supportsEnchantment/isPrimaryItemFor union native source eligibility, enabling direct table offers and
anvil books while leaving nested head maps independent. Blank frames have no enchantability. Standalone
heads continue exposing their native editable components and eligibility through HeadItem.

Mending needs one narrow, required mixin (`ExperienceOrbMixin`, MixinExtras `@WrapMethod` around private
`ExperienceOrb#repairPlayerItems(ServerPlayer,int)`). The native helper that selects Mending gear,
`EnchantmentHelper#getRandomItemWith(REPAIR_WITH_XP,...)`, reads **raw** ENCHANTMENTS rather than the
gameplay hook, so it cannot discover nested head-only Mending. The wrapper calls
`ShaxeEnchantments.repairFromXp(player,amount)`, then passes the unspent amount to native repair for ordinary
armor and other equipped items. It uses native `modifyDurabilityToRepairFromXp` and source repair ratios,
repairs only eligible damaged heads (including retained broken heads), and preserves native XP rounding.
Heads are repaired in enum order before ordinary native armor repair. No synthetic outer durability,
synthetic global Mending, or recursive pickup events are introduced. The hook is after native pickup
cancellation and never changes orb value/count, preserving every unit of a merged XP orb.

`AnvilUpdateEvent` rejects Shaxe+Shaxe combinations and head pairs with different underlying source
signatures. Comparing source item IDs alone would admit generic modded tools whose material is a custom
component, so source identity also compares immutable components after removing damage, enchantments,
repair cost and name. Ordinary standalone material repair, books, and renames use native anvil behavior.
`GrindstoneEvent.OnPlaceItem` rejects combining an assembled Shaxe with another input and cross-source head
pairs. Single Shaxe grinding removes globals while retaining every local source/component; single detached
head grinding removes its local enchantments through wrapper synchronization.

Verified at 2026-10-29 22:16 Warsaw: `gradlew build runGameTestServer` succeeds with all 22 required tests
(21 Shaxe plus Minecraft's built-in). New native proofs include:

- Actual survival stone Silk Touch and gravel Fortune III drops, including local-over-global conflict
  precedence and unchanged raw head/global maps.
- Actual Player mining speed with local V, global II, immediate head switching/stale equipped effects,
  and an unrelated external efficiency modifier retained.
- Two hundred native mining uses with seeded Unbreaking: combined local I/global III wear exactly matches
  a native Unbreaking III tool, without leaking III into the stored head or wearing other heads.
- Actual charged `Player.attack` damage matches a native Sharpness III axe even after mining context.
  Mock players do not receive movement packets that normally drive `ServerPlayer.doTick`; the test explicitly
  invokes the real tick to apply equipment modifiers and charge attacks before comparing damage.
- Actual orb pickup restores a broken head with local Mending, leaves unrelated non-Mending heads alone,
  repairs another head with global Mending, consumes two merged orb units without changing shared value,
  and leaves both head and orb untouched when PickupXp is canceled.
- Native EnchantmentMenu offers/application for standalone heads and assembled Shaxes; native anvil material
  repair/global books; cross-material/assembled combination guards; single-item grindstone preservation;
  exact per-head/global component equality after native extraction and smithing reinstallation.

Limitations: source items that inspect the player's held registry item directly may need explicit integration.
Local Curse of Vanishing currently follows active-head gameplay merging and may affect the whole equipped
Shaxe on death; per-head death handling requires a separate explicit policy and is not covered by these tests.

For the later enchantment work, the shipped NeoForge sources verify these extension hooks:

- `IItemExtension#getAllEnchantments(ItemStack, HolderLookup.RegistryLookup<Enchantment>)` returns gameplay
  enchantments, defaulting to `stack.getTagEnchantments()`.
- `IItemExtension#getEnchantmentLevel(ItemInstance, Holder<Enchantment>)` defaults to the raw stored level;
  its contract requires consistency with `getAllEnchantments`.
- `IItemStackExtension#getAllEnchantments(RegistryLookup<Enchantment>)` invokes the item override then
  `EventHooks.getAllEnchantmentLevels`. `ItemInstanceExtension#getEnchantmentLevel` invokes its override
  then `EventHooks.getEnchantmentLevelSpecific`.
- `EnchantmentHelper` uses these gameplay methods in several paths, but selecting the proper head still
  requires block/attack context; simply merging enchantments would give unrelated heads' effects.
