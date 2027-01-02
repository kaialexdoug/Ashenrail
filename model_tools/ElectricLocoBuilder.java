import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// Builds the electric locomotive: its box model, its texture, a preview picture, an item icon
// and a Blockbench file. Everything about how the locomotive looks is in this one file.
//
// Run it from the AshenRail folder:
//
//     java model_tools/ElectricLocoBuilder.java
//
// It writes:
//     <mod>/src/main/java/com/ashenlight/ashenrail/ElectricLocomotiveParts.java   the boxes
//     <mod>/src/main/resources/assets/ashenrail/textures/entity/electric_locomotive_texture.png
//     ... and <colour>_electric_locomotive_texture.png for each of the other colours
//     <mod>/src/main/resources/assets/ashenrail/textures/item/electric_locomotive.png
//     model_tools/out/electric_locomotive_preview.png     what it looks like
//     model_tools/out/electric_locomotive.bbmodel         open this in Blockbench
//
// To change the shape, edit build(). To change the colours or the painted details (windows,
// plates, rivets), edit the palette and paint(). Then run it again.
//
// Measurements are in pixels (16 to a block). x is left/right, z is along the locomotive with
// the front at +z, and h is the height above the bottom of the track block. The top of the
// rails is at h = 3.
public class ElectricLocoBuilder {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";
    static final int TEX_W = 512;
    static final int TEX_H = 256;

    // ------------------------------------------------------------------------------------
    // the model
    // ------------------------------------------------------------------------------------

    static final class Part {
        final String name;
        final Part parent;
        // where the part turns around, in model space (y points DOWN there, and 24 is h = 0)
        final double pivotX, pivotY, pivotZ;
        final double xRot;
        final List<Box> boxes = new ArrayList<>();
        final List<Part> children = new ArrayList<>();

        Part(String name, Part parent, double pivotX, double pivotH, double pivotZ, double xRot) {
            this.name = name;
            this.parent = parent;
            this.pivotX = pivotX;
            this.pivotY = 24.0 - pivotH;
            this.pivotZ = pivotZ;
            this.xRot = xRot;
            if (parent != null) parent.children.add(this);
        }
    }

    static final class Box {
        Part part;
        String material;
        // in model space, before the part is turned
        double x0, y0, z0;
        int dx, dy, dz;
        double inflate;
        // boxes with the same key share one patch of the texture
        String uvKey;
        int u, v;
    }

    static final List<Part> ROOTS = new ArrayList<>();
    static final List<Part> PARTS = new ArrayList<>();
    static final List<Box> BOXES = new ArrayList<>();

    static Part part(String name, Part parent, double pivotX, double pivotH, double pivotZ) {
        return part(name, parent, pivotX, pivotH, pivotZ, 0.0);
    }

    static Part part(String name, Part parent, double pivotX, double pivotH, double pivotZ, double xRotDegrees) {
        Part p = new Part(name, parent, pivotX, pivotH, pivotZ, Math.toRadians(xRotDegrees));
        if (parent == null) ROOTS.add(p);
        PARTS.add(p);
        return p;
    }

    // a box from (x0, h0, z0) to (x1, h1, z1)
    static Box box(Part part, String material, String uvKey, double x0, double h0, double z0, double x1, double h1, double z1) {
        Box b = new Box();
        b.part = part;
        b.material = material;
        b.uvKey = uvKey;
        b.x0 = x0;
        b.y0 = 24.0 - h1;
        b.z0 = z0;
        b.dx = (int) Math.round(x1 - x0);
        b.dy = (int) Math.round(h1 - h0);
        b.dz = (int) Math.round(z1 - z0);
        part.boxes.add(b);
        BOXES.add(b);
        return b;
    }

    // the same on one side of the car (1: where x is above zero) or the other (-1), or at one end:
    // `near` and `far` are how far its two faces are from the middle
    static Box sideBox(Part part, String material, int side, double near, double h0, double z0, double far, double h1, double z1) {
        return box(part, material, material + (side > 0 ? "_right" : "_left"),
                side > 0 ? near : -far, h0, z0, side > 0 ? far : -near, h1, z1);
    }

    // A wheel is four flat bars, 8 long and 3 wide, crossed like an asterisk, which makes an
    // octagon. Bars of exactly that size leave a notch at each corner of the octagon, because a
    // bar 8 long would have to be 3.31 wide to reach its neighbours. Growing every bar by the
    // same amount on all sides closes the notches (8.54 long, 3.54 wide), and keeps the box a
    // whole number of pixels with one "inflate" value, which is all that Blockbench can store.
    static final double OCTAGON = Math.tan(Math.toRadians(22.5));
    static final double WHEEL_GROW = (8.0 * OCTAGON - 3.0) / (2.0 * (1.0 - OCTAGON));   // 0.268
    static final double WHEEL_RADIUS = 4.0 + WHEEL_GROW;
    static final double RAIL_TOP = 3.0;
    static final double WHEEL_H = RAIL_TOP + WHEEL_RADIUS;   // height of the axles

    // The flange is a flat ring on the inner face of each wheel, a little bigger than the wheel.
    // It is made like the wheel - four strips crossed like an asterisk - but the strips are boxes
    // with no thickness, FLANGE_SIZE long and FLANGE_WIDE wide, and only their two ends are
    // painted, which leaves the middle open. (10 and 4 is as near to an exact octagon as whole
    // pixels get; a strip cannot be grown like the wheel's bars, or it would get a thickness.)
    static final int FLANGE_SIZE = 10;
    static final int FLANGE_WIDE = 4;
    static final double FLANGE_X = 5.5 - WHEEL_GROW - 0.15;   // just clear of the wheel's inner face

    // The dark web in the middle of a wheel's outer face is made the same way: four flat strips
    // crossed like an asterisk, painted all over, which together are one clean octagon inside
    // the bright rim. (Painted on the bars themselves it could only be a rectangle on each
    // bar, and the corners of the four rectangles stuck out past each other.) 7 and 3 is again
    // as near to an exact octagon as whole pixels get, and leaves a rim 0.77 wide.
    static final int WEB_SIZE = 7;
    static final int WEB_WIDE = 3;
    // (It stands as far off the wheel's outer face as the flange does off the inner one. Nearer
    // than that, the two flicker when they are seen from far away.)
    static final double WEB_X = 7.5 + WHEEL_GROW + 0.18;
    // Unlike a flange's, the web's strips have a grit, each its own, so they cannot lie in one
    // plane: each is this much further out than the last.
    static final double WEB_STEP = 0.02;

    // The two bogies. Each one turns on a pin under the body, this far from the middle, and
    // carries two axles.
    // the middle of a buffer's plate: this far from the middle of the track, and this high
    static final double BUFFER_X = 7.0;
    static final double BUFFER_H = 12.0;

    static final double BOGIE_Z = 18.0;
    static final double AXLE_SPREAD = 6.0;   // from the pin to each of the bogie's axles
    static final int AXLE_COUNT = 4;

    // A bogie has its frame outside the wheels: an iron casting with a box on the end of
    // each axle, and a nest of springs in the middle. X is iron, the two kinds of S the springs,
    // and a dot a hole that the wheels are seen through.
    static final String[] SIDEFRAME = {
            "....XXXXXXXX....",
            "..XXXXXXXXXXXX..",
            "XXXX.sSsSsS.XXXX",
            "XXXX.sSsSsS.XXXX",
            "XXXX.sSsSsS.XXXX",
            ".XX.XXXXXXXX.XX.",
    };
    static final double SIDEFRAME_TOP = 10.5;

    // the wall between a cab and the machine room is this far from the middle
    static final double BULKHEAD = 12.0;
    // where the driver sits: the middle of the seat, measured from the middle of the locomotive
    static final double SEAT_Z = 16.0;
    // the game puts a sitting player's feet this high (the same as the steam locomotive)
    static final double SEAT_HEIGHT = 0.4;

    // the lamp on the ceiling of each cab: its middle, measured from the middle of the
    // locomotive. A little ahead of the driver, whose head reaches the ceiling, and behind the
    // top of the windscreen.
    static final double CAB_LAMP_Z = 21.0;
    // the lining of a cab, which is what is seen of it while its light is on, is this far
    // inside its walls (see build)
    static final double LINING = 0.25;
    static final double POST_LINING = 0.12;  // how far the lit copy of a windscreen post stands in from the post
    // how far the lit copy of a windscreen stands in from the end of the body. (At least 0.2:
    // any nearer, and it meets the lit ceiling beyond where that stops, which leaves a slit
    // that the dark roof shows through.)
    static final double SCREEN_LINING = 0.3;
    static final double SCREEN_SIDE_X = 10.9;             // the lit sides of a windscreen: between the lining and the wall

    // The walls end this far from the middle, and are this high.
    static final double BODY_END = 29.0;
    static final double WALL_TOP = 36.0;
    static final double CAB_CEILING = WALL_TOP - 0.5;     // the ceiling of a lit cab (see build)
    // Each end's windscreen leans back. It is a slab this long that stands on the steel band,
    // at this height, and is turned about its lower edge until its upper edge reaches the roof.
    static final double SCREEN_H = 24.0;
    static final int SCREEN_LENGTH = 13;
    static final double SCREEN_LEAN = Math.toDegrees(Math.acos((WALL_TOP - SCREEN_H) / SCREEN_LENGTH));   // 22.6 degrees
    // how far back it goes for each pixel it goes up
    static final double SCREEN_SLOPE = Math.tan(Math.toRadians(SCREEN_LEAN));
    // which puts its upper edge this far from the middle. the roof stands out a pixel beyond it.
    static final double SCREEN_TOP_Z = BODY_END - (WALL_TOP - SCREEN_H) * SCREEN_SLOPE;   // 24
    static final double ROOF_END = SCREEN_TOP_Z + 1.0;

    // ---- the single cab locomotive ----
    //
    // The same locomotive with a cab at the front only. Its machine room goes on to the other end,
    // which is a flat wall, straight up to the roof, with a door in the middle of it to get in by
    // from the next car. On the roof above the door there are two headlights, for backing up, and
    // low on the wall two red lamps.
    static boolean SINGLE = false;
    // its roof stands out a pixel beyond that wall, and the walkway on it goes on toward it
    static final double REAR_ROOF = BODY_END + 1.0;
    static final double REAR_MONITOR = 24.0;
    // the door is this far to each side of the middle, and this high
    static final double DOOR_X = 4.5, DOOR_TOP = 34.0;
    // the middle of each of the two headlights
    static final double REAR_LAMP_X = 4.0;

    static String name() {
        return SINGLE ? "single_cab_electric_locomotive" : "electric_locomotive";
    }

    static void buildRear(Part body) {
        // the door, as far out of the wall as the steel band, which it parts
        box(body, "reardoor", "reardoor", -DOOR_X, 14.0, -BODY_END - 0.5, DOOR_X, DOOR_TOP, -BODY_END + 0.5);
        Part lights = part("lights_rear", body, 0.0, 0.0, 0.0);
        Part tail = part("tail_rear", body, 0.0, 0.0, 0.0);

        for (int side = -1; side <= 1; side += 2) {
            sideBox(body, "strip", side, DOOR_X, 21.0, -BODY_END - 0.5, 11.5, 24.0, -BODY_END + 0.5);

            // a handrail to each side of it, on two stays
            sideBox(body, "handrail", side, 5.0, 17.0, -BODY_END - 2.0, 6.0, 32.0, -BODY_END - 1.0);
            for (double h = 18.0; h <= 30.0; h += 12.0) {
                box(body, "handrail", "handrail_stay", side > 0 ? 5.0 : -6.0, h, -BODY_END - 1.0, side > 0 ? 6.0 : -5.0, h + 1.0, -BODY_END).inflate = -0.02;
            }

            // a headlight, like the front one, and its bulb
            sideBox(body, "rearhousing", side, REAR_LAMP_X - 2.0, 36.0, -REAR_ROOF - 1.0, REAR_LAMP_X + 2.0, 40.0, -REAR_ROOF + 3.0);
            double x = side * REAR_LAMP_X;
            box(lights, "bulb", "bulb", x - 1.0, 37.0, -REAR_ROOF - 1.5, x + 1.0, 39.0, -REAR_ROOF - 0.5);

            // and a red lamp, twice as wide as the ones at the front
            box(tail, "tail", "tail_wide", side > 0 ? 7.0 : -9.0, 16.0, -BODY_END - 1.0, side > 0 ? 9.0 : -7.0, 18.0, -BODY_END).inflate = -0.02;
        }
    }

