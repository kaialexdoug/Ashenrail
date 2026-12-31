package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Draws an outline round the track that the track item in the player's hand has selected: the
// same kind of line as the one round the block you are looking at, in the colour of the line of
// particles that shows where the link would run (see TrackItem).
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public class TrackSelectionOutline {
    private static final float RED = 0.35f, GREEN = 0.95f, BLUE = 1.0f;

    // a hair bigger than the track, so that the line is not drawn inside its sides
    private static final double PROUD = 0.005d;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        BlockPos selected = TrackItem.selection(mc.player.getMainHandItem(), mc.level);
        if (selected == null) selected = TrackItem.selection(mc.player.getOffhandItem(), mc.level);
        if (selected == null) return;

        BlockState state = mc.level.getBlockState(selected);
        if (!(state.getBlock() instanceof TrackBlock)) return;

        // everything is drawn from where the camera is
        Vec3 camera = event.getCamera().getPosition();
        AABB box = state.getShape(mc.level, selected).bounds()
                .move(selected)
                .inflate(PROUD)
                .move(-camera.x, -camera.y, -camera.z);

        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box, RED, GREEN, BLUE, 1.0f);
        buffers.endBatch(RenderType.lines());
    }
}
