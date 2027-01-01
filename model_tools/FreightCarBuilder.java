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

// Builds the two freight cars, the box car and the tank car: for each its box model, its
// texture in every colour, a preview picture, an item icon and a Blockbench file. Everything
// about how they look is in this one file.
//
// Run it from the AshenRail folder:
//
//     java model_tools/FreightCarBuilder.java
//
// It writes, for each car (here the box car):
//     <mod>/src/main/java/com/ashenlight/ashenrail/BoxCarParts.java                  the boxes
//     <mod>/src/main/resources/assets/ashenrail/textures/entity/box_car_texture.png
//     ... and <colour>_box_car_texture.png for each of the other colours
//     <mod>/src/main/resources/assets/ashenrail/textures/item/box_car.png
//     model_tools/out/box_car_preview.png     what it looks like
//     model_tools/out/box_car.bbmodel         open this in Blockbench
//
// To change the shape, edit boxCar() or tankCar(). To change the colours or the painted
// details, edit the palette and paint(). Then run it again.
//
// Measurements are in pixels (16 to a block). x is left/right, z is along the car with the
// front at +z, and h is the height above the bottom of the track block. The top of the rails
// is at h = 3.
//
// The wheels, the coupler, the palettes and the smooth paint are the passenger car's (see
// PassengerCarBuilder.java).
public class FreightCarBuilder {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";
    static final int TEX_W = 512;
    static final int TEX_H = 256;

    // What is built: its name in the files, the name of its classes, its name in words, and the
    // colour that has no name of its own in the files.
    enum Car {
        BOX("box_car", "BoxCar", "box car", "red"),
        TANK("tank_car", "TankCar", "tank car", "black");

        final String id, javaName, words, plain;

        Car(String id, String javaName, String words, String plain) {
            this.id = id;
            this.javaName = javaName;
            this.words = words;
            this.plain = plain;
        }
    }

    // the one that is being built
    static Car CAR;

    // ------------------------------------------------------------------------------------
    // the model
    // ------------------------------------------------------------------------------------

    static final class Part {
        final String name;
        final Part parent;
        // where the part turns around, in model space (y points DOWN there, and 24 is h = 0)
        final double pivotX, pivotY, pivotZ;
        // (turned about x first, and then about z, as the game does)
        final double xRot, zRot;
        final List<Box> boxes = new ArrayList<>();
        final List<Part> children = new ArrayList<>();

        Part(String name, Part parent, double pivotX, double pivotH, double pivotZ, double xRot, double zRot) {
            this.name = name;
            this.parent = parent;
            this.pivotX = pivotX;
            this.pivotY = 24.0 - pivotH;
            this.pivotZ = pivotZ;
            this.xRot = xRot;
            this.zRot = zRot;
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
        return part(name, parent, pivotX, pivotH, pivotZ, xRotDegrees, 0.0);
    }

