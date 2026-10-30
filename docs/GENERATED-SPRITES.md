# Generated sprites

Shaxe composes the original Minecraft tool textures. It does not paint new heads, recolor them, or replace
their outlines with a custom silhouette. The handle uses Minecraft's stick texture. Heads are extracted by
aligning that stick texture with each source tool and subtracting matching handle pixels. There are no
rectangular head crops. Differently colored shafts, such as Netherite, are recognized from their lower
overlap with the stick; tiny isolated handle-shading remnants are removed. Head pixels otherwise retain
their source colors and positions. The axe has no downward offset: all three heads mount at the original
upper socket. Detached heads use the same extracted artwork, centered in the item icon. Templates reuse
Minecraft's upgrade-template texture.

The client resolves each stored native tool's loaded item model and obtains its atlas particle sprite. Pixel
Stick alignment is normalized to the standard 16-pixel tool layout, so resource packs with larger textures
retain their source artwork. The mesh is extruded like a normal generated Minecraft item. Its UVs refer directly to
the loaded source atlas, preserving colors, outlines and animated textures. No generated PNG is installed in
the player's resource packs.

NativeSpriteAssembly resolves all head intersections together, assigning each output pixel to exactly one
head. Source alpha contours and the distance to each head's edge guide interlocking masks at the socket.
Dark outer outlines that have become internal joins use adjacent native interior pixels from that same head.
No new colors are painted. One shared occupancy mask emits side faces only around the complete tool's
outside; there are no stacked front surfaces or internal walls between materials. Drawing independent
heads at slightly different depths caused the previous broken-looking overlap and is no longer used.

When an axe is installed, the pickaxe's left arm is removed along the stepped outer contour of the stick
socket. The axe owns the left blade, while the pickaxe retains its right point. With no axe installed the
pickaxe keeps its full native head; detached pickaxe heads also remain unchanged.
The assembled pickaxe and axe pieces sit one vanilla pixel above their original texture position; the
shovel and stick stay in place. The socket cut moves with the pickaxe rather than being recalculated across it.

Detached-head caches have at most 256 entries and assembled-tool caches at most 128 material combinations.
Each baked model owns its caches; resource reload replaces the model and caches together. Head-local glint applies only to that
head, while global enchantments give the complete tool glint. Broken heads retain their standard texture and
show an empty red durability section.

NativeSpriteLayout has no Minecraft imports. tools/NativeSpritePreview.java uses that exact crop/placement
logic with the actual vanilla PNGs and checks that every head and the handle remain visible in all seven
vanilla materials plus a mixed-material tool. The optional gradlew runClient -PshaxeClientCheck screen checks
the actual baked models and GPU rendering after connecting to a test world.

tools/StickMaskCheck.java verifies that matching and recolored shafts are removed, nonrectangular source
head pixels survive, and installed heads do not shift from their source socket.

tools/PixelAssemblyCheck.java checks every one of the 343 vanilla material combinations plus all eight
missing-head configurations: unique output pixels, visible material sections, native source samples, and
identical masks regardless of input-layer order. The preview and in-game model call the same compositor.

Materials are recognized through native tool tags, classes and mining-rule metadata. A mod whose appearance
depends on a special model, shader tint or unrelated particle sprite may require a visual integration. The
standard Minecraft tool texture layout requires none.
