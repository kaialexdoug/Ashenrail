package com.ashenlight.ashenrail;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Client: where the train cars are, for a map, and how they are drawn on one: each car is a box in
// its colour with a black edge, as long and as wide as the car, and turned as it is. The server
// sends them (see TrainMapSync). They are drawn over the tracks on Xaero's World Map and Xaero's
// Minimap when those are installed (see the xaero package).
public class TrainMapBoxes {
    // a car's place is not sent every tick: a box glides from the last one to the next in this
    // time, in milliseconds. One that is further off than this, in blocks, was moved there.
    private static final float GLIDE = TrainMapSync.EVERY * 50.0f;
    private static final float TOO_FAR_TO_GLIDE = 16.0f;

    private static final class Box {
        TrainMapMessage.Car car;
        float fromX, fromZ, fromYaw;
        long since;

        // {x, z, yaw}, now. Where this game has the car itself, the car knows best: the box is
        // then where the car is drawn.
        float[] place(Level level, float partialTicks) {
            if (level != null && this.car.entity() >= 0 && level.getEntity(this.car.entity()) instanceof TrainCar near
                    && near.getUUID().equals(this.car.id())) {
                return new float[]{(float) Mth.lerp(partialTicks, near.xo, near.getX()),
                        (float) Mth.lerp(partialTicks, near.zo, near.getZ()), Mth.lerp(partialTicks, near.yRotO, near.getYRot())};
            }
            float done = Mth.clamp((Util.getMillis() - this.since) / GLIDE, 0.0f, 1.0f);
            return new float[]{Mth.lerp(done, this.fromX, this.car.x()), Mth.lerp(done, this.fromZ, this.car.z()),
                    Mth.rotLerp(done, this.fromYaw, this.car.yaw())};
        }
    }

    private static final Map<ResourceLocation, Map<UUID, Box>> BOXES = new HashMap<>();

    public static void receive(TrainMapMessage message) {
        Map<UUID, Box> boxes = BOXES.computeIfAbsent(message.dimension, key -> new HashMap<>());
        if (message.all) boxes.clear();
        message.gone.forEach(boxes::remove);

        for (TrainMapMessage.Car car : message.cars) {
            Box box = boxes.get(car.id());
            float[] from = box == null ? null : box.place(null, 0.0f);
            if (box == null) boxes.put(car.id(), box = new Box());
            if (from == null || Math.abs(from[0] - car.x()) + Math.abs(from[1] - car.z()) > TOO_FAR_TO_GLIDE) {
                from = new float[]{car.x(), car.z(), car.yaw()};
            }
            box.fromX = from[0];
            box.fromZ = from[1];
            box.fromYaw = from[2];
            box.car = car;
            box.since = Util.getMillis();
        }
    }

    // on leaving a world
    public static void clear() {
        BOXES.clear();
    }

    public static boolean any(ResourceKey<Level> dimension) {
        Map<UUID, Box> boxes = dimension == null ? null : BOXES.get(dimension.location());
        return boxes != null && !boxes.isEmpty();
    }

    // What the train is called that has a car at this place, or null if none is there or it has no name.
    // `widest`: a box is drawn at least this wide, in blocks.
    public static String trainAt(ResourceKey<Level> dimension, double x, double z, double widest) {
        if (!any(dimension)) return null;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level != null && mc.level.dimension() == dimension ? mc.level : null;
        for (Box box : BOXES.get(dimension.location()).values()) {
            if (box.car.train().isEmpty()) continue;
            float[] place = box.place(level, mc.getFrameTime());
            double yaw = Math.toRadians(place[2]), noseX = -Math.sin(yaw), noseZ = Math.cos(yaw);
            double dx = x - place[0], dz = z - place[1];
            if (Math.abs(dx * noseX + dz * noseZ) <= Math.max(box.car.length(), widest) / 2.0d
                    && Math.abs(dx * noseZ - dz * noseX) <= Math.max(box.car.width(), widest) / 2.0d) return box.car.train();
        }
        return null;
    }

