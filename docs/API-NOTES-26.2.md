# Generated item colors and atlas sprites

Verified against the extracted Minecraft 26.2 and NeoForge 26.2.0.63 sources:

- ItemModel.BakingContext.sprites().get(SpriteId) resolves an item atlas sprite at bake time
- new SpriteId(TextureAtlas.LOCATION_ITEMS, Identifier) addresses that sprite
- the item atlas directory source includes textures/item across namespaces, including Shaxe's
  neutral item/pixel utility texture
- the extended BakedQuad constructor accepts BakedNormals and BakedColors; BakedColors.of(int)
  supplies uniform ARGB vertex color, allowing exact generated shades over the white utility texel
- TextureAtlasSprite.getPixelRGBA(frame, x, y) returns ARGB source samples used by the compositor

The baked model owns both generated geometry caches, so a resource reload releases old atlas references.
