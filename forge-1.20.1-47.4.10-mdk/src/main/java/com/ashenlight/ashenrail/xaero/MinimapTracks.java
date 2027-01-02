package com.ashenlight.ashenrail.xaero;

import com.ashenlight.ashenrail.MapMarks;
import com.ashenlight.ashenrail.TrackMapLines;
import com.ashenlight.ashenrail.TrainCar;
import com.ashenlight.ashenrail.TrainMapBoxes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import xaero.common.HudMod;
import xaero.common.XaeroMinimapSession;
import xaero.common.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;
import xaero.common.minimap.render.MinimapFBORenderer;
import xaero.hud.minimap.Minimap;
import xaero.hud.minimap.element.render.MinimapElementReader;
import xaero.hud.minimap.element.render.MinimapElementRenderInfo;
import xaero.hud.minimap.element.render.MinimapElementRenderLocation;
import xaero.hud.minimap.element.render.MinimapElementRenderProvider;
import xaero.hud.minimap.element.render.MinimapElementRenderer;
import xaero.hud.minimap.element.render.MinimapElementRendererHandler;
import xaero.hud.minimap.radar.state.RadarList;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.List;

// The tracks on Xaero's Minimap, and the stations, the train assemblers and the trains on them: in the map itself,
// under the dots and the waypoints, turning with it and cut off at its edge like the ground it shows.
//
// Like the world map, the minimap draws "elements" - things at a place in the world - each
// kind with a renderer, a provider and a reader (see WorldMapTracks). It does not tell a
// renderer how far the map is zoomed or turned, only where it has moved its drawing to for the
// element in hand. So the tracks are a single element placed PROBE blocks east of the middle
// of the map: where the minimap puts that, is its zoom and turn, and the lines are drawn from
// the middle with those.
public final class MinimapTracks extends MinimapElementRenderer<Object, MinimapTracks.Place> {
    private static final Object ALL_TRACKS = new Object();

    private static final double PROBE = 64.0d;

    // how wide the white line is, in pixels of the minimap: this at least, this share of a
    // block on a map zoomed in, and this at most
    private static final float WHITE_LEAST = 1.6f;
    private static final float WHITE_OF_A_BLOCK = 0.45f;
    private static final float WHITE_MOST = 3.5f;
    // and the black edge on each side of it
    private static final float EDGE = 0.9f;
    // a train car's box is at least this many pixels wide: wider than the track, edge and all
    private static final float BOX_LEAST = 5.0f;
    // (a whole pixel: of anything thinner, a side would be missing now and then)
    private static final float BOX_EDGE = 1.0f;
    // the squares that the mark of a station or an assembler is made of
    private static final float SQUARE = 1.0f;

    // the minimap is drawn on a square of 512 pixels: nothing further than this from its
    // middle can be seen
    private static final float REACH = 400.0f;

    // The minimap's renderers for things in the map itself are kept by the part of it that
    // draws the map, in a field that has no method to ask for it.
    private static Field renderersField;
    // the list of renderers this one was last added to
    private static Object attachedTo;
    private static boolean broken;

    // adds the tracks to the minimap's renderers, once the minimap has made its list of them
    // (which it does when it is first drawn, and again when it has to set itself up anew)
    static void attach() throws ReflectiveOperationException {
        HudMod mod = HudMod.INSTANCE;
        Minimap minimap = mod == null ? null : mod.getMinimap();
        MinimapFBORenderer mapRenderer = minimap == null ? null : minimap.getMinimapFBORenderer();
        if (mapRenderer == null) return;

        if (renderersField == null) {
            renderersField = MinimapFBORenderer.class.getDeclaredField("minimapElementMapRendererHandler");
            renderersField.setAccessible(true);
        }

        Object renderers = renderersField.get(mapRenderer);
        if (renderers == null || renderers == attachedTo) return;

        ((MinimapElementRendererHandler) renderers).add(new MinimapTracks());
        attachedTo = renderers;
    }

    // (the radar makes its lists anew every tick, and they are drawn after this)
    static void takeCarsOffTheRadar() {
        XaeroMinimapSession session = XaeroMinimapSession.getCurrentSession();
        if (session == null) return;
        for (RadarList list : session.getMinimapProcessor().getRadarSession().getState().getRadarLists()) {
            for (Iterator<Entity> near = list.getEntities().iterator(); near.hasNext(); ) {
                if (near.next() instanceof TrainCar) near.remove();
            }
        }
    }

