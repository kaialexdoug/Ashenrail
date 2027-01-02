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

// Builds the passenger cars, the iron one and the wooden ones: their box models, their textures, and
// for each of the two models a preview picture and a Blockbench file. Everything about how they look is
// in this one file.
//
// Run it from the AshenRail folder:
//
//     java model_tools/PassengerCarBuilder.java
//
// It writes:
//     <mod>/src/main/java/com/ashenlight/ashenrail/IronPassengerCarParts.java   the boxes
//     <mod>/src/main/resources/assets/ashenrail/textures/entity/iron_passenger_car_texture.png
//     ... and <colour>_iron_passenger_car_texture.png for each of the other colours
//     <mod>/src/main/resources/assets/ashenrail/textures/item/iron_passenger_car.png
//     model_tools/out/iron_passenger_car_preview.png     what it looks like
//     model_tools/out/iron_passenger_car.bbmodel         open this in Blockbench
// and for the wooden ones WoodenPassengerCarParts.java, <wood>_passenger_car_texture.png,
// wooden_passenger_car_preview.png and so on, and the picture wooden_passenger_car_woods.png of them all.
//
// To change the shape, edit build(). To change the colours or the painted details (windows,
// doors, grilles), edit the palette and paint(); the designs of the wooden cars are in WOODS. Then run it
// again.
//
// Measurements are in pixels (16 to a block). x is left/right, z is along the car with the
// front at +z, and h is the height above the bottom of the track block. The top of the rails
// is at h = 3.
//
// The wheels, bogies, buffers and coupler are the diesel locomotive's (see
// DieselLocoBuilder.java), and so are the palettes and the way the paint is put on: what is
// new here is the body on top of them.
public class PassengerCarBuilder {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";
    static final int TEX_W = 512;
    // (the wooden cars have more parts, and need a taller one)
    static int TEX_H = 256;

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

    // The body stands on the floor: one long room, with four windows in each side wall and a
    // door in each end wall. Of the iron car's walls the foot is painted, and the rest is bare iron, with
    // one dark band all round for the windows.
    static final double FLOOR_H = 14.0;
    static final double BODY_END = 30.0;     // the end walls
    static final double BODY_X = 11.0;       // half the width of the body
    static final double PAINT_TOP = 22.0;    // how high the paint reaches on the walls
    static final double WALL_TOP = 36.0;     // as high as the locomotives' walls
    static final double BAND_LOW = 24.0, BAND_HIGH = 35.0;

    // The iron car's roof is flush with its walls: a slab as big as the body, a smaller one on it, which
    // rounds its edges off, and two flat boxes for the air conditioning.
    static final double ROOF_TOP = 38.0;
    static final double RAISED_X = 9.0;
    static final double RAISED_END = 29.0;
    static final double RAISED_TOP = 39.0;
    static final double COOLER_X = 5.0, COOLER_FROM = 7.0, COOLER_TO = 19.0, COOLER_TOP = 40.0;

    // the four windows of each side wall: the middle of each, half the width of its glass, and
    // the lower and upper edges of the glass
    static final double[] WINDOW_Z = {-21.0, -7.0, 7.0, 21.0};
    static final double WINDOW_HALF = 5.0;
    static final double WINDOW_LOW = 25.0, WINDOW_HIGH = 34.0;

    // The four seats, one behind the other down the middle of the car, all facing its front:
    // the middle of each, the front one first. They are as far forward as they can be: a
    // sitting passenger's legs reach 11 pixels ahead, and stop just short of the front wall and
    // of the back of the seat ahead. That puts each passenger a little behind the middle of a
    // window.
    static final double[] SEAT_Z = {18.0, 4.0, -10.0, -24.0};
    // the game puts a sitting player's feet this high (the same as the locomotives)
    static final double SEAT_HEIGHT = 0.4;

    // The lamps on the ceiling: the middle of each, the front one first. Each is a little
    // ahead of a seat - over the knees of whoever sits there, and clear of their head, which
    // reaches the ceiling. (These are the wooden cars'. The iron car has two long strips of light, one on
    // each side of the heads.)
    static final double[] LAMP_Z = {25.0, 11.0, -3.0, -17.0};
    static final double STRIP_X = 5.0, STRIP_WIDE = 2.0, STRIP_END = 26.0;

    // The lining: the inside of the car as it is seen, lit or not. It is the
    // walls, the floor and the ceiling over again, this far inside them, and the game draws it
    // lit (see InteriorLights in the mod). While the lights are off it is drawn in the light
    // around the car, so that the room stays the same size when they are switched.
    static final double LINING = 0.25;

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
        box(underframe, "underbox", "underbox", -8.0, 5.0, -6.0, 8.0, 11.0, 6.0);

        // --- the body. it leans in curves, about a line just above the bogies.
        Part body = part("wholebody", null, 0.0, 0.0, 0.0);

        // the frame: a hair wider than the walls, so that its edge - the sill - stands out
        // under them. its top is the floor.
        box(body, "chassis", "chassis", -12.0, 11.0, -30.0, 12.0, FLOOR_H, 30.0);

        // the walls: one hollow shell, with the windows left out of it
        box(body, "shell", "shell", -BODY_X, FLOOR_H, -BODY_END, BODY_X, WALL_TOP, BODY_END);

        if (WOOD == null) ironRoof(body);
        else woodenRoof(body);

        // What is inside the car is in three parts of its own, so that the game can draw it lit
        // while the car's lights are on: what stands in it, its lining, and its lamps.

        // inside: the seats. each is the locomotives' stool with a back to lean on, and its
        // cushions are the colour of the car.
        Part inside = part("inside", body, 0.0, 0.0, 0.0);
        for (double seat : SEAT_Z) {
            box(inside, "seatpost", "seatpost", -1.0, FLOOR_H, seat - 1.0, 1.0, 16.0, seat + 1.0);
            box(inside, "seat", "seat", -3.0, 16.0, seat - 3.0, 3.0, 18.0, seat + 3.0);
            box(inside, "seatback", "seatback", -3.0, 18.0, seat - 3.0, 3.0, 28.0, seat - 2.0);
        }

        // the lining (see LINING)
        Part glow = part("glow", body, 0.0, 0.0, 0.0);
        box(glow, "lining", "lining", -BODY_X, FLOOR_H, -BODY_END, BODY_X, WALL_TOP, BODY_END).inflate = -LINING;
        // Its floor is a sheet of its own, whose upper side is painted. (The game shades a side by the way it
        // faces: the lining's own floor is the underside of a box, and would be nearly black.)
        box(glow, "floorsheet", "floorsheet", -BODY_X, FLOOR_H + LINING, -BODY_END, BODY_X, FLOOR_H + LINING, BODY_END);

        // the lamps: a flat fitting on the ceiling over each seat, or the two strips
        Part lamps = part("lights_inside", body, 0.0, 0.0, 0.0);
        if (WOOD == null) {
            for (int side = -1; side <= 1; side += 2) {
                sideBox(lamps, "lightstrip", side, STRIP_X, WALL_TOP - 1.0, -STRIP_END, STRIP_X + STRIP_WIDE, WALL_TOP, STRIP_END).inflate = -0.02;
                // (the light itself is the upper side of a sheet, for the same reason as the floor. It closes the
                // fitting below: any higher, the edge of the fitting would hide it from across the car.)
                sideBox(lamps, "tube", side, STRIP_X, WALL_TOP - 0.95, -STRIP_END, STRIP_X + STRIP_WIDE, WALL_TOP - 0.95, STRIP_END);
            }
        } else {
            for (double lamp : LAMP_Z) {
                box(lamps, "ceilinglamp", "ceilinglamp", -2.0, WALL_TOP - 1.0, lamp - 1.0, 2.0, WALL_TOP, lamp + 1.0).inflate = -0.02;
            }
            // and the carriage lamps at its corners, which shine when the others do
            // (a hair away from the wall, or their backs and the wall would flicker)
            for (int corner = 0; corner < 4; corner++) {
                boolean right = (corner & 1) == 0, rear = corner > 1;
                box(lamps, "lantern", "lantern", right ? 10.0 : -12.0, 27.0, rear ? 30.05 : -31.05, right ? 12.0 : -10.0, 30.0, rear ? 31.05 : -30.05);
            }
        }