    static void build() {
        // --- the bogies. each is its own part so it can follow the track by itself, and each
        // axle inside it is a part so it can spin.
        int axleNumber = 1;
        for (int end = 1; end >= -1; end -= 2) {
            double pin = end * BOGIE_Z;
            Part bogie = part(end > 0 ? "bogie_front" : "bogie_rear", null, 0.0, WHEEL_H, pin);

            // the frame between the wheels, and the casting outside them (see SIDEFRAME)
            box(bogie, "bogie", "bogie", -5.0, 5.0, pin - 11.0, 5.0, 10.0, pin + 11.0);
            for (int side = -1; side <= 1; side += 2) {
                // (a little clear of the wheels and of the ends of the axles)
                sideBox(bogie, "sideframe", side, 8.3, SIDEFRAME_TOP - 6.0, pin - 8.0, 9.3, SIDEFRAME_TOP, pin + 8.0);
                for (int which = -1; which <= 1; which += 2) {
                    double z = pin + which * AXLE_SPREAD;
                    sideBox(bogie, "axlebox", side, 9.3, WHEEL_H - 1.0, z - 1.0, 10.3, WHEEL_H + 1.0, z + 1.0);
                }
            }

            for (int which = 1; which >= -1; which -= 2) {
                double z = pin + which * AXLE_SPREAD;
                String name = "axle" + axleNumber++;
                Part axle = part(name, bogie, 0.0, WHEEL_H, z);
                box(axle, "axle", "axle", -8.0, WHEEL_H - 1.0, z - 1.0, 8.0, WHEEL_H + 1.0, z + 1.0).inflate = -0.05;

                // a wheel is four flat bars crossed like an asterisk, which makes an octagon
                // (see WHEEL_GROW)
                for (int spoke = 0; spoke < 4; spoke++) {
                    Part turned = part(name + "_wheels" + (spoke + 1), axle, 0.0, WHEEL_H, z, spoke * 45.0);
                    for (int side = -1; side <= 1; side += 2) {
                        double inner = side * 5.5;
                        double outer = side * 7.5;
                        // (the wheels of the two sides are painted apart, because which of a
                        // bar's two faces is the outer one depends on the side it is on)
                        Box wheel = box(turned, "wheel", side > 0 ? "wheel_right" : "wheel_left",
                                Math.min(inner, outer), WHEEL_H - 4.0, z - 1.5,
                                Math.max(inner, outer), WHEEL_H + 4.0, z + 1.5);
                        // each bar a hair bigger than the last, which stops the four flickering
                        // where their faces lie on top of each other
                        wheel.inflate = WHEEL_GROW + 0.01 * spoke;

                        // and one strip of the flange with every bar
                        box(turned, "flange", "flange",
                                side * FLANGE_X, WHEEL_H - FLANGE_SIZE / 2.0, z - FLANGE_WIDE / 2.0,
                                side * FLANGE_X, WHEEL_H + FLANGE_SIZE / 2.0, z + FLANGE_WIDE / 2.0);

                        // and one strip of the dark web on the outer face
                        double web = side * (WEB_X + WEB_STEP * spoke);
                        box(turned, "web" + spoke, "web" + spoke,
                                web, WHEEL_H - WEB_SIZE / 2.0, z - WEB_WIDE / 2.0,
                                web, WHEEL_H + WEB_SIZE / 2.0, z + WEB_WIDE / 2.0);
                    }
                }
            }
        }

        // --- the box of equipment slung under the floor between the bogies
        Part underframe = part("underframe", null, 0.0, 0.0, 0.0);
        box(underframe, "equipment", "equipment", -7.0, 5.0, -5.0, 7.0, 11.0, 5.0);

        // --- the body. it rocks from side to side around the rails.
        Part body = part("wholebody", null, 0.0, 0.0, 0.0);
        box(body, "chassis", "chassis", -11.0, 11.0, -30.0, 11.0, 14.0, 30.0);    // its top is the cab floor
        box(body, "body", "body", -11.0, 14.0, -BODY_END, 11.0, WALL_TOP, BODY_END);   // a hollow shell
        box(body, "roof", "roof", -10.0, WALL_TOP, SINGLE ? -REAR_ROOF : -ROOF_END, 10.0, 38.0, ROOF_END);
        box(body, "monitor", "monitor", -5.0, 38.0, SINGLE ? -REAR_MONITOR : -16.0, 5.0, 40.0, 16.0);

        // the machine room fills the middle of the shell. only its two end walls are ever seen:
        // they are the back walls of the cabs.
        box(body, "machine", "machine", -11.0, 14.0, -BULKHEAD, 11.0, 36.0, BULKHEAD);

        // the steel band round the waist: four thin strips on the walls, half in and half
        // out, so that it shows inside the cabs as a rail and leaves them empty
        for (int side = -1; side <= 1; side += 2) {
            box(body, "strip", "strip_side", side > 0 ? 10.5 : -11.5, 21.0, -28.5, side > 0 ? 11.5 : -10.5, 24.0, 28.5);
        }

        // What is inside the two cabs is in three parts of its own, so that the game can draw
        // it lit while the cabs' lights are on (see InteriorLights in the mod):
        //   inside         what stands in them
        //   glow           their lining: their walls, floor and ceiling over again, a hair
        //                  inside the real ones. It is drawn lit, and only while the lights
        //                  are on.
        //   lights_inside  the lamps on their ceilings
        Part inside = part("inside", body, 0.0, 0.0, 0.0);
        Part glow = part("glow", body, 0.0, 0.0, 0.0);
        Part cabLamps = part("lights_inside", body, 0.0, 0.0, 0.0);

        for (int end = -1; end <= 1; end += 2) {
            String which = end > 0 ? "front" : "rear";

            if (!SINGLE || end > 0) box(body, "strip", "strip_end", -11.5, 21.0, end > 0 ? 28.5 : -29.5, 11.5, 24.0, end > 0 ? 29.5 : -28.5);

            // buffer beam, two buffers and a coupler. A buffer is a short stalk with a plate
            // on the end of it, the same size as the steam locomotive's, under a marker lamp.
            box(body, "beam", "beam", -10.0, 10.0, end > 0 ? 30.0 : -31.0, 10.0, 14.0, end > 0 ? 31.0 : -30.0);
            for (int side = -1; side <= 1; side += 2) {
                double x = side * BUFFER_X;
                box(body, "bufferstalk", "bufferstalk",
                        x - 0.5, BUFFER_H - 0.5, end > 0 ? 31.0 : -32.0,
                        x + 0.5, BUFFER_H + 0.5, end > 0 ? 32.0 : -31.0);
                box(body, "buffer", "buffer",
                        x - 1.5, BUFFER_H - 1.5, end > 0 ? 32.0 : -33.0,
                        x + 1.5, BUFFER_H + 1.5, end > 0 ? 33.0 : -32.0);
            }
            // The coupler, which is every car's (see readCoupler), comes out of a pocket under
            // the beam. The pocket is part of the frame, not of the body: like the coupler, it
            // stays level while the body leans. The locomotive is 4 blocks long: its body
            // ends 32 pixels from its middle. (The pocket is a hair smaller than its box, so
            // that its sides do not lie in the sides of the beam and of the coupler.)
            box(underframe, "pocket", "pocket", -3.0, 7.0, end > 0 ? 30.0 : -32.0, 3.0, 10.0, end > 0 ? 32.0 : -30.0).inflate = -0.02;
            addCoupler(end, 32.0);

            // (a single cab locomotive has none at the rear: see buildRear)
            if (SINGLE && end < 0) {
                buildRear(body);
                continue;
            }

            // inside the cab: a driving desk under the windscreen, and a stool to sit on
            box(inside, "desk", "desk", -9.0, 21.0, end > 0 ? 26.0 : -29.0, 9.0, 23.0, end > 0 ? 29.0 : -26.0).inflate = -0.02;
            double seat = end * SEAT_Z;
            box(inside, "seatpost", "seatpost", -1.0, 14.0, seat - 1.0, 1.0, 16.0, seat + 1.0);
            box(inside, "seat", "seat", -3.0, 16.0, seat - 3.0, 3.0, 18.0, seat + 3.0);

            // The rail round the cab's walls. It is the half of the steel band that stands
            // inside the cab, as a rail of its own round that half - a hair bigger than it, and
            // wholly inside the walls - so that it is lit with the rest of the cab, and the
            // band outside is not.
            for (int side = -1; side <= 1; side += 2) {
                box(inside, "strip", "rail_side",
                        side > 0 ? 9.95 : -10.95, 21.0, end > 0 ? BULKHEAD - 0.05 : -BODY_END + 0.05,
                        side > 0 ? 10.95 : -9.95, 24.0, end > 0 ? BODY_END - 0.05 : -BULKHEAD + 0.05).inflate = 0.02;
            }
            box(inside, "strip", "rail_end", -10.0, 21.0, end > 0 ? BODY_END - 1.0 : -BODY_END, 10.0, 24.0, end > 0 ? BODY_END : -BODY_END + 1.0).inflate = 0.03;

            // the lining of the cab (see above), from the machine room's wall to the end wall
            box(glow, "cablining", "cablining_" + which,
                    -11.0, 14.0, end > 0 ? BULKHEAD : -BODY_END,
                    11.0, WALL_TOP, end > 0 ? BODY_END : -BULKHEAD).inflate = -LINING;

            // the lamp: a flat fitting on the ceiling, a little ahead of the driver
            box(cabLamps, "ceilinglamp", "ceilinglamp", -2.0, WALL_TOP - 1.0, end * CAB_LAMP_Z - 1.0, 2.0, WALL_TOP, end * CAB_LAMP_Z + 1.0).inflate = -0.02;

            // the windscreen, leaning back (a hair bigger than its box, which keeps its edges
            // clear of the walls). The upper part of the end wall is left out: this stands there.
            // (Each end's has its own patch of the texture: which of its two faces is the outer
            // one depends on the end.)
            Part screen = part("windscreen_" + which, body, 0.0, SCREEN_H, end * BODY_END, end * SCREEN_LEAN);
            box(screen, "windscreen", "windscreen_" + which,
                    -11.0, SCREEN_H, end > 0 ? BODY_END - 1.0 : -BODY_END,
                    11.0, SCREEN_H + SCREEN_LENGTH, end > 0 ? BODY_END : -BODY_END + 1.0).inflate = 0.05;
            // the post between its two panes, a pixel wide. (The slab is an even number of
            // pixels wide, so a post painted on it could only be two wide, or off the middle:
            // this one is a box of its own, in the middle.) It runs on behind the frame, from
            // the frame's lower bar to the very top of the slab, under the roof: the frame is
            // only as thick as paint, and a post that stopped at the edge of the panes showed a
            // gap above it from inside the cab.
            box(screen, "screenpost", "screenpost",
                    -0.5, SCREEN_H + 1.0, end > 0 ? BODY_END - 1.0 : -BODY_END,
                    0.5, SCREEN_H + SCREEN_LENGTH, end > 0 ? BODY_END : -BODY_END + 1.0);

            // The lining of the windscreen: its frame over again, a little further in and
            // leaning the same way. From inside the cab it is in front of the real frame, and
            // from outside it is behind it. It is flat, with no thickness: a slab like the
            // real one has a lower edge, which came out through the rail under it as a dark
            // line, and an upper one, which hung under the ceiling. Its foot is inside the
            // rail, and its head is above the lining of the ceiling.
            Part litScreen = part("glowscreen_" + which, glow, 0.0, SCREEN_H, end * BODY_END, end * SCREEN_LEAN);
            double litZ = end > 0 ? BODY_END - SCREEN_LINING : -BODY_END + SCREEN_LINING;
            box(litScreen, "windscreen", "glowscreen_" + which, -11.0, SCREEN_H, litZ, 11.0, SCREEN_H + SCREEN_LENGTH, litZ);
            // The real slab is a pixel thick, and its two sides show from inside the cab, past
            // the stepped edge of the side walls: each has a lit side of its own, flat, just
            // inside the wall.
            for (int side = -1; side <= 1; side += 2) {
                box(litScreen, "screenside", "glowscreenside",
                        side * SCREEN_SIDE_X, SCREEN_H, end > 0 ? BODY_END - 1.0 : -BODY_END,
                        side * SCREEN_SIDE_X, SCREEN_H + SCREEN_LENGTH, end > 0 ? BODY_END : -BODY_END + 1.0);
            }
            // The inner corner of the real slab's upper edge hangs a little way under the roof,
            // lower than the top of the cab's lining. So the lit cab has a ceiling of its own,
            // flat, lower than that corner, from the machine room's wall to the windscreen: from
            // inside, nothing of the real slab shows under it.
            box(glow, "cabceiling", "cabceiling_" + which,
                    -11.0, CAB_CEILING, end > 0 ? BULKHEAD : -SCREEN_TOP_Z,
                    11.0, CAB_CEILING, end > 0 ? SCREEN_TOP_Z : -BULKHEAD);
            // and the lining of its post: the post over again, a hair bigger and a hair further
            // in. From inside the cab it covers the real post and stands just behind the lit
            // frame, as the real post stands behind the real one.
            box(litScreen, "screenpost", "screenpost",
                    -0.5, SCREEN_H + 1.0, end > 0 ? BODY_END - 1.0 - POST_LINING : -BODY_END + POST_LINING,
                    0.5, SCREEN_H + SCREEN_LENGTH, end > 0 ? BODY_END - POST_LINING : -BODY_END + 1.0 + POST_LINING).inflate = 0.02;

            // the housing of the headlight, on the edge of the roof, a pixel proud of it. (Each
            // end's has its own patch of the texture: which part of its underside is left out
            // depends on the end.)
            box(body, "housing", "housing_" + which, -2.0, 36.0, end > 0 ? ROOF_END - 3.0 : -ROOF_END - 1.0, 2.0, 40.0, end > 0 ? ROOF_END + 1.0 : -ROOF_END + 3.0);

            // Everything at this end that lights up: the headlight's bulb, and the two marker
            // lamps low on the nose. They are a part of their own so that the game can draw
            // them glowing when this end leads, and dark when it trails.
            Part lights = part("lights_" + which, body, 0.0, 0.0, 0.0);
            box(lights, "bulb", "bulb", -1.0, 37.0, end > 0 ? ROOF_END + 0.5 : -ROOF_END - 1.5, 1.0, 39.0, end > 0 ? ROOF_END + 1.5 : -ROOF_END - 0.5);
            // (the marker lamps start at the end wall, z 29, and are a hair smaller than their box, so
            // that their backs sit just outside the wall and nothing of them shows inside the cab)
            for (int side = -1; side <= 1; side += 2) {
                box(lights, "marker", "marker",
                        side > 0 ? 6.0 : -8.0, 16.0, end > 0 ? 29.0 : -30.0,
                        side > 0 ? 8.0 : -6.0, 18.0, end > 0 ? 30.0 : -29.0).inflate = -0.02;
            }

            // The two tail lamps: red, as tall as a marker lamp and half as wide, each on the
            // outer side of one. They are a part of their own as well: the game draws them
            // glowing when this end trails, and dark when it leads.
            Part tail = part("tail_" + which, body, 0.0, 0.0, 0.0);
            for (int side = -1; side <= 1; side += 2) {
                box(tail, "tail", "tail",
                        side > 0 ? 8.0 : -9.0, 16.0, end > 0 ? 29.0 : -30.0,
                        side > 0 ? 9.0 : -8.0, 18.0, end > 0 ? 30.0 : -29.0).inflate = -0.02;
            }
        }
    }

