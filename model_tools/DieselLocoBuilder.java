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

// Builds the diesel locomotive: its box model, its texture, a preview picture, an item icon
// and a Blockbench file. Everything about how the locomotive looks is in this one file.
//
// Run it from the AshenRail folder:
//
//     java model_tools/DieselLocoBuilder.java
//
// It writes:
//     <mod>/src/main/java/com/ashenlight/ashenrail/DieselLocomotiveParts.java   the boxes
//     <mod>/src/main/resources/assets/ashenrail/textures/entity/diesel_locomotive_texture.png
//     ... and <colour>_diesel_locomotive_texture.png for each of the other colours
//     <mod>/src/main/resources/assets/ashenrail/textures/item/diesel_locomotive.png
//     model_tools/out/diesel_locomotive_preview.png     what it looks like
//     model_tools/out/diesel_locomotive.bbmodel         open this in Blockbench
//
// To change the shape, edit build(). To change the colours or the painted details (windows,
// doors, louvres, stripes), edit the palette and paint(). Then run it again.
//
// Measurements are in pixels (16 to a block). x is left/right, z is along the locomotive with
// the front at +z, and h is the height above the bottom of the track block. The top of the
// rails is at h = 3.
//
// The wheels, bogies, buffers, lamps and seat are the electric locomotive's (see
// ElectricLocoBuilder.java): what is new here is the body on top of them.
public class DieselLocoBuilder {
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


    // the middle of a buffer's plate: this far from the middle of the track, and this high
    static final double BUFFER_X = 7.0;
    static final double BUFFER_H = 12.0;

    // The two bogies. Each one turns on a pin under the body, this far from the middle, and
    // carries two axles.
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

    // The body stands on the floor. From the front: a low nose, the cab, and behind the cab the
    // hood over the engine. The hood is as high as the cab but narrower, which leaves a walkway
    // along each side of it.
    static final double FLOOR_H = 14.0;
    static final double BODY_END = 29.0;     // the front of the nose, and the back of the hood
    static final double CAB_FRONT = 24.0;    // the windscreen
    static final double BULKHEAD = 11.0;     // the back wall of the cab
    static final double CAB_X = 11.0;        // half the width of the cab and the nose
    static final double HOOD_X = 8.0;        // half the width of the hood
    static final double NOSE_TOP = 23.0;
    static final double WALL_TOP = 36.0;     // of the cab and of the hood

    // where the driver sits: the middle of the seat, measured from the middle of the locomotive
    static final double SEAT_Z = 15.0;
    // the game puts a sitting player's feet this high (the same as the other locomotives)
    static final double SEAT_HEIGHT = 0.4;

    // the lamp on the ceiling of the cab: its middle. A little ahead of the driver, whose head
    // reaches the ceiling, and behind the windscreen.
    static final double CAB_LAMP_Z = 20.0;
    // the lining of the cab, which is what is seen of it while its light is on, is this far
    // inside its walls (see build)
    static final double LINING = 0.25;
    static final double POST_LINING = 0.12;  // how far the lit copy of the windscreen post stands in from the post

    // the headlights that stand on the walls: how high the two on the nose are, and the two on
    // the rear wall (each is two pixels high)
    static final double NOSE_LAMP_H = 17.0;
    static final double[] REAR_LAMP_H = {26.0, 29.0};

    // on the hood's roof: the middle of each fan, and the middle and the top of the exhaust
    static final double[] FAN_Z = {-21.0, -11.0};
    static final double FAN_H = 38.5;
    static final double STACK_Z = 3.0;
    static final double STACK_TOP = 40.0;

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

        // --- the fuel tank, slung under the floor between the bogies
        Part underframe = part("underframe", null, 0.0, 0.0, 0.0);
        box(underframe, "tank", "tank", -8.0, 5.0, -6.0, 8.0, 11.0, 6.0);

        // --- the body. it leans in curves, about a line just above the bogies.
        Part body = part("wholebody", null, 0.0, 0.0, 0.0);

        // the frame: a hair wider than the cab, so that its edge - the striped sill - stands
        // out under the walls. its top is the floor of the cab and the walkways beside the hood.
        box(body, "chassis", "chassis", -12.0, 11.0, -30.0, 12.0, FLOOR_H, 30.0);

        // the hood over the engine, shut all round. its front wall is the back wall of the cab.
        box(body, "hood", "hood", -HOOD_X, FLOOR_H, -BODY_END, HOOD_X, WALL_TOP, BULKHEAD);
        // the cab: a hollow shell. its front wall is the windscreen, and under the windscreen
        // it is open into the nose, which is where the driver's legs go.
        box(body, "cab", "cab", -CAB_X, FLOOR_H, BULKHEAD, CAB_X, WALL_TOP, CAB_FRONT);
        // the post between the windscreen's two panes: thin, so that the driver, who sits
        // behind it, sees past it
        box(body, "post", "post", -0.5, 25.0, CAB_FRONT - 1.0, 0.5, 35.0, CAB_FRONT);
        // the nose: it stands out in front of the cab, under the windscreen
        box(body, "nose", "nose", -CAB_X, FLOOR_H, CAB_FRONT, CAB_X, NOSE_TOP, BODY_END);

