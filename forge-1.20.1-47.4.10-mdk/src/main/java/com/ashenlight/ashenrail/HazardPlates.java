package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.lighting.QuadLighter;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

// The black and yellow plates on the track that a train assembler is linked to: four of them, each a
// block long, between the rails, with arrow heads that point the way a car built there will. They
// follow the track, so they bend with a curve. A placed assembler draws its own, and while an
// assembler that is linked to a track is in someone's hand, they are drawn for that.
//
// Their top is half a pixel lower than that of the rails and of the third rail, which stands out of
// the middle of them on powered track; they are at the same height on every track.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public class HazardPlates implements BlockEntityRenderer<TrainAssemblerBlockEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(AshenRail.MODID, "block/hazard_plate");

    // in pixels. (They lie on the sleepers, which are one high, and are a hair narrower than the space
    // between the feet of the rails.)
    private static final float TOP = 2.5f, BOTTOM = 1.0f, HALF_WIDTH = 4.9f;
    private static final float GAP = 0.5f;          // left out at each end of a plate

    public HazardPlates(BlockEntityRendererProvider.Context context) {

    }

    @Override
    public void render(TrainAssemblerBlockEntity assembler, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        AssemblyTrack track = assembler.getTrack();
        if (track == null || assembler.getLevel() == null) return;
        draw(assembler.getLevel(), track, Vec3.atLowerCornerOf(assembler.getBlockPos()), pose, buffers.getBuffer(RenderType.solid()));
    }

    // they are some way off the block that draws them
    @Override
    public boolean shouldRenderOffScreen(TrainAssemblerBlockEntity assembler) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;

        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        boolean any = false;
        for (Player player : minecraft.level.players()) {
            for (InteractionHand hand : InteractionHand.values()) {
                AssemblyTrack track = TrainAssemblerItem.link(player.getItemInHand(hand), minecraft.level);
                if (track == null) continue;
                draw(minecraft.level, track, event.getCamera().getPosition(), event.getPoseStack(), buffers.getBuffer(RenderType.solid()));
                any = true;
            }
        }
        if (any) buffers.endBatch(RenderType.solid());
    }

    // `origin`: where in the world the pose stack is
    private static void draw(Level level, AssemblyTrack track, Vec3 origin, PoseStack pose, VertexConsumer out) {
        TextureAtlasSprite picture = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(TEXTURE);
        List<Vec3> points = track.points();
        int steps = AssemblyTrack.STEPS_IN_BLOCK;

        for (int plate = 0; plate < AssemblyTrack.LENGTH; plate++) {
            Vec3 middle = points.get(plate * steps + steps / 2);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(middle.x, middle.y + 0.1d, middle.z));

            Cut before = null;
            for (int i = 0; i <= steps; i++) {
                // how far along the plate this is, in pixels
                float along = Math.max(GAP, Math.min(16.0f - GAP, 16.0f * i / steps));
                Cut cut = cut(points, plate * steps + along * steps / 16.0f, along, origin);
                if (i == 0) end(pose, out, picture, light, cut, -1.0f);
                if (i == steps) end(pose, out, picture, light, cut, 1.0f);
                if (before != null) piece(pose, out, picture, light, before, cut);
                before = cut;
            }
        }
    }

    // A cut across the plates: its middle, the way that is forward there (and so the way that is to the
    // right of it: -z, x), and which row of the picture is there.
    private record Cut(float x, float y, float z, float aheadX, float aheadZ, float along) {
        float rightX() {
            return -this.aheadZ;
        }

        float rightZ() {
            return this.aheadX;
        }
    }

    // `at`: how many points from the first one
    private static Cut cut(List<Vec3> points, float at, float along, Vec3 origin) {
        int last = points.size() - 1;
        int from = Math.min(last - 1, (int) at);
        Vec3 point = points.get(from).lerp(points.get(from + 1), at - from);

        // (from the neighbours on both sides, so that two pieces that meet agree about it)
        Vec3 ahead = direction(points, from).lerp(direction(points, from + 1), at - from).normalize();
        return new Cut((float) (point.x - origin.x), (float) (point.y - origin.y), (float) (point.z - origin.z), (float) ahead.x, (float) ahead.z, along);
    }

    private static Vec3 direction(List<Vec3> points, int i) {
        return points.get(Math.min(points.size() - 1, i + 1)).subtract(points.get(Math.max(0, i - 1))).normalize();
    }

    private static void piece(PoseStack pose, VertexConsumer out, TextureAtlasSprite picture, int light, Cut back, Cut front) {
        float left = picture.getU(8.0f - HALF_WIDTH), right = picture.getU(8.0f + HALF_WIDTH);
        float backV = picture.getV(16.0f - back.along), frontV = picture.getV(16.0f - front.along);

        // (the corners of each side go round against the clock, as it is seen from outside)
        corner(pose, out, light, back, -1, TOP, left, backV, 0, 1, 0);
        corner(pose, out, light, back, 1, TOP, right, backV, 0, 1, 0);
        corner(pose, out, light, front, 1, TOP, right, frontV, 0, 1, 0);
        corner(pose, out, light, front, -1, TOP, left, frontV, 0, 1, 0);

        // the edges, which are dark: a strip at the side of the picture
        float outer = picture.getU(0.5f), inner = picture.getU(2.0f);
        corner(pose, out, light, front, -1, BOTTOM, outer, frontV, -front.rightX(), 0, -front.rightZ());
        corner(pose, out, light, back, -1, BOTTOM, outer, backV, -back.rightX(), 0, -back.rightZ());
        corner(pose, out, light, back, -1, TOP, inner, backV, -back.rightX(), 0, -back.rightZ());
        corner(pose, out, light, front, -1, TOP, inner, frontV, -front.rightX(), 0, -front.rightZ());

        corner(pose, out, light, back, 1, BOTTOM, outer, backV, back.rightX(), 0, back.rightZ());
        corner(pose, out, light, front, 1, BOTTOM, outer, frontV, front.rightX(), 0, front.rightZ());
        corner(pose, out, light, front, 1, TOP, inner, frontV, front.rightX(), 0, front.rightZ());
        corner(pose, out, light, back, 1, TOP, inner, backV, back.rightX(), 0, back.rightZ());
    }

    // the front end of a plate (1) or its back end (-1)
    private static void end(PoseStack pose, VertexConsumer out, TextureAtlasSprite picture, int light, Cut cut, float way) {
        float outer = picture.getU(0.5f), inner = picture.getU(2.0f), low = picture.getV(0.0f), high = picture.getV(10.0f);
        float normalX = way * cut.aheadX, normalZ = way * cut.aheadZ;
        corner(pose, out, light, cut, way, BOTTOM, outer, low, normalX, 0, normalZ);
        corner(pose, out, light, cut, -way, BOTTOM, outer, high, normalX, 0, normalZ);
        corner(pose, out, light, cut, -way, TOP, inner, high, normalX, 0, normalZ);
        corner(pose, out, light, cut, way, TOP, inner, low, normalX, 0, normalZ);
    }

    // a corner at a cut, on its right (1) or its left (-1)
    private static void corner(PoseStack pose, VertexConsumer out, int light, Cut cut, float side, float height, float u, float v,
                               float normalX, float normalY, float normalZ) {
        float across = side * HALF_WIDTH / 16.0f;
        float shade = QuadLighter.calculateShade(normalX, normalY, normalZ, false);
        out.vertex(pose.last().pose(), cut.x + cut.rightX() * across, cut.y + height / 16.0f, cut.z + cut.rightZ() * across)
                .color(shade, shade, shade, 1.0f)
                .uv(u, v)
                .uv2(light)
                .normal(pose.last().normal(), normalX, normalY, normalZ)
                .endVertex();
    }
}