    static Part part(String name, Part parent, double pivotX, double pivotH, double pivotZ, double xRotDegrees, double zRotDegrees) {
        Part p = new Part(name, parent, pivotX, pivotH, pivotZ, Math.toRadians(xRotDegrees), Math.toRadians(zRotDegrees));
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

    static Box endBox(Part part, String material, int end, double x0, double h0, double near, double x1, double h1, double far) {
        return box(part, material, material + (end > 0 ? "_front" : "_rear"),
                x0, h0, end > 0 ? near : -far, x1, h1, end > 0 ? far : -near);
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
    // carries two axles. They are near the ends of the car, with room for what hangs between.
    static final double BOGIE_Z = 20.0;
    static final double AXLE_SPREAD = 6.0;   // from the pin to each of the bogie's axles
    static final int AXLE_COUNT = 4;

    // A freight bogie has its frame outside the wheels: an iron casting with a box on the end of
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

    static void bogies() {
        int axleNumber = 1;
        // each bogie is its own part so it can follow the track by itself, and each axle inside
        // it is a part so it can spin
        for (int end = 1; end >= -1; end -= 2) {
            double pin = end * BOGIE_Z;
            Part bogie = part(end > 0 ? "bogie_front" : "bogie_rear", null, 0.0, WHEEL_H, pin);

            box(bogie, "bogie", "bogie", -5.0, 5.0, pin - 9.0, 5.0, 10.0, pin + 9.0);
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
    }

    // The beam across an end, and the coupler, which is every car's (see readCoupler). It comes
    // out of a pocket under the beam, which is part of the frame, not of the body: like the
    // coupler, it stays level while the body leans. A car is 4 blocks long: it ends 32 pixels
    // from its middle. (The pocket is a hair smaller than its box, so that its sides do not lie
    // in the sides of the coupler.)
    static void endOfCar(Part underframe, Part body, int end) {
        endBox(body, "beam", end, -12.0, 10.0, 31.0, 12.0, SILL_TOP, 32.0);
        box(underframe, "pocket", "pocket", -3.0, 7.0, end > 0 ? 30.0 : -32.0, 3.0, 10.0, end > 0 ? 32.0 : -30.0).inflate = -0.02;
        addCoupler(end, 32.0);
        // a step to climb up by, at each corner
        for (int side = -1; side <= 1; side += 2) {
            sideBox(body, "step", side, 11.0, 7.0, end > 0 ? 26.0 : -30.0, 12.0, 11.0, end > 0 ? 30.0 : -26.0).inflate = -0.02;
        }
    }

    static final double SILL_TOP = 13.0;

    // --- the box car --------------------------------------------------------------------

    // The hull: a long box. Its sides and its roof are ribbed - a rib every four pixels, two
    // wide and one deep, which leaves a groove as wide as a rib between them.
    static final double HULL_X = 11.0, HULL_END = 31.0, HULL_TOP = 37.0;
    static final int RIBS = 16, RIB_KINDS = 8;
    static final double RIB_EVERY = 4.0, RIB_WIDE = 2.0;
    static final double RAIL_LOW = 15.0, RAIL_HIGH = 35.0;   // where the ribs end, at a rail along the side

    // The doors are in the ends. Each of the two leaves has two rods that lock it, and three bars
    // across it that hold those.
    static final double[] ROD_X = {-8.5, -3.5, 3.5, 8.5};
    static final double[] BAR_H = {17.0, 25.0, 33.0};

    static void boxCar() {
        bogies();

        // what is slung under the floor: wide at the top, narrower toward the bottom
        Part underframe = part("underframe", null, 0.0, 0.0, 0.0);
        box(underframe, "underbox", "underbox_high", -8.0, 9.0, -8.0, 8.0, 11.0, 8.0);
        box(underframe, "underbox", "underbox_middle", -8.0, 7.0, -7.0, 8.0, 9.0, 7.0).inflate = -0.02;
        box(underframe, "underbox", "underbox_low", -8.0, 5.0, -6.0, 8.0, 7.0, 6.0);

        // the body leans in curves, about a line just above the bogies
        Part body = part("wholebody", null, 0.0, 0.0, 0.0);
        box(body, "sill", "sill", -12.0, 11.0, -HULL_END, 12.0, SILL_TOP, HULL_END);
        box(body, "hull", "hull", -HULL_X, SILL_TOP, -HULL_END, HULL_X, HULL_TOP, HULL_END);

        for (int side = -1; side <= 1; side += 2) {
            sideBox(body, "rail", side, 11.0, SILL_TOP, -HULL_END, 12.0, RAIL_LOW, HULL_END).uvKey += "_low";
            sideBox(body, "rail", side, 11.0, RAIL_HIGH, -HULL_END, 12.0, HULL_TOP, HULL_END).uvKey += "_high";
            // the edge of the roof
            sideBox(body, "roofedge", side, 10.0, HULL_TOP, -HULL_END, 12.0, HULL_TOP + 1.0, HULL_END);
        }
        for (int i = 0; i < RIBS; i++) {
            double z = -HULL_END + i * RIB_EVERY;
            for (int side = -1; side <= 1; side += 2) {
                // (there are a few kinds of each, so that the same specks are not on every one)
                sideBox(body, "rib", side, 11.0, RAIL_LOW, z, 12.0, RAIL_HIGH, z + RIB_WIDE).uvKey += i * 5 % RIB_KINDS;
            }
            box(body, "roofrib", "roofrib" + i * 5 % RIB_KINDS, -10.0, HULL_TOP, z, 10.0, HULL_TOP + 1.0, z + RIB_WIDE);
        }

        for (int end = -1; end <= 1; end += 2) {
            for (double x : ROD_X) endBox(body, "rod", end, x - 0.5, 14.0, 31.0, x + 0.5, 36.0, 32.0).inflate = -0.15;
            for (double h : BAR_H) endBox(body, "bar", end, -10.0, h, 31.0, 10.0, h + 1.0, 32.0);
            // the handles of the two rods beside the gap
            for (int side = -1; side <= 1; side += 2) {
                box(body, "handle", "handle", side > 0 ? 4.0 : -8.0, 22.6, end > 0 ? 31.2 : -32.2, side > 0 ? 8.0 : -4.0, 23.6, end > 0 ? 32.2 : -31.2).inflate = -0.1;
            }
            endOfCar(underframe, body, end);
        }
    }

    // --- the tank car -------------------------------------------------------------------

    // The tank is an eight-sided prism that lies along the car. It is made like a wheel: four
    // bars as long as the tank, crossed like an asterisk, each two of the eight sides. (See
    // WHEEL_GROW for why they are grown a little.)
    static final double TANK_H = 24.0;             // its middle
    static final int TANK_SIZE = 22, TANK_FLAT = 9;   // from one side to the one across, and the width of a side
    static final double TANK_END = 27.0;
    // Its ends bulge: a smaller plate on each, and one smaller than that. (The plates of the two
    // ends have a patch of the texture each: the side of a plate that is toward the tank is left
    // out, and that is a different side of the box at each end.)
    static final int[] HEAD_SIZE = {17, 12}, HEAD_FLAT = {7, 5};
    // the iron bands around it: where they are along the tank
    static final double BAND_Z = 7.0, BAND_THICK = 0.35;
    // the row of rivets round each end
    static final double RIVET_Z = 24.0;

    static double grow(int size, int flat) {
        return (size * OCTAGON - flat) / (2.0 * (1.0 - OCTAGON));
    }

    // something eight-sided around the middle of the tank, from z0 to z1
    static void octagon(Part body, String name, String material, String uvKey, int size, int flat, double grow, double z0, double z1) {
        for (int bar = 0; bar < 4; bar++) {
            Part turned = part(name + (bar + 1), body, 0.0, TANK_H, 0.0, 0.0, bar * 45.0);
            // (each bar a hair bigger than the last, as on the wheels)
            box(turned, material, uvKey + bar, -flat / 2.0, TANK_H - size / 2.0, z0, flat / 2.0, TANK_H + size / 2.0, z1).inflate = grow + 0.02 * bar;
        }
    }

    // A band around the tank: a flat plate on each of its eight sides, just as wide as it takes for
    // each two of them to meet at their corner. (Bars like the tank's, grown enough to lie outside
    // it, would be too wide for that: they stuck out past each other at every corner.)
    static void band(Part body, String name, double z) {
        double out = TANK_SIZE / 2.0 + grow(TANK_SIZE, TANK_FLAT) + BAND_THICK;
        double grow = out * OCTAGON - TANK_FLAT / 2.0;
        for (int bar = 0; bar < 4; bar++) {
            Part turned = part(name + (bar + 1), body, 0.0, TANK_H, 0.0, 0.0, bar * 45.0);
            // (each pair a hair further along than the last, so that the edges of two plates do not
            // lie in one plane where they overlap, inside the corner)
            double from = z - 1.0 + 0.02 * bar;
            for (int across = -1; across <= 1; across += 2) {
                double near = across * (out - grow) - (across > 0 ? 1.0 : 0.0);
                box(turned, "band", "band" + bar + (across > 0 ? "_over" : "_under"),
                        -TANK_FLAT / 2.0, TANK_H + near, from, TANK_FLAT / 2.0, TANK_H + near + 1.0, from + 2.0).inflate = grow;
            }
        }
    }

    static void tankCar() {
        bogies();
        Part underframe = part("underframe", null, 0.0, 0.0, 0.0);
        Part body = part("wholebody", null, 0.0, 0.0, 0.0);

        octagon(body, "tank", "tank", "tank", TANK_SIZE, TANK_FLAT, grow(TANK_SIZE, TANK_FLAT), -TANK_END, TANK_END);
        for (int end = -1; end <= 1; end += 2) {
            String where = end > 0 ? "front" : "rear";
            band(body, "band_" + where, end * BAND_Z);
            for (int i = 0; i < 2; i++) {
                double near = TANK_END + i;
                octagon(body, "head_" + where + (i + 1) + "_", "head", "head_" + where + i + "_", HEAD_SIZE[i], HEAD_FLAT[i], grow(HEAD_SIZE[i], HEAD_FLAT[i]),
                        end > 0 ? near : -near - 1.0, end > 0 ? near + 1.0 : -near);
            }

            // It stands on two platforms, one over each bogie, with nothing between them, in an iron
            // cradle at the inner end of each and a low one at the outer end.
            box(body, "platform", "platform", -12.0, 11.0, end > 0 ? 10.0 : -31.0, 12.0, SILL_TOP, end > 0 ? 31.0 : -10.0);
            for (int i = 0; i < 3; i++) {
                endBox(body, "saddle", end, -11.0, SILL_TOP + 2.0 * i, 10.0 + i, 11.0, SILL_TOP + 2.0 * i + 2.0, 17.0 - i).uvKey += i;
            }
            endBox(body, "chock", end, -10.0, SILL_TOP, 23.0, 10.0, SILL_TOP + 3.0, 26.0);

            endOfCar(underframe, body, end);
        }

        // The dome on top, with a lid: two boxes crossed, which takes its corners off. And the valve
        // that the tank is emptied through, under its middle.
        double top = TANK_H + TANK_SIZE / 2.0;
        box(body, "dome", "dome_long", -3.0, top, -5.0, 3.0, top + 3.0, 5.0);
        box(body, "dome", "dome_wide", -4.0, top, -4.0, 4.0, top + 3.0, 4.0).inflate = 0.01;
        box(body, "lid", "lid", -2.0, top + 3.0, -3.0, 2.0, top + 4.0, 3.0);
        box(body, "valve", "valve_high", -3.0, 11.0, -3.0, 3.0, 13.0, 3.0);
        box(body, "valve", "valve_low", -1.0, 8.0, -1.0, 1.0, 11.0, 1.0);
    }

    // ------------------------------------------------------------------------------------
    // colours
    // ------------------------------------------------------------------------------------

    // lightest first
    static final int[] IRON = {0xD0D3D6, 0xB4B8BC, 0x9A9EA3, 0x7F8388, 0x62666B};   // minecart / iron
    static final int[] DARK = {0x6A6D72, 0x53565B, 0x414347, 0x323437, 0x232528};   // dark iron
    // The underside - the bogies with their wheels, the frame, and what hangs under it - is the
    // ore car's iron: brown, rough, and nearly black. (RollingStockBuilder.java has the same shades.)
    static final int[] GRIME = {0x686060, 0x5A5152, 0x4A4142, 0x3E3637, 0x342D2D, 0x292424};

    // The hull and the tank are painted, and there is a car in every dye colour: {the colour's name
    // in the game, its paint}. The paints are the colours of the game's own coloured blocks.
    static final Object[][] COLOURS = {
            {"white", 0xE9ECEC}, {"orange", 0xF07613}, {"magenta", 0xBD44B3}, {"light_blue", 0x3AAFD9},
            {"yellow", 0xF8C627}, {"lime", 0x70B919}, {"pink", 0xED8DAC}, {"gray", 0x474F52},
            {"light_gray", 0x8E8E86}, {"cyan", 0x158991}, {"purple", 0x792AAC}, {"blue", 0x35399D},
            {"brown", 0x724728}, {"green", 0x546D1B}, {"red", 0xA12722}, {"black", 0x1D1D21},
    };

    // the shades of the paint in use, lightest first like the palettes above
    static int[] PAINT;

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
    // There is no grain in it. It is told to be metal by how it catches the light.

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

    // Reads a curve: {place, value, place, value ...}, the places going up.
    static double curve(double[] points, double at) {
        if (at <= points[0]) return points[1];
        for (int i = 2; i < points.length; i += 2) {
            if (at > points[i]) continue;
            double t = (at - points[i - 2]) / (points[i] - points[i - 2]);
            return points[i - 1] + (points[i + 1] - points[i - 1]) * t;
        }
        return points[points.length - 1];
    }

    // The box car is a working car, and its paint is not glossy: it is rough iron painted over, like
    // the ore car's tub. Nothing is mirrored in it, and its walls are only a little darker low down.
    static final double[] WALL_LIGHT = {13, 0.84, 16, 0.92, 21, 0.97, 30, 1.00, 37, 1.03};

    static int wall(double share, int ih, int along, int seed) {
        return rough(curve(WALL_LIGHT, ih) * share, along, ih, seed);
    }

    // rough paint, this light: specks, and wider stains under them
    static int rough(double light, int a, int b, int seed) {
        double speck = noise(a, b, seed) - 0.5;
        double stain = noise(Math.floorDiv(a, 3), Math.floorDiv(b, 2), seed + 1) - 0.5;
        double pit = noise(a, b, seed + 2) < 0.05 ? -0.07 : 0.0;
        return gloss(light + speck * 0.11 + stain * 0.07 + pit, 0.0);
    }

    // The same for the tank, by how far up the side of it a place looks: -90 is straight down, 0 is
    // level with its middle, 90 is straight up. Low down the dark ground is mirrored in it, and high
    // up the sky, brightest where its shoulder is.
    static final double[] TANK_LIGHT = {-90, 0.62, -50, 0.70, -25, 0.80, -8, 0.77, 3, 0.92, 20, 0.99, 38, 1.06, 48, 1.12, 58, 1.05, 90, 1.00};
    static final double[] TANK_GLOSS = {-90, 0.0, 5, 0.0, 30, 0.02, 42, 0.08, 48, 0.24, 54, 0.08, 66, 0.03, 90, 0.03};

    static double elevation(double wx, double wh) {
        return Math.toDegrees(Math.atan2(wh - TANK_H, Math.abs(wx)));
    }

    // one pixel of bare iron, darker or lighter (0 to 1)
    static int bareIron(double light) {
        int low = 0x54585D, high = 0xC4C8CC, colour = 0;
        double t = Math.max(0.0, Math.min(1.0, light));
        for (int shift = 16; shift >= 0; shift -= 8) {
            colour = (colour << 8) | (int) Math.round(((low >> shift) & 255) * (1.0 - t) + ((high >> shift) & 255) * t);
        }
        return solid(colour);
    }

    // ------------------------------------------------------------------------------------
    // painting
    // ------------------------------------------------------------------------------------

    enum Face { DOWN, UP, WEST, NORTH, EAST, SOUTH }

    // the part whose box is being painted (for boxes that are turned)
    static Part PAINTING;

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
        // whether the face looks toward the middle of the car, across it or along it
        boolean inward = (face == Face.EAST && x < 0.0) || (face == Face.WEST && x > 0.0);
        boolean toMiddle = (face == Face.SOUTH && z < 0.0) || (face == Face.NORTH && z > 0.0);

        switch (material) {
            // ---- the box car
            case "hull": {
                if (face == Face.UP) return CLEAR;                       // (on the sill)
                if (top) {
                    // the grooves of the roof, in the shadow of the ribs
                    return rough(Math.floorMod(iz, 4) == 3 ? 0.80 : 0.88, iz, ix, 70);
                }
                // the grooves of the sides: darkest right beside a rib
                if (side) return wall(Math.floorMod(iz, 4) == 3 ? 0.76 : 0.84, ih, iz, 73);

                // an end: a frame, and in it the two leaves of a door
                int away = (int) Math.floor(Math.abs(x));
                if (away >= 10) return wall(0.96, ih, ix, 76);
                if (ih >= 35) return wall(1.00, ih, ix, 76);
                if (ih < 14) return wall(0.90, ih, ix, 76);
                if (away == 0) return wall(ix == 0 ? 0.66 : 0.58, ih, ix, 76);          // the gap between the leaves
                if (ih == 34 || ih == 14 || away == 9) return wall(0.74, ih, ix, 76);   // and round them
                if (away == 1) return wall(1.04, ih, ix, 76);
                // (the shadow under each bar)
                for (double bar : BAR_H) if (ih == (int) bar - 1) return wall(0.82, ih, ix, 76);
                return wall(0.94, ih, ix, 76);
            }

            case "rib": {
                if (top || face == Face.UP || inward) return CLEAR;      // (on the rails, and on the wall)
                if (end) return wall(0.84, ih, iz, 79);
                return wall(Math.floorMod(iz, 4) == 1 ? 1.04 : 0.98, ih, iz, 79);
            }

            case "rail": {
                if (inward) return CLEAR;
                if (top || face == Face.UP) return ih < 20 ? (top ? wall(0.90, 15, iz, 82) : CLEAR) : (top ? CLEAR : wall(0.70, 35, iz, 82));
                double share = ih == 14 || ih == 36 ? 1.04 : 0.94;
                // a rivet where every rib ends
                if (side && Math.floorMod(iz, 4) == 1 && (ih == 13 || ih == 36)) return gloss(1.14, 0.08);
                return wall(share, ih, side ? iz : ix, 82);
            }

            case "roofedge": {
                if (face == Face.UP) return CLEAR;
                return rough(top ? 1.05 : (inward ? 0.80 : 1.07), iz, top ? ix : ih, 85);
            }

            case "roofrib": {
                if (face == Face.UP || side) return CLEAR;
                if (top) return rough(Math.floorMod(iz, 4) == 1 ? 1.08 : 1.01, iz, ix, 88);
                return rough(0.86, iz, ix, 88);
            }

            case "rod":
                // (its back is toward the door)
                if (toMiddle) return solid(DARK[3]);
                if (end) return solid(IRON[ih == 14 || ih == 35 ? 3 : 1]);
                return solid(IRON[3]);

            case "bar": {
                if (toMiddle) return CLEAR;
                int away = (int) Math.floor(Math.abs(x));
                // it clasps the rods, and is bolted on at its ends
                boolean clasp = away == 3 || away == 8;
                if (end) return solid(away == 9 ? DARK[3] : (clasp ? DARK[0] : DARK[2]));
                return solid(top ? DARK[clasp ? 0 : 1] : DARK[3]);
            }

            case "handle":
                return solid(end ? IRON[0] : (top ? IRON[1] : IRON[3]));

            case "underbox": {
                if (top && h < 10.9) return CLEAR;
                if (top || face == Face.UP) return grime(5, ix, iz, 30);
                int ia = side ? iz : ix;
                if (ih == 10) return grime(1, ia, ih, 31);               // its rim
                if (ih == 5) return grime(5, ia, ih, 31);
                // upright ribs
                return grime(Math.floorMod(ia, 3) == 0 ? 2 : 4, ia, ih, 32);
            }

            case "sill": {
                if (top || end) return CLEAR;                            // (under the hull, and behind the beams)
                if (face == Face.UP) return grime(5, ix, iz, 15);
                return plate(iz, 12 - ih, 2, 17);
            }

            // ---- the tank car
            case "tank":
            case "head":
            case "band": {
                // where the pixel is once its bar is turned
                double[] at = place(PAINTING, x, 24.0 - h, z);
                double up = elevation(at[0], at[1]);

                if (material.equals("band")) {
                    if (side) return CLEAR;                              // (inside the tank)
                    if (end) return bareIron(0.10 + 0.20 * (up + 90.0) / 180.0);
                    return bareIron(curve(TANK_LIGHT, up) * 1.5 - 0.85 + curve(TANK_GLOSS, up));
                }
                if (material.equals("head") && !end) {
                    return side ? CLEAR : gloss(curve(TANK_LIGHT, up) * 0.94, curve(TANK_GLOSS, up) * 0.5);
                }
                if (side) return CLEAR;
                if (end) {
                    if (toMiddle) return CLEAR;
                    // The ends are in the light of the sky too: lighter toward the top. (A plate is
                    // darker where the next one stands on it.)
                    double out = Math.hypot(at[0], at[1] - TANK_H), rise = (at[1] - TANK_H) / 11.0;
                    double light = 0.90 + 0.16 * rise, white = Math.max(0.0, 0.10 * (1.0 - Math.abs(rise - 0.35) * 3.0));
                    if (material.equals("tank")) light -= 0.06;
                    return gloss(light, out > 3.0 ? white : white + 0.03);
                }

                // along the tank: a seam near each end, and a row of rivets round it
                double light = curve(TANK_LIGHT, up), white = curve(TANK_GLOSS, up), from = Math.abs(z);
                int across = (int) Math.floor(x + TANK_FLAT / 2.0);
                if (between(from, RIVET_Z, RIVET_Z + 1.0) && across % 3 == 1) return gloss(Math.min(1.16, light * 1.12), white + 0.22);
                if (between(from, RIVET_Z - 1.0, RIVET_Z) && across % 3 == 1) return gloss(light * 0.76, 0.0);
                if (between(from, RIVET_Z - 3.0, RIVET_Z - 2.0)) return gloss(light * 0.80, 0.0);
                if (from >= RIVET_Z - 2.0) light *= 1.03;
                if (from >= TANK_END - 1.0) light *= 0.92;
                return gloss(light, white + (Math.abs(up) < 80.0 ? sheen(iz, (int) Math.floor(at[1])) * 0.8 : 0.0));
            }

            case "dome": {
                if (face == Face.UP) return CLEAR;
                if (top) return gloss(Math.abs(x) >= 3.0 || Math.abs(z) >= 4.0 ? 0.94 : 1.04, 0.05);
                if (ih == 37) return gloss(1.06, 0.14);                   // its rim
                return gloss(ih == 35 ? 0.76 : 0.92, side ? 0.03 : 0.0);
            }

            case "lid": {
                if (face == Face.UP) return CLEAR;
                if (top) {
                    boolean bolt = Math.abs(x) >= 1.0 && Math.abs(z) >= 2.0;
                    return bareIron(bolt ? 1.0 : (Math.abs(x) < 1.0 && Math.abs(z) < 1.0 ? 0.25 : 0.62));
                }
                return bareIron(0.35);
            }

            case "valve":
                if (top) return CLEAR;
                if (face == Face.UP) return solid(GRIME[5]);
                return grime(ih == 12 ? 1 : (ih == 11 || ih == 8 ? 4 : 2), side ? iz : ix, ih, 37);

            case "platform": {
                // a deck of ribbed plate, with a rim
                if (top) return grime(Math.abs(x) >= 11.0 || Math.abs(z) < 11.0 ? 0 : (Math.floorMod(ix + iz, 3) == 0 ? 1 : 2), ix, iz, 16);
                if (face == Face.UP) return grime(5, ix, iz, 15);
                if (end && !toMiddle) return CLEAR;                      // (behind the beam)
                return plate(side ? iz : ix, 12 - ih, 2, 17);
            }

            case "saddle":
            case "chock": {
                if (face == Face.UP) return CLEAR;
                if (top) return grime(0, ix, iz, 35);
                int ia = side ? iz : ix;
                // (stiffening plates across the cradle)
                if (end && Math.floorMod(ix, 4) == 1) return grime(4, ia, ih, 36);
                return grime(side ? 3 : 2, ia, ih, 36);
            }

            // ---- both
            case "beam": {
                if (toMiddle) return CLEAR;
                if (!end) return grime(top ? 1 : 4, ix, top ? iz : ih, 33);
                return plate(ix, 12 - ih, 3, 34);                        // like the sill
            }

            case "step": {
                // two hangers and a tread between them
                double along = Math.abs(z);
                if (top || face == Face.UP) return solid(GRIME[ih == 7 || face == Face.UP ? 2 : 3]);
                if (end) return solid(GRIME[3]);
                return ih == 7 || along < 27.0 || along >= 29.0 ? solid(GRIME[ih == 7 ? 1 : 2]) : CLEAR;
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

            case "bogie": {
                if (top || face == Face.UP) return grime(5, ix, iz, 27);
                int ia = side ? iz : ix;
                if (ih == 9) return grime(2, ia, ih, 28);
                return grime(ih == 5 ? 5 : 4, ia, ih, 29);
            }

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

                        PAINTING = b.part;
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

        String pose = p.xRot == 0.0 && p.zRot == 0.0
                ? "PartPose.offset(" + num(px) + ", " + num(py) + ", " + num(pz) + ")"
                : "PartPose.offsetAndRotation(" + num(px) + ", " + num(py) + ", " + num(pz) + ", " + num(p.xRot) + ", 0.0F, " + num(p.zRot) + ")";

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
        out.append("// The boxes that make up the ").append(CAR.words).append(".\n");
        out.append("//\n");
        out.append("// THIS FILE IS WRITTEN BY model_tools/FreightCarBuilder.java - change the shape there and\n");
        out.append("// run it again, because anything edited here is overwritten. How the model moves is in\n");
        out.append("// FreightCarModel.java, which the tool never touches.\n");
        out.append("public class ").append(CAR.javaName).append("Parts {\n");
        out.append("\tpublic static final int AXLE_COUNT = ").append(AXLE_COUNT).append(";\n\n");
        out.append("\t// in blocks\n");
        out.append("\tpublic static final double WHEEL_RADIUS = ").append(String.format(Locale.ROOT, "%.4f", WHEEL_RADIUS / 16.0)).append("d;\n\n");
        out.append("\t// how far each bogie's pin is from the middle of the car, in blocks\n");
        out.append("\tpublic static final double BOGIE_OFFSET = ").append(BOGIE_Z / 16.0).append("d;\n\n");
        out.append("\t// where the axles are: this far from the middle of the car toward its front, in blocks\n");
        out.append("\tpublic static final double[] AXLE_OFFSETS = {")
                .append((BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((BOGIE_Z - AXLE_SPREAD) / 16.0).append("d, ")
                .append((-BOGIE_Z + AXLE_SPREAD) / 16.0).append("d, ").append((-BOGIE_Z - AXLE_SPREAD) / 16.0).append("d};\n\n");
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
            double rx = x - p.pivotX, ry = y - p.pivotY, rz = z - p.pivotZ;
            double cos = Math.cos(p.xRot), sin = Math.sin(p.xRot);
            y = ry * cos - rz * sin;
            z = p.pivotZ + ry * sin + rz * cos;
            cos = Math.cos(p.zRot);
            sin = Math.sin(p.zRot);
            x = p.pivotX + rx * cos - y * sin;
            y = p.pivotY + rx * sin + y * cos;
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

    static void draw(Canvas canvas, BufferedImage texture, View view, boolean shaded) {
        for (Box b : BOXES) {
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
        draw(canvas, texture, angled(125.0, 30.0, 9.0, 1090.0, 290.0), true);  // rear three-quarter
        draw(canvas, texture, angled(-90.0, 0.0, 9.0, 420.0, 760.0), true);    // side
        draw(canvas, texture, angled(0.0, 0.0, 9.0, 930.0, 760.0), true);      // front
        draw(canvas, texture, angled(-90.0, 89.9, 5.0, 1290.0, 760.0), true);  // from above
        draw(canvas, texture, angled(-60.0, -12.0, 9.0, 420.0, 1200.0), true); // from below
        draw(canvas, texture, angled(-15.0, 20.0, 13.0, 1090.0, 1180.0), true);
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
        return UUID.nameUUIDFromBytes(("ashenrail-" + CAR.id + "-" + name).getBytes(StandardCharsets.UTF_8)).toString();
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
                .append("\"rotation\": ").append(list(-Math.toDegrees(p.xRot), 0, Math.toDegrees(p.zRot))).append(", ")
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
        out.append("\t\"name\": \"" + CAR.javaName + "Model\",\n");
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

        out.append("\t\"textures\": [{\"path\": \"\", \"name\": \"" + CAR.id + "_texture.png\", \"folder\": \"\", \"namespace\": \"\", ")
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

    static int paintOf(String colour) {
        for (Object[] named : COLOURS) if (named[0].equals(colour)) return (Integer) named[1];
        throw new IllegalStateException("no colour " + colour);
    }

    static void write(Path home, Path mod, Car car) throws Exception {
        CAR = car;
        ROOTS.clear();
        PARTS.clear();
        BOXES.clear();
        PAINT = paintShades(paintOf(car.plain));

        if (car == Car.BOX) boxCar();
        else tankCar();
        layOut();
        BufferedImage texture = paintTexture();

        Path java = mod.resolve("src/main/java/com/ashenlight/ashenrail/" + car.javaName + "Parts.java");
        Path entityTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/entity/" + car.id + "_texture.png");
        Path itemTexture = mod.resolve("src/main/resources/assets/ashenrail/textures/item/" + car.id + ".png");
        Path out = home.resolve("model_tools/out");
        Files.createDirectories(out);

        Files.writeString(java, partsJava());
        ImageIO.write(texture, "png", entityTexture.toFile());
        ImageIO.write(icon(texture), "png", itemTexture.toFile());
        ImageIO.write(preview(texture), "png", new File(out.toFile(), car.id + "_preview.png"));
        Files.writeString(out.resolve(car.id + ".bbmodel"), blockbench(texture));
        Files.writeString(out.resolve(car.id + "_faces.txt"), faces());

        // the same car in each of the other colours, and a picture of them all
        BufferedImage sheet = new BufferedImage(4 * 380, 4 * 260, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < COLOURS.length; i++) {
            String name = (String) COLOURS[i][0];
            PAINT = paintShades((Integer) COLOURS[i][1]);
            BufferedImage painted = paintTexture();
            if (!name.equals(car.plain)) ImageIO.write(painted, "png", entityTexture.resolveSibling(name + "_" + car.id + "_texture.png").toFile());
            Canvas canvas = new Canvas(380, 260, 0xFF8FB4D9);
            draw(canvas, painted, angled(-38.0, 24.0, 4.9, 190.0, 130.0), true);
            sheet.getGraphics().drawImage(toImage(canvas), (i % 4) * 380, (i / 4) * 260, null);
        }
        ImageIO.write(sheet, "png", new File(out.toFile(), car.id + "_colours.png"));
        System.out.println(car.words + ": " + BOXES.size() + " boxes in " + PARTS.size() + " parts, wrote " + java.getFileName() + ", its textures and " + car.id + "_preview.png");
    }

    public static void main(String[] args) throws Exception {
        Path home = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        readCoupler(home);
        Path mod = home.resolve(MOD);
        if (!Files.isDirectory(mod)) {
            throw new IllegalStateException("run this from the AshenRail folder (could not find " + mod + ")");
        }
        for (Car car : Car.values()) write(home, mod, car);
    }
}