        // the roofs, each in two steps, at one height from end to end. the cab's stands out a
        // little over the windscreen.
        box(body, "hoodroof", "hoodroof", -7.0, WALL_TOP, -28.0, 7.0, 37.0, BULKHEAD);
        box(body, "hoodtop", "hoodtop", -5.0, 37.0, -27.0, 5.0, 38.0, BULKHEAD + 1.0);
        box(body, "cabroof", "cabroof", -10.0, WALL_TOP, BULKHEAD, 10.0, 37.0, CAB_FRONT + 1.0);
        box(body, "cabtop", "cabtop", -8.0, 37.0, BULKHEAD + 1.0, 8.0, 38.0, CAB_FRONT - 2.0);

        // on the hood: the exhaust, and the two fans. A fan is a low ring with the blades
        // inside it. The blades are a part of their own, flat, so that the game can turn them.
        box(body, "stack", "stack", -2.0, 38.0, STACK_Z - 2.0, 2.0, STACK_TOP, STACK_Z + 2.0);
        for (int i = 0; i < FAN_Z.length; i++) {
            double z = FAN_Z[i];
            box(body, "fanring", "fanring", -4.0, 38.0, z - 4.0, 4.0, 39.0, z + 4.0);
            Part fan = part("fan" + (i + 1), body, 0.0, FAN_H, z);
            box(fan, "fan", "fan", -3.0, FAN_H, z - 3.0, 3.0, FAN_H, z + 3.0);
        }

        // What is inside the cab is in three parts of its own, so that the game can draw it lit
        // while the cab's light is on: what stands in it, its lining, and its lamp.

        // inside the cab: a control desk under the windscreen with the gauges standing on it, the
        // throttle on the driver's right and the brake on the left, and a stool to sit on
        Part inside = part("inside", body, 0.0, 0.0, 0.0);
        box(inside, "desk", "desk", -9.0, 20.0, 20.0, 9.0, NOSE_TOP, CAB_FRONT).inflate = -0.02;
        box(inside, "binnacle", "binnacle", -4.0, 23.0, 22.0, 4.0, 25.0, 23.0).inflate = -0.02;
        box(inside, "throttle", "throttle", 5.0, 23.0, 21.0, 6.0, 25.0, 22.0).inflate = -0.02;
        box(inside, "brake", "brake", -6.0, 23.0, 21.0, -5.0, 25.0, 22.0).inflate = -0.02;
        box(inside, "seatpost", "seatpost", -1.0, FLOOR_H, SEAT_Z - 1.0, 1.0, 16.0, SEAT_Z + 1.0);
        box(inside, "seat", "seat", -3.0, 16.0, SEAT_Z - 3.0, 3.0, 18.0, SEAT_Z + 3.0);

        // The lining: what the inside of the cab looks like while its light is on. It is the
        // cab's walls, floor and ceiling over again, a hair inside them, and the same of the
        // nose, where the driver's legs are. The game draws it lit (see InteriorLights in the
        // mod), and while the light is off does not draw it at all. (The nose's starts a pixel
        // inside the cab, under the desk, and is a hair smaller again: so the two meet with no
        // gap between them, and with none of their sides in one plane.)
        Part glow = part("glow", body, 0.0, 0.0, 0.0);
        box(glow, "cablining", "cablining", -CAB_X, FLOOR_H, BULKHEAD, CAB_X, WALL_TOP, CAB_FRONT).inflate = -LINING;
        box(glow, "noselining", "noselining", -CAB_X, FLOOR_H, CAB_FRONT - 1.0, CAB_X, NOSE_TOP, BODY_END).inflate = -LINING - 0.05;
        // The windscreen post stands a good way into the cab, through the lining, so it has a
        // lining of its own: the post over again, a hair bigger and a hair further in. From
        // inside the cab it covers the real post, and from outside the real post covers it.
        box(glow, "post", "post", -0.5, 25.0, CAB_FRONT - 1.0 - POST_LINING, 0.5, 35.0, CAB_FRONT - POST_LINING).inflate = 0.03;

        // the lamp: a flat fitting on the ceiling, a little ahead of the driver and above the
        // top of the windscreen, where it is out of the view ahead
        Part lamps = part("lights_inside", body, 0.0, 0.0, 0.0);
        box(lamps, "ceilinglamp", "ceilinglamp", -2.0, WALL_TOP - 1.0, CAB_LAMP_Z - 1.0, 2.0, WALL_TOP, CAB_LAMP_Z + 1.0).inflate = -0.02;

        for (int end = -1; end <= 1; end += 2) {
            // the beam across each end, with the striped "V" on it, two buffers and a coupler.
            // the buffers and the coupler are the other locomotives'.
            box(body, "beam", "beam", -12.0, 9.0, end > 0 ? 30.0 : -31.0, 12.0, FLOOR_H, end > 0 ? 31.0 : -30.0);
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
        }

