# Generated item colors and atlas sprites

Verified against the extracted Minecraft 26.2 and NeoForge 26.2.0.63 sources:

- resolve custom item materials during baking with
  context.blockModelBaker().materials().get(new Material(spriteIdentifier), resolvedModel).sprite()
- ItemModel.BakingContext.sprites() exposes the live AtlasManager, whose sprite lookup is populated
  only after upload; calling it from Unbaked.bake on a cold start throws Atlas not initialized and
  causes the generated item model to be replaced by the purple-and-black missing model
- MaterialBaker uses the pending SpriteLoader.Preparations, so it resolves the current reload's
  sprites before upload rather than the previous reload's atlas
- the item atlas directory source includes textures/item across namespaces, including Shaxe's
  neutral item/pixel utility texture
- the extended BakedQuad constructor accepts BakedNormals and BakedColors; BakedColors.of(int)
  supplies uniform ARGB vertex color, allowing exact generated shades over the white utility texel
- TextureAtlasSprite.getPixelRGBA(frame, x, y) returns ARGB source samples used by the compositor

The baked model owns both generated geometry caches, so a resource reload releases old atlas references.

# Direct crafting, upgrades and inventory lighting

Shared background: `VanillaStorage/docs/API-NOTES-26.2.md` and `docs/API-NOTES-CORE.md`.

`shaxe:shaxe_crafting` uses native `ShapedRecipePattern`, `NormalCraftingRecipe` placement and display codecs.
Its fixed 3x3 matching deliberately rejects mirroring, since each material cell names a physical head.
216 data recipes cover the six independently selectable material choices for pickaxe, axe and shovel.
Pickaxe uses the two equal top-right ingredients; shovel uses top-left; axe uses middle-left. The remaining
nonempty cells are sticks. Native CraftingMenu consumption and recipe-book displays are retained.

`SmithingMenu` delegates public constructors to a private `(int, Inventory, ContainerLevelAccess, Level)`
constructor. Slots 0-2 are native inputs, 3 is the native result, and 4-39 are player inventory. Slots 40-42
are read-only projections of installed heads, not independently stored stacks. They reject all transfers;
`clicked(int,int,ContainerInput,Player)` selects a head on both sides. `ContainerInput` replaces older
`ClickType`. A native DataSlot synchronizes selection. There is no extra crafting container.

`clickMenuButton(Player,int)` handles the hammer. It validates the current frame, selected head, material
and template on the server, updates the frame in place, and consumes one material. Netherite only accepts
a diamond head and consumes the native upgrade template as well. The native result slot stays empty in
upgrade mode. Template visibility depends on the selected diamond head or an already inserted template,
so switching selections cannot hide an owned item. Legacy head-template installation and native smithing
retain their ordinary recipe result path. Shift-click destinations are bounded before the virtual slots.

`TransmuteRecipe.createWithOriginalComponents(ItemStackTemplate,ItemStack)` is vanilla smithing's stack
conversion: new native item defaults plus the old component patch. This preserves local enchantments and
mod data while allowing new material defaults. Heads.set preserves the frame and other heads. Old direct
netherite head recipes were removed because they bypassed the required smithing template.

Slot coordinate fields are final in the compile artifact, unlike the stale extracted source. Client-only
mutable accessors reposition native inputs. The upgrade screen replaces vanilla armor-preview rendering,
adds three head selectors and one material slot, and sends the hammer through handleInventoryButtonClick.

Minecraft's ENTITY_TRANSLUCENT_EMISSIVE pipeline still defines PER_FACE_LIGHTING and can darken colors:
EMISSIVE alone only removes the light map. GuiItemLighting registers an inventory-only pipeline through
RegisterRenderPipelinesEvent.registerPipeline. It uses the ENTITY_EMISSIVE_SNIPPET with NO_CARDINAL_LIGHTING
and NO_OVERLAY, normal alpha blending, culling and the native item atlas. GeneratedShaxeModel caches GUI
quad copies with that material while retaining original colors, texels and geometry. Hand/world layers
continue to use the original quads and materials. Resource reload releases the model-owned GUI cache.

The native direct_crafting_and_upgrades regression covers all 216 combinations, actual crafting consumption,
head selection without extraction, enchantment/metadata preservation, material defaults, single consumption,
invalid/repeated/downgrade rejection, diamond/template visibility, netherite gating, close recovery and native
smithing. The offline generatedModelBakeCheck verifies unlit GUI pipeline flags, unchanged sampled colors and
original held quads, alongside existing bake/reload checks. In-game screen and GPU appearance still require
manual verification.

# Anvil workshop, shared integrity and half durability

User decisions: whole-tool or per-head apply/combine (no enchantment extraction); exact head import is a
separate operation returning the replaced head; largest existing integrity pool wins, never a sum/refill;
three equal durability segments stay visible together until all heads are full; installed heads have half
native capacity as the combined-tool tradeoff.