    // where the one element is: PROBE blocks east of the middle of the map
    static final class Place {
        double x;
        double z;
    }

    private MinimapTracks() {
        super(new Reader(), new Provider(), new Place());
    }

    // under everything else the minimap draws on itself
    @Override
    public int getOrder() {
        return -100;
    }

    @Override
    public boolean shouldRender(MinimapElementRenderLocation location) {
        return !broken && location == MinimapElementRenderLocation.IN_MINIMAP;
    }

    @Override
    public void preRender(MinimapElementRenderInfo info, BufferSource buffers, MultiTextureRenderTypeRendererProvider provider) {
        this.context.x = info.renderPos.x + PROBE;
        this.context.z = info.renderPos.z;
    }

    @Override
    public void postRender(MinimapElementRenderInfo info, BufferSource buffers, MultiTextureRenderTypeRendererProvider provider) {
    }

    @Override
    public boolean renderElement(Object element, boolean highlighted, boolean outOfBounds, double optionalDepth, float optionalScale,
                                 double partialX, double partialY, MinimapElementRenderInfo info, GuiGraphics graphics,
                                 BufferSource buffers) {
        try {
            XaeroMaps.takeCarsOffTheRadar();
            List<float[]> lines = TrackMapLines.of(info.mapDimension);
            if (lines.isEmpty() && !TrainMapBoxes.any(info.mapDimension) && !MapMarks.any(info.mapDimension)) return false;

            // The minimap has moved its drawing from the middle of the map to the whole pixel
            // nearest the element, and says how far off that is: together, where PROBE blocks
            // to the east are on the map. A block east is a pixels across and b down.
            PoseStack pose = graphics.pose();
            Matrix4f moved = pose.last().pose();
            float acrossMoved = moved.m30(), downMoved = moved.m31();
            double a = (acrossMoved + partialX) / PROBE, b = (downMoved + partialY) / PROBE;
            double zoom = Math.sqrt(a * a + b * b);
            if (zoom < 1.0e-6d) return false;

            // whatever the minimap has waiting to be drawn goes first, so that the lines are over it
            buffers.endBatch();

            pose.pushPose();
            pose.translate(-acrossMoved, -downMoved, 0.0f);
            float white = Mth.clamp((float) zoom * WHITE_OF_A_BLOCK, WHITE_LEAST, WHITE_MOST);
            TrackMapLines.draw(pose.last().pose(), lines, info.renderPos.x, info.renderPos.z, a, b, white, EDGE, REACH);
            MapMarks.draw(pose.last().pose(), info.mapDimension, info.renderPos.x, info.renderPos.z, a, b, SQUARE, BOX_EDGE, REACH);
            TrainMapBoxes.draw(pose.last().pose(), info.mapDimension, info.renderPos.x, info.renderPos.z, a, b,
                    Math.max(BOX_LEAST, white + 2.0f * EDGE), BOX_EDGE, REACH);
            pose.popPose();
        } catch (Throwable problem) {
            broken = true;
            XaeroMaps.gaveUp("Xaero's Minimap", problem);
        }
        // (false: the tracks do not count as one of the things the minimap stacks on each other)
        return false;
    }

    // the one thing to draw
    private static final class Provider extends MinimapElementRenderProvider<Object, Place> {
        private boolean given;

        @Override
        public void begin(MinimapElementRenderLocation location, Place context) {
            this.given = false;
        }

        @Override
        public boolean hasNext(MinimapElementRenderLocation location, Place context) {
            return !this.given;
        }

        @Override
        public Object getNext(MinimapElementRenderLocation location, Place context) {
            this.given = true;
            return ALL_TRACKS;
        }

        @Override
        public void end(MinimapElementRenderLocation location, Place context) {
        }
    }

    private static final class Reader extends MinimapElementReader<Object, Place> {
        // The tracks are measured in the blocks of the dimension the map shows, as the middle
        // of the map is: the minimap is told so, and does not scale where the element is.
        @Override
        public double getCoordinateScale(Object element, Place context, MinimapElementRenderInfo info) {
            return info.backgroundCoordinateScale;
        }

        @Override
        public boolean isInteractable(MinimapElementRenderLocation location, Object element) {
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
        public double getRenderY(Object element, Place context, float partialTicks) {
            return 0.0d;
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