        // --- the lamps: headlights only, and no red ones. Each end's are a part of their own,
        // so that the game can draw them glowing at the end that leads and dark at the other.

        // front: two in a housing that stands in the edge of the cab's roof, over the
        // windscreen, and two low on the nose, one on each side. (The housing's underside is
        // level with the roof's, so that nothing of it hangs into the driver's view.)
        box(body, "housing", "housing", -4.0, WALL_TOP, 23.0, 4.0, 39.0, 26.0);
        Part lightsFront = part("lights_front", body, 0.0, 0.0, 0.0);
        for (int side = -1; side <= 1; side += 2) {
            box(lightsFront, "bulb", "bulb", side > 0 ? 1.0 : -3.0, 36.5, 25.5, side > 0 ? 3.0 : -1.0, 38.5, 26.5);
            box(lightsFront, "lamp", "noselamp",
                    side > 0 ? 6.0 : -8.0, NOSE_LAMP_H, BODY_END,
                    side > 0 ? 8.0 : -6.0, NOSE_LAMP_H + 2.0, BODY_END + 1.0).inflate = -0.02;
        }

        // rear: two on the end wall of the hood, one above the other
        Part lightsRear = part("lights_rear", body, 0.0, 0.0, 0.0);
        for (double h : REAR_LAMP_H) {
            box(lightsRear, "lamp", "rearlamp", -1.0, h, -BODY_END - 1.0, 1.0, h + 2.0, -BODY_END).inflate = -0.02;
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
    static final int[] OAK = {0xC8A265, 0xB8945F, 0xA6844F, 0x8F7040, 0x6E5530};    // piston top
    static final int[] FLOOR = {0x94753F, 0x856838, 0x735A30, 0x5C4726};          // planks in the shade
    static final int[] SEAT_TOP = OAK, SEAT_FRAME = FLOOR;   // the stool: a wooden one
    static final int[] LAMP = {0xFFFBE0, 0xFFE98A, 0xF2C04E, 0xB98A2E};
    static final int[] TAIL = {0xFF4332, 0xE5382A, 0xC42B1F};   // a tail lamp's glass (top, bottom), and its sides
    static final int REDSTONE = 0xB3261A;

    // Part of the body is painted, and there is a locomotive in every dye colour:
    // {the colour's name in the game, its paint}. The paints are the colours of the game's own
    // coloured blocks. Red is the plain one - its texture has no colour in its name.
    static final String PLAIN_COLOUR = "red";
    static final int PLAIN_PAINT = 0xA12722;
    static final Object[][] COLOURS = {
            {"white", 0xE9ECEC}, {"orange", 0xF07613}, {"magenta", 0xBD44B3}, {"light_blue", 0x3AAFD9},
            {"yellow", 0xF8C627}, {"lime", 0x70B919}, {"pink", 0xED8DAC}, {"gray", 0x474F52},
            {"light_gray", 0x8E8E86}, {"cyan", 0x158991}, {"purple", 0x792AAC}, {"blue", 0x35399D},
            {"brown", 0x724728}, {"green", 0x546D1B}, {"red", 0xA12722}, {"black", 0x1D1D21},
    };

    // the shades of the paint in use, lightest first like the palettes above
    static int[] PAINT = paintShades(PLAIN_PAINT);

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
    // the black and yellow of the warning stripes
    static final int[] HAZARD = {0xFFD83D, 0xF5C41F, 0xD9A514};
    static final int SOOT = 0x101113;

    // one pixel of a warning stripe
    static int hazard(boolean yellow, int a, int b, int seed) {
        double roll = noise(a, b, seed);
        if (!yellow) return solid(GRIME[roll < 0.20 ? 4 : 5]);
        return solid(HAZARD[roll < 0.15 ? 2 : (roll > 0.85 ? 0 : 1)]);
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

    // one pixel of the top of the nose. It is brightest along its front edge, where it bends down.
    static int noseTop(int ix, int iz) {
        if (iz == (int) CAB_FRONT) return gloss(PAINT_LIGHT[0], 0.0);  // in the shadow of the windscreen
        boolean edge = iz == (int) BODY_END - 1;
        return gloss(edge ? 1.05 : 0.92, (edge ? 0.14 : 0.0) + sheen(ix, iz));
    }

    // How high the paint reaches on the side of the hood: it is a band along its foot, and it
    // sweeps up to the roof at the rear end. (The cab and the nose are painted as high as the
    // nose is.)
    static int paintTop(int iz) {
        if (iz >= -17) return 21;
        return Math.min((int) WALL_TOP, 21 + (int) Math.floor((-17 - iz) * 1.4));
    }

    // one pixel of the side of the hood
    static int hoodSide(int iz, int ih, double z, double h) {
        int top = paintTop(iz);
        if (ih < top) return painted(iz, ih);
        if (ih == 35) return calm(IRON, 0, iz, ih, 8);                               // bright lip under the roof
        if (ih == top) return calm(IRON, 0, iz, ih, 71);                             // a bright line along the paint's edge

        // two doors into the engine room, with louvres in their upper halves
        for (int door = -16; door <= -9; door += 7) {
            if (!between(z, door, door + 6.0) || !between(h, 22.0, 34.0)) continue;
            if (iz == door || iz == door + 5 || ih == 33) return solid(IRON[4]);     // the door's edges
            if (between(h, 27.0, 33.0)) return solid(ih % 2 == 0 ? DARK[3] : IRON[3]);
            if (iz == door + 4 && ih == 24) return solid(IRON[0]);                   // handle
            return calm(IRON, 2, iz, ih, 72);
        }

        // louvres in the wall over the engine, in two panels
        if (between(z, -1.0, 9.0) && between(h, 27.0, 33.0)) {
            if (iz == 3 || iz == 4) return calm(IRON, 3, iz, ih, 7);
            return solid(ih % 2 == 0 ? DARK[3] : IRON[3]);
        }
        if (between(z, -2.0, 10.0) && between(h, 26.0, 34.0)) return calm(IRON, 3, iz, ih, 7);

        if (iz == -18 || iz == -3) return solid(IRON[4]);                            // seams between the panels
        return calm(IRON, 1, iz, ih, 10);
    }

    // one pixel of the floor of the cab: dark mats, with a joint between them
    static int cabMats(int ix, int iz) {
        if (ix == 0 || ix == -1 || Math.floorMod(iz, 6) == 1) return solid(STONE[4]);
        return shade(DARK, 1, ix, iz, 14);
    }

    // one pixel of the side of the cab: paint as high as the nose, and a window above it
    static int cabSide(int iz, int ih, double z, double h) {
        if (ih < 23) return painted(iz, ih);
        if (ih == 23) return calm(IRON, 0, iz, ih, 71);                              // a bright line along the paint's edge
        if (ih == 35) return calm(IRON, 0, iz, ih, 8);                               // bright lip under the roof
        if (between(z, 14.0, 21.0) && between(h, 26.0, 34.0)) return CLEAR;
        if (between(z, 13.0, 22.0) && between(h, 25.0, 35.0)) return shade(DARK, 2, iz, ih, 6);
        return calm(IRON, 1, iz, ih, 10);
    }

    // one pixel of the front of the cab: the windscreen, flat. (The post between its two panes
    // is a box of its own.) Below it the wall is left out: the nose stands in front of it there,
    // and the driver's legs go into it.
    static int cabFront(int ix, int ih, double x, double h) {
        if (h < NOSE_TOP) return CLEAR;
        if (ih == 23) return calm(IRON, 0, ix, ih, 71);                              // the sill, level with the bright line
        if (Math.abs(x) < 10.0 && between(h, 25.0, 35.0)) return CLEAR;
        return shade(DARK, 2, ix, ih, 80);                                           // its frame
    }

    // One pixel of the back of the cab. The hood stands against the middle of it (and the
    // hood's own front wall is what shows inside the cab there). On each side of the hood
    // there is a narrow door onto the walkway, with a slit of a window.
    static int cabBack(int ix, int ih, double x, double h) {
        double away = Math.abs(x);
        int ia = (int) Math.floor(away);
        if (away < HOOD_X) return CLEAR;
        if (ih == 35) return calm(IRON, 0, ix, ih, 8);                               // bright lip under the roof
        if (ih > 32) return calm(IRON, 1, ix, ih, 10);
        if (ih == 32) return solid(IRON[4]);                                         // the top of the door
        if (ia == 9 && between(h, 26.0, 31.0)) return CLEAR;                         // its window
        if (ih >= 25) return shade(DARK, 2, ix, ih, 6);                              // the window's frame
        if (ih == 24) return calm(IRON, 1, ix, ih, 10);
        if (ih == 23) return calm(IRON, 0, ix, ih, 71);                              // the bright line, come round the corner
        if (ia == 10 && ih == 21) return solid(IRON[0]);                             // handle
        if (ia == 8 && ih > 14) return gloss(PAINT_LIGHT[0], 0.0);                   // the edge of the door
        return painted(ix, ih);
    }

    // one pixel of the rear wall of the hood: painted all over, with the dark plate that the
    // two headlights stand on, one above the other, and a vent under it
    static int rearWall(int ix, int ih, double x, double h) {
        if (Math.abs(x) < 2.0 && between(h, 25.0, 32.0)) return shade(DARK, 2, ix, ih, 74);
        if (between(x, -4.0, 4.0) && between(h, 15.0, 24.0)) {
            if (ix == -4 || ix == 3 || ih == 15 || ih == 23) return gloss(PAINT_LIGHT[0], 0.0);
            return solid(ih % 2 == 0 ? DARK[3] : IRON[3]);                           // four slots
        }
        return painted(ix, ih);
    }

    // one pixel of the front of the nose: painted, with a dark plate round each of its two
    // headlights
    static int noseFront(int ix, int ih, double x, double h) {
        if (between(Math.abs(x), 5.0, 9.0) && between(h, NOSE_LAMP_H - 1.0, NOSE_LAMP_H + 3.0)) return shade(DARK, 2, ix, ih, 75);
        return painted(ix, ih);
    }

    // one pixel of the wall between the cab and the engine room, seen from the cab
    static int bulkhead(int ix, int ih, double x, double h) {
        if (ih >= 33) {
            // warning stripes along the top
            if (ih == 35) return solid(DARK[4]);
            return solid(Math.floorMod(ix + ih, 4) < 2 ? HAZARD[1] : DARK[4]);
        }
        if (ih == 14) return shade(DARK, 4, ix, ih, 50);                             // kick plate

        // a door into the engine room, with a porthole
        if (between(x, -3.0, 3.0) && h < 32.0) {
            if (ix == -3 || ix == 2 || ih == 31) return solid(DARK[4]);              // door frame
            if (between(x, -2.0, 2.0) && between(h, 25.0, 29.0)) {
                boolean corner = (ix == -2 || ix == 1) && (ih == 25 || ih == 28);
                if (!corner) return solid(ix == -1 && ih == 27 ? IRON[2] : DARK[4]); // glass, with a glint
            }
            if (ix == 1 && between(h, 21.0, 23.0)) return solid(IRON[0]);            // handle
            if (ih == 19 || ih == 23) return calm(IRON, 4, ix, ih, 51);              // pressed panels
            return calm(IRON, 3, ix, ih, 52);
        }

        // left of the door: the electrical cabinet, with a vent, two lamps and a row of breakers
        if (between(x, -8.0, -4.0) && between(h, 19.0, 31.0)) {
            if (ix == -8 || ix == -5 || ih == 19 || ih == 30) return solid(STONE[4]);
            if (between(h, 25.0, 29.0)) return solid(ih % 2 == 0 ? DARK[3] : STONE[2]);
            if (ih == 23) return solid(ix == -7 ? REDSTONE : LAMP[1]);
            if (ih == 21) return solid(IRON[1]);
            return calm(STONE, 2, ix, ih, 53);
        }

        // right of the door: a fire extinguisher on the wall, and a pipe in the corner
        if (between(x, 4.0, 6.0) && between(h, 19.0, 25.0)) {
            if (ih == 24) return solid(ix == 4 ? DARK[4] : IRON[1]);                 // its valve and hose
            return solid(ix == 4 ? REDSTONE : 0x8E1E14);
        }
        if (ix == 7) return solid(Math.floorMod(ih, 6) == 0 ? IRON[4] : IRON[1]);    // pipe, with joints

        // riveted plate
        if (Math.floorMod(ih, 6) == 2 && Math.floorMod(ix, 3) == 0) return solid(DARK[0]);
        return calm(DARK, 2, ix, ih, 55);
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

        switch (material) {
            case "hood": {
                // Its top lies under its roof and its floor on the frame: both are left
                // see-through there, and the roof and the frame show instead. Only the ledge
                // round the roof is painted.
                if (top) return (Math.abs(x) < 7.0 && z >= -28.0) ? CLEAR : calm(IRON, 3, ix, iz, 1);
                if (face == Face.UP) return CLEAR;
                if (face == Face.SOUTH) return bulkhead(ix, ih, x, h);
                if (face == Face.NORTH) return rearWall(ix, ih, x, h);
                return hoodSide(iz, ih, z, h);
            }

            case "cab": {
                // A hollow shell whose walls are seen from both sides. Its floor is the frame
                // and its ceiling the roof: those are left see-through.
                if (top) return Math.abs(x) >= 10.0 ? calm(IRON, 3, ix, iz, 1) : CLEAR;
                if (face == Face.UP) return CLEAR;
                if (face == Face.SOUTH) return cabFront(ix, ih, x, h);
                if (face == Face.NORTH) return cabBack(ix, ih, x, h);
                return cabSide(iz, ih, z, h);
            }

            case "nose": {
                // Painted all over. Its back is open to the cab, and its floor is the frame.
                if (face == Face.NORTH || face == Face.UP) return CLEAR;
                if (top) {
                    return noseTop(ix, iz);
                }
                return end ? noseFront(ix, ih, x, h) : painted(iz, ih);
            }

            case "cablining": {
                // The inside of the cab over again, for when its light is on: its walls are
                // the cab's, with the engine room's wall where the hood stands against it, its
                // floor is the mats on the frame, and its ceiling the underside of the roof.
                if (top) return shade(DARK, 4, ix, iz, 21);
                if (face == Face.UP) return cabMats(ix, iz);
                if (face == Face.SOUTH) return cabFront(ix, ih, x, h);
                if (face == Face.NORTH) return Math.abs(x) < HOOD_X ? bulkhead(ix, ih, x, h) : cabBack(ix, ih, x, h);
                return cabSide(iz, ih, z, h);
            }

            case "noselining": {
                // ... and the inside of the nose: the nose's own walls, seen from behind, and
                // the frame under it. Its back is open to the cab.
                if (face == Face.NORTH) return CLEAR;
                if (face == Face.UP) return z < CAB_FRONT ? cabMats(ix, iz) : calm(DARK, 1, ix, iz, 15);
                if (top) {
                    return noseTop(ix, iz);
                }
                return end ? noseFront(ix, ih, x, h) : painted(iz, ih);
            }

            case "ceilinglamp": {
                // a flat lamp: a pane of glass, brightest in the middle, in an iron rim. (Its
                // back is on the ceiling.)
                if (top) return CLEAR;
                if (face == Face.UP) return solid(LAMP[Math.abs(x) < 1.0 ? 0 : 1]);
                return solid(IRON[3]);
            }

            // the post between the windscreen's panes
            case "post":
                return shade(DARK, 2, side ? iz : ix, ih, 80);

            case "chassis": {
                if (top) {
                    // the floor of the cab: dark mats, with a joint between them
                    if (Math.abs(x) < CAB_X && between(z, BULKHEAD, CAB_FRONT)) return cabMats(ix, iz);
                    // the walkway along each side of the hood: tread plate
                    if (Math.abs(x) >= HOOD_X && z < BULKHEAD) return calm(DARK, Math.floorMod(ix + iz, 2) == 0 ? 0 : 2, ix, iz, 15);
                    return calm(DARK, 1, ix, iz, 15);
                }
                if (face == Face.UP) return grime(5, ix, iz, 15);
                if (end) return grime(4, ix, ih, 16);                            // behind the beams
                // the sill: warning stripes, leaning the same way on both sides
                return hazard(Math.floorMod(iz + ih, 6) < 3, iz, ih, 17);
            }

            case "beam": {
                if (!end) return grime(4, ix, top ? iz : ih, 33);
                // warning stripes again, meeting in a "V" in the middle
                return hazard(Math.floorMod((int) Math.floor(Math.abs(x)) - ih, 6) < 3, ix, ih, 34);
            }

            // The roofs. The hood's two run up against the back of the cab: that end of them
            // is never seen, and is left out.
            case "hoodroof": {
                if (top) return calm(DARK, Math.abs(x) >= 6.0 || z < -27.0 ? 0 : 1, ix, iz, 18);
                if (face == Face.UP || face == Face.SOUTH) return CLEAR;
                return calm(DARK, 0, side ? iz : ix, ih, 22);
            }

            case "hoodtop": {
                if (top) {
                    // the well under each fan
                    for (double fan : FAN_Z) {
                        if (Math.abs(x) < 4.0 && Math.abs(z - fan) < 4.0) return solid(SOOT);
                    }
                    // a hatch over the engine
                    if (Math.abs(x) < 4.0 && between(z, -5.0, 0.0)) {
                        if (ix == -4 || ix == 3 || iz == -5 || iz == -1) return solid(DARK[4]);
                        if (ix == 2 && iz == -3) return solid(IRON[2]);              // its handle
                        return calm(DARK, 2, ix, iz, 23);
                    }
                    if (Math.abs(x) >= 4.0 || z < -26.0) return calm(DARK, 1, ix, iz, 24);
                    return calm(DARK, 2, ix, iz, 25);
                }
                if (face == Face.UP || face == Face.SOUTH) return CLEAR;
                return calm(DARK, 2, side ? iz : ix, ih, 27);
            }

            case "cabroof": {
                if (top) return calm(DARK, Math.abs(x) >= 9.0 || z < BULKHEAD + 1.0 || z >= CAB_FRONT ? 0 : 1, ix, iz, 18);
                // its underside is the ceiling of the cab (where the headlights' housing stands
                // in it, the housing's own underside shows instead)
                if (face == Face.UP) return Math.abs(x) < 4.0 && z >= 23.0 ? CLEAR : shade(DARK, 4, ix, iz, 21);
                return calm(DARK, 0, side ? iz : ix, ih, 22);
            }

            case "cabtop": {
                if (top) {
                    if (Math.abs(x) >= 7.0 || z < BULKHEAD + 2.0 || z >= CAB_FRONT - 3.0) return calm(DARK, 1, ix, iz, 24);
                    if (Math.floorMod(iz, 4) == 1) return calm(DARK, 3, ix, iz, 19);    // ribs
                    return calm(DARK, 2, ix, iz, 25);
                }
                if (face == Face.UP) return CLEAR;
                return calm(DARK, 2, side ? iz : ix, ih, 27);
            }

            case "stack": {
                if (top) {
                    boolean hole = Math.abs(x) < 1.0 && Math.abs(z - STACK_Z) < 1.0;
                    return hole ? solid(SOOT) : shade(DARK, 0, ix, iz, 92);
                }
                if (face == Face.UP) return CLEAR;
                return shade(DARK, ih == 39 ? 2 : 4, side ? iz : ix, ih, 93);       // sooty
            }

            case "fanring": {
                // The ring round a fan: a low box whose top is left open in the middle, like a
                // wheel's octagon, so that the blades inside it show. Its underside lies on the
                // roof and is left out.
                double fz = z - FAN_Z[0];
                if (top) {
                    boolean open = Math.abs(x) < 3.0 && Math.abs(fz) < 3.0 && !(Math.abs(x) >= 2.0 && Math.abs(fz) >= 2.0);
                    return open ? CLEAR : calm(IRON, 3, ix, iz, 90);
                }
                if (face == Face.UP) return CLEAR;
                return calm(IRON, 4, side ? iz : ix, ih, 91);
            }

            case "fan": {
                // the blades: a hub with four arms, each set to one side of the middle like a
                // pinwheel's, and nothing between them. Only the upper face is painted. A flat
                // box has a lower face in the same place, and the game lights a face that looks
                // down far less than one that looks up: with both painted, the blades flickered
                // between light and dark. (The one face shows from below as well.)
                if (!top) return CLEAR;
                int fx = (int) Math.floor(lx), fz = (int) Math.floor(lz);
                if (Math.abs(lx) < 1.0 && Math.abs(lz) < 1.0) return solid(DARK[0]);
                boolean arm = (fx == 0 && fz < -1) || (fz == 0 && fx > 0) || (fx == -1 && fz > 0) || (fz == -1 && fx < -1);
                return arm ? solid(IRON[1]) : CLEAR;
            }

            case "tank": {
                if (top || face == Face.UP) return grime(5, ix, iz, 30);
                int ia = side ? iz : ix;
                if (ih == 10 || ih == 5) return grime(5, ia, ih, 31);           // it is round: darker along its top and bottom
                if (side && (ia == -4 || ia == 3)) return solid(GRIME[5]);      // the straps it hangs in
                if (side && ia == 0 && ih == 9) return solid(GRIME[0]);         // filler cap
                if (side && ia == -2 && between(h, 6.0, 9.0)) return solid(ih == 6 ? LAMP[2] : GRIME[0]);   // sight glass
                return grime(ih >= 8 ? 2 : 3, ia, ih, 32);
            }

            case "desk": {
                if (top) {
                    // a row of switches and lamps on either side of the gauges
                    if (iz == 22) {
                        if (ix == -8) return solid(IRON[0]);
                        if (ix == 7) return solid(LAMP[1]);
                        if (ix == 8) return solid(REDSTONE);
                    }
                    if (iz == 20) return solid(DARK[3]);                        // the edge of the desk
                    return calm(DARK, 1, ix, iz, 43);
                }
                if (face == Face.UP) return shade(DARK, 4, ix, iz, 44);
                return shade(DARK, ih == 22 ? 1 : 3, side ? iz : ix, ih, 45);
            }

            case "binnacle": {
                // the gauges, standing on the desk and facing the driver: two dials with red
                // needles, and two warning lamps
                if (face == Face.NORTH) {
                    if (ix == -3 || ix == -2 || ix == 0 || ix == 1) {
                        return solid(ih == 23 && (ix == -2 || ix == 1) ? REDSTONE : IRON[0]);
                    }
                    if (ix == 3) return solid(ih == 24 ? LAMP[1] : REDSTONE);
                    return solid(DARK[4]);
                }
                return shade(DARK, top ? 1 : 3, side ? iz : ix, top ? iz : ih, 82);
            }

            // the two handles on the desk: a bright knob for the throttle, a red one for the brake
            case "throttle":
                return solid(top || ih == 24 ? IRON[0] : DARK[2]);

            case "brake":
                return solid(top || ih == 24 ? REDSTONE : DARK[2]);

            case "housing": {
                // the headlights' housing: a dark box with a reflector behind each bulb. its
                // underside is a piece of the cab's ceiling.
                if (face == Face.UP) return shade(DARK, 4, ix, iz, 21);
                if (face == Face.SOUTH) {
                    boolean reflector = between(Math.abs(x), 1.0, 3.0);
                    return reflector ? solid(LAMP[3]) : shade(DARK, 1, ix, ih, 40);
                }
                return shade(DARK, top ? 1 : 2, side ? iz : ix, top ? iz : ih, 41);
            }

            // the headlights that stand on a wall, the nose's and the rear's: each brighter in
            // its upper half
            case "lamp":
                if (!end) return solid(LAMP[2]);
                return solid(LAMP[Math.floorMod(ih - (int) NOSE_LAMP_H, 3) == 1 ? 0 : 1]);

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
        out.append("// The boxes that make up the diesel locomotive.\n");
        out.append("//\n");
        out.append("// THIS FILE IS WRITTEN BY model_tools/DieselLocoBuilder.java - change the shape there and\n");
        out.append("// run it again, because anything edited here is overwritten. How the model moves and\n");
        out.append("// glows is in DieselLocomotiveModel.java, which the tool never touches.\n");
        out.append("public class DieselLocomotiveParts {\n");
        out.append("\tpublic static final int AXLE_COUNT = ").append(AXLE_COUNT).append(";\n");
        out.append("\tpublic static final int FAN_COUNT = ").append(FAN_Z.length).append(";\n\n");
        out.append("\t// in blocks\n");
        out.append("\tpublic static final double WHEEL_RADIUS = ").append(String.format(Locale.ROOT, "%.4f", WHEEL_RADIUS / 16.0)).append("d;\n\n");
        out.append("\t// how far each bogie's pin is from the middle of the locomotive, in blocks\n");
        out.append("\tpublic static final double BOGIE_OFFSET = ").append(BOGIE_Z / 16.0).append("d;\n\n");
        out.append("\t// where the axles are: this far from the middle of the locomotive toward its nose, in blocks\n");
        out.append("\tpublic static final double[] AXLE_OFFSETS = {")
                .append((BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((BOGIE_Z - AXLE_SPREAD) / 16.0).append("d, ")
                .append((-BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((-BOGIE_Z - AXLE_SPREAD) / 16.0).append("d};\n\n");
        out.append("\t// where the driver sits: this far ahead of the middle of the locomotive, and this high\n");
        out.append("\t// above the bottom of the track block, in blocks\n");
        out.append("\tpublic static final double SEAT_OFFSET = ").append(SEAT_Z / 16.0).append("d;\n");
        out.append("\tpublic static final double SEAT_HEIGHT = ").append(SEAT_HEIGHT).append("d;\n\n");
        out.append("\t// where the top of the exhaust is, measured the same way\n");
        out.append("\tpublic static final double EXHAUST_OFFSET = ").append(STACK_Z / 16.0).append("d;\n");
        out.append("\tpublic static final double EXHAUST_HEIGHT = ").append(STACK_TOP / 16.0).append("d;\n\n");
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

    // the parts of the outside that a cutaway view leaves out, to show the cab
    static final List<String> SHELL = List.of("cab", "post", "cabroof", "cabtop", "housing", "bulb", "cablining", "noselining");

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
        draw(canvas, texture, angled(0.0, 0.0, 7.0, 890.0, 760.0), true);      // front
        draw(canvas, texture, angled(180.0, 0.0, 7.0, 1090.0, 760.0), true);   // rear
        draw(canvas, texture, angled(-90.0, 89.9, 5.0, 1330.0, 760.0), true);  // from above
        // the same without the cab's shell and the roof, to see into the cab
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
        return UUID.nameUUIDFromBytes(("ashenrail-diesel-" + name).getBytes(StandardCharsets.UTF_8)).toString();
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
        out.append("\t\"name\": \"DieselLocomotiveModel\",\n");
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

        out.append("\t\"textures\": [{\"path\": \"\", \"name\": \"diesel_locomotive_texture.png\", \"folder\": \"\", \"namespace\": \"\", ")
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

        build();
        layOut();
        BufferedImage texture = paintTexture();

        Path java = mod.resolve("src/main/java/com/ashenlight/ashenrail/DieselLocomotiveParts.java");
        Path entityTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/entity/diesel_locomotive_texture.png");
        Path itemTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/item/diesel_locomotive.png");
        Path out = home.resolve("model_tools/out");

        Files.createDirectories(itemTexture.getParent());
        Files.createDirectories(out);

        Files.writeString(java, partsJava());
        ImageIO.write(texture, "png", entityTexture.toFile());
        ImageIO.write(icon(texture), "png", itemTexture.toFile());
        ImageIO.write(preview(texture), "png", new File(out.toFile(), "diesel_locomotive_preview.png"));
        Files.writeString(out.resolve("diesel_locomotive.bbmodel"), blockbench(texture));
        Files.writeString(out.resolve("diesel_locomotive_faces.txt"), faces());

        // the same locomotive in each of the other colours, and a picture of them all
        BufferedImage sheet = new BufferedImage(4 * 380, 4 * 260, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < COLOURS.length; i++) {
            String name = (String) COLOURS[i][0];
            BufferedImage painted = texture;
            if (!name.equals(PLAIN_COLOUR)) {
                PAINT = paintShades((Integer) COLOURS[i][1]);
                painted = paintTexture();
                ImageIO.write(painted, "png", entityTexture.resolveSibling(name + "_diesel_locomotive_texture.png").toFile());
            }
            // (the front three-quarter view is the top left of the preview)
            sheet.getGraphics().drawImage(preview(painted).getSubimage(40, 30, 760, 520), (i % 4) * 380, (i / 4) * 260, 380, 260, null);
        }
        PAINT = paintShades(PLAIN_PAINT);
        ImageIO.write(sheet, "png", new File(out.toFile(), "diesel_locomotive_colours.png"));

        System.out.println(BOXES.size() + " boxes in " + PARTS.size() + " parts");
        System.out.println("wrote " + java);
        System.out.println("wrote " + entityTexture);
        System.out.println("wrote " + itemTexture);
        System.out.println("wrote " + out.resolve("diesel_locomotive_preview.png"));
        System.out.println("wrote " + out.resolve("diesel_locomotive.bbmodel"));
    }
}