AnvilMenuMixin wraps native createResult, projecting Container.getItem reads in createResult and
createResultInternal onto the selected native head and normalized donor. Native cost/repair/compatibility
logic and NeoForge update hooks execute against those sources. Broadcasts are suppressed during projection;
only the assembled result is synchronized. Existing imported enchantment levels are restored after native
calculation to prevent vanilla clamping them downward. Operations with no change except prior-work cost are
refused. Native onTake owns XP, repair material counts, cancellation hooks and anvil wear. The hammer takes
that native result and keeps it in the input slot; cancellation cannot duplicate it. Exact imports cost one
level, consume one donor, and return the original head, dropping it if inventory insertion fails.

Anvil input/result/player inventory indices remain 0/1/2/3-38. Four read-only target projections append at
39-42; all transfer and creative-clone paths are blocked. DataSlots sync target and operation mode.
ContainerInput is the current native click enum. The client widens the interface, repositions existing slots,
retains target-aware rename packets, and adds a scrollable comparison panel. Shared/local/effective effects
are distinct. EnchantmentGroups groups only identical holder+level pairs and labels head scope without
changing gameplay data. Description hover uses installed .desc/.description translations when available.
Both Slot coordinates and AbstractContainerScreen image dimensions are final in the compile artifact;
client-only Mutable accessors change their layout. Client appearance has not been verified in-game.

HeadWear stores native capacity and the native/scaled damage origin in a serialized component on each
installed head. Capacity becomes max(1,floor(native/2)) exactly once. Detaching restores native units and
accounts for wear/repair since installation; an unchanged remove/reinsert cycle preserves exact imported
wear even for odd capacities. Structural conversion writes DAMAGE directly because a repair-blocking curse
must not veto a change of units. Native anvil repair/Mending and breakage operate on the half-capacity stack.
Upgrades restore native units before transmutation and scale the new material once. Inventory migration
handles old unscaled heads. All three four-pixel segments remain visible together until all heads are full.

SharedIntegrity discovers optional aetherial:integrity dynamically. Aetherial's public record current/max
and constructor are reflected at the narrow component boundary; no hard dependency is introduced. The
largest capacity wins on import; equal capacity chooses higher current. Installed heads have no separate
pool. Existing nested pools migrate to the frame, preserving the winning current value. Extraction allocates
an equal share of current points across installed heads without duplicating points. An ownership UUID lets
reinstalling that same extracted share restore its points without treating unrelated imported pools as a sum.

Optional Pseudo mixins adapt Aetherial's raw action enchantment readers to the active effective native head;
Renewal alone reads the highest installed compatible level and still executes once on the frame. The native
integrity grant sweeps each head view and maintains one canonical pool, without clearing it merely because
the active head changed. Highest-priority Shaxe block/combat/use listeners establish action context first.
Quickstripper needs both the native axe and the original held-stack identity: its begin context is rebound
to the frame and optional hold ticks use the original Aetherial implementation. Native axe/pickaxe/shovel
item tags expose the combined tool to native tag-based effect gates.

Validation: native Shaxe tests exercise local/global repair/books/names, conflict and XP rejection, imported
Efficiency VII/Fortune V preservation, original-head return, grouped display, half durability across all
materials/kinds, wear-preserving detach/reinstall, native breakage/Mending and source metadata. The optional
Aetherial fixture uses its real jar to verify old-pool migration, largest-pool ownership, active-head levels,
Renewal aggregation, Quickstripper recognition, actual backlash spending and extraction point conservation.
Use -PshaxeAetherialJar=<absolute jar> for that run. The test server now selects --tests shaxe:* explicitly;
namespace enabling alone also ran sibling Aetherial tests. An exploratory unfiltered combined run passed
606/609 tests; three unrelated Aetherial Jab fixtures failed with null mock-player connections. No sibling
source files were changed. The targeted Shaxe suite is the acceptance suite for this change.

# Container-screen overlay, keybind and server packet (enchant manager)
- NeoForge sources jar (not in `build/mc-sources`): `~/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/26.2.0.63/*/neoforge-26.2.0.63-sources.jar`.
- Key: `new KeyMapping(name, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, key, new KeyMapping.Category(Identifier))`; register the category with `RegisterKeyMappingsEvent#registerCategory` first. Category lang key is `key.category.<ns>.<path>`.
- Screen hooks on `NeoForge.EVENT_BUS`: `ScreenEvent.KeyPressed.Pre`, `MouseButtonPressed.Pre`, `MouseButtonReleased.Pre`, `Render.Foreground`, `Closing`; cancel to swallow. Hovered slot is `AbstractContainerScreen.hoveredSlot` (protected, needs an accessor).
- Do not swap screens to show a panel: `AbstractContainerScreen.removed()` calls `menu.removed(player)`.
- Packets: `RegisterPayloadHandlersEvent#registrar(version).playToServer(type, codec, handler)`; client sends with `ClientPacketDistributor.sendToServer`. `Identifier.STREAM_CODEC` exists. `ServerPlayer.sendOverlayMessage(Component)` is the action bar; `Player.hasInfiniteMaterials()` replaces `getAbilities().instabuild`.
- Local build note: the global `~/.gradle/gradle.properties` pins an invalid `org.gradle.java.home`; run with `-Dorg.gradle.java.home=<~/.gradle/jdks/eclipse_adoptium-25-amd64-windows.2>`.
