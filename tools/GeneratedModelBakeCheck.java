package shaxe.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import net.neoforged.neoforge.client.entity.animation.json.AnimationLoader;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.List;

/** Runs the actual item-model bake without starting Minecraft or creating a GPU device. */
public final class GeneratedModelBakeCheck {
    private static final Identifier PIXEL = Identifier.fromNamespaceAndPath("shaxe", "item/pixel");
    private static final Identifier BASE = Identifier.fromNamespaceAndPath("shaxe", "item/generated_base");
    private static final String[] PARTS = {"", "p", "a", "s"};

    private static final UnbakedModel BASE_MODEL = new UnbakedModel() {
        @Override public TextureSlots.Data textureSlots() {
            return new TextureSlots.Data.Builder().addTexture("particle", new Material(PIXEL)).build();
        }
    };

    private static final ResolvedModel RESOLVED = new ResolvedModel() {
        @Override public UnbakedModel wrapped() { return BASE_MODEL; }
        @Override public ResolvedModel parent() { return null; }
        @Override public String debugName() { return BASE.toString(); }
    };

    public static void main(String[] args) throws Exception {
        var liveCalls = new AtomicInteger();
        try (var first = new TestSprite(0); var second = new TestSprite(4)) {
            SpriteGetter uninitializedLiveAtlas = id -> {
                liveCalls.incrementAndGet();
                throw new NullPointerException("Atlas not initialized: " + id);
            };
            var cold = bakeAll(first, uninitializedLiveAtlas);
            SpriteGetter previousLiveAtlas = id -> {
                liveCalls.incrementAndGet();
                return first;
            };
            var reloaded = bakeAll(second, previousLiveAtlas);
            checkGuiLighting(cold[0], first);
            for (int i = 0; i < PARTS.length; i++) {
                check(sprite(cold[i]) == first, "Cold model lost its original sprite: " + PARTS[i]);
                check(sprite(reloaded[i]) == second, "Reload retained the old atlas: " + PARTS[i]);
                check(cold[i] != reloaded[i], "Reload reused a baked model: " + PARTS[i]);
            }
            check(liveCalls.get() == 0, "Bake queried the live atlas " + liveCalls.get() + " times");
        }
        System.out.println("Generated models bake before atlas upload, reload cleanly, and use unlit GUI colors with unchanged hand materials");
    }

    private static void checkGuiLighting(GeneratedShaxeModel model, TextureAtlasSprite sprite) throws Exception {
        Material.Baked material = new Material.Baked(sprite, false);
        var info = BakedQuad.MaterialInfo.of(material, sprite.transparency(), -1, false, 0, false);
        var quad = new BakedQuad(new Vector3f(0, 0, 1), new Vector3f(1, 0, 1),
            new Vector3f(1, 1, 1), new Vector3f(0, 1, 1), 0, 0, 0, 0, Direction.SOUTH,
            info, BakedNormals.UNSPECIFIED, BakedColors.of(0xFFB57943));
        var layer = GeneratedShaxeModel.class.getDeclaredMethod("layer", ItemStackRenderState.class,
            Material.Baked.class, List.class, ItemDisplayContext.class, boolean.class, Object.class);
        layer.setAccessible(true);
        var gui = new ItemStackRenderState();
        var hand = new ItemStackRenderState();
        layer.invoke(model, gui, material, List.of(quad), ItemDisplayContext.GUI, false, "gui");
        layer.invoke(model, hand, material, List.of(quad), ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, false, "hand");
        Field layers = ItemStackRenderState.class.getDeclaredField("layers");
        layers.setAccessible(true);
        var guiQuad = ((ItemStackRenderState.LayerRenderState[]) layers.get(gui))[0].prepareQuadList().getFirst();
        var handQuad = ((ItemStackRenderState.LayerRenderState[]) layers.get(hand))[0].prepareQuadList().getFirst();
        check(guiQuad.materialInfo().itemRenderType() == GuiItemLighting.TYPE && !gui.usesBlockLight(), "GUI retained shaded item pipeline");
        check(guiQuad.bakedColors().equals(quad.bakedColors()) && guiQuad.packedUV0() == quad.packedUV0(), "GUI changed source colors or texels");
        check(handQuad == quad, "GUI lighting change modified the held geometry/material");
        var flags = GuiItemLighting.PIPELINE.getShaderDefines().flags();
        check(flags.containsAll(List.of("EMISSIVE", "NO_CARDINAL_LIGHTING", "NO_OVERLAY"))
            && !flags.contains("PER_FACE_LIGHTING"), "GUI shader can still darken the palette");
    }

    private static GeneratedShaxeModel[] bakeAll(TextureAtlasSprite pendingSprite, SpriteGetter live) throws Exception {
        var materialCalls = new AtomicInteger();
        MaterialBaker materials = new MaterialBaker(pendingSprite) {
            @Override protected Material.Baked bake(Material material) {
                materialCalls.incrementAndGet();
                check(material.sprite().equals(PIXEL), "Unexpected material: " + material);
                check(!material.forceTranslucent(), "Neutral pixel unexpectedly forces translucency");
                return new Material.Baked(pendingSprite, false);
            }
        };
        // Only the baker boundary is substituted. Real MaterialBaker caching, texture-slot resolution,
        // ModelRenderProperties and GeneratedShaxeModel.Unbaked.bake run with the production classes.
        ModelBaker baker = (ModelBaker) Proxy.newProxyInstance(ModelBaker.class.getClassLoader(),
                new Class<?>[]{ModelBaker.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getModel" -> {
                        check(BASE.equals(arguments[0]), "Unexpected base model: " + arguments[0]);
                        yield RESOLVED;
                    }
                    case "materials" -> materials;
                    default -> throw new AssertionError("Unexpected baker call: " + method);
                });
        var context = new ItemModel.BakingContext(baker, null, live, null, null, null,
                AnimationLoader.PendingAnimations.EMPTY);
        var result = new GeneratedShaxeModel[PARTS.length];
        for (int i = 0; i < PARTS.length; i++) {
            var baked = new GeneratedShaxeModel.Unbaked(PARTS[i]).bake(context, new Matrix4f());
            check(baked instanceof GeneratedShaxeModel, "Generated model was not baked: " + PARTS[i]);
            result[i] = (GeneratedShaxeModel) baked;
            check(sprite(result[i]) == pendingSprite, "Bake selected the wrong atlas: " + PARTS[i]);
        }
        check(materialCalls.get() == 1, "Pending pixel did not pass through MaterialBaker");
        return result;
    }

    private static TextureAtlasSprite sprite(GeneratedShaxeModel model) throws Exception {
        // Observe the selected sprite without adding a production-only testing accessor.
        Field white = GeneratedShaxeModel.class.getDeclaredField("white");
        white.setAccessible(true);
        return (TextureAtlasSprite) white.get(model);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class TestSprite extends TextureAtlasSprite {
        private TestSprite(int x) {
            super(TextureAtlas.LOCATION_ITEMS, createContents(), 16, 16, x, 0, 0);
        }

        private static SpriteContents createContents() {
            var image = new NativeImage(1, 1, false);
            image.setPixel(0, 0, 0xFFFFFFFF);
            return new SpriteContents(PIXEL, new FrameSize(1, 1), image);
        }
    }
}
