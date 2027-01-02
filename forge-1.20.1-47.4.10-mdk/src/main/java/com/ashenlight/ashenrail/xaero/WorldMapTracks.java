package com.ashenlight.ashenrail.xaero;

import com.ashenlight.ashenrail.StationMapDots;
import com.ashenlight.ashenrail.TrackMapLines;
import com.ashenlight.ashenrail.TrainMapBoxes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import xaero.map.WorldMap;
import xaero.map.element.MapElementRenderHandler;
import xaero.map.element.render.ElementReader;
import xaero.map.element.render.ElementRenderInfo;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;
import xaero.map.element.render.ElementRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

import java.util.ArrayList;
import java.util.List;

// The tracks on Xaero's World Map, and the stations and the trains on them.
//
// The map draws "elements": things at a place in the world, such as waypoints. For each kind
// there is a renderer, with a provider that hands it the elements and a reader that answers
// the map's questions about one. The tracks are a single element, placed wherever the middle
// of the map is: the map then moves its drawing to exactly there, measured in pixels of the
// screen, and all the lines are drawn from that spot.
public final class WorldMapTracks extends ElementRenderer<Object, WorldMapTracks.Place, WorldMapTracks> {
    private static final Object ALL_TRACKS = new Object();

    // how wide the white line is: this many pixels on a map zoomed far out, this share of a
    // block on a map zoomed in, and this many pixels at most
    private static final float WHITE_LEAST = 2.0f;
    private static final float WHITE_OF_A_BLOCK = 0.45f;
    private static final float WHITE_MOST = 5.0f;
    // and the black edge on each side of it
    private static final float EDGE = 1.0f;
    // a train car's box is at least this many pixels wide: wider than the track, edge and all
    private static final float BOX_LEAST = 6.0f;
    // the squares that a station's circle is made of
    private static final float SQUARE = 2.0f;

    // far more than any screen is wide: on this map everything that is in sight is drawn
    private static final float REACH = 100000.0f;

    // the list of renderers this one was last added to
    private static MapElementRenderHandler attachedTo;
    private static boolean broken;

    // adds the tracks to the map's renderers, once the map has made its list of them
    static void attach() {
        MapElementRenderHandler renderers = WorldMap.mapElementRenderHandler;
        if (renderers == null || renderers == attachedTo) return;

        renderers.add(new WorldMapTracks());
        attachedTo = renderers;
    }

    // where the one element is: the middle of the map
    static final class Place {
        double x;
        double z;
    }

    private WorldMapTracks() {
        super(new Place(), new Provider(), new Reader());
    }

    // under everything else the map draws on itself: waypoints and players stay on top
    @Override
    public int getOrder() {
        return -100;
    }

    // (the tracks are where they are: they are not moved for a map of another dimension)
    @Override
    public boolean shouldBeDimScaled() {
        return false;
    }

    @Override
    public boolean shouldRender(ElementRenderLocation location, boolean pre) {
        return !pre && !broken && location == ElementRenderLocation.WORLD_MAP;
    }

    @Override
    public void preRender(ElementRenderInfo info, BufferSource buffers, MultiTextureRenderTypeRendererProvider provider, boolean pre) {
        this.context.x = info.renderPos.x;
        this.context.z = info.renderPos.z;
    }

    @Override
    public void postRender(ElementRenderInfo info, BufferSource buffers, MultiTextureRenderTypeRendererProvider provider, boolean pre) {
    }

    @Override
    public void renderElementShadow(Object element, boolean hovered, float optionalScale, double partialX, double partialY,
                                    ElementRenderInfo info, GuiGraphics graphics, BufferSource buffers,
                                    MultiTextureRenderTypeRendererProvider provider) {
    }

