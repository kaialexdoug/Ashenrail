package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.lighting.QuadLighter;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// The plates of the stations: each a white square with a black cross, between the rails. (They are drawn
// like the plates of the train assemblers: see HazardPlates.)
//
// A plate is half a pixel higher than the rails. So on powered track it covers the third rail with its lamps, and the
// whole cross can be seen; and it lies clear of an assembler's plates, if it is on the same track.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class StationPlates {
    private static final ResourceLocation TEXTURE = new ResourceLocation(AshenRail.MODID, "block/station_plate");

    // in pixels
    private static final float TOP = 3.5f, BOTTOM = 1.0f, HALF = 4.9f;

    // from how far away they are seen, in blocks
    private static final double SEEN_FROM = 128.0d;

    private StationPlates() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;

        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        boolean any = false;
        for (Station station : ClientStations.here()) any |= draw(station, event, buffers);
        if (ClientStations.draft() != null) any |= draw(ClientStations.draft(), event, buffers);
        if (any) buffers.endBatch(RenderType.solid());
    }

    private static boolean draw(Station station, RenderLevelStageEvent event, MultiBufferSource buffers) {
        Vec3 eye = event.getCamera().getPosition(), place = station.place();
        if (place.distanceToSqr(eye) > SEEN_FROM * SEEN_FROM || !event.getFrustum().isVisible(AABB.ofSize(place, 1.0d, 1.0d, 1.0d))) return false;

        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlasSprite picture = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(TEXTURE);
        int light = LevelRenderer.getLightColor(minecraft.level, BlockPos.containing(place.x, place.y + 0.1d, place.z));
        Plate plate = new Plate(event.getPoseStack(), buffers.getBuffer(RenderType.solid()), picture, light,
                (float) (place.x - eye.x), (float) (place.y - eye.y), (float) (place.z - eye.z),
                (float) station.along().x, (float) station.along().y, (float) station.along().z);

        // the top, and the four sides. (The corners go round against the clock, as seen from outside.)
        plate.corner(-1, -1, TOP, 8.0f - HALF, 8.0f + HALF, 0, 1, 0);
        plate.corner(-1, 1, TOP, 8.0f + HALF, 8.0f + HALF, 0, 1, 0);
        plate.corner(1, 1, TOP, 8.0f + HALF, 8.0f - HALF, 0, 1, 0);
        plate.corner(1, -1, TOP, 8.0f - HALF, 8.0f - HALF, 0, 1, 0);
        plate.side(1, 0);
        plate.side(-1, 0);
        plate.side(0, 1);
        plate.side(0, -1);
        return true;
    }

    // x, y, z: its middle, as seen from the camera. aheadX, aheadZ: the way the track runs (and so the way
    // that is to the right of it: -z, x), and how far up it goes in a block.
    private record Plate(PoseStack pose, VertexConsumer out, TextureAtlasSprite picture, int light,
                         float x, float y, float z, float aheadX, float climb, float aheadZ) {

        // ahead, right: which corner, -1 or 1 each. u, v: where on the picture, in pixels
        void corner(float ahead, float right, float height, float u, float v, float normalX, float normalY, float normalZ) {
            float along = ahead * HALF / 16.0f, across = right * HALF / 16.0f;
            float shade = QuadLighter.calculateShade(normalX, normalY, normalZ, false);
            this.out.vertex(this.pose.last().pose(), this.x + this.aheadX * along - this.aheadZ * across, this.y + this.climb * along + height / 16.0f,
                            this.z + this.aheadZ * along + this.aheadX * across)
                    .color(shade, shade, shade, 1.0f)
                    .uv(this.picture.getU(u), this.picture.getV(v))
                    .uv2(this.light)
                    .normal(this.pose.last().normal(), normalX, normalY, normalZ)
                    .endVertex();
        }

        // the side that looks ahead (1, 0), back (-1, 0), right (0, 1) or left (0, -1)
        void side(int ahead, int right) {
            float normalX = this.aheadX * ahead - this.aheadZ * right, normalZ = this.aheadZ * ahead + this.aheadX * right;
            // (to the right of someone who looks at it from outside is the way round against the clock)
            int nextAhead = -right, nextRight = ahead;
            this.corner(ahead + nextAhead, right + nextRight, BOTTOM, 3.0f, 2.0f, normalX, 0, normalZ);
            this.corner(ahead - nextAhead, right - nextRight, BOTTOM, 13.0f, 2.0f, normalX, 0, normalZ);
            this.corner(ahead - nextAhead, right - nextRight, TOP, 13.0f, 0.5f, normalX, 0, normalZ);
            this.corner(ahead + nextAhead, right + nextRight, TOP, 3.0f, 0.5f, normalX, 0, normalZ);
        }
    }
}
