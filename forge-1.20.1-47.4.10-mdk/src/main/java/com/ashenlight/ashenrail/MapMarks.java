package com.ashenlight.ashenrail;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Client: how the stations and the train assemblers are drawn on a map, both made of squares, with a black
// edge like that of the tracks: each platform is a circle in its station's color, and the plates on which an
// assembler builds are a square with yellow and black stripes. They are drawn over the tracks, and under the trains, on Xaero's World Map and
// Xaero's Minimap when those are installed (see the xaero package).
public class MapMarks {
    // the circle, from top to bottom: how many squares wide it is there
    private static final int[] ROWS = {3, 5, 7, 7, 7, 5, 3};
    private static final int BLACK = 0xFF000000;
    // the stripes: as the plates of an assembler have them, two squares wide
    private static final int YELLOW = 0xFFEFBE2A, STRIPE = 2;

    // the middle of each assembler's plates: the server tells it (see Assemblers)
    private static final Map<ResourceLocation, List<Vec3>> ASSEMBLERS = new HashMap<>();

    public static void receive(AssemblersMessage message) {
        ASSEMBLERS.put(message.dimension(), message.plates());
    }

    // on leaving a world
    public static void clear() {
        ASSEMBLERS.clear();
    }

    private static List<Vec3> assemblers(ResourceKey<Level> dimension) {
        return dimension == null ? List.of() : ASSEMBLERS.getOrDefault(dimension.location(), List.of());
    }

    public static boolean any(ResourceKey<Level> dimension) {
        return !ClientStations.of(dimension).isEmpty() || !assemblers(dimension).isEmpty();
    }

    // What the marks are called that this place is in: a station with the number of the platform, if it has
    // one, and a train assembler. radius: of the marks, in blocks
    public static List<Component> namesAt(ResourceKey<Level> dimension, double x, double z, double radius) {
        List<Component> names = new ArrayList<>();
        Station nearest = null;
        double least = radius * radius;
        for (Station station : ClientStations.of(dimension)) {
            double dx = station.place().x - x, dz = station.place().z - z, distance = dx * dx + dz * dz;
            if (distance > least) continue;
            least = distance;
            nearest = station;
        }
        if (nearest != null) names.add(nearest.title());

        for (Vec3 plates : assemblers(dimension)) {
            if (Math.abs(plates.x - x) > radius || Math.abs(plates.z - z) > radius) continue;
            names.add(AshenRail.TRAIN_ASSEMBLER.get().getName());
            break;
        }
        return names;
    }

    public static float radius(float square) {
        return square * ROWS.length / 2.0f;
    }

    // Draws the marks of a dimension on a map. What the origin, a, b and reach are is told in
    // TrackMapLines.draw: a point of the world is drawn in the same place.
    //
    //   square   how big each of the squares is that a mark is made of, in pixels
    //   edge     how wide its black edge is, in pixels
    public static void draw(Matrix4f pose, ResourceKey<Level> dimension, double originX, double originZ, double a, double b,
                            float square, float edge, float reach) {
        if (!any(dimension)) return;

        // (what is on or off is put back afterwards, for the map's own drawing)
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Vec3 plates : assemblers(dimension)) {
            double x = plates.x - originX, z = plates.z - originZ;
            float across = (float) (a * x - b * z), down = (float) (b * x + a * z);
            if (Math.abs(across) > reach || Math.abs(down) > reach) continue;
            stripes(buffer, pose, across, down, square, edge);
        }
        for (Station station : ClientStations.of(dimension)) {
            double x = station.place().x - originX, z = station.place().z - originZ;
            float across = (float) (a * x - b * z), down = (float) (b * x + a * z);
            if (Math.abs(across) > reach || Math.abs(down) > reach) continue;
            circle(buffer, pose, across, down, square, edge, BLACK);
            circle(buffer, pose, across, down, square, 0.0f, TrainMapBoxes.solid(station.color()));
        }
        Tesselator.getInstance().end();

        if (depth) RenderSystem.enableDepthTest();
        if (cull) RenderSystem.enableCull();
    }

    private static void circle(BufferBuilder buffer, Matrix4f pose, float x, float y, float square, float bigger, int colour) {
        float top = y - radius(square);
        for (int row = 0; row < ROWS.length; row++) {
            float half = ROWS[row] * square / 2.0f + bigger, from = top + row * square - bigger, to = top + (row + 1) * square + bigger;
            box(buffer, pose, x - half, from, x + half, to, colour);
        }
    }

    // a black square, as big as a circle, with yellow stripes across it that lean to the right
    private static void stripes(BufferBuilder buffer, Matrix4f pose, float x, float y, float square, float edge) {
        float half = radius(square), left = x - half, top = y - half;
        box(buffer, pose, left - edge, top - edge, x + half + edge, y + half + edge, BLACK);
        for (int row = 0; row < ROWS.length; row++) {
            for (int column = 0; column < ROWS.length; column++) {
                if ((row + column) % (2 * STRIPE) >= STRIPE) continue;
                box(buffer, pose, left + column * square, top + row * square, left + (column + 1) * square, top + (row + 1) * square, YELLOW);
            }
        }
    }

    private static void box(BufferBuilder buffer, Matrix4f pose, float left, float top, float right, float bottom, int colour) {
        buffer.vertex(pose, left, top, 0.0f).color(colour).endVertex();
        buffer.vertex(pose, left, bottom, 0.0f).color(colour).endVertex();
        buffer.vertex(pose, right, bottom, 0.0f).color(colour).endVertex();
        buffer.vertex(pose, right, top, 0.0f).color(colour).endVertex();
    }
}
