package shaxe.client;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import shaxe.HeadItem;
import shaxe.HeadKind;
import shaxe.Heads;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;

/** Native texture pieces are cut into one surface before meshing; material boundaries are not layered walls. */
public final class GeneratedShaxeModel implements ItemModel {
    private final ModelRenderProperties properties;
    private final Matrix4fc transform;
    private final char onlyPart;
    private final TextureAtlasSprite white;
    private final Map<List<BakedQuad>, List<BakedQuad>> guiQuads = new IdentityHashMap<>();
    private final Map<Key, List<BakedQuad>> parts = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, List<BakedQuad>> eldest) {
            return this.size() > 256;
        }
    };
    // These keys belong to the baked model, so resource reload also releases every old atlas reference.
    private final Map<AssemblyKey, Map<Character, List<BakedQuad>>> assemblies = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<AssemblyKey, Map<Character, List<BakedQuad>>> eldest) {
            return this.size() > 128;
        }
    };

    private GeneratedShaxeModel(ModelRenderProperties properties, Matrix4fc transform, char onlyPart,
            TextureAtlasSprite white) {
        this.properties = properties;
        this.transform = transform;
        this.onlyPart = onlyPart;
        this.white = white;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
            ItemDisplayContext context, ClientLevel level, ItemOwner owner, int seed) {
        ItemStack handle = new ItemStack(Items.STICK);
        Material.Baked stick = this.material(handle, resolver, level, owner, seed);
        if (this.onlyPart != 0) {
            ItemStack source = HeadItem.unwrap(item);
            if (!source.isEmpty()) {
                Material.Baked material = this.material(source, resolver, level, owner, seed);
                Key key = new Key(material.sprite(), stick.sprite(), this.onlyPart);
                this.layer(output, material, this.parts.computeIfAbsent(key, GeneratedShaxeModel::generatePart),
                        context, item.hasFoil() || source.hasFoil(), key);
            }
            return;
        }
        Map<Character, ItemStack> sources = new LinkedHashMap<>();
        Map<Character, Material.Baked> materials = new LinkedHashMap<>();
        sources.put('H', handle);
        materials.put('H', stick);
        for (HeadKind kind : HeadKind.values()) {
            ItemStack head = Heads.get(item, kind);
            if (head.isEmpty()) continue;
            char part = switch (kind) { case PICKAXE -> 'P'; case AXE -> 'A'; case SHOVEL -> 'S'; };
            sources.put(part, head);
            materials.put(part, this.material(head, resolver, level, owner, seed));
        }
        AssemblyKey key = new AssemblyKey(stick.sprite(), sprite(materials, 'P'), sprite(materials, 'A'), sprite(materials, 'S'));
        Map<Character, List<BakedQuad>> geometry = this.assemblies.computeIfAbsent(key, this::generateAssembly);
        for (var entry : materials.entrySet()) {
            char part = entry.getKey();
            this.layer(output, entry.getValue(), geometry.getOrDefault(part, List.of()), context,
                    item.hasFoil() || sources.get(part).hasFoil(), key);
        }
    }

    private static TextureAtlasSprite sprite(Map<Character, Material.Baked> materials, char part) {
        Material.Baked material = materials.get(part);
        return material == null ? null : material.sprite();
    }

    private void layer(ItemStackRenderState output, Material.Baked material, List<BakedQuad> quads,
            ItemDisplayContext context, boolean foil, Object identity) {
        if (quads.isEmpty()) return;
        var layer = output.newLayer();
        this.properties.applyToLayer(layer, context);
        // The inventory is a pixel icon: display its sampled palette without directional dimming.
        // A separate GUI material retains the existing shaded geometry and lighting in the hand/world.
        if (context == ItemDisplayContext.GUI) layer.setUsesBlockLight(false);
        layer.setParticleMaterial(material);
        layer.setLocalTransform(this.transform);
        if (context == ItemDisplayContext.GUI) {
            if (this.guiQuads.size() >= 256) this.guiQuads.clear();
            layer.prepareQuadList().addAll(this.guiQuads.computeIfAbsent(quads,
                source -> source.stream().map(GeneratedShaxeModel::guiQuad).toList()));
        } else {
            layer.prepareQuadList().addAll(quads);
        }
        layer.setExtents(() -> CuboidItemModelWrapper.computeExtents(quads));
        if (foil) layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
        if (material.sprite().isAnimated() || foil) output.setAnimated();
        output.appendModelIdentityElement(identity);
    }

    static BakedQuad guiQuad(BakedQuad quad) {
        var original = quad.materialInfo();
        var material = new BakedQuad.MaterialInfo(original.sprite(), original.layer(),
            GuiItemLighting.TYPE, original.tintIndex(), false, 15, false);
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
            quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(), material,
            quad.bakedNormals(), quad.bakedColors());
    }

    private Material.Baked material(ItemStack source, ItemModelResolver resolver,
            ClientLevel level, ItemOwner owner, int seed) {
        ItemStackRenderState nativeState = new ItemStackRenderState();
        resolver.updateForTopItem(nativeState, source, ItemDisplayContext.GUI, level, owner, seed);
        Material.Baked material = nativeState.pickParticleMaterial(RandomSource.create(0));
        return material == null ? this.properties.particleMaterial() : material;
    }

    private record Key(TextureAtlasSprite sprite, TextureAtlasSprite stick, char part) {}
    private record AssemblyKey(TextureAtlasSprite stick, TextureAtlasSprite pickaxe,
            TextureAtlasSprite axe, TextureAtlasSprite shovel) {}

    private static int[] colors(TextureAtlasSprite sprite) {
        int width = sprite.contents().width(), height = sprite.contents().height();
        int[] result = new int[width * height];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            result[x + y * width] = sprite.getPixelRGBA(0, x, y);
        }
        return result;
    }

    private static List<BakedQuad> generatePart(Key key) {
        TextureAtlasSprite sprite = key.sprite(), stick = key.stick();
        int width = sprite.contents().width(), height = sprite.contents().height();
        var pixels = NativeSpriteLayout.pixels(key.part(), width, height, colors(sprite),
                stick.contents().width(), stick.contents().height(), colors(stick));
        boolean[] occupied = new boolean[width * height];
        for (var pixel : pixels) occupied[pixel.x() + pixel.y() * width] = true;
        List<BakedQuad> result = new ArrayList<>();
        for (var pixel : pixels) addPixel(result, sprite, pixel.sourceX(), pixel.sourceY(),
                pixel.x(), pixel.y(), width, height, occupied);
        return List.copyOf(result);
    }

    private Map<Character, List<BakedQuad>> generateAssembly(AssemblyKey key) {
        Map<Character, TextureAtlasSprite> sprites = new LinkedHashMap<>();
        sprites.put('H', key.stick());
        if (key.pickaxe() != null) sprites.put('P', key.pickaxe());
        if (key.axe() != null) sprites.put('A', key.axe());
        if (key.shovel() != null) sprites.put('S', key.shovel());
        List<NativeSpriteAssembly.Texture> textures = new ArrayList<>();
        for (var entry : sprites.entrySet()) {
            TextureAtlasSprite sprite = entry.getValue();
            textures.add(new NativeSpriteAssembly.Texture(entry.getKey(), sprite.contents().width(),
                    sprite.contents().height(), colors(sprite)));
        }
        var assembly = NativeSpriteAssembly.compose(textures);
        int size = assembly.size();
        boolean[] occupied = new boolean[size * size];
        for (var pixel : assembly.pixels()) occupied[pixel.x() + pixel.y() * size] = true;
        Map<Character, List<BakedQuad>> result = new LinkedHashMap<>();
        for (var pixel : assembly.pixels()) {
            // A shared occupancy mask emits side walls only at the outside of the complete tool. The old
            // independent meshes added walls and duplicate front faces through the middle of the head.
            addPixel(result.computeIfAbsent(pixel.part(), ignored -> new ArrayList<>()), sprites.get(pixel.part()),
                    pixel.sourceX(), pixel.sourceY(), pixel.x(), pixel.y(), size, size, occupied,
                    pixel.color(), this.white);
        }
        result.replaceAll((part, quads) -> List.copyOf(quads));
        return Map.copyOf(result);
    }

    private static void addPixel(List<BakedQuad> result, TextureAtlasSprite sprite, int sx, int sy,
            int x, int y, int width, int height, boolean[] occupied) {
        addPixel(result,sprite,sx,sy,x,y,width,height,occupied,0,null);
    }

    private static void addPixel(List<BakedQuad> result, TextureAtlasSprite sprite, int sx, int sy,
            int x, int y, int width, int height, boolean[] occupied, int desiredColor, TextureAtlasSprite white) {
        int color=0xFFFFFFFF;
        if(desiredColor!=0 && desiredColor!=sprite.getPixelRGBA(0,sx,sy)) {
            // Reference calibration includes shades not present in the installed Copper tool palette and
            // Netherite handle colors absent from the stick. A neutral texel carries the generated ARGB
            // exactly, without a second painted item texture or a combinatorial atlas of material variants.
            sprite=white;sx=0;sy=0;color=desiredColor;
        }
        var info = BakedQuad.MaterialInfo.of(new Material.Baked(sprite, false), sprite.transparency(), -1, false, 0, false);
        long uv = UVPair.pack(sprite.getU((sx + 0.5f) / sprite.contents().width()),
                sprite.getV((sy + 0.5f) / sprite.contents().height()));
        float left = x / (float) width, right = (x + 1) / (float) width;
        float bottom = (height - 1 - y) / (float) height, top = (height - y) / (float) height;
        float front = 8.5f / 16, back = 7.5f / 16;
        face(result, info, uv, color, Direction.SOUTH, left,bottom,front, right,bottom,front, right,top,front, left,top,front);
        face(result, info, uv, color, Direction.NORTH, right,bottom,back, left,bottom,back, left,top,back, right,top,back);
        if (!occupied(occupied,width,height,x-1,y)) face(result,info,uv,color,Direction.WEST,
                left,bottom,back, left,bottom,front, left,top,front, left,top,back);
        if (!occupied(occupied,width,height,x+1,y)) face(result,info,uv,color,Direction.EAST,
                right,bottom,front, right,bottom,back, right,top,back, right,top,front);
        if (!occupied(occupied,width,height,x,y-1)) face(result,info,uv,color,Direction.UP,
                left,top,front, right,top,front, right,top,back, left,top,back);
        if (!occupied(occupied,width,height,x,y+1)) face(result,info,uv,color,Direction.DOWN,
                left,bottom,back, right,bottom,back, right,bottom,front, left,bottom,front);
    }

    private static boolean occupied(boolean[] pixels, int width, int height, int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height && pixels[x + y * width];
    }

    private static void face(List<BakedQuad> out, BakedQuad.MaterialInfo material, long uv, int color, Direction direction,
            float ax,float ay,float az,float bx,float by,float bz,
            float cx,float cy,float cz,float dx,float dy,float dz) {
        out.add(new BakedQuad(new Vector3f(ax,ay,az),new Vector3f(bx,by,bz),
                new Vector3f(cx,cy,cz),new Vector3f(dx,dy,dz),uv,uv,uv,uv,direction,material,
                BakedNormals.UNSPECIFIED,BakedColors.of(color)));
    }

    public record Unbaked(String part) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> CODEC = com.mojang.serialization.Codec.STRING
                .optionalFieldOf("part", "").xmap(Unbaked::new, Unbaked::part);
        private static final Identifier BASE = Identifier.fromNamespaceAndPath("shaxe", "item/generated_base");
        @Override public MapCodec<Unbaked> type() { return CODEC; }
        @Override public void resolveDependencies(ResolvableModel.Resolver resolver) { resolver.markDependency(BASE); }
        @Override public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transform) {
            var resolved = context.blockModelBaker().getModel(BASE);
            // Item models bake during reload preparation, before the new atlas is installed. The old
            // live SpriteGetter lookup failed on first load and could retain the previous atlas on reload;
            // materials resolve against the pending stitched atlas used by the rest of this bake.
            var white = context.blockModelBaker().materials()
                    .get(new Material(Identifier.fromNamespaceAndPath("shaxe", "item/pixel")), resolved).sprite();
            return new GeneratedShaxeModel(ModelRenderProperties.fromResolvedModel(context.blockModelBaker(),
                    resolved, resolved.getTopTextureSlots()), transform, this.part.isEmpty() ? (char) 0 : this.part.charAt(0),
                    white);
        }
    }
}