    // ------------------------------------------------------------------------------------
    // colours
    // ------------------------------------------------------------------------------------

    // lightest first
    static final int[] IRON = {0xD0D3D6, 0xB4B8BC, 0x9A9EA3, 0x7F8388, 0x62666B};   // minecart / iron
    static final int[] STONE = {0x9B9B9B, 0x868686, 0x747474, 0x626262, 0x4E4E4E};  // piston sides
    static final int[] DARK = {0x6A6D72, 0x53565B, 0x414347, 0x323437, 0x232528};   // dark iron
    // The underside - the bogies with their wheels, the frame, and what hangs under it - is the
    // ore car's iron: brown, rough, and nearly black. (RollingStockBuilder.java has the same shades.)
    static final int[] GRIME = {0x686060, 0x5A5152, 0x4A4142, 0x3E3637, 0x342D2D, 0x292424};
    static final int[] SEAT_TOP = DARK, SEAT_FRAME = STONE;   // the stool: its cushion, and the frame under it
    static final int[] LAMP = {0xFFFBE0, 0xFFE98A, 0xF2C04E, 0xB98A2E};
    static final int[] TAIL = {0xFF4332, 0xE5382A, 0xC42B1F};   // a tail lamp's glass (top, bottom), and its sides
    static final int REDSTONE = 0xB3261A;

    // The lower half of the body is painted, and there is a locomotive in every dye colour:
    // {the colour's name in the game, its paint}. The paints are the colours of the game's own
    // coloured blocks. Gray is the plain one - its texture has no colour in its name.
    static final String PLAIN_COLOUR = "gray";
    static final Object[][] COLOURS = {
            {"white", 0xE9ECEC}, {"orange", 0xF07613}, {"magenta", 0xBD44B3}, {"light_blue", 0x3AAFD9},
            {"yellow", 0xF8C627}, {"lime", 0x70B919}, {"pink", 0xED8DAC}, {"gray", 0x474F52},
            {"light_gray", 0x8E8E86}, {"cyan", 0x158991}, {"purple", 0x792AAC}, {"blue", 0x35399D},
            {"brown", 0x724728}, {"green", 0x546D1B}, {"red", 0xA12722}, {"black", 0x1D1D21},
    };

    // the shades of the paint in use, lightest first like the palettes above
    static int[] PAINT = paintShades(0x474F52);

    static int[] paintShades(int rgb) {
        double[] share = {1.16, 1.07, 0.97, 0.87, 0.70};
        int[] channel = {(rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255};
        // a light colour is toned down a little, so that its lightest shade is not plain white
        double fit = Math.min(1.0, 250.0 / (Math.max(channel[0], Math.max(channel[1], channel[2])) * share[0]));

        int[] shades = new int[share.length];
        for (int i = 0; i < shades.length; i++) {
            for (int c = 0; c < 3; c++) {
                // (the last part keeps the shades of a very dark colour apart)
                double value = channel[c] * share[i] * fit + (share[i] - 1.0) * 20.0;
                shades[i] = (shades[i] << 8) | (int) Math.max(0, Math.min(255, Math.round(value)));
            }
        }
        return shades;
    }

    static final int CLEAR = 0x00000000;

    static int solid(int rgb) {
        return 0xFF000000 | rgb;
    }

    // a repeatable "random" number from 0 to 1 for a spot, so the texture is the same every run
    static double noise(int a, int b, int seed) {
        int n = a * 374761393 + b * 668265263 + seed * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;
        return (n & 0xFFFF) / 65535.0;
    }

    // picks a shade around `level`, nudged lighter or darker here and there like vanilla textures
    static int shade(int[] palette, int level, int a, int b, int seed) {
        double roll = noise(a, b, seed);
        int offset = roll < 0.18 ? -1 : (roll > 0.84 ? 1 : 0);
        int index = Math.max(0, Math.min(palette.length - 1, level + offset));
        return solid(palette[index]);
    }

    // the same, for smooth surfaces like sheet metal: far fewer odd pixels
    static int calm(int[] palette, int level, int a, int b, int seed) {
        double roll = noise(a, b, seed);
        int offset = roll < 0.07 ? -1 : (roll > 0.93 ? 1 : 0);
        int index = Math.max(0, Math.min(palette.length - 1, level + offset));
        return solid(palette[index]);
    }

    // One pixel of the underside's iron: this shade, and here and there a speck that is a shade
    // lighter or darker.
    static int grime(int level, int a, int b, int seed) {
        double roll = noise(a, b, seed);
        return grain(level + (roll < 0.14 ? -1 : (roll > 0.84 ? 1 : 0)), a, b, seed);
    }

    // The same without the specks, only with the fine grain that is on every pixel: for a casting.
    static int grain(int level, int a, int b, int seed) {
        int rgb = GRIME[Math.max(0, Math.min(GRIME.length - 1, level))];
        int grain = (int) Math.round((noise(a, b, seed + 500) - 0.5) * 8.0);
        int colour = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            colour = (colour << 8) | Math.max(0, Math.min(255, ((rgb >> shift) & 255) + grain));
        }
        return solid(colour);
    }

    // A beam of riveted plate, like the band round the ore car's tub: a lip along its top edge,
    // rivets under that, and a strap over each joint between two plates. `row` counts down from
    // the top of it, and `rows` is how high it is.
    static int plate(int along, int row, int rows, int seed) {
        boolean rivet = Math.floorMod(along, 4) == 1, strap = Math.floorMod(along, 8) == 3;
        if (row == 0) return grime(rivet && rows < 3 ? 0 : 1, along, row, seed);
        if (row == 1 && rivet && rows > 2) return solid(GRIME[0]);
        if (row == rows - 1) return grime(strap ? 3 : 4, along, row, seed);
        return grime(strap ? 2 : 3, along, row, seed);
    }

    static boolean between(double value, double low, double high) {
        return value >= low && value < high;
    }

    // ---- the paint: smooth, glossy sheet metal --------------------------------------------
    //
    // There is no grain in it. It is told to be metal by how it catches the light: it gets lighter
    // evenly from its foot up, the sky is mirrored in it as one bright line along the whole train
    // (at the same height on every car), and now and then there is a faint slanting sheen.

    // the height of that line, and how light the paint is at each height from the foot of the
    // walls (14) up, and how much white is in it there
    static final double[] PAINT_LIGHT = {0.70, 0.86, 0.90, 0.95, 1.01, 1.07, 1.04, 1.00, 0.97};
    static final double[] PAINT_GLOSS = {0.00, 0.00, 0.00, 0.01, 0.05, 0.16, 0.06, 0.02, 0.00};
    static final int SHEEN_EVERY = 22;