        for (int end = -1; end <= 1; end += 2) {
            // the beam across each end, with two buffers and a coupler. the buffers and the
            // coupler are the locomotives'.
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
            // stays level while the body leans. The car is 4 blocks long: its body ends 32
            // pixels from its middle. (The pocket is a hair smaller than its box, so that its
            // sides do not lie in the sides of the beam and of the coupler.)
            box(underframe, "pocket", "pocket", -3.0, 7.0, end > 0 ? 30.0 : -32.0, 3.0, 10.0, end > 0 ? 32.0 : -30.0).inflate = -0.02;
            addCoupler(end, 32.0);
        }
    }

    static void ironRoof(Part body) {
        box(body, "roof", "roof", -BODY_X, WALL_TOP, -BODY_END, BODY_X, ROOF_TOP, BODY_END);
        box(body, "raised", "raised", -RAISED_X, ROOF_TOP, -RAISED_END, RAISED_X, RAISED_TOP, RAISED_END);
        for (int end = -1; end <= 1; end += 2) {
            box(body, "cooler", "cooler", -COOLER_X, RAISED_TOP, end > 0 ? COOLER_FROM : -COOLER_TO, COOLER_X, COOLER_TOP, end > 0 ? COOLER_TO : -COOLER_FROM);
        }
    }

    // The wooden cars' roof stands out past the walls all round, and is arched, in three steps. On it is a
    // raised strip with little panes, or an ornament along the ridge, and an ornamental board hangs
    // from its edge. Not every wood has all of these (see WOODS).
    static void woodenRoof(Part body) {
        box(body, "eaves", "eaves", -13.0, WALL_TOP, -32.0, 13.0, 37.0, 32.0);
        box(body, "arch1", "arch1", -11.0, 37.0, -31.0, 11.0, 38.0, 31.0);
        box(body, "arch2", "arch2", -8.0, 38.0, -30.0, 8.0, 39.0, 30.0);
        box(body, "clere", "clere", -5.0, 39.0, -25.0, 5.0, 41.0, 25.0);
        box(body, "crest", "crest", 0.0, 39.0, -28.0, 0.0, 42.0, 28.0);
        for (int side = -1; side <= 1; side += 2) {
            box(body, "valance", "valance", side * 12.5, 34.0, -31.0, side * 12.5, 36.0, 31.0);
            box(body, "valance_end", "valance_end", -12.0, 34.0, side * 31.5, 12.0, 36.0, side * 31.5);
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
    static final int[] STEEL = {0xDDE1E4, 0xCCD1D5, 0xBCC2C7, 0xA5ABB1, 0x868C93};   // smooth steel sheet
    static final int[] BAND = {0x3B4148, 0x2B3036, 0x22262B, 0x1A1D21};           // dark glass
    static final int FLOOR = 0x8B9095;                                            // smooth flooring
    static final int[] LAMP = {0xFFFBE0, 0xFFE98A, 0xF2C04E, 0xB98A2E};
    static final int[] TAIL = {0xFF4332, 0xE5382A, 0xC42B1F};   // a tail lamp's glass (top, bottom), and its sides
    static final int REDSTONE = 0xB3261A;

    // Part of the body is painted, and there is a car in every dye colour:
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
        if (!yellow) return solid(roll < 0.12 ? DARK[3] : DARK[4]);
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

    // One pixel of the floor. The iron car's is one smooth gray sheet: soft clouds of a slightly lighter and
    // darker gray, a very fine fleck, and a darker edge along the walls.
    static int floor(int ix, int iz) {
        if (WOOD != null) return woodenFloor(ix, iz);
        double cloud = (soft(ix / 5.0, iz / 7.0, 14) - 0.5) * 14.0 + (soft(ix / 2.0, iz / 2.5, 15) - 0.5) * 7.0;
        double fleck = noise(ix, iz, 16) > 0.93 ? 6.0 : (noise(ix, iz, 17) > 0.95 ? -6.0 : 0.0);
        boolean edge = ix < -10 || ix > 9 || iz < -29 || iz > 28;
        return lighter(FLOOR, (int) Math.round(cloud + fleck) - (edge ? 26 : 0));
    }

    // noise without hard edges: the four corners of the square that a spot is in, blended
    static double soft(double a, double b, int seed) {
        int ia = (int) Math.floor(a), ib = (int) Math.floor(b);
        double s = a - ia, t = b - ib;
        s = s * s * (3.0 - 2.0 * s);
        t = t * t * (3.0 - 2.0 * t);
        return (noise(ia, ib, seed) * (1.0 - s) + noise(ia + 1, ib, seed) * s) * (1.0 - t)
                + (noise(ia, ib + 1, seed) * (1.0 - s) + noise(ia + 1, ib + 1, seed) * s) * t;
    }

    // one pixel of the ceiling: pale panels, with a seam over each post between the windows
    static int ceiling(int ix, int iz) {
        if (WOOD != null) return woodenCeiling(ix, iz);
        if (Math.floorMod(iz, 14) == 0 || ix == -1 || ix == 0) return solid(STEEL[3]);
        return sheet(2, ix, iz);
    }

    // smooth steel: one shade, with next to no grain
    static int sheet(int level, int a, int b) {
        return lighter(STEEL[level], (int) Math.round((soft(a / 4.0, b / 4.0, 23) - 0.5) * 8.0 + (noise(a, b, 24) - 0.5) * 6.0));
    }

    // The dark band all round the car that its windows are in: it shines a little along its upper edge, as
    // glass does.
    static int band(int a, int ih) {
        if (ih == (int) BAND_LOW || ih == (int) BAND_HIGH - 1) return solid(BAND[2]);
        return solid(BAND[Math.floorMod(a + ih, 9) < 2 ? 0 : 1]);
    }

    // one pixel of a side wall: paint along its foot, steel above it, and the band with four windows
    static int wallSide(int iz, int ih, double z, double h) {
        if (WOOD != null) return woodenSide(iz, ih, z, h);
        if (h < PAINT_TOP) return painted(iz, ih);
        if (ih == (int) PAINT_TOP) return solid(STEEL[0]);                           // a bright line along the paint's edge
        if (ih == 35) return solid(STEEL[1]);

        if (between(h, BAND_LOW, BAND_HIGH)) {
            for (double window : WINDOW_Z) {
                double away = Math.abs(z - window);
                // (the corners of the glass are rounded off)
                boolean corner = away > WINDOW_HALF - 1.0 && (ih == (int) WINDOW_LOW || ih == (int) WINDOW_HIGH - 1);
                if (away < WINDOW_HALF && between(h, WINDOW_LOW, WINDOW_HIGH) && !corner) return CLEAR;
            }
            if (Math.abs(z) < 28.0) return band(iz, ih);
        }
        return sheet(Math.abs(z) > 29.0 ? 3 : 2, iz, ih);
    }

    // one pixel of an end wall: a door in the middle with a tall window in it, and the band with a window
    // on each side of the door
    static int wallEnd(int ix, int ih, double x, double h) {
        if (WOOD != null) return woodenEnd(ix, ih, x, h);
        double away = Math.abs(x);
        int ia = (int) Math.floor(away);

        if (away < 4.0 && h < 34.0) {
            if (ia == 3 || ih == 33) return solid(STEEL[4]);                         // the door's edges
            boolean corner = ia == 1 && (ih == 21 || ih == 31);
            if (away < 2.0 && between(h, 21.0, 32.0) && !corner) return CLEAR;       // its window
            if (between(h, 20.0, 33.0)) return solid(BAND[2]);                       // the window's rubber seal
            if (ih == 14) return shade(DARK, 3, ix, ih, 50);                         // kick plate
            if (ih == 18 && ia < 2) return solid(STEEL[0]);                          // handle
            return sheet(2, ix, ih);
        }

        if (h < PAINT_TOP) return painted(ix, ih);
        if (ih == (int) PAINT_TOP) return solid(STEEL[0]);                           // the bright line, come round the corner
        if (ih == 35) return solid(STEEL[1]);
        if (between(h, BAND_LOW, BAND_HIGH) && away < 10.0 && away >= 4.0) {
            if (between(away, 5.0, 9.0) && between(h, WINDOW_LOW, WINDOW_HIGH)) return CLEAR;
            return band(ix, ih);
        }
        return sheet(ia == 10 ? 3 : 2, ix, ih);
    }

    // ------------------------------------------------------------------------------------
    // the wooden cars
    //
    // There is one of every wood. They are one model: what is different from wood to wood is how it
    // is painted, and which of its ornaments are there at all - a part that a wood does not have is
    // left see-through. Each is made after the door of its wood in the game: its boards and panels,
    // its windows and its own doors are what that door has.
    // ------------------------------------------------------------------------------------

    enum Boards { PANELS, PLANKS, SMOOTH, ARCHES, SLATS, TALL_PANELS, NESTED, PAINTED, CANES, BROAD, VINES }

    static final class Wood {
        final String name;
        final Boards boards;
        // the wood itself, lightest first (six shades); its trim (three); and its roof (four)
        final int[] shades, trim, roof;
        final int cushion;
        // what is on its roof: a raised strip with little panes, or an ornament along the ridge
        boolean raised = false, thatched = false;
        String[] crest = null;
        // the board that hangs from the edge of the roof: two rows, over and over
        String[] valance;
        // A window, from its top down and ten wide: '.' is open, 'w' the wall, '#' its frame, '+' the
        // light edge of that, 'p' and 'q' a pale pane and its bars, 't' trim.
        String[] window;
        boolean roundTop = false;
        // The door at each end, eight wide and twenty high: '.' is open, 0 to 5 the shades of the
        // wood, t, T and d the trim, i and I iron, k and K brass, p and q as above.
        String[] door;

        Wood(String name, Boards boards, int cushion, int[] shades, int[] trim, int[] roof) {
            this.name = name;
            this.boards = boards;
            this.cushion = cushion;
            this.shades = shades;
            this.trim = trim;
            this.roof = roof;
        }

        Wood raised() { this.raised = true; return this; }
        Wood thatched() { this.thatched = true; return this; }
        Wood crest(String... rows) { this.crest = rows; return this; }
        Wood valance(String... rows) { this.valance = rows; return this; }
        Wood window(boolean roundTop, String... rows) { this.roundTop = roundTop; this.window = rows; return this; }
        Wood door(String... rows) { this.door = rows; return this; }
    }

    static int[] shades(int... rgb) {
        return rgb;
    }

    static final Wood[] WOODS = {
            // small panes and square panels
            new Wood("oak", Boards.PANELS, 0x3F6338, shades(0xC6A164, 0xB8945F, 0xA88652, 0x957443, 0x7B5E35, 0x5F4827),
                    shades(0x8A6A3C, 0x6E522C, 0x543D20), shades(0x6B5F52, 0x5C5146, 0x4D443B, 0x3E3630)).raised()
                    .valance("####", "##..")
                    .window(false, "##########", "#...##...#", "#...##...#", "##########", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "++++++++++")
                    .door("11111112", "14444442", "1..44..2", "1..44..2", "1..44..2", "14444442", "1..44..2", "1..44..2", "12222222", "15545542",
                            "15215212", "14114112", "12222k22", "15545542", "15215212", "14114112", "12222222", "15545542", "14114112", "33333334"),
            // upright planks held together by iron bands
            new Wood("spruce", Boards.PLANKS, 0x7A2A26, shades(0x8D6A3D, 0x80603A, 0x735433, 0x64482A, 0x523A21, 0x3E2B18),
                    shades(0x6B6E73, 0x4A4D52, 0x2F3135), shades(0x564C42, 0x483F37, 0x3B342D, 0x2E2823))
                    .crest("..#...", ".###..", "######").valance("######", "#.##.#")
                    .window(false, "iIiiIiiIii", "4444444444", "4........4", "4........4", "4........4", "4........4", "4........4", "4........4", "4........4", "4........4", "iIiiIiiIii")
                    .door("44444444", "32413243", "iIiIiIiI", "3i4444i3", "3i....i3", "3i....i3", "3i....i3", "3i4444i3", "32413243", "iIiIiIiI",
                            "32413243", "3241II43", "3241II43", "32413243", "32413243", "32413243", "iIiIiIiI", "32413243", "32413243", "55555555"),
            // smooth boards, and a paper screen over each window
            new Wood("birch", Boards.SMOOTH, 0x3F7078, shades(0xE0D39A, 0xD5C688, 0xC8B77A, 0xB5A46C, 0x998858, 0x776A44),
                    shades(0x6A5137, 0x4E3A26, 0x372818), shades(0x8C8474, 0x7D7566, 0x6C6558, 0x5A5449))
                    .valance("########", "#..##..#")
                    .window(false, "##########", "#ppqppqpp#", "#qqqqqqqq#", "#ppqppqpp#", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "##########")
                    .door("11111112", "14444442", "14pqpq42", "14qqqq42", "14....42", "14....42", "14....42", "14....42", "14qqqq42", "14pqpq42",
                            "14444442", "12122212", "122122T2", "12122212", "12212212", "12122112", "12212212", "12122212", "12222212", "33333334"),
            // a fan of bars under a round arch
            new Wood("jungle", Boards.ARCHES, 0x3C6B45, shades(0xC79A74, 0xB88764, 0xA97B57, 0x946845, 0x754F34, 0x553825),
                    shades(0x7D5537, 0x5E3F28, 0x432B1B), shades(0x66704E, 0x566043, 0x475038, 0x38402C))
                    .crest("......", ".#..#.", "######").valance("#######", "##...##")
                    .window(true, "ww######ww", "w#.#..#.#w", "#..#..#..#", "##########", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "++++++++++")
                    .door("11444411", "14.44.41", "4..44..4", "4..44..4", "44444444", "21144112", "214..412", "214..412", "21444412", "32222223",
                            "24111142", "241111I2", "24111142", "24111142", "24222242", "32444423", "21111112", "12111121", "22333322", "44444444"),
            // tall narrow lights, with slats under them
            new Wood("acacia", Boards.SLATS, 0xC58A2C, shades(0xCB7748, 0xBC663A, 0xAC5B33, 0x974F2B, 0x783D21, 0x592C17),
                    shades(0x86431F, 0x693216, 0x4B220E), shades(0x807970, 0x716A62, 0x605A53, 0x4E4944)).raised()
                    .valance("####", ".##.")
                    .window(false, "##########", "#..#..#..#", "#..#..#..#", "#..#..#..#", "#..#..#..#", "#..#..#..#", "#..#..#..#", "#..#..#..#", "#..#..#..#", "#..#..#..#", "++++++++++")
                    .door("11111112", "14444442", "1.4..4.2", "1.4..4.2", "1.4..4.2", "1.4..4.2", "1.4..4.2", "1.4..4.2", "1.4..4.2", "12222222",
                            "12222iI2", "14444442", "15455452", "15455452", "15455452", "15455452", "15455452", "15455452", "12222222", "33333334"),
            // tall panels and brass
            new Wood("dark_oak", Boards.TALL_PANELS, 0x6E1F2A, shades(0x6B4826, 0x573A1E, 0x493118, 0x3C2813, 0x2E1E0E, 0x201409),
                    shades(0xD9B24A, 0xB08A30, 0x7C5F1F), shades(0x47403B, 0x3A3430, 0x2E2926, 0x23201E)).raised()
                    .valance("####", "#..#")
                    .window(false, "##########", "#...##...#", "#...##...#", "#...##...#", "#...##...#", "#...##...#", "#...##...#", "#...##...#", "#...##...#", "#...##...#", "tttttttttt")
                    .door("22222223", "25555553", "2..55..3", "2..55..3", "2..55..3", "2..55..3", "2..55..3", "2..55..3", "2..55..3", "22222223",
                            "22222k23", "25555553", "25425423", "25425423", "25425423", "25425423", "25425423", "25425423", "23333333", "44444444"),
            // one frame inside another, round a diamond
            new Wood("mangrove", Boards.NESTED, 0x2E5148, shades(0x96573F, 0x874836, 0x783A33, 0x672B2A, 0x521D20, 0x3B1216),
                    shades(0xB0703F, 0x8A4E2C, 0x5C2E1C), shades(0x5A4B48, 0x4B3E3C, 0x3D3230, 0x302725)).raised()
                    .valance("######", ".####.")
                    .window(true, "w########w", "###....###", "##......##", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "tttttttttt")
                    .door("22222222", "24444442", "244..442", "24....42", "24....42", "24....42", "24....42", "24....42", "24444442", "22222222",
                            "25555552", "25333352", "253tt352", "25t44t52", "253tt3k2", "25333352", "25555552", "22222222", "23333332", "44444444"),
            // a lattice with flowers cut out of it
            new Wood("cherry", Boards.PAINTED, 0xB4566B, shades(0xF1D9D4, 0xE8C6C0, 0xE2B3AD, 0xD89C97, 0xC47F7B, 0x9E5D5C),
                    shades(0xFBF1EE, 0xECD9D5, 0xC9ACA8), shades(0x94858A, 0x837579, 0x706367, 0x5D5256)).raised()
                    .valance("#####", ".###.")
                    .window(false, "##########", "#.#.##.#.#", "##.#..#.##", "#.#.##.#.#", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "tttttttttt")
                    .door("00000001", "11111112", "1.3..3.1", "13.33.31", "1.3..3.1", "13.33.31", "1.3..3.1", "13.33.31", "11111111", "33333333",
                            "02332320", "023tt320", "023tt320", "02332320", "02323320", "02332320", "02323320", "02332320", "02323320", "44444444"),
            // canes, and a roof of straw
            new Wood("bamboo", Boards.CANES, 0x54803A, shades(0xF0DC84, 0xE0CA68, 0xCFB951, 0xB8A448, 0x94823A, 0x6F602A),
                    shades(0x9C8A3E, 0x7C6C2E, 0x5A4E20), shades(0xC2AC62, 0xAF9953, 0x9A8546, 0x7F6D39)).thatched()
                    .valance("#.##.", "#..#.")
                    .window(false, "##########", "#.#.##.#.#", "##......##", "#........#", "##......##", "#........#", "##......##", "#........#", "##......##", "#........#", "++++++++++")
                    .door("11111112", "13333332", "13333332", "13....32", "1......2", "13....32", "1......2", "13....32", "13333332", "11011101",
                            "22222222", "13000k32", "13000032", "13000032", "13333332", "11111111", "14444442", "10110112", "11011012", "44444444"),
            // broad planks, and pointed windows
            new Wood("crimson", Boards.BROAD, 0x8A2F27, shades(0x93456A, 0x823C5A, 0x6F354F, 0x5B2D41, 0x452332, 0x301823),
                    shades(0x5A2A3C, 0x3E1B29, 0x28101A), shades(0x4E3039, 0x41272F, 0x342026, 0x28181D))
                    .crest(".#....", ".##..#", "######").valance("######", "..##..")
                    .window(true, "wwww##wwww", "www#..#www", "ww#....#ww", "w#......#w", "#........#", "#........#", "#........#", "#........#", "#........#", "#........#", "##########")
                    .door("11111111", "33333333", "10....01", "1......1", "1......1", "1......1", "10....01", "44444444", "11011101", "00100110",
                            "11011011", "44444554", "11101551", "01110111", "11011101", "44444444", "10110110", "01101011", "11011011", "55555555"),
            // round windows, and vines that glow
            new Wood("warped", Boards.VINES, 0x74396A, shades(0x449B98, 0x398382, 0x2F706D, 0x285C55, 0x1E4642, 0x133130),
                    shades(0x2FD0AE, 0x1FA68C, 0x146B60), shades(0x2C4A49, 0x233D3C, 0x1B302F, 0x142423))
                    .crest("..##..", "#...#.", "######").valance("######", "#.#...")
                    .window(true, "www####www", "ww#....#ww", "w#......#w", "#........#", "#........#", "#........#", "#........#", "#........#", "w#......#w", "ww#....#ww", "www####www")
                    .door("t1221t31", "1t22t132", "t24..421", "1t....41", "14....4t", "14....t1", "124..4t1", "12444t21", "1322t231", "132t1231",
                            "13t2123k", "1t22123k", "t322t231", "1t2t1t31", "13t212t1", "1322123t", "132212t1", "1322tt31", "13tt1231", "55555555"),
    };

    // the wood that is being painted, or null for the iron car
    static Wood WOOD = null;
    // what paintWooden paints
    static final List<String> WOODEN = List.of("eaves", "arch1", "arch2", "clere", "crest", "valance", "valance_end", "lantern",
            "seatpost", "seat", "seatback", "ceilinglamp");

    static final int[] BRASS = {0xE8C560, 0xC79C38, 0x8F6C22};
    static final int[] PAPER = {0xF7F1DE, 0xE6DDC4, 0xBFB08C};
    static final int[] GLOW = {0xFFE9A8, 0xF2BE58};

    // one pixel of wood, about this light, with a fine grain that runs along it
    static int grainOf(int level, int along, int across, int seed) {
        int rgb = WOOD.shades[Math.max(0, Math.min(5, level))];
        double streak = noise(Math.floorDiv(along, 3), across, seed) * 0.6 + noise(along, across, seed + 7) * 0.4;
        int by = (int) Math.round((streak - 0.5) * 16.0);
        return lighter(rgb, by);
    }

    static int lighter(int rgb, int by) {
        int colour = 0;
        for (int shift = 16; shift >= 0; shift -= 8) colour = (colour << 8) | Math.max(0, Math.min(255, ((rgb >> shift) & 255) + by));
        return solid(colour);
    }

    static int trim(int level, int a, int b) {
        return lighter(WOOD.trim[Math.max(0, Math.min(2, level))], (int) Math.round((noise(a, b, 91) - 0.5) * 10.0));
    }

    // a letter of a door or a window (see Wood)
    static int letter(char c, int a, int ih) {
        if (c >= '0' && c <= '5') return grainOf(c - '0', ih, a, 80);
        switch (c) {
            case '.': return CLEAR;
            case '#': return grainOf(4, ih + a, a, 81);
            case '+': return grainOf(0, a, ih, 82);
            case 't': return trim(0, a, ih);
            case 'T': return trim(1, a, ih);
            case 'd': return trim(2, a, ih);
            case 'i': return solid(DARK[3]);
            case 'I': return solid(DARK[0]);
            case 'k': return solid(BRASS[0]);
            case 'K': return solid(BRASS[1]);
            case 'p': return solid(PAPER[Math.floorMod(a + ih, 3) == 0 ? 1 : 0]);
            case 'q': return solid(PAPER[2]);
            default: throw new IllegalStateException("no letter " + c);
        }
    }

    static final int BELT = 23;       // the rail under the windows
    static final int WALL_FOOT = 14;

    // The wall under the windows: `a` along it, `ih` its height. Between the board along its foot and
    // the rail under the windows there are eight rows, and the windows are 14 apart.
    static int boards(int a, int ih) {
        int row = ih - WALL_FOOT - 1;            // 0 to 7, from the foot up
        int seven = Math.floorMod(a, 7), fourteen = Math.floorMod(a, 14);
        switch (WOOD.boards) {
            case PANELS: {
                // square panels, sunk into the wall: dark under their upper edge, light on the lower one
                if (seven == 0 || row == 0 || row == 7) return grainOf(1, a, ih, 1);
                if (row == 6 || seven == 1) return grainOf(4, a, ih, 1);
                if (row == 1 || seven == 6) return grainOf(0, a, ih, 1);
                return grainOf(2, ih, a, 1);
            }
            case PLANKS: {
                if (row == 1 || row == 6) return solid(Math.floorMod(a, 4) == 1 ? DARK[0] : (noise(a, ih, 5) < 0.3 ? DARK[2] : DARK[3]));
                int plank = Math.floorDiv(a, 3);
                if (Math.floorMod(a, 3) == 0) return grainOf(5, ih, a, 2);
                return grainOf(1 + (int) (noise(plank, 0, 3) * 2.99), ih, a, 2);
            }
            case SMOOTH: {
                // wide smooth boards with a thin dark line round each
                if (fourteen == 0) return trim(1, a, ih);
                if (fourteen == 1 || fourteen == 13 || row == 0 || row == 7) return grainOf(1, a, ih, 3);
                if (row == 1 || row == 6 || fourteen == 2 || fourteen == 12) return grainOf(3, a, ih, 3);
                return grainOf(noise(a, 0, 33) < 0.3 ? 1 : 0, ih, a, 3);
            }
            case ARCHES: {
                // a row of blind arches
                String[] arch = {"#.....#", "#.....#", "#.....#", "#.....#", "#.....#", "#.....#", ".#...#.", "..###.."};
                boolean line = arch[row].charAt(seven) == '#';
                if (line) return grainOf(4, a, ih, 4);
                boolean inside = row < 7 && seven > 0 && seven < 6 && !(row == 6 && (seven == 1 || seven == 5));
                return grainOf(inside ? 2 : 1, inside ? ih : a, inside ? a : ih, 4);
            }
            case SLATS: {
                if (row == 0 || row == 7) return grainOf(1, a, ih, 5);
                int slat = Math.floorMod(a, 4);
                return grainOf(slat == 0 ? 5 : (slat == 1 ? 3 : (slat == 2 ? 1 : 2)), ih, a, 5);
            }
            case TALL_PANELS: {
                if (row == 0 || row == 7) return grainOf(1, a, ih, 6);
                int[] across = {1, 5, 4, 4, 3, 1, 5};
                return grainOf(across[seven], ih, a, 6);
            }
            case NESTED: {
                // one frame inside another, and a diamond in the middle
                int fromSide = Math.min(fourteen, 14 - fourteen), fromEdge = Math.min(row, 7 - row);
                int ring = Math.min(fromSide, fromEdge);
                double diamond = Math.abs(fourteen - 7.0) * 0.5 + Math.abs(row - 3.5);
                if (fourteen >= 4 && fourteen <= 10 && diamond < 1.6) return trim(diamond < 0.9 ? 2 : 0, a, ih);
                return grainOf(ring == 0 ? 1 : (ring == 1 ? 4 : (ring == 2 ? 2 : 3)), a, ih, 7);
            }
            case PAINTED: {
                // upright boards, and here and there a petal
                if (row == 4) return trim(0, a, ih);
                if (row == 3) return grainOf(4, a, ih, 8);
                int board = Math.floorDiv(a, 2);
                if (row != 0 && row != 7 && noise(a, ih, 88) > 0.965) return solid(0xFBEDEA);
                return grainOf(Math.floorMod(a, 4) == 0 ? 3 : (Math.floorMod(board, 2) == 0 ? 1 : 2), ih, a, 8);
            }
            case CANES: {
                // canes lying on each other, two rows each, with a knot now and then
                int cane = Math.floorDiv(ih, 2);
                boolean upper = Math.floorMod(ih, 2) == 1;
                int knot = Math.floorMod(a + cane * 5, 11);
                if (knot == 0) return grainOf(upper ? 3 : 5, a, ih, 9);
                if (knot == 1) return grainOf(0, a, ih, 9);
                return grainOf(upper ? (noise(Math.floorDiv(a, 4), cane, 10) < 0.35 ? 0 : 1) : 4, a, ih, 9);
            }
            case BROAD: {
                // broad planks, three rows each
                int plank = Math.floorDiv(row + 1, 3), within = Math.floorMod(row + 1, 3);
                if (within == 0) return grainOf(5, a, ih, 11);
                if (Math.floorMod(a + plank * 11, 24) == 0) return grainOf(5, a, ih, 11);
                return grainOf(within == 2 ? 0 : (noise(Math.floorDiv(a, 3), plank, 12) < 0.3 ? 2 : 1), a, ih, 11);
            }
            default: {
                // VINES: upright boards, with a vine that winds along over them
                double vine = 3.5 + 2.6 * Math.sin(a * 2.0 * Math.PI / 14.0), other = 3.5 - 2.6 * Math.sin(a * 2.0 * Math.PI / 28.0);
                if (Math.abs(row - vine) < 0.8) return trim(0, a, ih);
                if (Math.abs(row - other) < 0.55) return trim(1, a, ih);
                if (Math.floorMod(a, 4) == 0) return grainOf(4, ih, a, 13);
                return grainOf(1 + (int) (noise(Math.floorDiv(a, 4), 1, 14) * 1.99), ih, a, 13);
            }
        }
    }

    // what both kinds of wall have: the board along the foot, the rail under the windows, and the trim
    // under the roof. 0: none of these.
    static int woodenRails(int a, int ih) {
        if (ih == WALL_FOOT) return grainOf(5, a, ih, 70);
        if (ih == BELT) return trim(Math.floorMod(a, 7) == 0 ? 2 : 1, a, ih);
        if (ih == BELT - 1) return grainOf(4, a, ih, 71);
        if (ih == 35) return trim(1, a, ih);
        return 0;
    }

    // the posts between the windows, and at the corners
    static int post(int a, int ih, boolean corner) {
        if (ih == 34) return grainOf(4, a, ih, 72);
        return grainOf(corner ? 3 : 1, ih, a, 73);
    }

    static int woodenSide(int iz, int ih, double z, double h) {
        int rails = woodenRails(iz, ih);
        boolean corner = Math.abs(z) > BODY_END - 2.0;
        if (corner && ih != 35) return ih == BELT ? trim(0, iz, ih) : grainOf(Math.abs(z) > BODY_END - 1.0 ? 3 : 4, ih, iz, 74);
        if (rails != 0) return rails;
        if (ih < BELT) return boards(iz, ih);

        for (double window : WINDOW_Z) {
            double across = z - window + 5.0;
            if (across < 0.0 || across >= 10.0) continue;
            char c = WOOD.window[34 - ih].charAt((int) across);
            return c == 'w' ? post(iz, ih, false) : letter(c, iz, ih);
        }
        return post(iz, ih, false);
    }

    static int woodenEnd(int ix, int ih, double x, double h) {
        double away = Math.abs(x);
        int ia = (int) Math.floor(away);
        if (away < 4.0 && h < 34.0) return letter(WOOD.door[33 - ih].charAt(ix + 4), ix, ih);
        if (ia == 4 && ih < 35) return trim(ih == 34 ? 2 : 1, ix, ih);               // round the door
        if (ia == 10 && ih != 35) return ih == BELT ? trim(0, ix, ih) : grainOf(3, ih, ix, 74);

        int rails = woodenRails(ix, ih);
        if (rails != 0) return rails;
        if (ih < BELT) return boards(ix < 0 ? ix + 11 : ix - 4, ih);

        // a narrow window on each side of the door
        boolean top = WOOD.roundTop && ih == 33 && ia != 7;
        if (ia >= 6 && ia <= 8 && ih >= 25 && ih <= 33 && !top) return CLEAR;
        if (ih == 24) return letter(WOOD.window[10].charAt(4), ix, ih);
        return WOOD.roundTop && ih == 34 && ia != 7 ? post(ix, ih, false) : letter('#', ix, ih);
    }

    // the floor: boards along the car, in the car's own wood, worn and a little darker
    static int woodenFloor(int ix, int iz) {
        int board = Math.floorDiv(ix + 2, 4);
        if (Math.floorMod(ix + 2, 4) == 0) return grainOf(5, iz, ix, 15);
        if (Math.floorMod(iz + board * 9, 22) == 0) return grainOf(5, iz, ix, 15);
        return grainOf(3 - (noise(board, Math.floorDiv(iz + board * 9, 22), 16) < 0.4 ? 1 : 0), iz, ix, 15);
    }

    // the ceiling: pale boards, and a rib over each post
    static int woodenCeiling(int ix, int iz) {
        if (Math.floorMod(iz + 1, 14) < 2) return grainOf(4, ix, iz, 17);
        return grainOf(Math.floorMod(ix, 4) == 0 ? 3 : 1, iz, ix, 18);
    }

    // the roof from above: painted canvas, or straw
    static int woodenRoof(int level, int ix, int iz) {
        int rgb = WOOD.roof[Math.max(0, Math.min(3, level))];
        if (WOOD.thatched) {
            double straw = noise(Math.floorDiv(ix, 3), iz, 19);
            return lighter(rgb, (int) Math.round((straw - 0.5) * 46.0));
        }
        // (a seam over every second window post)
        if (Math.floorMod(iz + 1, 14) == 0) return solid(WOOD.roof[Math.min(3, level + 1)]);
        return lighter(rgb, (int) Math.round((noise(ix, iz, 20) - 0.5) * 12.0));
    }

    static boolean pattern(String[] rows, int row, int along) {
        return rows[row].charAt(Math.floorMod(along, rows[row].length())) == '#';
    }

    // the parts that only the wooden cars have, and those that are another colour on them
    static int paintWooden(String material, Face face, double x, double h, double z) {
        int ix = (int) Math.floor(x), ih = (int) Math.floor(h), iz = (int) Math.floor(z);
        boolean side = face == Face.EAST || face == Face.WEST, top = face == Face.DOWN, under = face == Face.UP;
        int along = side ? iz : ix;
        // (ornaments are the same from both ends and from both sides)
        int mirrored = (int) Math.floor(Math.abs(side ? z : x));

        switch (material) {
            case "eaves": {
                if (top) return woodenRoof(Math.abs(x) > 12.0 || Math.abs(z) > 31.0 ? 0 : 1, ix, iz);
                if (under) return Math.abs(x) < BODY_X && Math.abs(z) < BODY_END ? woodenCeiling(ix, iz) : grainOf(4, iz, ix, 21);
                return WOOD.thatched ? woodenRoof(2, along, ih) : trim(0, along, ih);
            }
            case "arch1":
                if (under) return CLEAR;
                return top ? woodenRoof(1, ix, iz) : woodenRoof(2, along, ih);
            case "arch2":
                if (under) return CLEAR;
                return top ? woodenRoof(Math.abs(x) < 1.0 && !WOOD.raised ? 0 : 2, ix, iz) : woodenRoof(3, along, ih);
            case "clere": {
                if (!WOOD.raised || under) return CLEAR;
                if (top) return woodenRoof(Math.abs(x) >= 4.0 || Math.abs(z) >= 24.0 ? 0 : 1, ix, iz);
                if (ih == 40) return trim(1, along, ih);
                // little panes, with a post between each two
                return Math.floorMod(along, 4) == 0 || !side && Math.abs(x) >= 4.0 ? trim(2, along, ih) : solid(GLOW[1]);
            }
            case "crest":
                return !side || WOOD.crest == null || !pattern(WOOD.crest, 41 - ih, mirrored) ? CLEAR : trim(ih == 39 ? 1 : 0, mirrored, ih);
            case "valance":
                return !side || !pattern(WOOD.valance, 35 - ih, mirrored) ? CLEAR : trim(ih == 35 ? 1 : 0, mirrored, ih);
            case "valance_end":
                return side || top || under || !pattern(WOOD.valance, 35 - ih, mirrored) ? CLEAR : trim(ih == 35 ? 1 : 0, mirrored, ih);
            case "lantern": {
                if (top || under || ih == 29) return solid(BRASS[2]);
                if (ih == 27) return solid(BRASS[1]);
                return solid(GLOW[0]);
            }

            case "seatpost":
                return top || under ? CLEAR : grainOf(5, ih, along, 46);
            case "seat": {
                if (top) return shade(PAINT, Math.abs(x) >= 2.0 || Math.abs(z - SEAT_Z[0]) >= 2.0 ? 3 : 1, ix, iz, 47);
                if (under) return grainOf(5, iz, ix, 48);
                return ih == 17 ? shade(PAINT, 3, along, ih, 49) : grainOf(2, along, ih, 49);
            }
            case "seatback": {
                // a cushion in a wooden frame, with boards behind it
                if (under) return CLEAR;
                boolean frame = Math.abs(x) >= 2.0 || ih >= 26;
                if (face == Face.SOUTH && !frame) {
                    // (buttons in it)
                    return Math.floorMod(ih, 3) == 0 && ix == (Math.floorMod(ih, 6) == 0 ? -1 : 0) ? solid(PAINT[4]) : shade(PAINT, 1, ix, ih, 47);
                }
                if (ih == 27 || top) return trim(1, along, top ? iz : ih);
                return grainOf(frame ? 2 : 3, ih, along, 49);
            }
            case "ceilinglamp":
                if (top) return CLEAR;
                return under ? solid(LAMP[Math.abs(x) < 1.0 ? 0 : 1]) : solid(BRASS[1]);
            default:
                throw new IllegalStateException("no paint for " + material);
        }
    }

    // ------------------------------------------------------------------------------------
    // painting
    // ------------------------------------------------------------------------------------

    enum Face { DOWN, UP, WEST, NORTH, EAST, SOUTH }

    // The colour of one pixel of the texture.
    //   face      which side of the box (DOWN is the top as you see it in game, UP the bottom)
    //   x, h, z   where that pixel is on the car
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
        if (WOOD != null && WOODEN.contains(material)) return paintWooden(material, face, x, h, z);

        switch (material) {
            case "shell": {
                // A hollow shell whose walls are seen from both sides. Its floor is the frame
                // and its ceiling the roof: those are left see-through.
                if (top || face == Face.UP) return CLEAR;
                return end ? wallEnd(ix, ih, x, h) : wallSide(iz, ih, z, h);
            }

            case "chassis": {
                if (top) {
                    // the ledge outside the walls
                    if (Math.abs(x) >= BODY_X) return grime(1, ix, iz, 15);
                    return floor(ix, iz);
                }
                if (face == Face.UP) return grime(5, ix, iz, 15);
                if (end) return CLEAR;                                           // behind the beams
                return plate(iz, 13 - ih, 3, 17);                                // the sill
            }

            case "beam": {
                if (!end) return grime(top ? 1 : 4, ix, top ? iz : ih, 33);
                return plate(ix, 13 - ih, 5, 34);                                // like the sill
            }

            case "roof": {
                if (top) return sheet(3, ix, iz);
                // (its underside is the ceiling; the lights on it are boxes of their own)
                if (face == Face.UP) return ceiling(ix, iz);
                // a gutter along its foot, and the sheet that bends over above it
                return ih == 36 ? solid(STEEL[4]) : sheet(2, side ? iz : ix, ih);
            }

            case "raised": {
                // (its underside lies on the roof)
                if (face == Face.UP) return CLEAR;
                if (!top) return sheet(2, side ? iz : ix, ih);
                // smooth sheets, with a seam over every post between the windows
                if (Math.floorMod(iz, 14) == 0) return solid(STEEL[4]);
                return sheet(3, ix, iz);
            }

            case "cooler": {
                if (face == Face.UP) return CLEAR;
                if (!top) return solid(DARK[Math.floorMod(side ? iz : ix, 2) == 0 ? 1 : 3]);
                // two round fans under a grille, in a lid
                double fan = Math.hypot(x, Math.abs(Math.abs(z) - 13.0) - 3.0);
                if (fan < 2.6) return solid(DARK[(ix + iz) % 2 == 0 ? 4 : 3]);
                return solid(fan < 3.4 ? DARK[2] : DARK[0]);
            }

            case "floorsheet":
                return top ? floor(ix, iz) : CLEAR;

            case "lightstrip":
                // the white fitting of a long tube of light, open below
                return top || face == Face.UP ? CLEAR : solid(0xFFFFFF);

            case "tube":
                return top ? solid(Math.floorMod(iz, 13) == 0 ? STEEL[1] : 0xFFFDF2) : CLEAR;

            case "underbox": {
                // a box of equipment: two doors in each side, one with a grille and one with a handle
                if (top || face == Face.UP) return grime(5, ix, iz, 30);
                int ia = side ? iz : ix;
                if (ih == 10) return grime(1, ia, ih, 31);                      // its lid
                if (ih == 5) return grime(5, ia, ih, 31);
                if (side) {
                    if (ia == -6 || ia == 5 || ia == -1 || ia == 0) return solid(GRIME[5]);   // its frame, and between the doors
                    if (between(z, -5.0, -2.0) && between(h, 7.0, 9.0)) return solid(GRIME[ih % 2 == 0 ? 5 : 0]);
                    if (ia == 3 && ih == 8) return solid(GRIME[0]);
                }
                return grime(3, ia, ih, 32);
            }

            case "seatpost":
                // (its two ends are on the floor and under the seat)
                if (top || face == Face.UP) return CLEAR;
                return shade(DARK, 3, side ? iz : ix, ih, 46);

            case "seat": {
                // the cushion, in the car's colour and worn in the middle, on a dark frame
                if (top) {
                    boolean rim = Math.abs(x) >= 2.0 || Math.abs(z - SEAT_Z[0]) >= 2.0;
                    return shade(PAINT, rim ? 3 : 1, ix, iz, 47);
                }
                if (face == Face.UP) return shade(DARK, 4, ix, iz, 48);
                if (ih == 17) return shade(PAINT, 3, side ? iz : ix, ih, 49);
                return shade(DARK, 2, side ? iz : ix, ih, 49);
            }

            case "seatback": {
                // the back of a seat: a cushion in the car's colour toward the passenger, in a smooth light
                // shell. (It stands on the seat: its underside is left out.)
                if (face == Face.UP) return CLEAR;
                if (face == Face.SOUTH) return shade(PAINT, Math.abs(x) >= 2.0 || ih == 27 ? 3 : 1, ix, ih, 47);
                if (top) return solid(STEEL[1]);
                return sheet(ih == 27 ? 1 : 3, side ? iz : ix, ih);
            }

            case "lining": {
                // The inside of the car over again, for when its lights are on (see LINING):
                // its walls are the shell's, and its ceiling the underside of the roof. Its floor is a
                // sheet of its own.
                if (top) return ceiling(ix, iz);
                if (face == Face.UP) return CLEAR;
                // (in the iron car the posts between the windows are dark outside only)
                if (WOOD == null && !end && between(h, BAND_LOW, BAND_HIGH) && wallSide(iz, ih, z, h) != CLEAR) return sheet(1, iz, ih);
                return end ? wallEnd(ix, ih, x, h) : wallSide(iz, ih, z, h);
            }

            case "ceilinglamp": {
                // a flat lamp: a pane of glass, brightest in the middle, in an iron rim. (Its
                // back is on the ceiling.)
                if (top) return CLEAR;
                if (face == Face.UP) return solid(LAMP[Math.abs(x) < 1.0 ? 0 : 1]);
                return solid(IRON[3]);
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

    static String partsJava(String name) {
        StringBuilder out = new StringBuilder();
        out.append("package com.ashenlight.ashenrail;\n\n");
        out.append("import net.minecraft.client.model.geom.PartPose;\n");
        out.append("import net.minecraft.client.model.geom.builders.CubeDeformation;\n");
        out.append("import net.minecraft.client.model.geom.builders.CubeListBuilder;\n");
        out.append("import net.minecraft.client.model.geom.builders.LayerDefinition;\n");
        out.append("import net.minecraft.client.model.geom.builders.MeshDefinition;\n");
        out.append("import net.minecraft.client.model.geom.builders.PartDefinition;\n\n");
        out.append(WOOD == null ? "// The boxes that make up the iron passenger car.\n" : "// The boxes that make up the wooden passenger cars: the same ones for every wood.\n");
        out.append("//\n");
        out.append("// THIS FILE IS WRITTEN BY model_tools/PassengerCarBuilder.java - change the shape there and\n");
        out.append("// run it again, because anything edited here is overwritten. How the model moves is in\n");
        out.append("// PassengerCarModel.java, which the tool never touches.\n");
        out.append("public class ").append(name).append(" {\n");
        out.append("\tpublic static final int AXLE_COUNT = ").append(AXLE_COUNT).append(";\n\n");
        out.append("\t// in blocks\n");
        out.append("\tpublic static final double WHEEL_RADIUS = ").append(String.format(Locale.ROOT, "%.4f", WHEEL_RADIUS / 16.0)).append("d;\n\n");
        out.append("\t// how far each bogie's pin is from the middle of the car, in blocks\n");
        out.append("\tpublic static final double BOGIE_OFFSET = ").append(BOGIE_Z / 16.0).append("d;\n\n");
        out.append("\t// where the axles are: this far from the middle of the car toward its front, in blocks\n");
        out.append("\tpublic static final double[] AXLE_OFFSETS = {")
                .append((BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((BOGIE_Z - AXLE_SPREAD) / 16.0).append("d, ")
                .append((-BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((-BOGIE_Z - AXLE_SPREAD) / 16.0).append("d};\n\n");
        out.append("\t// where the passengers sit: how far ahead of the middle of the car each seat is (the\n");
        out.append("\t// front one first), and how high above the bottom of the track block, in blocks\n");
        out.append("\tpublic static final double[] SEAT_OFFSETS = {");
        for (int i = 0; i < SEAT_Z.length; i++) out.append(i > 0 ? ", " : "").append(SEAT_Z[i] / 16.0).append("d");
        out.append("};\n");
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

    // the parts of the outside that a cutaway view leaves out, to show the seats
    static final List<String> SHELL = List.of("shell", "roof", "raised", "cooler", "lining", "eaves", "arch1", "arch2", "clere", "crest", "valance", "valance_end");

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
        // the same without the walls and the roof, to see the seats
        draw(canvas, texture, angled(-38.0, 30.0, 9.0, 420.0, 1200.0), true, true);
        draw(canvas, texture, angled(142.0, 30.0, 9.0, 1090.0, 1200.0), true, true);
        return toImage(canvas);
    }

    // the item icon: the car seen from the side, one texture pixel per icon pixel
    static BufferedImage icon(BufferedImage texture) {
        Canvas canvas = new Canvas(64, 64, CLEAR);
        draw(canvas, texture, (x, h, z) -> new double[]{32.0 + z, 52.0 - h, -x}, false);
        return toImage(canvas);
    }

    // ------------------------------------------------------------------------------------
    // the Blockbench file
    // ------------------------------------------------------------------------------------

    static String id(String name) {
        return UUID.nameUUIDFromBytes(("ashenrail-passenger-" + name).getBytes(StandardCharsets.UTF_8)).toString();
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

    static String blockbench(BufferedImage texture, String name) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(texture, "png", png);

        StringBuilder out = new StringBuilder();
        out.append("{\n");
        out.append("\t\"meta\": {\"format_version\": \"4.10\", \"model_format\": \"modded_entity\", \"box_uv\": true},\n");
        out.append("\t\"name\": \"").append(name).append("\",\n");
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

        out.append("\t\"textures\": [{\"path\": \"\", \"name\": \"").append(name).append("_texture.png\", \"folder\": \"\", \"namespace\": \"\", ")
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

    // Puts the coupler on one end of a car whose body ends `halfLength` pixels from its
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

        iron(home, mod);
        wooden(home, mod);
    }

    // starts on another model
    static void clear(Wood wood) {
        WOOD = wood;
        TEX_H = wood == null ? 256 : 320;
        ROOTS.clear();
        PARTS.clear();
        BOXES.clear();
    }

    // makes the model, and writes it: its Java file, the preview, the Blockbench file and what OverlapCheck
    // reads. Returns its texture.
    static BufferedImage make(Path home, Path mod, String id, String parts) throws Exception {
        build();
        layOut();
        BufferedImage texture = paintTexture();

        Path java = mod.resolve("src/main/java/com/ashenlight/ashenrail/" + parts + ".java");
        Path out = home.resolve("model_tools/out");
        Files.createDirectories(out);
        Files.writeString(java, partsJava(parts));
        ImageIO.write(preview(texture), "png", new File(out.toFile(), id + "_preview.png"));
        Files.writeString(out.resolve(id + ".bbmodel"), blockbench(texture, id));
        Files.writeString(out.resolve(id + "_faces.txt"), faces());

        System.out.println(id + ": " + BOXES.size() + " boxes in " + PARTS.size() + " parts");
        System.out.println("wrote " + java);
        System.out.println("wrote " + out.resolve(id + "_preview.png"));
        return texture;
    }

    // one of each on one sheet: from the front, and from the side
    // (drawn for all of them at once)
    static void writeSheet(Path file, List<BufferedImage> textures) throws Exception {
        BufferedImage[] views = textures.parallelStream().map(texture -> {
            Canvas canvas = new Canvas(760, 940, 0xFF8FB4D9);
            draw(canvas, texture, angled(-38.0, 24.0, 9.0, 380.0, 280.0), true);
            draw(canvas, texture, angled(-90.0, 0.0, 9.0, 380.0, 740.0), true);
            return toImage(canvas);
        }).toArray(BufferedImage[]::new);
        BufferedImage sheet = new BufferedImage(4 * 570, (views.length + 3) / 4 * 705, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < views.length; i++) sheet.getGraphics().drawImage(views[i], (i % 4) * 570, (i / 4) * 705, 570, 705, null);
        ImageIO.write(sheet, "png", file.toFile());
    }

    static void iron(Path home, Path mod) throws Exception {
        clear(null);
        PAINT = paintShades(PLAIN_PAINT);
        BufferedImage texture = make(home, mod, "iron_passenger_car", "IronPassengerCarParts");

        Path entityTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/entity/iron_passenger_car_texture.png");
        Path itemTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/item/iron_passenger_car.png");
        Files.createDirectories(itemTexture.getParent());
        ImageIO.write(texture, "png", entityTexture.toFile());
        ImageIO.write(icon(texture), "png", itemTexture.toFile());

        // the same car in each of the other colours, and a picture of them all
        List<BufferedImage> all = new ArrayList<>();
        for (int i = 0; i < COLOURS.length; i++) {
            String name = (String) COLOURS[i][0];
            BufferedImage painted = texture;
            if (!name.equals(PLAIN_COLOUR)) {
                PAINT = paintShades((Integer) COLOURS[i][1]);
                painted = paintTexture();
                ImageIO.write(painted, "png", entityTexture.resolveSibling(name + "_iron_passenger_car_texture.png").toFile());
            }
            all.add(painted);
        }
        writeSheet(home.resolve("model_tools/out/iron_passenger_car_colours.png"), all);
    }

    static void wooden(Path home, Path mod) throws Exception {
        List<BufferedImage> all = new ArrayList<>();
        for (int i = 0; i < WOODS.length; i++) {
            Wood wood = WOODS[i];
            PAINT = paintShades(wood.cushion);
            BufferedImage texture;
            if (i == 0) {
                clear(wood);
                texture = make(home, mod, "wooden_passenger_car", "WoodenPassengerCarParts");
            } else {
                WOOD = wood;
                texture = paintTexture();
            }
            ImageIO.write(texture, "png", mod.resolve("src/main/resources/assets/ashenrail/textures/entity/" + wood.name + "_passenger_car_texture.png").toFile());
            all.add(texture);
        }
        writeSheet(home.resolve("model_tools/out/wooden_passenger_car_woods.png"), all);
    }
}
