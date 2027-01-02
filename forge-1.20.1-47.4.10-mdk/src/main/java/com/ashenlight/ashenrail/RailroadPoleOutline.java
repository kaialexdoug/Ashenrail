package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

// Draws an outline round the cars that the railroad pole in the player's hand has picked out:
// the same kind of line as the one round the block you are looking at, the size of the car and
// turned the way the car is. Blue for a picked car; green or red for a moment after the second
// click (see RailroadPoleItem).
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public class RailroadPoleOutline {
    // the outline starts at the top of the rails
    private static final double BOTTOM = 3.0d / 16.0d;

    // a hair bigger than the car, so that the line is not drawn inside its sides
    private static final double PROUD = 0.03d;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        List<RailroadPoleItem.Outline> outlines = RailroadPoleItem.outlines(mc.player.getItemInHand(InteractionHand.MAIN_HAND), mc.level);
        if (outlines.isEmpty()) outlines = RailroadPoleItem.outlines(mc.player.getItemInHand(InteractionHand.OFF_HAND), mc.level);
        if (outlines.isEmpty()) return;

        // everything is drawn from where the camera is
        Vec3 camera = event.getCamera().getPosition();
        float partialTicks = event.getPartialTick();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        for (RailroadPoleItem.Outline outline : outlines) {
            TrainCar car = outline.car();
            if (car.isRemoved()) continue;

            double halfLength = car.getCarLength() / 2.0d + PROUD;
            double halfWidth = car.getCarWidth() / 2.0d + PROUD;
            AABB box = new AABB(-halfWidth, BOTTOM, -halfLength, halfWidth, car.getCarHeight() + PROUD, halfLength);

            float red = (outline.color() >> 16 & 255) / 255.0f;
            float green = (outline.color() >> 8 & 255) / 255.0f;
            float blue = (outline.color() & 255) / 255.0f;

            pose.pushPose();
            pose.translate(
                    Mth.lerp(partialTicks, car.xo, car.getX()) - camera.x,
                    Mth.lerp(partialTicks, car.yo, car.getY()) - camera.y,
                    Mth.lerp(partialTicks, car.zo, car.getZ()) - camera.z);
            // (the box is drawn with its length along the car)
            pose.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(partialTicks, car.yRotO, car.getYRot())));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTicks, car.xRotO, car.getXRot())));
            LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box, red, green, blue, 1.0f);
            pose.popPose();
        }
        buffers.endBatch(RenderType.lines());
    }
}
