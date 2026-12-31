package com.ashenlight.ashenrail;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Client: where the tracks are, as lines for a map, and how such lines are drawn: white, with a
// black edge. The server sends them (see TrackMapSync). They are drawn on Xaero's World Map and
// Xaero's Minimap when those are installed (see the xaero package); without them nothing here
// is used.
//
// A line is {x, z, x, z, ...}: the points it runs through. Straight track is two points;
// a curve is a point every half block, which is far closer than a map can show, so it is drawn
// as the curve it is.
public class TrackMapLines {
    private static final List<float[]> NONE = List.of();

    private static final Map<ResourceLocation, List<float[]>> LINES = new HashMap<>();
    // the parts of a dimension's tracks that have come so far, until all of them are there
    private static final Map<ResourceLocation, List<float[]>> ARRIVING = new HashMap<>();

    public static void receive(TrackMapMessage message) {
        List<float[]> arriving = message.part == 0 ? new ArrayList<>() : ARRIVING.get(message.dimension);
        if (arriving == null) return;

        arriving.addAll(message.lines);
        if (message.part + 1 < message.parts) {
            ARRIVING.put(message.dimension, arriving);
        } else {
            ARRIVING.remove(message.dimension);
            LINES.put(message.dimension, arriving);
        }
    }

    // on leaving a world
    public static void clear() {
        LINES.clear();
        ARRIVING.clear();
    }

    public static List<float[]> of(ResourceKey<Level> dimension) {
        return dimension == null ? NONE : LINES.getOrDefault(dimension.location(), NONE);
    }

    // ---- drawing ---------------------------------------------------------------------------

    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    // Draws lines on a map. A point (x, z) of the world is drawn at
    //
    //     across = a * (x - originX) - b * (z - originZ)
    //     down   = b * (x - originX) + a * (z - originZ)
    //
    // which is the map's zoom and turn in one: for a map with north at the top, a is how many
    // pixels a block is and b is 0.
    //
    //   white, edge   how wide the white line is, and the black edge on each side of it, in pixels
    //   reach         nothing further than this from the middle is drawn, in pixels (the map is
    //                 smaller than that)
    public static void draw(Matrix4f pose, List<float[]> lines, double originX, double originZ, double a, double b,
                            float white, float edge, float reach) {
        if (lines.isEmpty()) return;

        // (what is on or off is put back afterwards, for the map's own drawing. The lines are
        // solid, so how colours are blended does not matter and is left alone.)
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        // all of the black first, and the white on top of it: where lines meet, the white of
        // one is not cut by the black of another
        strokes(pose, lines, originX, originZ, a, b, white + 2.0f * edge, reach, BLACK);
        strokes(pose, lines, originX, originZ, a, b, white, reach, WHITE);

        if (depth) RenderSystem.enableDepthTest();
        if (cull) RenderSystem.enableCull();
    }

    private static void strokes(Matrix4f pose, List<float[]> lines, double originX, double originZ, double a, double b,
                                float width, float reach, int colour) {
        float half = width / 2.0f;

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (float[] line : lines) {
            float fromX = 0.0f, fromY = 0.0f;
            for (int i = 0; i + 1 < line.length; i += 2) {
                double x = line[i] - originX, z = line[i + 1] - originZ;
                float toX = (float) (a * x - b * z), toY = (float) (b * x + a * z);

                if (i > 0 && !(Math.max(fromX, toX) < -reach || Math.min(fromX, toX) > reach
                        || Math.max(fromY, toY) < -reach || Math.min(fromY, toY) > reach)) {
                    float alongX = toX - fromX, alongY = toY - fromY;
                    float length = (float) Math.sqrt(alongX * alongX + alongY * alongY);
                    if (length > 1.0e-4f) {
                        // Each piece is a strip as wide as the line, and half that longer at
                        // each end: the pieces of a line that bends overlap there, and leave
                        // no notch on the outside of the bend.
                        alongX *= half / length;
                        alongY *= half / length;
                        float startX = fromX - alongX, startY = fromY - alongY, endX = toX + alongX, endY = toY + alongY;

                        buffer.vertex(pose, startX - alongY, startY + alongX, 0.0f).color(colour).endVertex();
                        buffer.vertex(pose, startX + alongY, startY - alongX, 0.0f).color(colour).endVertex();
                        buffer.vertex(pose, endX + alongY, endY - alongX, 0.0f).color(colour).endVertex();
                        buffer.vertex(pose, endX - alongY, endY + alongX, 0.0f).color(colour).endVertex();
                    }
                }
                fromX = toX;
                fromY = toY;
            }
        }

        Tesselator.getInstance().end();
    }
}
