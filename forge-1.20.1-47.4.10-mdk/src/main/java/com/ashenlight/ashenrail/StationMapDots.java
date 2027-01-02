package com.ashenlight.ashenrail;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

// Client: how the stations are drawn on a map: each platform is a circle made of squares, in its station's
// color, with a black edge like that of the tracks. They are drawn over the tracks, and under the trains, on
// Xaero's World Map and Xaero's Minimap when those are installed (see the xaero package).
public class StationMapDots {
    // the circle, from top to bottom: how many squares wide it is there
    private static final int[] ROWS = {3, 5, 7, 7, 7, 5, 3};
    private static final int BLACK = 0xFF000000;

    public static boolean any(ResourceKey<Level> dimension) {
        return !ClientStations.of(dimension).isEmpty();
    }

    // What the station is called whose circle this place is in, with the number of the platform if it has one;
    // null if there is none. radius: of the circles, in blocks
    public static Component stationAt(ResourceKey<Level> dimension, double x, double z, double radius) {
        Station nearest = null;
        double least = radius * radius;
        for (Station station : ClientStations.of(dimension)) {
            double dx = station.place().x - x, dz = station.place().z - z, distance = dx * dx + dz * dz;
            if (distance > least) continue;
            least = distance;
            nearest = station;
        }
        return nearest == null ? null : nearest.title();
    }

    public static float radius(float square) {
        return square * ROWS.length / 2.0f;
    }

    // Draws the stations of a dimension on a map. What the origin, a, b and reach are is told in
    // TrackMapLines.draw: a point of the world is drawn in the same place.
    //
    //   square   how big each of the squares is that a circle is made of, in pixels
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
            buffer.vertex(pose, x - half, from, 0.0f).color(colour).endVertex();
            buffer.vertex(pose, x - half, to, 0.0f).color(colour).endVertex();
            buffer.vertex(pose, x + half, to, 0.0f).color(colour).endVertex();
            buffer.vertex(pose, x + half, from, 0.0f).color(colour).endVertex();
        }
    }
}