    @Override
    public boolean renderElement(Object element, boolean hovered, double optionalDepth, float optionalScale, double partialX,
                                 double partialY, ElementRenderInfo info, GuiGraphics graphics, BufferSource buffers,
                                 MultiTextureRenderTypeRendererProvider provider) {
        try {
            XaeroMaps.takeCarsOffTheRadar();
            List<float[]> lines = TrackMapLines.of(info.mapDimension);
            if (lines.isEmpty() && !TrainMapBoxes.any(info.mapDimension) && !StationMapDots.any(info.mapDimension)) return false;

            // whatever the map has waiting to be drawn goes first, so that the lines are over it
            buffers.endBatch();

            // (the map makes the things on it bigger on a big screen: the lines too)
            float bigger = Math.max(1.0f, optionalScale);
            float white = Mth.clamp((float) info.scale * WHITE_OF_A_BLOCK, WHITE_LEAST * bigger, WHITE_MOST * bigger);
            TrackMapLines.draw(graphics.pose().last().pose(), lines, info.renderPos.x, info.renderPos.z, info.scale, 0.0d,
                    white, EDGE * bigger, REACH);
            // (in whole pixels: all its squares are as big as each other)
            float square = Math.round(SQUARE * bigger);
            StationMapDots.draw(graphics.pose().last().pose(), info.mapDimension, info.renderPos.x, info.renderPos.z, info.scale, 0.0d,
                    square, Math.round(EDGE * bigger), REACH);
            TrainMapBoxes.draw(graphics.pose().last().pose(), info.mapDimension, info.renderPos.x, info.renderPos.z, info.scale, 0.0d,
                    Math.max(BOX_LEAST * bigger, white + 2.0f * EDGE * bigger), EDGE * bigger, REACH);

            // the names of the station and of the train that the pointer is on
            List<Component> names = new ArrayList<>();
            Component station = StationMapDots.stationAt(info.mapDimension, info.mouseX, info.mouseZ, StationMapDots.radius(square) / info.scale);
            if (station != null) names.add(station);
            String train = TrainMapBoxes.trainAt(info.mapDimension, info.mouseX, info.mouseZ, BOX_LEAST * bigger / info.scale);
            if (train != null) names.add(Component.literal(train));
            if (!names.isEmpty()) writeNames(graphics, names, (info.mouseX - info.renderPos.x) * info.scale, (info.mouseZ - info.renderPos.z) * info.scale);
        } catch (Throwable problem) {
            broken = true;
            XaeroMaps.gaveUp("Xaero's World Map", problem);
        }
        // (false: the tracks do not count as one of the things the map stacks on each other)
        return false;
    }

    // Writes names beside the pointer, one over the other, in a dark box. (The map is drawn in pixels of the screen: writing
    // as big as everywhere else has to be made bigger there.)
    private static void writeNames(GuiGraphics graphics, List<Component> names, double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        float size = (float) mc.getWindow().getGuiScale();
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0d);
        graphics.pose().scale(size, size, 1.0f);
        int width = 0, top = -10 * names.size();
        for (Component name : names) width = Math.max(width, mc.font.width(name));
        graphics.fill(7, top - 3, 13 + width, 0, 0xE0100010);
        for (int i = 0; i < names.size(); i++) graphics.drawString(mc.font, names.get(i), 10, top + 10 * i, 0xFFFFFF);
        graphics.flush();
        graphics.pose().popPose();
    }

    // the one thing to draw
    private static final class Provider extends ElementRenderProvider<Object, Place> {
        private boolean given;

        @Override
        public void begin(ElementRenderLocation location, Place context) {
            this.given = false;
        }

        @Override
        public boolean hasNext(ElementRenderLocation location, Place context) {
            return !this.given;
        }

        @Override
        public Object getNext(ElementRenderLocation location, Place context) {
            this.given = true;
            return ALL_TRACKS;
        }

        @Override
        public void end(ElementRenderLocation location, Place context) {
        }
    }

    private static final class Reader extends ElementReader<Object, Place, WorldMapTracks> {
        // the one element is always in sight: it is the middle of the map
        @Override
        public boolean isOnScreen(Object element, double cameraX, double cameraZ, int width, int height, double scale,
                                  double screenSizeBasedScale, double rendererDimDiv, Place context, float partialTicks) {
            return true;
        }

        // and it is not something to point at or click
        @Override
        public boolean isInteractable(ElementRenderLocation location, Object element) {
            return false;
        }

        @Override
        public boolean isHidden(Object element, Place context) {
            return false;
        }

        @Override
        public double getRenderX(Object element, Place context, float partialTicks) {
            return context.x;
        }

        @Override
        public double getRenderZ(Object element, Place context, float partialTicks) {
            return context.z;
        }

        @Override
        public int getInteractionBoxLeft(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getInteractionBoxRight(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getInteractionBoxTop(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getInteractionBoxBottom(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getRenderBoxLeft(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getRenderBoxRight(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getRenderBoxTop(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getRenderBoxBottom(Object element, Place context, float partialTicks) {
            return 0;
        }

        @Override
        public int getLeftSideLength(Object element, Minecraft mc) {
            return 0;
        }

        @Override
        public String getMenuName(Object element) {
            return "";
        }

        @Override
        public String getFilterName(Object element) {
            return "";
        }

        @Override
        public int getMenuTextFillLeftPadding(Object element) {
            return 0;
        }

        @Override
        public int getRightClickTitleBackgroundColor(Object element) {
            return 0;
        }

        @Override
        public boolean shouldScaleBoxWithOptionalScale() {
            return false;
        }
    }
}
