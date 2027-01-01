package com.ashenlight.ashenrail;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

// What oil looks like, from outside and from inside. Someone whose eyes are in it sees nothing but
// oil: it covers the whole view. (Its pictures are made by model_tools/OilTextures.java.) Client only.
public class OilLook implements IClientFluidTypeExtensions {
    private static final ResourceLocation STILL = new ResourceLocation(AshenRail.MODID, "block/oil_still");
    private static final ResourceLocation FLOWING = new ResourceLocation(AshenRail.MODID, "block/oil_flow");
    private static final ResourceLocation INSIDE = new ResourceLocation(AshenRail.MODID, "textures/misc/inside_oil.png");

    @Override
    public ResourceLocation getStillTexture() {
        return STILL;
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return FLOWING;
    }

    @Override
    public ResourceLocation getRenderOverlayTexture(Minecraft minecraft) {
        return INSIDE;
    }

    // The view from inside: as the game does it for water, drifting as the player looks around, but
    // nothing can be seen through it, and it covers the player's hand too.
    @Override
    public void renderOverlay(Minecraft minecraft, PoseStack poseStack) {
        float aside = -minecraft.player.getYRot() / 64.0f, up = minecraft.player.getXRot() / 64.0f;
        Matrix4f pose = poseStack.last().pose();

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, INSIDE);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.vertex(pose, -2.0f, -2.0f, -0.5f).uv(4.0f + aside, 4.0f + up).endVertex();
        builder.vertex(pose, 2.0f, -2.0f, -0.5f).uv(aside, 4.0f + up).endVertex();
        builder.vertex(pose, 2.0f, 2.0f, -0.5f).uv(aside, up).endVertex();
        builder.vertex(pose, -2.0f, 2.0f, -0.5f).uv(4.0f + aside, up).endVertex();
        BufferUploader.drawWithShader(builder.end());
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    // (for a camera that is in the oil without being the player's eyes: it is black all around)
    @Override
    public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector3f fluidFogColor) {
        return new Vector3f(0.02f, 0.02f, 0.025f);
    }

    @Override
    public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick, float nearDistance, float farDistance, FogShape shape) {
        RenderSystem.setShaderFogStart(0.0f);
        RenderSystem.setShaderFogEnd(0.75f);
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
    }
}