    // ---- drawing -------------------------------------------------------------------------------

    private static final int BLACK = 0xFF000000;
    private static final int NO_COLOUR = 0xFF9D9D97;
    // a box is never shorter than this, in pixels
    private static final float SHORTEST = 2.0f;

    private static int colour(byte color) {
        return color < 0 ? NO_COLOUR : solid(DyeColor.byId(color));
    }

    static int solid(DyeColor color) {
        float[] parts = color.getTextureDiffuseColors();
        return 0xFF000000 | Math.round(parts[0] * 255.0f) << 16 | Math.round(parts[1] * 255.0f) << 8 | Math.round(parts[2] * 255.0f);
    }

    // Draws the cars of a dimension on a map. What the origin, a, b and reach are is told in
    // TrackMapLines.draw: a point of the world is drawn in the same place.
    //
    //   thinnest   a box is at least this wide, in pixels, so that it can be seen on a map that is
    //              zoomed far out, and is wider than the track it is on
    //   edge       how wide its black edge is, in pixels
    public static void draw(Matrix4f pose, ResourceKey<Level> dimension, double originX, double originZ, double a, double b,
                            float thinnest, float edge, float reach) {
        if (!any(dimension)) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level != null && mc.level.dimension() == dimension ? mc.level : null;
        float partialTicks = mc.getFrameTime();
        double zoom = Math.sqrt(a * a + b * b);

        // each box: {middle across, middle down, way its nose points across, down, half its length,
        // half its width}, and its colour
        Collection<Box> boxes = BOXES.get(dimension.location()).values();
        List<float[]> places = new ArrayList<>(boxes.size());
        List<Integer> colours = new ArrayList<>(boxes.size());
        for (Box box : boxes) {
            float[] place = box.place(level, partialTicks);
            double x = place[0] - originX, z = place[1] - originZ;
            float across = (float) (a * x - b * z), down = (float) (b * x + a * z);
            if (Math.abs(across) > reach || Math.abs(down) > reach) continue;

            double yaw = Math.toRadians(place[2]);
            double noseX = -Math.sin(yaw), noseZ = Math.cos(yaw);
            places.add(new float[]{across, down,
                    (float) ((a * noseX - b * noseZ) / zoom), (float) ((b * noseX + a * noseZ) / zoom),
                    // (shorter by its edge, so that there is a line between two cars of a train)
                    Math.max(SHORTEST, (float) (box.car.length() * zoom) - edge) / 2.0f,
                    Math.max(thinnest, (float) (box.car.width() * zoom)) / 2.0f});
            colours.add(colour(box.car.color()));
        }
        if (places.isEmpty()) return;

        // (what is on or off is put back afterwards, for the map's own drawing)
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // all of the black first: the edge of one car does not cut into the next
        for (float[] place : places) quad(buffer, pose, place, edge, BLACK);
        for (int i = 0; i < places.size(); i++) quad(buffer, pose, places.get(i), 0.0f, colours.get(i));
        Tesselator.getInstance().end();

        if (depth) RenderSystem.enableDepthTest();
        if (cull) RenderSystem.enableCull();
    }

    private static void quad(BufferBuilder buffer, Matrix4f pose, float[] place, float bigger, int colour) {
        float alongX = place[2] * (place[4] + bigger), alongY = place[3] * (place[4] + bigger);
        float asideX = -place[3] * (place[5] + bigger), asideY = place[2] * (place[5] + bigger);

        buffer.vertex(pose, place[0] - alongX - asideX, place[1] - alongY - asideY, 0.0f).color(colour).endVertex();
        buffer.vertex(pose, place[0] - alongX + asideX, place[1] - alongY + asideY, 0.0f).color(colour).endVertex();
        buffer.vertex(pose, place[0] + alongX + asideX, place[1] + alongY + asideY, 0.0f).color(colour).endVertex();
        buffer.vertex(pose, place[0] + alongX - asideX, place[1] + alongY - asideY, 0.0f).color(colour).endVertex();
    }
}