    // the paint in use, this light (1 is its own colour), with this much white mirrored in it
    static int gloss(double light, double white) {
        double[] share = {1.16, 1.07, 0.97, 0.87, 0.70};   // (as in paintShades)
        int i = 0;
        while (i < share.length - 2 && light < share[i + 1]) i++;
        double t = Math.max(0.0, Math.min(1.0, (share[i] - light) / (share[i] - share[i + 1])));
        int colour = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double value = ((PAINT[i] >> shift) & 255) * (1.0 - t) + ((PAINT[i + 1] >> shift) & 255) * t;
            colour = (colour << 8) | (int) Math.round(value + (255.0 - value) * white);
        }
        return solid(colour);
    }

    // the sheen: a broad slanting streak and a thin one beside it
    static double sheen(int a, int b) {
        int at = Math.floorMod(a + b, SHEEN_EVERY);
        return at < 3 ? 0.06 : (at == 4 ? 0.04 : 0.0);
    }

    // one pixel of a painted wall: `a` along it, `b` its height
    static int painted(int a, int b) {
        int row = b - 14;
        if (row <= 0) return gloss(PAINT_LIGHT[0], 0.0);               // the shadow along its foot
        double light = 0.96, white = 0.0;
        if (row < PAINT_LIGHT.length) {
            light = PAINT_LIGHT[row];
            white = PAINT_GLOSS[row];
        } else if (b >= 32) {
            // (a wall that is painted up to the roof has a softer line under that as well)
            light = b == 33 ? 1.04 : 1.00;
            white = b == 33 ? 0.09 : 0.03;
        }
        return gloss(light, white + sheen(a, b));
    }

    // ------------------------------------------------------------------------------------
    // painting
    // ------------------------------------------------------------------------------------

    enum Face { DOWN, UP, WEST, NORTH, EAST, SOUTH }

    // The colour of one pixel of the texture.
    //   face      which side of the box (DOWN is the top as you see it in game, UP the bottom)
    //   x, h, z   where that pixel is on the locomotive
    //   lx, ly, lz  the same spot measured from the middle of the part (used for the wheels)
    static int paint(String material, Face face, double x, double h, double z, double lx, double ly, double lz) {
        int ix = (int) Math.floor(x);
        int ih = (int) Math.floor(h);
        int iz = (int) Math.floor(z);
        boolean side = face == Face.EAST || face == Face.WEST;
        boolean end = face == Face.NORTH || face == Face.SOUTH;
        boolean top = face == Face.DOWN;
        // whether the face looks toward the middle of the car, across it
        boolean inward = (face == Face.EAST && x < 0.0) || (face == Face.WEST && x > 0.0);
        // whether it is on the rear half of a locomotive with one cab
        boolean cabless = SINGLE && z < 0.0;

        switch (material) {
            case "body": {
                // The shell is hollow and its walls are seen from both sides. Its floor would
                // lie exactly on the chassis and its ceiling exactly under the roof, so those
                // are left see-through and the chassis and the roof show instead. (Its top ends
                // where the roof does: beyond that there are the windscreens.)
                if (top) return (Math.abs(x) < 10.0 || Math.abs(z) >= ROOF_END && !cabless) ? CLEAR : shade(IRON, 3, ix, iz, 1);
                if (face == Face.UP) return CLEAR;

                // Above the steel band the end walls are left out, because the windscreens
                // stand there, leaning back. The side walls end at the windscreens: every pixel
                // of them that would stand out in front of one is left out. (The steps this
                // makes are hidden in the thickness of the windscreen's frame.)
                if (h >= SCREEN_H && !cabless) {
                    if (end) return CLEAR;
                    int outer = iz >= 0 ? iz + 1 : -iz;   // how far from the middle the pixel reaches
                    if (outer > BODY_END - (ih + 1 - SCREEN_H) * SCREEN_SLOPE) return CLEAR;
                }

                // along the wall: z on the sides, x on the ends
                double along = side ? z : x;
                int ia = side ? iz : ix;
                double away = Math.abs(along);

                // lower half: painted plate, in the locomotive's colour
                if (h < 21.0) return painted(ia, ih);

                // upper half: iron panels with the windows cut out
                // cab side windows, one at each end, between the machine room and the windscreen
                if (side && !cabless) {
                    if (between(away, 15.0, 22.0) && between(h, 26.0, 35.0)) return CLEAR;
                    if (between(away, 14.0, 23.0) && between(h, 25.0, 36.0)) return shade(DARK, 2, ia, ih, 6);
                }

                if (side) {
                    // louvres over the machine room in the middle
                    if (between(away, 3.0, 11.0) && between(h, 26.0, 34.0)) {
                        return solid(ih % 2 == 0 ? DARK[3] : IRON[3]);
                    }
                    if (between(away, 2.0, 12.0) && between(h, 25.0, 35.0)) return calm(IRON, 3, ia, ih, 7);
                    // (and where there is no cab, once more)
                    if (cabless && between(away, 17.0, 25.0) && between(h, 26.0, 34.0)) return solid(ih % 2 == 0 ? DARK[3] : IRON[3]);
                    if (cabless && between(away, 16.0, 26.0) && between(h, 25.0, 35.0)) return calm(IRON, 3, ia, ih, 7);
                    // the seam where the cab joins the machine room
                    if (ia == 12 || ia == -13 && !cabless) return solid(IRON[4]);
                } else if (cabless) {
                    // the rear wall: a grille to each side of the door
                    if (between(away, 7.0, 9.0) && between(h, 26.0, 33.0)) return solid(ih % 2 == 0 ? DARK[3] : IRON[3]);
                    if (between(away, 6.0, 10.0) && between(h, 25.0, 34.0)) return calm(IRON, 3, ia, ih, 7);
                }

                if (ih == 35) return calm(IRON, 0, ia, ih, 8);           // bright lip under the roof
                if (ih == 24) return calm(IRON, 3, ia, ih, 8);           // shadow above the steel band
                if (away >= (side ? 28.0 : 10.0)) return calm(IRON, 2, ia, ih, 9);   // corner posts
                return calm(IRON, 1, ia, ih, 10);
            }

            case "cablining": {
                // The inside of a cab over again, for when its light is on. Its ceiling is the
                // underside of the roof, as far as the windscreen; its floor is the frame's
                // tread plate; and its walls are the shell's, with the machine room's wall at
                // the end toward the middle of the locomotive.
                if (top) return Math.abs(z) >= SCREEN_TOP_Z ? CLEAR : shade(DARK, 4, ix, iz, 21);
                if (face == Face.UP) return paint("chassis", Face.DOWN, x, h, z, lx, ly, lz);
                boolean inner = end && (face == Face.SOUTH) != (z > 0.0);
                return paint(inner ? "machine" : "body", face, x, h, z, lx, ly, lz);
            }

            case "ceilinglamp": {
                // a flat lamp: a pane of glass, brightest in the middle, in an iron rim. (Its
                // back is on the ceiling.)
                if (top) return CLEAR;
                if (face == Face.UP) return solid(LAMP[Math.abs(x) < 1.0 ? 0 : 1]);
                return solid(IRON[3]);
            }

            case "windscreen": {
                // A frame between corner posts of the wall's iron: the opening in it is left
                // see-through. (The post that parts it into two panes is a box of its own. h is
                // measured along the slab here, from its lower edge.)
                double up = h - SCREEN_H;
                boolean corner = Math.abs(x) >= 10.0;
                if (!end) return side ? calm(IRON, 2, iz, ih, 9) : shade(DARK, 3, ix, iz, 81);
                // Only the outer face of the slab is painted. With the inner one painted as
                // well, a pixel behind it, the frame looked like two frames, one inside the
                // other. (The one face shows from inside the cab too.)
                if ((face == Face.SOUTH) != (z > 0.0)) return CLEAR;
                if (up < 1.0) return calm(IRON, 3, ix, ih, 8);                       // shadow above the steel band
                if (corner) return calm(IRON, 2, ix, ih, 9);
                boolean pane = Math.abs(x) < 9.0 && between(up, 2.0, SCREEN_LENGTH - 1.0);
                return pane ? CLEAR : shade(DARK, 2, ix, ih, 6);
            }

            // Two flat pieces of a lit cab. The two faces of a flat piece lie in one plane, so
            // only one of them is painted.
            case "screenside":
                // a side of a windscreen
                return face == Face.EAST ? calm(IRON, 2, iz, ih, 9) : CLEAR;
            case "cabceiling":
                // the ceiling, like the underside of the roof
                return top ? shade(DARK, 4, ix, iz, 21) : CLEAR;

            case "screenpost":
                // the post between a windscreen's two panes, the colour of its frame
                return shade(DARK, 2, ix, ih, 6);

            case "strip": {
                // the band round the waist: a rail of bright steel in riveted lengths, lit
                // along its upper edge and in shadow along its lower one
                if (top) return calm(IRON, 0, ix, iz, 11);
                if (face == Face.UP) return calm(IRON, 4, ix, iz, 12);
                int ia = side ? iz : ix;
                if (Math.floorMod(ia, 8) == 0) return solid(DARK[1]);                  // joints between the lengths
                if (ih == 22 && Math.floorMod(ia, 4) == 2) return solid(IRON[4]);      // rivets
                int level = ih == 23 ? 0 : (ih == 21 ? 3 : 1);
                return calm(IRON, level, ia, ih, 13);
            }

            case "machine": {
                // only the end walls show (the back wall of each cab); the rest of this box
                // is inside the shell
                if (!end) return CLEAR;

                if (ih >= 33) {
                    // hazard stripes along the top
                    if (ih == 35) return solid(DARK[4]);
                    return solid(Math.floorMod(ix + ih, 4) < 2 ? LAMP[2] : DARK[4]);
                }
                if (ih == 14) return shade(DARK, 4, ix, ih, 50);             // kick plate

                // a door into the machine room, with a porthole
                if (between(x, -4.0, 4.0) && h < 32.0) {
                    if (ix == -4 || ix == 3 || ih == 31) return solid(DARK[4]);          // door frame
                    if (between(x, -2.0, 2.0) && between(h, 25.0, 29.0)) {
                        boolean corner = (ix == -2 || ix == 1) && (ih == 25 || ih == 28);
                        if (!corner) return solid(ix == -1 && ih == 27 ? IRON[2] : DARK[4]);   // glass, with a glint
                    }
                    if (ix == 2 && between(h, 21.0, 23.0)) return solid(IRON[0]);         // handle
                    if (ih == 17 || ih == 23) return calm(IRON, 4, ix, ih, 51);           // pressed panels
                    return calm(IRON, 3, ix, ih, 52);
                }

                // left of the door: a switch cabinet with a vent and two indicator lights
                if (between(x, -10.0, -5.0) && between(h, 18.0, 31.0)) {
                    if (ix == -10 || ix == -6 || ih == 18 || ih == 30) return solid(STONE[4]);
                    if (between(h, 25.0, 29.0)) return solid(ih % 2 == 0 ? DARK[3] : STONE[2]);   // vent
                    if (ih == 22 && ix == -9) return solid(REDSTONE);
                    if (ih == 22 && ix == -7) return solid(LAMP[1]);
                    if (ih == 20 && between(x, -9.0, -6.0)) return solid(IRON[1]);         // switches
                    return calm(STONE, 2, ix, ih, 53);
                }

                // right of the door: two pipes with a valve, and a gauge
                if (ix == 6 || ix == 9) {
                    if (ix == 6 && between(h, 21.0, 23.0)) return solid(REDSTONE);       // valve wheel
                    return solid(Math.floorMod(ih, 6) == 0 ? IRON[4] : IRON[1]);         // pipe, with joints
                }
                if (ix == 7 || ix == 10) return shade(DARK, 4, ix, ih, 54);              // the pipes' shadow
                if (between(x, 7.0, 9.0) && between(h, 27.0, 29.0)) return solid(ix == 7 && ih == 28 ? REDSTONE : IRON[0]);   // gauge

                // riveted plate
                if (Math.floorMod(ih, 6) == 2 && Math.floorMod(ix, 3) == 0) return solid(DARK[0]);
                return calm(DARK, 2, ix, ih, 55);
            }

            case "desk": {
                if (top) {
                    double fromEnd = 29.0 - Math.abs(z);
                    if (fromEnd >= 2.0) return solid(DARK[3]);                       // edge of the desk
                    if (fromEnd >= 1.0) {
                        if (ix == -7 || ix == -4) return solid(IRON[0]);            // dials
                        if (ix == 3) return solid(REDSTONE);                        // stop button
                        if (ix == 6) return solid(LAMP[1]);                         // lamp
                    }
                    return calm(DARK, 1, ix, iz, 43);
                }
                if (face == Face.UP) return shade(DARK, 4, ix, iz, 44);
                return shade(DARK, ih == 22 ? 1 : 3, side ? iz : ix, ih, 45);
            }

            case "seatpost":
                return shade(DARK, 3, side ? iz : ix, top ? iz : ih, 46);

            case "seat": {
                // the stool, with a worn top
                if (top) {
                    boolean rim = Math.abs(x) >= 2.0 || Math.abs(Math.abs(z) - SEAT_Z) >= 2.0;
                    return shade(SEAT_TOP, rim ? 3 : 1, ix, iz, 47);
                }
                if (face == Face.UP) return shade(SEAT_FRAME, 3, ix, iz, 48);
                return shade(SEAT_FRAME, ih == 17 ? 0 : 2, side ? iz : ix, ih, 49);
            }

            case "chassis": {
                if (top) {
                    // the floor of the cabs: steel tread plate, in sheets with a joint between them
                    if (Math.floorMod(iz, 8) == 0) return solid(DARK[4]);
                    return calm(DARK, Math.floorMod(ix + iz, 2) == 0 ? 0 : 2, ix, iz, 14);
                }
                if (face == Face.UP) return grime(5, ix, iz, 15);
                return plate(side ? iz : ix, 13 - ih, 3, 17);                      // the sill
            }

            case "roof": {
                if (top) {
                    if (Math.abs(x) >= 9.0 || Math.abs(z) >= (cabless ? REAR_ROOF : ROOF_END) - 1.0) return calm(DARK, 0, ix, iz, 18);
                    if (Math.floorMod(iz, 8) == 4) return calm(DARK, 2, ix, iz, 19);    // ribs
                    return calm(DARK, 1, ix, iz, 20);
                }
                if (face == Face.UP) return shade(DARK, 4, ix, iz, 21);
                return calm(DARK, ih == 37 ? 0 : 2, side ? iz : ix, ih, 22);
            }

            case "monitor": {
                if (top) {
                    // an iron walkway along the roof: riveted sheets with a seam between them
                    if (Math.abs(x) >= 4.0 || Math.abs(z) >= (cabless ? REAR_MONITOR : 16.0) - 1.0) return calm(IRON, 4, ix, iz, 23);
                    if (Math.floorMod(iz, 8) == 0) return solid(DARK[1]);
                    if ((ix == -4 || ix == 3) && Math.floorMod(iz, 8) == 4) return solid(IRON[0]);
                    return calm(IRON, 2, ix, iz, 24);
                }
                if (face == Face.UP) return shade(DARK, 4, ix, iz, 25);
                int ia = side ? iz : ix;
                if (ih == 38 && side && Math.floorMod(ia, 2) == 0) return solid(DARK[3]);  // vents
                return shade(IRON, ih == 39 ? 2 : 3, ia, ih, 26);
            }

            case "bogie": {
                if (top || face == Face.UP) return grime(5, ix, iz, 27);
                int ia = side ? iz : ix;
                if (ih == 9) return grime(2, ia, ih, 28);
                return grime(ih == 5 ? 5 : 4, ia, ih, 29);
            }

            case "sideframe": {
                if (top || face == Face.UP || end) {
                    // (its edge is only there where the frame reaches it)
                    String row = SIDEFRAME[top ? 0 : (face == Face.UP ? 5 : Math.min(5, (int) Math.floor(SIDEFRAME_TOP - h)))];
                    char c = row.charAt(end ? 0 : (int) Math.floor(z - Math.signum(z) * BOGIE_Z + 8.0));
                    return c == '.' ? CLEAR : grain(top ? 0 : 3, ix, top || face == Face.UP ? iz : ih, 56);
                }
                int row = Math.min(5, (int) Math.floor(SIDEFRAME_TOP - h));
                char c = SIDEFRAME[row].charAt((int) Math.floor(z - Math.signum(z) * BOGIE_Z + 8.0));
                if (c == '.') return CLEAR;
                if (c == 's') return solid(GRIME[0]);
                if (c == 'S') return solid(GRIME[5]);
                if (inward) return grain(4, iz, row, 57);
                return grain(row == 0 ? 0 : (row == 5 ? 2 : 1), iz, row, 57);
            }

            case "axlebox":
                if (inward) return CLEAR;
                if (!side) return grain(top ? 0 : 3, ix, top || face == Face.UP ? iz : ih, 58);
                return solid(GRIME[h > WHEEL_H ? 0 : 4]);

            case "marker":
                if (!end) return solid(LAMP[2]);
                return solid(LAMP[between(h, 17.0, 18.0) ? 0 : 1]);

            case "equipment": {
                if (top || face == Face.UP) return grime(5, ix, iz, 30);
                int ia = side ? iz : ix;
                if (ih == 10 || ih == 5) return grime(ih == 10 ? 1 : 5, ia, ih, 31);
                if (side && ia == 0) return solid(GRIME[5]);                 // the gap between two lids
                if (side && (ia == -2 || ia == 1) && ih == 8) return solid(GRIME[0]);  // handles
                return grime(3, ia, ih, 32);
            }

            case "beam": {
                if (!end) return grime(top ? 1 : 4, ix, top ? iz : ih, 33);
                return plate(ix, 13 - ih, 4, 34);                             // like the sill
            }

            case "buffer": {
                // the plate you would bump into: a rim round a brighter middle, on both of its
                // faces (which of the two is the outer one depends on the end it is at)
                if (!end) return solid(GRIME[3]);
                boolean middle = Math.abs(Math.abs(x) - BUFFER_X) < 0.5 && Math.abs(h - BUFFER_H) < 0.5;
                return solid(GRIME[middle ? 0 : 1]);
            }

            case "bufferstalk":
                return grime(3, side ? iz : ix, top ? iz : ih, 38);

            case "tail":
                // like a marker lamp: brighter in its upper half
                if (!end) return solid(TAIL[2]);
                return solid(TAIL[between(h, 17.0, 18.0) ? 0 : 1]);

            case "coupler":
            case "knuckle": {
                // Where the pixel is on its coupler, the way coupler.txt measures it: the rear
                // coupler is the front one turned half round. (lx and lz are measured from the
                // coupler's pin, which is at the end of the body.)
                int out = z < 0.0 ? -1 : 1;
                return couplerColour(material, top ? "top" : (face == Face.UP ? "under" : (end ? "end" : "side")),
                        out * lx, h, out * lz - COUPLER_REACH);
            }

            case "pocket":
                // the box under the buffer beam that the coupler comes out of
                if (end) return grime(ih == 9 ? 1 : 4, ix, ih, 39);
                return grime(side ? 3 : (top ? 3 : 5), side ? iz : ix, top ? iz : ih, 39);

            case "housing": {
                // Its underside lies exactly in the cab's ceiling (the underside of the roof),
                // where the two flickered: it is left see-through there. Only the lip that
                // overhangs the edge of the roof has one.
                if (face == Face.UP && Math.abs(z) < ROOF_END) return CLEAR;
                if (end) {
                    boolean rim = Math.abs(x) >= 1.0 || h < 37.0 || h >= 39.0;
                    return rim ? shade(DARK, 1, ix, ih, 40) : solid(LAMP[3]);
                }
                return shade(DARK, top ? 1 : 2, side ? iz : ix, top ? iz : ih, 41);
            }

            case "rearhousing": {
                // (the same: what of its underside is under the roof is left out)
                if (face == Face.UP && z > -REAR_ROOF) return CLEAR;
                int across = ix - (int) Math.signum(x) * (int) REAR_LAMP_X;
                if (end) return across < -1 || across > 0 || h < 37.0 || h >= 39.0 ? shade(DARK, 1, ix, ih, 40) : solid(LAMP[3]);
                return shade(DARK, top ? 1 : 2, side ? iz : ix, top ? iz : ih, 41);
            }

            case "handrail":
                return solid(IRON[top || end && ih % 5 != 0 ? 0 : 1]);

            case "reardoor": {
                if (!end) return solid(DARK[3]);
                // (from its middle: it is nine pixels wide)
                int from = (int) Math.round(x);
                int away = Math.abs(from);
                if (away == 4 || ih == 33) return solid(DARK[3]);                      // the frame
                if (ih == 14) return solid(DARK[4]);                                   // the sill
                if (away <= 2 && between(h, 25.0, 31.0)) {
                    // a window, dark, with a glint across it
                    if (away == 2 || ih == 25 || ih == 30) return solid(DARK[2]);
                    return solid(from + ih == 28 ? IRON[3] : DARK[4]);
                }
                if (from == 3 && between(h, 21.0, 23.0)) return solid(IRON[0]);        // handle
                if (from == -3 && (ih == 18 || ih == 29)) return solid(DARK[1]);       // hinges
                if (away <= 2 && between(h, 16.0, 23.0)) {
                    // a panel pressed into it
                    if (ih == 22 || from == -2) return solid(IRON[4]);
                    if (ih == 16 || from == 2) return solid(IRON[1]);
                    return calm(IRON, 3, from, ih, 51);
                }
                return calm(IRON, 2, from, ih, 52);
            }

            case "bulb":
                if (!end) return solid(LAMP[2]);
                return solid(LAMP[(ix + ih) % 2 == 0 ? 0 : 1]);

            case "axle":
                // the ends poke through the wheels as hub caps
                if (side) return solid(GRIME[1]);
                return grime(4, (int) Math.floor(lx), (int) Math.floor(lz), 42);

            case "flange": {
                // one strip of a flange: only its two ends are there. The four strips of a
                // flange lie in one plane, on top of each other, so they are one flat colour:
                // whichever of them the game draws, the pixel is the same.
                return side && Math.abs(ly) >= WHEEL_RADIUS - 1.0 ? solid(GRIME[3]) : CLEAR;
            }

            case "web0":
            case "web1":
            case "web2":
            case "web3":
                // One strip of the dark web of a wheel, with a slight grit. A flat box has two
                // faces in the same place, and the grit goes by where the pixel is on the
                // strip, so both come out the same.
                if (!side) return CLEAR;
                return grime(5, (int) Math.floor(ly), (int) Math.floor(lz), 60 + (material.charAt(3) - '0'));

            case "wheel": {
                if (side) {
                    // the flat faces of the wheel. the outer one is the rim, all over:
                    // the dark web in the middle of it is a flat octagon of its own (see
                    // WEB_SIZE). the inner one, behind the flange, is dark.
                    return solid(GRIME[Math.abs(x) > 6.5 ? 3 : 4]);
                }
                // the tread that runs on the rail, with a slight grit
                if (end) return solid(GRIME[2]);
                return grime(Math.abs(lz) < 0.5 ? 1 : 2, (int) Math.floor(lx), (int) Math.floor(lz), 64);
            }

            default:
                return solid(0xFF00FF);
        }
    }

    // ------------------------------------------------------------------------------------
    // laying the boxes out on the texture
    // ------------------------------------------------------------------------------------

    static void layOut() {
        // one patch per key. a patch is (2 * (dx + dz)) wide and (dz + dy) tall.
        Map<String, Box> first = new LinkedHashMap<>();
        for (Box b : BOXES) {
            Box seen = first.putIfAbsent(b.uvKey, b);
            if (seen != null && (seen.dx != b.dx || seen.dy != b.dy || seen.dz != b.dz)) {
                throw new IllegalStateException("boxes sharing '" + b.uvKey + "' must be the same size");
            }
        }

        List<Box> order = new ArrayList<>(first.values());
        order.sort((a, b) -> Integer.compare(b.dz + b.dy, a.dz + a.dy));

        // tallest first, in rows
        int u = 0, v = 0, rowHeight = 0;
        for (Box b : order) {
            int w = 2 * (b.dx + b.dz);
            int h = b.dz + b.dy;
            if (u + w > TEX_W) {
                u = 0;
                v += rowHeight + 1;
                rowHeight = 0;
            }
            if (v + h > TEX_H) throw new IllegalStateException("the texture is too small for all the boxes");
            b.u = u;
            b.v = v;
            u += w + 1;
            rowHeight = Math.max(rowHeight, h);
        }

        for (Box b : BOXES) {
            Box owner = first.get(b.uvKey);
            b.u = owner.u;
            b.v = owner.v;
        }
    }

    // where each face of a box sits inside its patch: {u, v, width, height}
    static int[] faceRect(Box b, Face face) {
        switch (face) {
            case WEST: return new int[]{b.u, b.v + b.dz, b.dz, b.dy};
            case NORTH: return new int[]{b.u + b.dz, b.v + b.dz, b.dx, b.dy};
            case EAST: return new int[]{b.u + b.dz + b.dx, b.v + b.dz, b.dz, b.dy};
            case SOUTH: return new int[]{b.u + b.dz + b.dx + b.dz, b.v + b.dz, b.dx, b.dy};
            case DOWN: return new int[]{b.u + b.dz, b.v, b.dx, b.dz};
            default: return new int[]{b.u + b.dz + b.dx, b.v, b.dx, b.dz};   // UP
        }
    }

    // The spot on the box that a place on one of its faces shows. s runs across the face's
    // patch (0 to 1, left to right) and t down it. This is the game's own box layout.
    static double[] facePoint(Box b, Face face, double s, double t) {
        double x1 = b.x0 + b.dx, y1 = b.y0 + b.dy, z1 = b.z0 + b.dz;
        switch (face) {
            case WEST: return new double[]{b.x0, b.y0 + t * b.dy, z1 - s * b.dz};
            case EAST: return new double[]{x1, b.y0 + t * b.dy, b.z0 + s * b.dz};
            case NORTH: return new double[]{b.x0 + s * b.dx, b.y0 + t * b.dy, b.z0};
            case SOUTH: return new double[]{x1 - s * b.dx, b.y0 + t * b.dy, z1};
            case DOWN: return new double[]{b.x0 + s * b.dx, b.y0, z1 - t * b.dz};
            default: return new double[]{b.x0 + s * b.dx, y1, z1 - t * b.dz};   // UP
        }
    }

    static BufferedImage paintTexture() {
        BufferedImage image = new BufferedImage(TEX_W, TEX_H, BufferedImage.TYPE_INT_ARGB);
        Map<String, Boolean> done = new LinkedHashMap<>();

        for (Box b : BOXES) {
            if (done.put(b.uvKey, true) != null) continue;

            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);
                for (int j = 0; j < rect[3]; j++) {
                    for (int i = 0; i < rect[2]; i++) {
                        double[] p = facePoint(b, face, (i + 0.5) / rect[2], (j + 0.5) / rect[3]);

                        // nudge the spot just inside the box, so a pixel on the very edge of a
                        // face still counts as belonging to the row or column it is drawn in
                        double cx = b.x0 + b.dx / 2.0, cy = b.y0 + b.dy / 2.0, cz = b.z0 + b.dz / 2.0;
                        double x = p[0] + Math.signum(cx - p[0]) * 1.0e-4;
                        double y = p[1] + Math.signum(cy - p[1]) * 1.0e-4;
                        double z = p[2] + Math.signum(cz - p[2]) * 1.0e-4;

                        int colour = paint(b.material, face, x, 24.0 - y, z,
                                x - b.part.pivotX, y - b.part.pivotY, z - b.part.pivotZ);
                        image.setRGB(rect[0] + i, rect[1] + j, colour);
                    }
                }
            }
        }
        return image;
    }

    // ------------------------------------------------------------------------------------
    // the Java file the game loads
    // ------------------------------------------------------------------------------------

    static String num(double value) {
        if (Math.abs(value) < 1.0e-9) value = 0.0;
        String text = String.format(Locale.ROOT, "%.4f", value);
        text = text.replaceAll("0+$", "").replaceAll("\\.$", ".0");
        return text + "F";
    }

    static void writePartJava(StringBuilder out, Part p, String parentVariable) {
        // positions are measured from the parent part
        double px = p.pivotX, py = p.pivotY, pz = p.pivotZ;
        if (p.parent != null) {
            px -= p.parent.pivotX;
            py -= p.parent.pivotY;
            pz -= p.parent.pivotZ;
        }

        StringBuilder cubes = new StringBuilder("CubeListBuilder.create()");
        for (Box b : p.boxes) {
            cubes.append("\n\t\t\t\t.texOffs(").append(b.u).append(", ").append(b.v).append(")")
                    .append(".addBox(")
                    .append(num(b.x0 - p.pivotX)).append(", ").append(num(b.y0 - p.pivotY)).append(", ").append(num(b.z0 - p.pivotZ)).append(", ")
                    .append(num(b.dx)).append(", ").append(num(b.dy)).append(", ").append(num(b.dz))
                    .append(", new CubeDeformation(").append(num(b.inflate)).append("))");
        }

        String pose = p.xRot == 0.0
                ? "PartPose.offset(" + num(px) + ", " + num(py) + ", " + num(pz) + ")"
                : "PartPose.offsetAndRotation(" + num(px) + ", " + num(py) + ", " + num(pz) + ", " + num(p.xRot) + ", 0.0F, 0.0F)";

        out.append("\t\tPartDefinition ").append(p.name).append(" = ").append(parentVariable)
                .append(".addOrReplaceChild(\"").append(p.name).append("\", ").append(cubes).append(",\n\t\t\t\t")
                .append(pose).append(");\n\n");

        for (Part child : p.children) writePartJava(out, child, p.name);
    }

    static String partsJava() {
        StringBuilder out = new StringBuilder();
        out.append("package com.ashenlight.ashenrail;\n\n");
        out.append("import net.minecraft.client.model.geom.PartPose;\n");
        out.append("import net.minecraft.client.model.geom.builders.CubeDeformation;\n");
        out.append("import net.minecraft.client.model.geom.builders.CubeListBuilder;\n");
        out.append("import net.minecraft.client.model.geom.builders.LayerDefinition;\n");
        out.append("import net.minecraft.client.model.geom.builders.MeshDefinition;\n");
        out.append("import net.minecraft.client.model.geom.builders.PartDefinition;\n\n");
        out.append("// The boxes that make up the electric locomotive").append(SINGLE ? " with one cab" : "").append(".\n");
        out.append("//\n");
        out.append("// THIS FILE IS WRITTEN BY model_tools/ElectricLocoBuilder.java - change the shape there and\n");
        out.append("// run it again, because anything edited here is overwritten. How the model moves and\n");
        out.append("// glows is in ElectricLocomotiveModel.java, which the tool never touches.\n");
        out.append("public class ").append(SINGLE ? "SingleCabElectricLocomotiveParts" : "ElectricLocomotiveParts").append(" {\n");
        out.append("\tpublic static final int AXLE_COUNT = ").append(AXLE_COUNT).append(";\n\n");
        out.append("\t// in blocks\n");
        out.append("\tpublic static final double WHEEL_RADIUS = ").append(String.format(Locale.ROOT, "%.4f", WHEEL_RADIUS / 16.0)).append("d;\n\n");
        out.append("\t// how far each bogie's pin is from the middle of the locomotive, in blocks\n");
        out.append("\tpublic static final double BOGIE_OFFSET = ").append(BOGIE_Z / 16.0).append("d;\n\n");
        out.append("\t// where the axles are: this far from the middle of the locomotive toward its nose, in blocks\n");
        out.append("\tpublic static final double[] AXLE_OFFSETS = {")
                .append((BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((BOGIE_Z - AXLE_SPREAD) / 16.0).append("d, ")
                .append((-BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((-BOGIE_Z - AXLE_SPREAD) / 16.0).append("d};\n\n");
        out.append("\t// where the driver of each cab sits: this far from the middle of the locomotive, and this\n");
        out.append("\t// high above the bottom of the track block, in blocks\n");
        out.append("\tpublic static final double SEAT_OFFSET = ").append(SEAT_Z / 16.0).append("d;\n");
        out.append("\tpublic static final double SEAT_HEIGHT = ").append(SEAT_HEIGHT).append("d;\n\n");
        out.append("\tpublic static LayerDefinition createBodyLayer() {\n");
        out.append("\t\tMeshDefinition meshdefinition = new MeshDefinition();\n");
        out.append("\t\tPartDefinition partdefinition = meshdefinition.getRoot();\n\n");
        for (Part root : ROOTS) writePartJava(out, root, "partdefinition");
        out.append("\t\treturn LayerDefinition.create(meshdefinition, ").append(TEX_W).append(", ").append(TEX_H).append(");\n");
        out.append("\t}\n");
        out.append("}\n");
        return out.toString();
    }

    // ------------------------------------------------------------------------------------
    // the preview picture
    // ------------------------------------------------------------------------------------

    // a box corner, moved to where its part (and the parts above it) put it. returns {x, h, z}.
    static double[] place(Part p, double x, double y, double z) {
        while (p != null) {
            double ry = y - p.pivotY, rz = z - p.pivotZ;
            double cos = Math.cos(p.xRot), sin = Math.sin(p.xRot);
            y = p.pivotY + ry * cos - rz * sin;
            z = p.pivotZ + ry * sin + rz * cos;
            p = p.parent;
        }
        return new double[]{x, 24.0 - y, z};
    }

    static final class Canvas {
        final int width, height;
        final int[] colour;
        final double[] depth;

        Canvas(int width, int height, int background) {
            this.width = width;
            this.height = height;
            this.colour = new int[width * height];
            this.depth = new double[width * height];
            Arrays.fill(this.colour, background);
            Arrays.fill(this.depth, Double.NEGATIVE_INFINITY);
        }
    }

    interface View {
        // {screen x, screen y, depth} - bigger depth is nearer the viewer
        double[] project(double x, double h, double z);
    }

    static View angled(double yawDegrees, double pitchDegrees, double scale, double centreX, double centreY) {
        double yaw = Math.toRadians(yawDegrees), pitch = Math.toRadians(pitchDegrees);
        return (x, h, z) -> {
            double rx = x * Math.cos(yaw) - z * Math.sin(yaw);
            double rz = x * Math.sin(yaw) + z * Math.cos(yaw);
            double up = (h - 20.0) * Math.cos(pitch) - rz * Math.sin(pitch);
            double toward = (h - 20.0) * Math.sin(pitch) + rz * Math.cos(pitch);
            return new double[]{centreX + rx * scale, centreY - up * scale, toward};
        };
    }

    // the parts of the outside that a cutaway view leaves out, to show the cabs
    static final List<String> SHELL = List.of("body", "windscreen", "screenpost", "screenside", "cabceiling", "roof", "monitor", "strip", "housing", "bulb", "cablining");

    static void draw(Canvas canvas, BufferedImage texture, View view, boolean shaded) {
        draw(canvas, texture, view, shaded, false);
    }

    static void draw(Canvas canvas, BufferedImage texture, View view, boolean shaded, boolean cutaway) {
        for (Box b : BOXES) {
            if (cutaway && SHELL.contains(b.material)) continue;
            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);

                // the four corners of the face, pushed out by the box's inflate
                double[][] corners = new double[4][];
                double[][] st = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                double cx = b.x0 + b.dx / 2.0, cy = b.y0 + b.dy / 2.0, cz = b.z0 + b.dz / 2.0;
                for (int k = 0; k < 4; k++) {
                    double[] p = facePoint(b, face, st[k][0], st[k][1]);
                    p[0] += Math.signum(p[0] - cx) * b.inflate;
                    p[1] += Math.signum(p[1] - cy) * b.inflate;
                    p[2] += Math.signum(p[2] - cz) * b.inflate;
                    double[] world = place(b.part, p[0], p[1], p[2]);
                    corners[k] = view.project(world[0], world[1], world[2]);
                }

                // which way the face points, for a little shading
                double[] a = place(b.part, cx, cy, cz);
                double[] centre = facePoint(b, face, 0.5, 0.5);
                double[] c = place(b.part, centre[0], centre[1], centre[2]);
                double nx = c[0] - a[0], nh = c[1] - a[1], nz = c[2] - a[2];
                double length = Math.sqrt(nx * nx + nh * nh + nz * nz);
                double light = 1.0;
                if (shaded && length > 0.0) {
                    nx /= length; nh /= length; nz /= length;
                    light = Math.min(1.0, nx * nx * 0.62 + nh * nh * (nh > 0 ? 1.0 : 0.5) + nz * nz * 0.82);
                }

                fill(canvas, texture, rect, corners, st, 0, 1, 2, light);
                fill(canvas, texture, rect, corners, st, 0, 2, 3, light);
            }
        }
    }

    // Every side of every box, for OverlapCheck: its name, its patch of the texture
    // {u, v, width, height}, where its four corners are (x, h, z), in the order the patch's
    // corners go: top left, top right, bottom right, bottom left, and which way it faces. (That
    // cannot be told from the corners: a flat box's two sides have the same ones.)
    static String faces() {
        StringBuilder out = new StringBuilder();
        for (Box b : BOXES) {
            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);
                if (rect[2] == 0 || rect[3] == 0) continue;

                out.append(b.part.name).append('/').append(b.material).append('/').append(face).append(';');
                out.append(rect[0]).append(' ').append(rect[1]).append(' ').append(rect[2]).append(' ').append(rect[3]).append(';');

                double[][] st = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                double cx = b.x0 + b.dx / 2.0, cy = b.y0 + b.dy / 2.0, cz = b.z0 + b.dz / 2.0;
                for (int k = 0; k < 4; k++) {
                    double[] p = facePoint(b, face, st[k][0], st[k][1]);
                    p[0] += Math.signum(p[0] - cx) * b.inflate;
                    p[1] += Math.signum(p[1] - cy) * b.inflate;
                    p[2] += Math.signum(p[2] - cz) * b.inflate;
                    double[] world = place(b.part, p[0], p[1], p[2]);
                    out.append(String.format(Locale.ROOT, "%.5f %.5f %.5f ", world[0], world[1], world[2]));
                }

                // (in the box's own space, where y goes down: DOWN is the side that faces up in game)
                double[] way = switch (face) {
                    case WEST -> new double[]{-1, 0, 0};
                    case EAST -> new double[]{1, 0, 0};
                    case NORTH -> new double[]{0, 0, -1};
                    case SOUTH -> new double[]{0, 0, 1};
                    case DOWN -> new double[]{0, -1, 0};
                    default -> new double[]{0, 1, 0};
                };
                double[] from = place(b.part, cx, cy, cz), to = place(b.part, cx + way[0], cy + way[1], cz + way[2]);
                out.append(String.format(Locale.ROOT, ";%.5f %.5f %.5f", to[0] - from[0], to[1] - from[1], to[2] - from[2]));
                out.append('\n');
            }
        }
        return out.toString();
    }

    static void fill(Canvas canvas, BufferedImage texture, int[] rect, double[][] p, double[][] st, int a, int b, int c, double light) {
        double area = (p[b][0] - p[a][0]) * (p[c][1] - p[a][1]) - (p[c][0] - p[a][0]) * (p[b][1] - p[a][1]);
        if (Math.abs(area) < 1.0e-9) return;

        int minX = (int) Math.max(0, Math.floor(Math.min(p[a][0], Math.min(p[b][0], p[c][0]))));
        int maxX = (int) Math.min(canvas.width - 1, Math.ceil(Math.max(p[a][0], Math.max(p[b][0], p[c][0]))));
        int minY = (int) Math.max(0, Math.floor(Math.min(p[a][1], Math.min(p[b][1], p[c][1]))));
        int maxY = (int) Math.min(canvas.height - 1, Math.ceil(Math.max(p[a][1], Math.max(p[b][1], p[c][1]))));

        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                double px = x + 0.5, py = y + 0.5;
                double wa = ((p[b][0] - px) * (p[c][1] - py) - (p[c][0] - px) * (p[b][1] - py)) / area;
                double wb = ((p[c][0] - px) * (p[a][1] - py) - (p[a][0] - px) * (p[c][1] - py)) / area;
                double wc = 1.0 - wa - wb;
                if (wa < 0.0 || wb < 0.0 || wc < 0.0) continue;

                double depth = wa * p[a][2] + wb * p[b][2] + wc * p[c][2];
                int at = y * canvas.width + x;
                if (depth <= canvas.depth[at]) continue;

                double s = wa * st[a][0] + wb * st[b][0] + wc * st[c][0];
                double t = wa * st[a][1] + wb * st[b][1] + wc * st[c][1];
                int tu = rect[0] + Math.min(rect[2] - 1, (int) (s * rect[2]));
                int tv = rect[1] + Math.min(rect[3] - 1, (int) (t * rect[3]));
                int argb = texture.getRGB(tu, tv);
                if ((argb >>> 24) < 26) continue;   // see-through, like the game's cutout

                int r = (int) (((argb >> 16) & 0xFF) * light);
                int g = (int) (((argb >> 8) & 0xFF) * light);
                int bl = (int) ((argb & 0xFF) * light);
                canvas.colour[at] = 0xFF000000 | (r << 16) | (g << 8) | bl;
                canvas.depth[at] = depth;
            }
        }
    }

    static BufferedImage toImage(Canvas canvas) {
        BufferedImage image = new BufferedImage(canvas.width, canvas.height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, canvas.width, canvas.height, canvas.colour, 0, canvas.width);
        return image;
    }

    static BufferedImage preview(BufferedImage texture) {
        Canvas canvas = new Canvas(1500, 1480, 0xFF8FB4D9);
        draw(canvas, texture, angled(-38.0, 24.0, 9.0, 420.0, 290.0), true);   // front three-quarter
        draw(canvas, texture, angled(142.0, 24.0, 9.0, 1090.0, 290.0), true);  // rear three-quarter
        draw(canvas, texture, angled(-90.0, 0.0, 9.0, 420.0, 760.0), true);    // side
        draw(canvas, texture, angled(0.0, 0.0, 9.0, 960.0, 760.0), true);      // front
        draw(canvas, texture, angled(-90.0, 89.9, 6.0, 1260.0, 760.0), true);  // from above
        // the same without the shell, to see into the cabs
        draw(canvas, texture, angled(-38.0, 30.0, 9.0, 420.0, 1200.0), true, true);
        draw(canvas, texture, angled(142.0, 30.0, 9.0, 1090.0, 1200.0), true, true);
        return toImage(canvas);
    }

    // the item icon: the locomotive seen from the side, one texture pixel per icon pixel
    static BufferedImage icon(BufferedImage texture) {
        Canvas canvas = new Canvas(64, 64, CLEAR);
        draw(canvas, texture, (x, h, z) -> new double[]{32.0 + z, 52.0 - h, -x}, false);
        return toImage(canvas);
    }

    // ------------------------------------------------------------------------------------
    // the Blockbench file
    // ------------------------------------------------------------------------------------

    static String id(String name) {
        return UUID.nameUUIDFromBytes(("ashenrail-electric-" + (SINGLE ? "single-" : "") + name).getBytes(StandardCharsets.UTF_8)).toString();
    }

    static String list(double... values) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) out.append(", ");
            double value = Math.abs(values[i]) < 1.0e-9 ? 0.0 : values[i];
            out.append(value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.4f", value));
        }
        return out.append("]").toString();
    }

    static void writeGroup(StringBuilder out, Part p, String indent) {
        out.append(indent).append("{\"name\": \"").append(p.name).append("\", ")
                // Blockbench looks at the model from the other side: x is flipped and y goes up
                .append("\"origin\": ").append(list(-p.pivotX, 24.0 - p.pivotY, p.pivotZ)).append(", ")
                .append("\"rotation\": ").append(list(-Math.toDegrees(p.xRot), 0, 0)).append(", ")
                .append("\"color\": 0, \"uuid\": \"").append(id("group-" + p.name)).append("\", ")
                .append("\"export\": true, \"mirror_uv\": false, \"isOpen\": false, \"locked\": false, \"visibility\": true, \"autouv\": 0, ")
                .append("\"children\": [");

        boolean firstChild = true;
        for (Box b : p.boxes) {
            out.append(firstChild ? "" : ", ").append("\"").append(id("cube-" + BOXES.indexOf(b))).append("\"");
            firstChild = false;
        }
        for (Part child : p.children) {
            out.append(firstChild ? "\n" : ",\n");
            writeGroup(out, child, indent + "\t");
            firstChild = false;
        }
        out.append("]}");
    }

    static String blockbench(BufferedImage texture) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(texture, "png", png);

        StringBuilder out = new StringBuilder();
        out.append("{\n");
        out.append("\t\"meta\": {\"format_version\": \"4.10\", \"model_format\": \"modded_entity\", \"box_uv\": true},\n");
        out.append("\t\"name\": \"").append(SINGLE ? "SingleCab" : "").append("ElectricLocomotiveModel\",\n");
        out.append("\t\"model_identifier\": \"\",\n");
        out.append("\t\"modded_entity_entity_class\": \"\",\n");
        out.append("\t\"modded_entity_version\": \"1.17\",\n");
        out.append("\t\"modded_entity_flip_y\": true,\n");
        out.append("\t\"visible_box\": [5, 3, 1],\n");
        out.append("\t\"variable_placeholders\": \"\",\n");
        out.append("\t\"variable_placeholder_buttons\": [],\n");
        out.append("\t\"timeline_setups\": [],\n");
        out.append("\t\"unhandled_root_fields\": {},\n");
        out.append("\t\"resolution\": {\"width\": ").append(TEX_W).append(", \"height\": ").append(TEX_H).append("},\n");

        out.append("\t\"elements\": [\n");
        for (int i = 0; i < BOXES.size(); i++) {
            Box b = BOXES.get(i);
            double x1 = b.x0 + b.dx, y1 = b.y0 + b.dy, z1 = b.z0 + b.dz;
            int u = b.u, v = b.v, dx = b.dx, dy = b.dy, dz = b.dz;

            out.append("\t\t{\"name\": \"").append(b.material).append("\", \"box_uv\": true, \"rescale\": false, \"locked\": false, ")
                    .append("\"render_order\": \"default\", \"allow_mirror_modeling\": true, ")
                    .append("\"from\": ").append(list(-x1, 24.0 - y1, b.z0)).append(", ")
                    .append("\"to\": ").append(list(-b.x0, 24.0 - b.y0, z1)).append(", ")
                    .append("\"autouv\": 0, \"color\": ").append(i % 8).append(", ")
                    .append("\"inflate\": ").append(String.format(Locale.ROOT, "%.4f", b.inflate)).append(", ")
                    .append("\"origin\": ").append(list(-b.part.pivotX, 24.0 - b.part.pivotY, b.part.pivotZ)).append(", ")
                    .append("\"uv_offset\": ").append(list(u, v)).append(", ")
                    .append("\"faces\": {")
                    .append("\"north\": {\"uv\": ").append(list(u + dz, v + dz, u + dz + dx, v + dz + dy)).append(", \"texture\": 0}, ")
                    .append("\"east\": {\"uv\": ").append(list(u, v + dz, u + dz, v + dz + dy)).append(", \"texture\": 0}, ")
                    .append("\"south\": {\"uv\": ").append(list(u + dz + dx + dz, v + dz, u + dz + dx + dz + dx, v + dz + dy)).append(", \"texture\": 0}, ")
                    .append("\"west\": {\"uv\": ").append(list(u + dz + dx, v + dz, u + dz + dx + dz, v + dz + dy)).append(", \"texture\": 0}, ")
                    .append("\"up\": {\"uv\": ").append(list(u + dz + dx, v + dz, u + dz, v)).append(", \"texture\": 0}, ")
                    .append("\"down\": {\"uv\": ").append(list(u + dz + dx + dx, v, u + dz + dx, v + dz)).append(", \"texture\": 0}")
                    .append("}, \"type\": \"cube\", \"uuid\": \"").append(id("cube-" + i)).append("\"}")
                    .append(i < BOXES.size() - 1 ? ",\n" : "\n");
        }
        out.append("\t],\n");

        out.append("\t\"outliner\": [\n");
        for (int i = 0; i < ROOTS.size(); i++) {
            writeGroup(out, ROOTS.get(i), "\t\t");
            out.append(i < ROOTS.size() - 1 ? ",\n" : "\n");
        }
        out.append("\t],\n");

        out.append("\t\"textures\": [{\"path\": \"\", \"name\": \"" + name() + "_texture.png\", \"folder\": \"\", \"namespace\": \"\", ")
                .append("\"id\": \"0\", \"width\": ").append(TEX_W).append(", \"height\": ").append(TEX_H)
                .append(", \"uv_width\": ").append(TEX_W).append(", \"uv_height\": ").append(TEX_H)
                .append(", \"particle\": false, \"layers_enabled\": false, \"render_mode\": \"default\", \"render_sides\": \"auto\", ")
                .append("\"frame_time\": 1, \"frame_order_type\": \"loop\", \"frame_order\": \"\", \"frame_interpolate\": false, ")
                .append("\"visible\": true, \"internal\": true, \"saved\": false, \"uuid\": \"").append(id("texture")).append("\", ")
                .append("\"source\": \"data:image/png;base64,").append(Base64.getEncoder().encodeToString(png.toByteArray())).append("\"}]\n");
        out.append("}\n");
        return out.toString();
    }

    // ------------------------------------------------------------------------------------

    // ------------------------------------------------------------------------------------
    // the coupler
    //
    // Every car and locomotive has the same knuckle coupler at each end, so that any two of
    // them couple properly. Its shape, its place, its colours and its texture are in
    // model_tools/coupler.txt (see there), which all the model tools read.
    // ------------------------------------------------------------------------------------

    static final List<String[]> COUPLER_NAMES = new ArrayList<>();     // {name, paint}
    static final List<double[]> COUPLER_BOXES = new ArrayList<>();     // {x0, x1, h0, h1, d0, d1}
    static final Map<String, Integer> COUPLER_COLOURS = new LinkedHashMap<>();
    static double COUPLER_REACH, COUPLER_PIN_H;
    // its texture (see coupler.txt): one step of light, the grain {lighter, darker} in pixels
    // of a hundred, the rim {upper row lighter, lower row darker} in steps, and the marks
    // ("x d" of a pixel of the top -> steps)
    static int COUPLER_STEP;
    static final int[] COUPLER_GRAIN = new int[2], COUPLER_RIM = new int[2];
    static final Map<String, Integer> COUPLER_MARKS = new LinkedHashMap<>();

    static void readCoupler(Path home) throws Exception {
        for (String line : Files.readAllLines(home.resolve("model_tools/coupler.txt"))) {
            String[] word = line.trim().split("\\s+");
            if (line.isBlank() || word[0].startsWith("#")) continue;

            switch (word[0]) {
                case "reach":
                    COUPLER_REACH = Double.parseDouble(word[1]);
                    break;
                case "pin_height":
                    COUPLER_PIN_H = Double.parseDouble(word[1]);
                    break;
                case "colour":
                    COUPLER_COLOURS.put(word[1] + "." + word[2], 0xFF000000 | Integer.parseInt(word[3], 16));
                    break;
                case "step":
                    COUPLER_STEP = Integer.parseInt(word[1]);
                    break;
                case "grain":
                    COUPLER_GRAIN[0] = Integer.parseInt(word[1]);
                    COUPLER_GRAIN[1] = Integer.parseInt(word[2]);
                    break;
                case "rim":
                    COUPLER_RIM[0] = Integer.parseInt(word[1]);
                    COUPLER_RIM[1] = Integer.parseInt(word[2]);
                    break;
                case "mark":
                    COUPLER_MARKS.put(Integer.parseInt(word[1]) + " " + Integer.parseInt(word[2]), Integer.parseInt(word[3]));
                    break;
                case "box": {
                    double[] box = new double[6];
                    for (int i = 0; i < 6; i++) box[i] = Double.parseDouble(word[3 + i]);
                    COUPLER_NAMES.add(new String[]{word[1], word[2]});
                    COUPLER_BOXES.add(box);
                    break;
                }
                default:
                    throw new IllegalStateException("coupler.txt: " + line);
            }
        }
        if (COUPLER_BOXES.isEmpty() || COUPLER_REACH <= 0.0) throw new IllegalStateException("coupler.txt has no coupler in it");
        if (COUPLER_STEP <= 0) throw new IllegalStateException("coupler.txt has no texture in it (step, grain, rim)");
    }

    // The colour of one pixel of a coupler: the colour of its side, made lighter or darker by
    // the texture that coupler.txt describes (the grain, the rim of the upright sides, the
    // marks).
    //   side      which way the pixel faces: "top", "under", "side" or "end"
    //   x, h, d   the middle of the pixel, as coupler.txt measures a coupler at the FRONT of
    //             a car: x across, h above the ground, d along from the face. (For the coupler
    //             at the back, the caller turns the place half round first.)
    // It goes by nothing else, so a pixel comes out the same on every vehicle. This function
    // is the same, letter for letter, in all the model tools.
    static int couplerColour(String paint, String side, double x, double h, double d) {
        Integer colour = COUPLER_COLOURS.get(paint + "." + side);
        if (colour == null) throw new IllegalStateException("coupler.txt has no colour for " + paint + " " + side);

        int ix = (int) Math.floor(x), id = (int) Math.floor(d);
        // the upper row of pixels, the lower row, or neither (the shank is one pixel high)
        int row = h > COUPLER_PIN_H + 0.25 ? 1 : (h < COUPLER_PIN_H - 0.25 ? -1 : 0);

        // the grain: a pixel here and there, always the same ones
        int steps = 0;
        int n = ix * 374761393 + id * 668265263 + row * 1274126177 + side.charAt(0) * 40503;
        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;
        int roll = ((n & 0xFFFF) * 100) >> 16;   // 0 to 99
        if (roll < COUPLER_GRAIN[0]) steps++;
        else if (roll >= 100 - COUPLER_GRAIN[1]) steps--;

        // the rim of the upright sides, and the marks on the top
        if (side.equals("side") || side.equals("end")) steps += row > 0 ? COUPLER_RIM[0] : (row < 0 ? -COUPLER_RIM[1] : 0);
        if (side.equals("top")) steps += COUPLER_MARKS.getOrDefault(ix + " " + id, 0);

        int change = steps * COUPLER_STEP;
        int r = Math.max(0, Math.min(255, ((colour >> 16) & 0xFF) + change));
        int g = Math.max(0, Math.min(255, ((colour >> 8) & 0xFF) + change));
        int b = Math.max(0, Math.min(255, (colour & 0xFF) + change));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // Puts the coupler on one end of a locomotive whose body ends `halfLength` pixels from its
    // middle (half of getCarLength in its class). It is a part of its own, with its pivot at
    // its pin, so that the game can turn it toward the car it holds, and it does not lean
    // with the body. The two couplers do not share their patches of the texture: the rear one
    // is the front one turned half round, and a box that is only moved would show the same
    // picture the wrong way round.
    static void addCoupler(int end, double halfLength) {
        Part coupler = part(end > 0 ? "couplerfront" : "couplerback", null, 0.0, COUPLER_PIN_H, end * halfLength);
        double face = halfLength + COUPLER_REACH;
        for (int i = 0; i < COUPLER_BOXES.size(); i++) {
            String[] named = COUPLER_NAMES.get(i);
            double[] c = COUPLER_BOXES.get(i);
            double xa = end * c[0], xb = end * c[1], za = end * (face + c[4]), zb = end * (face + c[5]);
            box(coupler, named[1], (end > 0 ? "coupler_" : "couplerback_") + named[0],
                    Math.min(xa, xb), c[2], Math.min(za, zb), Math.max(xa, xb), c[3], Math.max(za, zb));
        }
    }

    public static void main(String[] args) throws Exception {
        Path home = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        readCoupler(home);
        Path mod = home.resolve(MOD);
        if (!Files.isDirectory(mod)) {
            throw new IllegalStateException("run this from the AshenRail folder (could not find " + mod + ")");
        }

        for (boolean single : new boolean[]{false, true}) {
            SINGLE = single;
            write(home, mod);
        }
    }

    // makes one of the two, with everything that is written of it
    static void write(Path home, Path mod) throws Exception {
        ROOTS.clear();
        PARTS.clear();
        BOXES.clear();
        build();
        layOut();
        BufferedImage texture = paintTexture();

        Path java = mod.resolve("src/main/java/com/ashenlight/ashenrail/" + (SINGLE ? "SingleCab" : "") + "ElectricLocomotiveParts.java");
        Path entityTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/entity/" + name() + "_texture.png");
        Path itemTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/item/" + name() + ".png");
        Path out = home.resolve("model_tools/out");

        Files.createDirectories(itemTexture.getParent());
        Files.createDirectories(out);

        Files.writeString(java, partsJava());
        ImageIO.write(texture, "png", entityTexture.toFile());
        ImageIO.write(icon(texture), "png", itemTexture.toFile());
        ImageIO.write(preview(texture), "png", new File(out.toFile(), name() + "_preview.png"));
        Files.writeString(out.resolve(name() + ".bbmodel"), blockbench(texture));
        Files.writeString(out.resolve(name() + "_faces.txt"), faces());

        // the same locomotive in each of the other colours, and a picture of them all
        BufferedImage sheet = new BufferedImage(4 * 380, 4 * 260, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < COLOURS.length; i++) {
            String name = (String) COLOURS[i][0];
            BufferedImage painted = texture;
            if (!name.equals(PLAIN_COLOUR)) {
                PAINT = paintShades((Integer) COLOURS[i][1]);
                painted = paintTexture();
                ImageIO.write(painted, "png", entityTexture.resolveSibling(name + "_" + name() + "_texture.png").toFile());
            }
            // (the front three-quarter view is the top left of the preview)
            sheet.getGraphics().drawImage(preview(painted).getSubimage(40, 30, 760, 520), (i % 4) * 380, (i / 4) * 260, 380, 260, null);
        }
        PAINT = paintShades(0x474F52);
        ImageIO.write(sheet, "png", new File(out.toFile(), name() + "_colours.png"));

        System.out.println(BOXES.size() + " boxes in " + PARTS.size() + " parts");
        System.out.println("wrote " + java);
        System.out.println("wrote " + entityTexture);
        System.out.println("wrote " + itemTexture);
        System.out.println("wrote " + out.resolve(name() + "_preview.png"));
        System.out.println("wrote " + out.resolve(name() + ".bbmodel"));
    }
}
