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
