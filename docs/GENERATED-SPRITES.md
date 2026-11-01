# Generated sprites

Assembled tools use one shared 16×16 shading stencil matching the user's seven-material reference.
Each pixel has exactly one owner: handle, axe (left blade), pickaxe (right point), or shovel (top cap).
Mixed materials use the owning head's palette; missing heads leave their section empty. The handle
follows the first installed head in pickaxe/axe/shovel order, including the dark Netherite handle.

There are no overlapping source tool layers or rectangular head crops in the assembled sprite.
ReferenceSpritePattern stores a common stencil and compact palette profiles, rather than a PNG for every
possible material combination. Unchanged vanilla source sets are recognized by pixel fingerprints and
use calibrated reference colors. Copper's reference colors differ from the installed vanilla palette.
Unknown materials and changed resource-pack sprites supply their own head and handle colors, sorted
by brightness and mapped onto the stencil's shading roles.

NativeSpriteAssembly is game-free and shared by the preview, verification tools, and live item model.
The model samples matching colors directly from the loaded source atlas. Reference shades absent from
the source use a neutral white utility texel with per-quad ARGB colors. This also supports the Netherite
handle without changing Minecraft's stick asset. No generated resource pack is installed. One occupancy
mask emits only external side walls; material boundaries have no duplicate surfaces.
The neutral texel is resolved through the pending material baker. Accessing the live atlas during
model preparation fails on the first startup and can retain stale sprite coordinates after a reload.

Detached heads still use NativeSpriteLayout's source-art extraction: align the loaded stick with the
tool shaft and subtract matching or recolored handle pixels. Their nonrectangular native head shapes
are centered in the icon. Templates reuse Minecraft's upgrade-template texture.

Detached-head caches hold at most 256 entries, assembled caches at most 128 combinations. Resource
reload replaces the baked model and its caches, including all atlas references. Local glint applies
to the owning head; global enchantments apply glint to the complete tool. Broken heads remain visible
with an empty red durability section.

## Verification

- `gradlew -I tools/generated-model-bake-check.gradle generatedModelBakeCheck` invokes the real
  generated-model bake with an unavailable live atlas and then a stale live atlas, checking all four
  item types use the pending reload's sprite without launching a client
- tools/ImportSpriteReference.java reproduces the shared stencil and calibrated palettes from the
  original 3330×520 reference and installed vanilla source textures
- tools/ReferenceGoalCheck.java compares all seven generated sprites against reference fingerprints
  and optionally the original image: 1792 of 1792 pixels match, including transparency; it also checks
  synthetic modded materials use their own palettes
- tools/PixelAssemblyCheck.java checks 343 material combinations and eight missing-head configurations
  for unique output pixels, visible parts, opaque source samples, and input-order independence
- tools/StickMaskCheck.java checks detached-head extraction
- tools/NativeSpritePreview.java exports the actual compositor output as a nearest-neighbor preview

Offline comparison verifies generator pixels. GPU rendering, lighting, glint and reload appearance
still need a user-supplied in-game screenshot; Computer Use is not used for this project.
Special modded models whose particle sprite is unrelated to their visible tool, or whose appearance
depends on shader tint, may require an explicit integration.
