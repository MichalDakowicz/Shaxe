package shaxe.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Exact palette colors for inventory pixels; held tools retain the ordinary item pipeline. */
public final class GuiItemLighting {
    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
        .withLocation(Identifier.fromNamespaceAndPath("shaxe", "pipeline/gui_item"))
        .withShaderDefine("NO_CARDINAL_LIGHTING")
        .withShaderDefine("NO_OVERLAY")
        .withShaderDefine("ALPHA_CUTOUT", 0.1F)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withCull(true)
        .build();
    public static final RenderType TYPE = RenderType.create("shaxe_gui_item", RenderSetup.builder(PIPELINE)
        .withTexture("Sampler0", TextureAtlas.LOCATION_ITEMS).createRenderSetup());

    private GuiItemLighting() {}

    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }
}
