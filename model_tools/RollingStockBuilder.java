import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Rebuilds the steam locomotive and the ore car out of the models that were drawn in Blockbench,
// and builds the steam locomotive's tender, which was not drawn, out of the locomotive's paint.
//
// It starts from the Blockbench files kept in model_tools/blockbench, exactly as they were made
// (for each vehicle: the exported model class, the texture and the .bbmodel project). It takes
// off the parts that are being replaced, adds the new ones (bogies, wheels with flat flanges,
// piston boxes, the deeper ore car body), and writes:
//
//     <mod>/src/main/java/com/ashenlight/ashenrail/SteamLocomotiveParts.java   the boxes
//     <mod>/src/main/java/com/ashenlight/ashenrail/OreCarParts.java
//     <mod>/src/main/java/com/ashenlight/ashenrail/TenderParts.java
//     <mod>/src/main/resources/assets/ashenrail/textures/entity/...            the textures
//         (and again in every other colour: see COLOURS)
//     model_tools/out/steam_locomotive.bbmodel, ore_car.bbmodel, tender.bbmodel    to open in Blockbench
//     model_tools/out/steam_locomotive_preview.png and so on                       a quick look
//
// Run it from the AshenRail folder:
//
//     java model_tools/RollingStockBuilder.java
//
// Boxes that came from Blockbench keep their place on the texture, so the painting done there is
// untouched. The new boxes are painted here, into the empty part of each texture.
//
// What is changed is in steamLocomotive() and oreCar(), and the tender is in tender(), all near
// the bottom. How the models move (wheels, rods, bogies, sway, the glowing headlight, the fire)
// is not in here: that is in SteamLocomotiveModel.java, OreCarModel.java and TenderModel.java,
// which this tool never touches.
public class RollingStockBuilder {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";

    // ------------------------------------------------------------------------------------
    // a model: parts holding boxes
    // ------------------------------------------------------------------------------------

    static final class Part {
        final String name;
        Part parent;
        final List<Part> children = new ArrayList<>();
        final List<Box> boxes = new ArrayList<>();
        double x, y, z;            // where the part sits inside its parent (PartPose.offset)
        double xRot, yRot, zRot;   // how it is turned, in radians

        // Blockbench has no part for a box that is turned by itself: it keeps the turn on the
        // box, and only makes a part for it (called something_r1) when it exports. Such a part
        // is marked here, so that it goes back into the Blockbench file as a turned box.
        boolean turnedBox;
        Map<String, Object> source;   // the group it came from in the Blockbench file, if any

        Part(String name) {
            this.name = name;
        }
    }

    static final class Box {
        Part part;
        double x, y, z;            // the corner, measured from the part, as in addBox
        int dx, dy, dz;            // the size, also the size of its patch on the texture
        double inflate;            // how far every side is pushed out (CubeDeformation)
        int u, v;                  // where its patch of the texture starts (texOffs)
        String label = "cube";     // its name in the Blockbench file
        Map<String, Object> source;   // the cube it came from in the Blockbench file, if any

        // Only for new boxes that need painting (boxes from Blockbench are painted already):
        String uvKey;              // boxes with the same key share one patch of the texture
        String paint;              // which painter colours it (see paint), or
        Box over;                  // for a picture of the fire: the wall it is drawn in front of
        Box copyOf;                // take the colours of this box instead, side for side,
        final double[] copyShift = new double[3];   // from the spot this far along it
        int[] copyRows, copyColumns;   // or, for a box of another size: for each pixel down it
                                       // (rows) and along it (columns), which pixel of the old box
        double ring;               // for a strip of a flange: how far from the axle its paint starts
    }

    static final class Model {
        String id;
        final Part root = new Part("root");
        int textureWidth, textureHeight;
        BufferedImage texture;
        int[] palette;             // its shades of iron, light to dark, for painting new boxes
        Model paintedLike;         // for the tender: the locomotive its paint is taken from
        final List<int[]> free = new ArrayList<>();   // empty parts of the texture: {u, v, width, height}

        List<Part> parts() {
            List<Part> all = new ArrayList<>();
            collect(this.root, all);
            return all;
        }

        private static void collect(Part p, List<Part> all) {
            for (Part child : p.children) {
                all.add(child);
                collect(child, all);
            }
        }

        List<Box> boxes() {
            List<Box> all = new ArrayList<>();
            for (Part p : parts()) all.addAll(p.boxes);
            return all;
        }

        Part find(String name) {
            for (Part p : parts()) if (p.name.equals(name)) return p;
            throw new IllegalStateException("there is no part called " + name);
        }
    }

    // ------------------------------------------------------------------------------------
    // reading a model class exported by Blockbench
    // ------------------------------------------------------------------------------------

    // one part: PartDefinition <name> = <parent>.addOrReplaceChild("<name>", ...);
    static final Pattern PART = Pattern.compile("PartDefinition (\\w+) = (\\w+)\\.addOrReplaceChild\\(\"(\\w+)\",(.*?);", Pattern.DOTALL);

    // the pieces inside it, in the order they are written
    static final Pattern STEP = Pattern.compile(
            "\\.texOffs\\(([^()]*)\\)"
                    + "|\\.addBox\\(([^()]*)(?:, new CubeDeformation\\(([^()]*)\\))?\\)"
                    + "|PartPose\\.(\\w+)\\(([^()]*)\\)");

    static final Pattern TEXTURE_SIZE = Pattern.compile("LayerDefinition\\.create\\(\\w+, (\\d+), (\\d+)\\)");

    static double[] numbers(String list) {
        String[] words = list.split(",");
        double[] values = new double[words.length];
        for (int i = 0; i < words.length; i++) values[i] = Double.parseDouble(words[i].trim());   // "1.5F" is fine
        return values;
    }

    static int count(String text, String word) {
        int found = 0;
        for (int at = text.indexOf(word); at >= 0; at = text.indexOf(word, at + 1)) found++;
        return found;
    }

    static int whole(double value) {
        if (value != Math.rint(value)) throw new IllegalStateException("expected a whole number, found " + value);
        return (int) value;
    }

    static Model read(String source) {
        if (source.contains(".mirror(")) throw new IllegalStateException("mirrored boxes are not handled");

        Model model = new Model();
        Map<String, Part> byVariable = new HashMap<>();
        byVariable.put("partdefinition", model.root);
        int boxes = 0;

        Matcher partMatch = PART.matcher(source);
        while (partMatch.find()) {
            Part part = new Part(partMatch.group(3));
            part.parent = byVariable.get(partMatch.group(2));
            if (part.parent == null) throw new IllegalStateException("part " + part.name + " hangs from something unknown");
            part.parent.children.add(part);
            byVariable.put(partMatch.group(1), part);

            int u = 0, v = 0;
            Matcher step = STEP.matcher(partMatch.group(4));
            while (step.find()) {
                String found = step.group();
                if (found.startsWith(".texOffs")) {
                    double[] n = numbers(step.group(1));
                    u = whole(n[0]);
                    v = whole(n[1]);
                } else if (found.startsWith(".addBox")) {
                    double[] n = numbers(step.group(2));
                    if (n.length != 6) throw new IllegalStateException("a box this tool cannot read: " + found);
                    Box box = new Box();
                    box.part = part;
                    box.u = u;
                    box.v = v;
                    box.x = n[0];
                    box.y = n[1];
                    box.z = n[2];
                    box.dx = whole(n[3]);
                    box.dy = whole(n[4]);
                    box.dz = whole(n[5]);
                    if (step.group(3) != null) {
                        double[] grow = numbers(step.group(3));
                        if (grow.length != 1) throw new IllegalStateException("a box this tool cannot read: " + found);
                        box.inflate = grow[0];
                    }
                    part.boxes.add(box);
                    boxes++;
                } else {
                    double[] n = numbers(step.group(5));
                    switch (step.group(4)) {
                        case "offset" -> {
                            part.x = n[0]; part.y = n[1]; part.z = n[2];
                        }
                        case "rotation" -> {
                            part.xRot = n[0]; part.yRot = n[1]; part.zRot = n[2];
                        }
                        case "offsetAndRotation" -> {
                            part.x = n[0]; part.y = n[1]; part.z = n[2];
                            part.xRot = n[3]; part.yRot = n[4]; part.zRot = n[5];
                        }
                        default -> throw new IllegalStateException("a part position this tool cannot read: " + found);
                    }
                }
            }
        }

        // make sure nothing in the file was skipped
        if (model.parts().size() != count(source, ".addOrReplaceChild(")) throw new IllegalStateException("could not read every part");
        if (boxes != count(source, ".addBox(")) throw new IllegalStateException("could not read every box");

        Matcher size = TEXTURE_SIZE.matcher(source);
        if (!size.find()) throw new IllegalStateException("could not find the texture size");
        model.textureWidth = Integer.parseInt(size.group(1));
        model.textureHeight = Integer.parseInt(size.group(2));
        return model;
    }

    // ------------------------------------------------------------------------------------
    // where things are
    // ------------------------------------------------------------------------------------

    // A point of a part, moved to where the part (and the parts above it) put it. This is the
    // model's own space, as the game holds it: y points DOWN and the ground is at y = 24, z is
    // toward the front.
    static double[] place(Part p, double x, double y, double z) {
        for (; p != null && p.parent != null; p = p.parent) {
            double cos, sin, t;

            // the game turns a part around x first, then y, then z
            cos = Math.cos(p.xRot); sin = Math.sin(p.xRot);
            t = y * cos - z * sin; z = y * sin + z * cos; y = t;

            cos = Math.cos(p.yRot); sin = Math.sin(p.yRot);
            t = x * cos + z * sin; z = -x * sin + z * cos; x = t;

            cos = Math.cos(p.zRot); sin = Math.sin(p.zRot);
            t = x * cos - y * sin; y = x * sin + y * cos; x = t;

            x += p.x; y += p.y; z += p.z;
        }
        return new double[]{x, y, z};
    }

    // Where a part's pivot is while nothing is turned: the offsets of it and of the parts above
    // it, added up. (Blockbench measures everything this way, turned or not.)
    static double[] pivot(Part p) {
        double x = 0, y = 0, z = 0;
        for (; p != null && p.parent != null; p = p.parent) {
            x += p.x; y += p.y; z += p.z;
        }
        return new double[]{x, y, z};
    }

    // ------------------------------------------------------------------------------------
    // the six sides of a box and their patches of the texture
    // ------------------------------------------------------------------------------------

    // named after the direction each side faces in the model's own space (Y0 faces up in game)
    enum Face { Y0, Y1, X0, Z0, X1, Z1 }

    // {u, v, width, height} of the side's patch, the way the game lays a box out
    static int[] faceRect(Box b, Face face) {
        return switch (face) {
            case Y0 -> new int[]{b.u + b.dz, b.v, b.dx, b.dz};
            case Y1 -> new int[]{b.u + b.dz + b.dx, b.v, b.dx, b.dz};
            case X0 -> new int[]{b.u, b.v + b.dz, b.dz, b.dy};
            case Z0 -> new int[]{b.u + b.dz, b.v + b.dz, b.dx, b.dy};
            case X1 -> new int[]{b.u + b.dz + b.dx, b.v + b.dz, b.dz, b.dy};
            case Z1 -> new int[]{b.u + b.dz + b.dx + b.dz, b.v + b.dz, b.dx, b.dy};
        };
    }

    // The spot of the box that the texture shows at (s, t) of a side's patch: s runs 0..1 from
    // the patch's left edge to its right, t from its top to its bottom. The spot is measured
    // from the box's corner, in pixels: {0..dx, 0..dy, 0..dz}.
    static double[] faceSpot(Box b, Face face, double s, double t) {
        return switch (face) {
            case Y0 -> new double[]{s * b.dx, 0, (1 - t) * b.dz};
            case Y1 -> new double[]{s * b.dx, b.dy, (1 - t) * b.dz};
            case X0 -> new double[]{0, t * b.dy, (1 - s) * b.dz};
            case Z0 -> new double[]{s * b.dx, t * b.dy, 0};
            case X1 -> new double[]{b.dx, t * b.dy, s * b.dz};
            case Z1 -> new double[]{(1 - s) * b.dx, t * b.dy, b.dz};
        };
    }

    // the other way round: which pixel of a side's patch shows a spot of the box
    static int[] facePixel(Box b, Face face, double[] spot) {
        double s, t;
        switch (face) {
            case Y0, Y1 -> { s = spot[0] / b.dx; t = 1 - spot[2] / b.dz; }
            case X0 -> { s = 1 - spot[2] / b.dz; t = spot[1] / b.dy; }
            case X1 -> { s = spot[2] / b.dz; t = spot[1] / b.dy; }
            case Z0 -> { s = spot[0] / b.dx; t = spot[1] / b.dy; }
            default -> { s = 1 - spot[0] / b.dx; t = spot[1] / b.dy; }
        }
        int[] rect = faceRect(b, face);
        int i = Math.max(0, Math.min(rect[2] - 1, (int) Math.floor(s * rect[2])));
        int j = Math.max(0, Math.min(rect[3] - 1, (int) Math.floor(t * rect[3])));
        return new int[]{rect[0] + i, rect[1] + j};
    }

    // which way a side faces, in the box's own space
    static double[] faceNormal(Face face) {
        return switch (face) {
            case Y0 -> new double[]{0, -1, 0};
            case Y1 -> new double[]{0, 1, 0};
            case X0 -> new double[]{-1, 0, 0};
            case X1 -> new double[]{1, 0, 0};
            case Z0 -> new double[]{0, 0, -1};
            case Z1 -> new double[]{0, 0, 1};
        };
    }

    // ------------------------------------------------------------------------------------
    // changing a model
    //
    // Places are given the way they are thought about: x across (the wheels are at +-6.5), h the
    // height above the ground in pixels, z along the vehicle (the front is +). 16 pixels = 1 block.
    // ------------------------------------------------------------------------------------

    static Part addPart(Part parent, String name, double x, double h, double z) {
        Part p = new Part(name);
        p.parent = parent;
        parent.children.add(p);
        double[] base = pivot(parent);
        p.x = x - base[0];
        p.y = (24.0 - h) - base[1];
        p.z = z - base[2];
        return p;
    }

    // a part that only holds boxes turned around the axle (the x axis) by so many degrees
    static Part addTurned(Part parent, String name, double x, double h, double z, double degrees) {
        Part p = addPart(parent, name, x, h, z);
        p.xRot = Math.toRadians(degrees);
        p.turnedBox = true;
        return p;
    }

    static void remove(Part p) {
        p.parent.children.remove(p);
    }

    // hangs a part from another part, without moving it
    static void moveTo(Part p, Part parent) {
        double[] at = pivot(p);
        p.parent.children.remove(p);
        p.parent = parent;
        parent.children.add(p);
        double[] base = pivot(parent);
        p.x = at[0] - base[0];
        p.y = at[1] - base[1];
        p.z = at[2] - base[2];
    }

    // A new box from corner to corner. Inside a turned part, give the corners as they are
    // before the turn. Boxes given the same uvKey share one patch of the texture.
    static Box addBox(Part part, String label, String paint, String uvKey,
                      double x0, double h0, double z0, double x1, double h1, double z1) {
        double[] base = pivot(part);
        Box b = new Box();
        b.part = part;
        b.label = label;
        b.paint = paint;
        b.uvKey = uvKey;
        b.x = Math.min(x0, x1) - base[0];
        b.y = (24.0 - Math.max(h0, h1)) - base[1];
        b.z = Math.min(z0, z1) - base[2];
        b.dx = whole(Math.rint(Math.abs(x1 - x0) * 1000) / 1000);
        b.dy = whole(Math.rint(Math.abs(h1 - h0) * 1000) / 1000);
        b.dz = whole(Math.rint(Math.abs(z1 - z0) * 1000) / 1000);
        part.boxes.add(b);
        return b;
    }

    // a new box that takes its colours from a box painted in Blockbench, side for side. `shift`
    // is how far into the old box the new one's corner is, in pixels (x, down, z).
    static Box addCopy(Part part, String label, String uvKey, Box from, double shiftX, double shiftY, double shiftZ,
                       double x0, double h0, double z0, double x1, double h1, double z1) {
        Box b = addBox(part, label, null, uvKey, x0, h0, z0, x1, h1, z1);
        b.copyOf = from;
        b.copyShift[0] = shiftX;
        b.copyShift[1] = shiftY;
        b.copyShift[2] = shiftZ;
        return b;
    }

    // a new box that uses, as it is, the patch of the texture of a Blockbench box of the same size
    static Box addTwin(Part part, String label, Box of, double x0, double h0, double z0, double x1, double h1, double z1) {
        Box b = addBox(part, label, null, null, x0, h0, z0, x1, h1, z1);
        if (b.dx != of.dx || b.dy != of.dy || b.dz != of.dz) throw new IllegalStateException("a twin has to be the same size");
        b.u = of.u;
        b.v = of.v;
        return b;
    }

    // the one box of a part that has this size
    static Box boxOf(Part part, int dx, int dy, int dz) {
        Box found = null;
        for (Box b : part.boxes) {
            if (b.dx != dx || b.dy != dy || b.dz != dz) continue;
            if (found != null) throw new IllegalStateException(part.name + " has more than one box of that size");
            found = b;
        }
        if (found == null) throw new IllegalStateException(part.name + " has no box of that size");
        return found;
    }

    // ------------------------------------------------------------------------------------
    // wheels
    //
    // A wheel is an octagon. For the pieces of an octagon to meet at its corners, a flat side
    // has to be 0.414 times as long as the wheel is across. Boxes are whole pixels, so each one
    // is made a little bigger or smaller all round ("inflate" in Blockbench) to get there.
    // ------------------------------------------------------------------------------------

    static final double OCTAGON = Math.tan(Math.toRadians(22.5));   // 0.414
    static final double RAIL_TOP = 3.0;
    static final double WHEEL_X = 6.5;     // the middle of a wheel, from the middle of the track

    // the wheels drawn in Blockbench: a rim of eight boxes 4 long, which meet exactly
    static final double BIG_WHEEL = 2.0 / OCTAGON;            // radius 4.83
    static final double BIG_AXLE_H = RAIL_TOP + BIG_WHEEL;    // 7.83
    static final double BIG_FLANGE_X = 5.4;                   // just inside the wheel's inner face, at 5.5

    // The new small wheels: 6 pixels across, and solid. Their flat sides have to be 2.485 long,
    // so a box 2 long is grown by 0.243, which makes the wheel 1.485 thick, from 5.757 to 7.243.
    static final double SMALL_WHEEL = 3.0;
    static final double SMALL_AXLE_H = RAIL_TOP + SMALL_WHEEL;     // 6
    static final double GROW_2 = SMALL_WHEEL * OCTAGON - 1.0;      // +0.243
    static final double SMALL_FLANGE_X = 5.65;                     // just inside the wheel's inner face

    // The flange: a flat ring on the inner face of a wheel, a little bigger than the wheel. It
    // is made the way a solid wheel is - four strips crossed like an asterisk, which make an
    // octagon - but the strips are boxes with no thickness, and only their two ends are painted,
    // which leaves the middle of the wheel open.
    //
    // This adds one of the four strips: `across` is how big the flange is from side to side,
    // `wide` how wide the strip is. A strip cannot be grown or shrunk like the pieces of a
    // wheel, because that would give it a thickness, so its size has to be right in whole
    // pixels: 12 by 5 (for the big wheels) and 7 by 3 (for the small ones) are within a tenth
    // of a pixel of 0.414. The sizes in between are not, and leave notched corners.
    static Box addFlangeStrip(Part holder, double x, double axleH, double z, int across, int wide, double wheelRadius, String uvKey) {
        Box b = addBox(holder, "flange", "flange", uvKey,
                x, axleH - across / 2.0, z - wide / 2.0, x, axleH + across / 2.0, z + wide / 2.0);
        b.ring = wheelRadius - 0.5;
        return b;
    }

    // The dark web in the middle of a solid wheel's outer face is made the same way: four flat
    // strips crossed like an asterisk, painted all over, which together are one clean octagon
    // inside the rim. (Painted on the blocks of the wheel themselves it could only be a
    // rectangle on each block, and the corners of the rectangles stuck out past each other.)
    // For the small wheels the strips are 5 by 2, which leaves a rim half a pixel wide.
    // (It stands as far off the wheel's outer face as a flange does off the inner one. Nearer
    // than that, the two flicker when they are seen from far away.)
    static final double SMALL_WEB_X = WHEEL_X + 0.5 + GROW_2 + 0.18;

    // `side` is which side of the car the wheel is on (1 or -1), and `number` which of the
    // wheel's four strips this is (0 to 3). Unlike a flange's, these strips have a grit, each
    // its own, so they cannot lie in one plane: each is a hair further out than the last.
    static final double WEB_STEP = 0.02;

    static Box addWebStrip(Part holder, int side, int number, double axleH, double z) {
        double x = side * (SMALL_WEB_X + WEB_STEP * number);
        return addBox(holder, "web", "web", "web" + number, x, axleH - 2.5, z - 1.0, x, axleH + 2.5, z + 1.0);
    }

    // a whole flange in a group of its own: one strip in the group, three in turned parts
    // named <turnedName><number>. returns the next free number.
    static int addFlange(Part group, String turnedName, int number, double x, double axleH, double z,
                         int across, int wide, double wheelRadius, String uvKey) {
        double[] at = pivot(group);
        double[] angles = {0.0, -90.0, 45.0, -45.0};
        for (int k = 0; k < 4; k++) {
            Part holder = k == 0 ? group : addTurned(group, turnedName + (number++), at[0], 24.0 - at[1], at[2], angles[k]);
            addFlangeStrip(holder, x, axleH, z, across, wide, wheelRadius, uvKey);
        }
        return number;
    }

    // ------------------------------------------------------------------------------------
    // painting the new boxes
    // ------------------------------------------------------------------------------------

    static final int CLEAR = 0x00000000;

    static double noise(int a, int b) {
        long h = a * 374761393L + b * 668265263L + 20240417L * 2147483647L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65535.0;
    }

    // the same with a slight grit, for wheels: a pixel here and there is a shade lighter or darker
    static int grit(Model m, int level, int u, int v) {
        double roll = noise(u * 31 + 7, v * 17 + 3);
        return tone(m, level + (roll < 0.18 ? -1 : (roll > 0.80 ? 1 : 0)), u, v);
    }

    // a shade of the model's iron (0 = lightest) with the fine grain the Blockbench painting has
    static int tone(Model m, int level, int u, int v) {
        int rgb = m.palette[Math.max(0, Math.min(m.palette.length - 1, level))];
        int grain = (int) Math.round((noise(u, v) - 0.5) * 7.0);
        int r = Math.max(0, Math.min(255, ((rgb >> 16) & 0xFF) + grain));
        int g = Math.max(0, Math.min(255, ((rgb >> 8) & 0xFF) + grain));
        int b = Math.max(0, Math.min(255, (rgb & 0xFF) + grain));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // The side frame of an ore car bogie, seen from the side, one letter per pixel: an arch bar
    // truck. '.' is a hole, to see the wheels through. The axle boxes (J) and the springs (S)
    // are boxes of their own in front of it.
    static final String[] FRAME = {
            ".....hhhhhh.....",
            "...hhh#SS#hhh...",
            "..JJJ.#SS#.JJJ..",
            "..JJJ.#SS#.JJJ..",
            "..JJJ######JJJ..",
            "....dddddddd....",
    };

    // The colour of one pixel of a new box.
    //   spot   where the pixel is on the box, in pixels from its corner {across x, down, along z}
    //   u, v   where the pixel is on the texture (only used to vary the grain)
    static int paint(Model m, Box b, Face face, double[] spot, int u, int v) {
        boolean side = face == Face.X0 || face == Face.X1;
        boolean end = face == Face.Z0 || face == Face.Z1;
        boolean top = face == Face.Y0;
        int col = (int) Math.floor(spot[2]);   // along the vehicle
        int row = (int) Math.floor(spot[1]);   // down
        int across = (int) Math.floor(spot[0]);

        switch (b.paint) {
            case "flange": {
                // one strip of a flange: only its two ends are there. The four strips of a
                // flange lie in one plane, on top of each other, so they are one flat colour
                // with no grain: whichever of them the game draws, the pixel is the same.
                double fromAxle = Math.abs(spot[1] - b.dy / 2.0);
                return side && fromAxle >= b.ring ? 0xFF000000 | m.palette[3] : CLEAR;
            }

            case "web": {
                // One strip of the dark web of a solid wheel. A flat box has two faces in the
                // same place, so the grit goes by where the pixel is on the strip, not where
                // it is on the texture: both faces come out the same.
                if (!side) return CLEAR;
                int number = b.uvKey.charAt(b.uvKey.length() - 1) - '0';
                return grit(m, 5, col + 40 * number, row + 200);
            }

            case "disc_up":
            case "disc_down": {
                // One of the eight blocks of a solid wheel, which reach from the axle to the
                // rim. Its flat faces are the colour of the rim all over: the dark web in the
                // middle of the wheel is a flat octagon of its own (see addWebStrip).
                // (They have no grit: the eight blocks lie on top of each other there.)
                if (side) return tone(m, 3, u, v);
                return grit(m, end ? 4 : 2, u, v);             // the tread that runs on the rail
            }

            case "plate": {
                // The band of riveted iron plate round the bottom of the ore car's tub, on a
                // long thin box: a lip along the top, a row of rivets under it and another
                // along the bottom, and on the long sides a strap over each joint between two
                // plates. It is drawn outward from the middle, so that both halves match.
                int length = side ? b.dz : (end ? b.dx : 0);
                if (length <= 1) return tone(m, top ? 3 : 5, u, v);   // its thin faces

                int along = side ? col : across;
                int fromMiddle = along >= length / 2 ? along - length / 2 : length / 2 - 1 - along;
                boolean strap = length > 20 && fromMiddle % 8 == 4;
                boolean rivet = fromMiddle % 4 == 2;

                if (row == 0) return tone(m, 1, u, v);                                  // the lip
                if (row == b.dy - 1) return tone(m, rivet ? 1 : (strap ? 3 : 4), u, v);  // in shadow
                if (row == 1 && rivet) return tone(m, 0, u, v);
                return tone(m, strap ? 2 : 3, u, v);
            }

            case "frame": {
                String[] frame = b.dz == FRAME[0].length() ? FRAME : TENDER_FRAME;
                char c;
                if (side) c = frame[row].charAt(col);
                else if (end) c = '.';
                else c = frame[top ? 0 : frame.length - 1].charAt(col);
                return switch (c) {
                    case '.' -> CLEAR;
                    case 'h' -> tone(m, 0, u, v);
                    case 'd' -> tone(m, 2, u, v);
                    case 'J', 'S' -> tone(m, 5, u, v);
                    default -> tone(m, 1, u, v);
                };
            }

            case "journal": {
                // an axle box: a lid with a bolt in the middle
                if (side) return tone(m, row == 1 && col == 1 ? 5 : (row == 2 ? 1 : 0), u, v);
                return tone(m, top ? 0 : 2, u, v);
            }

            case "spring": {
                // coils
                if (top || face == Face.Y1) return tone(m, 4, u, v);
                return tone(m, row % 2 == 0 ? 0 : 5, u, v);
            }

            case "bolster":
                return tone(m, side ? 2 : (top ? 3 : 4), u, v);

            case "sill": {
                // the beam under the floor, with a rivet now and then
                if (side && row == 0 && col % 6 == 3) return tone(m, 1, u, v);
                return tone(m, top || face == Face.Y1 ? 5 : 4, u, v);
            }

            case "draft": {
                // the box the coupler comes out of
                if (end) {
                    boolean edge = across == 0 || across == b.dx - 1 || row == 0;
                    return tone(m, edge ? 1 : 4, u, v);
                }
                return tone(m, side ? 3 : (top ? 3 : 5), u, v);
            }

            case "fire":
                return face == Face.Z0 ? firePixel(m, b, across, row) : CLEAR;

            case "tenderside": {
                // the outer face is the cab's side, made longer; the inner one is the bunker's
                int out = b.uvKey.endsWith("-1") ? -1 : 1;
                if (side && (face == Face.X1) == (out > 0)) {
                    // (counted from the left edge of the face, as someone standing in front of
                    // it sees it, so that the lettering reads the same on both sides)
                    int i = face == Face.X1 ? col : b.dz - 1 - col;
                    return cabPaint(m, i, row, b.dz, 2, true);
                }
                if (side) return bunkerPaint(m, col, row, b.dy, u, v);
                return cabPaint(m, 0, top ? 0 : (end ? row : 11), 36, 2, false);
            }

            case "tenderrear":
                // (the ends of the side walls are beside it: with them its frame has two pixels
                // of red outside it as well)
                if (face == Face.Z0) return riveted(cabPaint(m, across, row, b.dx, 1, false), across == 0 || across == b.dx - 1, row);
                if (face == Face.Z1) return bunkerPaint(m, across, row, b.dy, u, v);
                return cabPaint(m, 0, top ? 0 : 11, 36, 2, false);

            case "tenderfront":
                // plain, like the ends of the cab, with a row of rivets down each side
                if (face == Face.Z0) return bunkerPaint(m, across, row, b.dy, u, v);
                return riveted(cabRed(m, u, v), end && ((b.uvKey.equals("frontleft") && across == 0)
                        || (b.uvKey.equals("frontright") && across == b.dx - 1)), row);

            case "bunker":
                return bunkerPaint(m, end ? across : col, row, b.dy, u, v);

            case "deck": {
                // iron plates with a joint across them now and then, and a rivet at each side of it
                if (!top) return bunkerPaint(m, across, row, 12, u, v);
                int joint = Math.floorMod(col, 7);
                if (joint == 3) return tone(m, 3, u, v);
                if (joint == 4 && across % 4 == 1) return tone(m, 0, u, v);
                return tone(m, across == 0 || across == b.dx - 1 ? 3 : 2, u, v);
            }

            case "hatch": {
                // a ring of bolts round the lid of the water tank
                if (!top) return tone(m, 4, u, v);
                boolean edge = across == 0 || across == b.dx - 1 || col == 0 || col == b.dz - 1;
                return tone(m, edge ? ((across + col) % 2 == 0 ? 1 : 3) : 4, u, v);
            }

            case "hatchlid":
                return tone(m, top ? 1 : 3, u, v);

            case "coalplate":
                return coalPlate(m, face, side ? col : across, row, u, v);

            case "chute":
                return grit(m, top ? 4 : 2, u, v);

            case "tendersill": {
                // a deep beam: a lip along the top and the bottom, and a rivet now and then
                if (!side) return tone(m, end ? 4 : 5, u, v);
                if (row == 0 || row == b.dy - 1) return tone(m, row == 0 ? 3 : 4, u, v);
                return tone(m, col % 5 == 2 ? 2 : 4, u, v);
            }

            case "axle":
                return grit(m, end || side ? 3 : 4, u, v);

            case "coupler":
            case "knuckle": {
                // Where the pixel is on its coupler, the way coupler.txt measures it: the rear
                // coupler is the front one turned half round. (The spot is nudged just inside
                // the box, so that a pixel of a side counts as part of the row it is drawn in.)
                int out = b.part.name.equals("couplerback") ? -1 : 1;
                double sx = Math.max(1.0e-4, Math.min(b.dx - 1.0e-4, spot[0]));
                double sy = Math.max(1.0e-4, Math.min(b.dy - 1.0e-4, spot[1]));
                double sz = Math.max(1.0e-4, Math.min(b.dz - 1.0e-4, spot[2]));
                double[] pin = pivot(b.part);
                return couplerColour(b.paint, top ? "top" : (face == Face.Y1 ? "under" : (end ? "end" : "side")),
                        out * (pin[0] + b.x + sx), 24.0 - (pin[1] + b.y + sy), out * (b.z + sz) - COUPLER_REACH);
            }

            default:
                return 0xFFFF00FF;
        }
    }

    // the iron of the bunker's walls, inside: dark, with a rib now and then, blacker toward the
    // floor from the coal that has lain there
    static int bunkerPaint(Model m, int along, int row, int height, int u, int v) {
        int level = along % 5 == 2 ? 4 : 5;
        int argb = tone(m, level, u, v);
        double soot = 0.80 - 0.35 * row / height;
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) out = (out << 8) | (int) (((argb >> shift) & 0xFF) * soot);
        return 0xFF000000 | out;
    }

    // gives every new box a patch in the empty part of the texture, and paints it
    static void paintNewBoxes(Model m) {
        Map<String, Box> first = new LinkedHashMap<>();
        for (Box b : m.boxes()) {
            if (b.uvKey == null) continue;
            Box seen = first.putIfAbsent(b.uvKey, b);
            if (seen != null && (seen.dx != b.dx || seen.dy != b.dy || seen.dz != b.dz)) {
                throw new IllegalStateException("boxes sharing '" + b.uvKey + "' must be the same size");
            }
        }

        // tallest first, in rows, through the empty areas one after the other
        List<Box> order = new ArrayList<>(first.values());
        order.sort((a, b) -> Integer.compare(b.dz + b.dy, a.dz + a.dy));
        int area = 0, u = 0, v = 0, rowHeight = 0;
        for (Box b : order) {
            int w = 2 * (b.dx + b.dz), h = b.dz + b.dy;
            while (true) {
                if (area >= m.free.size()) throw new IllegalStateException("the texture has no room left for '" + b.uvKey + "'");
                int[] rect = m.free.get(area);
                if (u + w > rect[2]) {
                    u = 0;
                    v += rowHeight + 1;
                    rowHeight = 0;
                }
                if (w <= rect[2] && v + h <= rect[3]) {
                    b.u = rect[0] + u;
                    b.v = rect[1] + v;
                    u += w + 1;
                    rowHeight = Math.max(rowHeight, h);
                    break;
                }
                area++;
                u = 0;
                v = 0;
                rowHeight = 0;
            }
        }
        for (Box b : m.boxes()) {
            if (b.uvKey == null) continue;
            b.u = first.get(b.uvKey).u;
            b.v = first.get(b.uvKey).v;
        }

        for (Box b : order) {
            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);
                for (int j = 0; j < rect[3]; j++) {
                    for (int i = 0; i < rect[2]; i++) {
                        if ((m.texture.getRGB(rect[0] + i, rect[1] + j) >>> 24) != 0) {
                            throw new IllegalStateException("'" + b.uvKey + "' would be painted over something at " + (rect[0] + i) + ", " + (rect[1] + j));
                        }
                        double[] spot = faceSpot(b, face, (i + 0.5) / rect[2], (j + 0.5) / rect[3]);
                        int colour;
                        if (b.copyOf != null) {
                            for (int k = 0; k < 3; k++) spot[k] += b.copyShift[k];
                            if (b.copyRows != null) spot[1] = b.copyRows[Math.max(0, Math.min(b.dy - 1, (int) Math.floor(spot[1])))] + 0.5;
                            if (b.copyColumns != null) spot[2] = b.copyColumns[Math.max(0, Math.min(b.dz - 1, (int) Math.floor(spot[2])))] + 0.5;
                            int[] pixel = facePixel(b.copyOf, face, spot);
                            colour = (m.paintedLike != null ? m.paintedLike : m).texture.getRGB(pixel[0], pixel[1]);
                        } else {
                            colour = paint(m, b, face, spot, rect[0] + i, rect[1] + j);
                        }
                        PAINTED.add(new int[]{rect[0] + i, rect[1] + j, colour});
                    }
                }
            }
        }
        // (painted in one go at the end, so that copying never reads something just painted)
        for (int[] pixel : PAINTED) m.texture.setRGB(pixel[0], pixel[1], pixel[2]);
        PAINTED.clear();
    }

    static final List<int[]> PAINTED = new ArrayList<>();

    // Finds the empty part of a texture: everything to the right of, and everything below, the
    // patches of the Blockbench boxes.
    static void findFreeAreas(Model m) {
        int right = 0, bottom = 0;
        for (Box b : m.boxes()) {
            right = Math.max(right, b.u + 2 * (b.dx + b.dz));
            bottom = Math.max(bottom, b.v + b.dz + b.dy);
        }
        for (int y = 0; y < m.textureHeight; y++) {
            for (int x = 0; x < m.textureWidth; x++) {
                if ((m.texture.getRGB(x, y) >>> 24) == 0) continue;
                right = Math.max(right, x + 1);
                bottom = Math.max(bottom, y + 1);
            }
        }
        right += 2;
        bottom += 2;
        m.free.add(new int[]{0, bottom, m.textureWidth, m.textureHeight - bottom});
        m.free.add(new int[]{right, 0, m.textureWidth - right, bottom - 1});
    }

    // ------------------------------------------------------------------------------------
    // the Java file the game loads
    // ------------------------------------------------------------------------------------

    static String num(double value) {
        double rounded = Math.rint(value * 10000.0) / 10000.0;
        if (rounded == 0.0) rounded = 0.0;   // no "-0.0"
        if (rounded == Math.rint(rounded)) return String.format(Locale.ROOT, "%.1fF", rounded);
        String text = String.format(Locale.ROOT, "%.4f", rounded);
        while (text.endsWith("0")) text = text.substring(0, text.length() - 1);
        return text + "F";
    }

    static void writePartJava(StringBuilder out, Part p, String parentVariable) {
        StringBuilder cubes = new StringBuilder("CubeListBuilder.create()");
        for (Box b : p.boxes) {
            cubes.append(p.boxes.size() > 1 ? "\n\t\t\t\t" : "")
                    .append(".texOffs(").append(b.u).append(", ").append(b.v).append(")")
                    .append(".addBox(")
                    .append(num(b.x)).append(", ").append(num(b.y)).append(", ").append(num(b.z)).append(", ")
                    .append(num(b.dx)).append(", ").append(num(b.dy)).append(", ").append(num(b.dz))
                    .append(", new CubeDeformation(").append(num(b.inflate)).append("))");
        }

        boolean turned = p.xRot != 0.0 || p.yRot != 0.0 || p.zRot != 0.0;
        String pose = turned
                ? "PartPose.offsetAndRotation(" + num(p.x) + ", " + num(p.y) + ", " + num(p.z) + ", " + num(p.xRot) + ", " + num(p.yRot) + ", " + num(p.zRot) + ")"
                : "PartPose.offset(" + num(p.x) + ", " + num(p.y) + ", " + num(p.z) + ")";

        out.append("\t\tPartDefinition ").append(p.name).append(" = ").append(parentVariable)
                .append(".addOrReplaceChild(\"").append(p.name).append("\", ").append(cubes)
                .append(p.boxes.size() > 1 ? ",\n\t\t\t\t" : ", ").append(pose).append(");\n\n");

        for (Part child : p.children) writePartJava(out, child, p.name);
    }

    // `numbers` is the block of constants the model and the vehicle classes read
    static String partsJava(Model m, String className, String what, String modelClass, String numbers) {
        Set<String> names = new HashSet<>();
        for (Part p : m.parts()) {
            if (!names.add(p.name)) throw new IllegalStateException("two parts are called " + p.name);
        }

        StringBuilder out = new StringBuilder();
        out.append("package com.ashenlight.ashenrail;\n\n");
        out.append("import net.minecraft.client.model.geom.PartPose;\n");
        out.append("import net.minecraft.client.model.geom.builders.CubeDeformation;\n");
        out.append("import net.minecraft.client.model.geom.builders.CubeListBuilder;\n");
        out.append("import net.minecraft.client.model.geom.builders.LayerDefinition;\n");
        out.append("import net.minecraft.client.model.geom.builders.MeshDefinition;\n");
        out.append("import net.minecraft.client.model.geom.builders.PartDefinition;\n\n");
        out.append("// The boxes that make up ").append(what).append(".\n");
        out.append("//\n");
        out.append("// THIS FILE IS WRITTEN BY model_tools/RollingStockBuilder.java, which starts from the model\n");
        out.append("// drawn in Blockbench (kept in model_tools/blockbench) and changes it. Change the shape\n");
        out.append("// there and run it again, because anything edited here is overwritten. How the model\n");
        out.append("// moves is in ").append(modelClass).append(".java, which the tool never touches.\n");
        out.append("public class ").append(className).append(" {\n");
        out.append(numbers).append("\n");
        out.append("\tpublic static LayerDefinition createBodyLayer() {\n");
        out.append("\t\tMeshDefinition meshdefinition = new MeshDefinition();\n");
        out.append("\t\tPartDefinition partdefinition = meshdefinition.getRoot();\n\n");
        for (Part child : m.root.children) writePartJava(out, child, "partdefinition");
        out.append("\t\treturn LayerDefinition.create(meshdefinition, ").append(m.textureWidth).append(", ").append(m.textureHeight).append(");\n");
        out.append("\t}\n");
        out.append("}\n");
        return out.toString();
    }

    // reads the written file back and makes sure it says what the model says
    static void checkJava(Model m, String java) {
        Model again = read(java);
        List<Part> a = m.parts(), b = again.parts();
        if (a.size() != b.size()) throw new IllegalStateException("the written file has a different number of parts");
        for (int i = 0; i < a.size(); i++) {
            Part p = a.get(i), q = b.get(i);
            boolean same = p.name.equals(q.name) && p.parent.name.equals(q.parent.name) && p.boxes.size() == q.boxes.size()
                    && near(new double[]{p.x, p.y, p.z, p.xRot, p.yRot, p.zRot}, new double[]{q.x, q.y, q.z, q.xRot, q.yRot, q.zRot}, 1.0e-4);
            for (int k = 0; same && k < p.boxes.size(); k++) {
                Box c = p.boxes.get(k), d = q.boxes.get(k);
                same = c.u == d.u && c.v == d.v && c.dx == d.dx && c.dy == d.dy && c.dz == d.dz
                        && near(new double[]{c.x, c.y, c.z, c.inflate}, new double[]{d.x, d.y, d.z, d.inflate}, 1.0e-4);
            }
            if (!same) throw new IllegalStateException("the written file differs from the model at part " + p.name);
        }
    }

    static boolean near(double[] a, double[] b, double within) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - b[i]) > within) return false;
        return true;
    }

    // ------------------------------------------------------------------------------------
    // JSON, which is what a .bbmodel file is
    // ------------------------------------------------------------------------------------

    static final class Json {
        final String text;
        int at;

        Json(String text) {
            this.text = text;
        }

        static Object parse(String text) {
            Json json = new Json(text);
            Object value = json.value();
            json.space();
            if (json.at != text.length()) throw new IllegalStateException("something is left over after the JSON");
            return value;
        }

        void space() {
            while (this.at < this.text.length() && Character.isWhitespace(this.text.charAt(this.at))) this.at++;
        }

        Object value() {
            space();
            char c = this.text.charAt(this.at);
            if (c == '{') {
                Map<String, Object> map = new LinkedHashMap<>();
                this.at++;
                space();
                if (this.text.charAt(this.at) == '}') {
                    this.at++;
                    return map;
                }
                while (true) {
                    space();
                    String key = string();
                    space();
                    expect(':');
                    map.put(key, value());
                    space();
                    if (this.text.charAt(this.at) == ',') {
                        this.at++;
                        continue;
                    }
                    expect('}');
                    return map;
                }
            }
            if (c == '[') {
                List<Object> list = new ArrayList<>();
                this.at++;
                space();
                if (this.text.charAt(this.at) == ']') {
                    this.at++;
                    return list;
                }
                while (true) {
                    list.add(value());
                    space();
                    if (this.text.charAt(this.at) == ',') {
                        this.at++;
                        continue;
                    }
                    expect(']');
                    return list;
                }
            }
            if (c == '"') return string();
            if (this.text.startsWith("true", this.at)) {
                this.at += 4;
                return Boolean.TRUE;
            }
            if (this.text.startsWith("false", this.at)) {
                this.at += 5;
                return Boolean.FALSE;
            }
            if (this.text.startsWith("null", this.at)) {
                this.at += 4;
                return null;
            }
            int start = this.at;
            while (this.at < this.text.length() && "+-0123456789.eE".indexOf(this.text.charAt(this.at)) >= 0) this.at++;
            return Double.parseDouble(this.text.substring(start, this.at));
        }

        void expect(char c) {
            if (this.text.charAt(this.at) != c) throw new IllegalStateException("expected " + c + " at " + this.at);
            this.at++;
        }

        String string() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (true) {
                char c = this.text.charAt(this.at++);
                if (c == '"') return out.toString();
                if (c != '\\') {
                    out.append(c);
                    continue;
                }
                char e = this.text.charAt(this.at++);
                switch (e) {
                    case 'n' -> out.append('\n');
                    case 't' -> out.append('\t');
                    case 'r' -> out.append('\r');
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'u' -> {
                        out.append((char) Integer.parseInt(this.text.substring(this.at, this.at + 4), 16));
                        this.at += 4;
                    }
                    default -> out.append(e);
                }
            }
        }

        static void write(StringBuilder out, Object value) {
            if (value instanceof Map<?, ?> map) {
                out.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (!first) out.append(',');
                    first = false;
                    write(out, entry.getKey().toString());
                    out.append(':');
                    write(out, entry.getValue());
                }
                out.append('}');
            } else if (value instanceof List<?> list) {
                out.append('[');
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) out.append(',');
                    write(out, list.get(i));
                }
                out.append(']');
            } else if (value instanceof String text) {
                out.append('"');
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    switch (c) {
                        case '"' -> out.append("\\\"");
                        case '\\' -> out.append("\\\\");
                        case '\n' -> out.append("\\n");
                        case '\t' -> out.append("\\t");
                        case '\r' -> out.append("\\r");
                        default -> {
                            if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                            else out.append(c);
                        }
                    }
                }
                out.append('"');
            } else if (value instanceof Double number) {
                if (number == Math.rint(number) && Math.abs(number) < 1.0e15) out.append((long) (double) number);
                else out.append(number);
            } else {
                out.append(value);   // true, false, null, whole numbers
            }
        }

        @SuppressWarnings("unchecked")
        static Object copy(Object value) {
            if (value instanceof Map<?, ?> map) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<String, Object> entry : ((Map<String, Object>) map).entrySet()) out.put(entry.getKey(), copy(entry.getValue()));
                return out;
            }
            if (value instanceof List<?> list) {
                List<Object> out = new ArrayList<>();
                for (Object item : list) out.add(copy(item));
                return out;
            }
            return value;
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Object value) {
        return (List<Object>) value;
    }

    static double[] doubles(Object value) {
        if (value == null) return new double[]{0, 0, 0};
        List<Object> items = list(value);
        double[] out = new double[items.size()];
        for (int i = 0; i < out.length; i++) out[i] = (Double) items.get(i);
        return out;
    }

    static List<Object> rounded(double... values) {
        List<Object> out = new ArrayList<>();
        for (double value : values) {
            double r = Math.rint(value * 100000.0) / 100000.0;
            out.add(r == 0.0 ? 0.0 : r);
        }
        return out;
    }

    // ------------------------------------------------------------------------------------
    // the Blockbench file
    //
    // Blockbench looks at a model from the other side: x is flipped, y points up from the
    // ground, and turns around x and y run the other way.
    // ------------------------------------------------------------------------------------

    // {from x, y, z, to x, y, z} of a box, as Blockbench keeps it
    static double[] bbFromTo(Box b) {
        double[] base = pivot(b.part);
        double x0 = base[0] + b.x, y0 = base[1] + b.y, z0 = base[2] + b.z;
        return new double[]{-(x0 + b.dx), 24.0 - (y0 + b.dy), z0, -x0, 24.0 - y0, z0 + b.dz};
    }

    static double[] bbOrigin(Part p) {
        double[] at = pivot(p);
        return new double[]{-at[0], 24.0 - at[1], at[2]};
    }

    static double[] bbRotation(Part p) {
        return new double[]{-Math.toDegrees(p.xRot), -Math.toDegrees(p.yRot), Math.toDegrees(p.zRot)};
    }

    // where each side of a box is on the texture, as Blockbench writes it
    static Map<String, Object> bbFaces(Box b) {
        int u = b.u, v = b.v, dx = b.dx, dy = b.dy, dz = b.dz;
        Map<String, Object> faces = new LinkedHashMap<>();
        faces.put("north", bbFace(u + dz, v + dz, u + dz + dx, v + dz + dy));
        faces.put("east", bbFace(u, v + dz, u + dz, v + dz + dy));
        faces.put("south", bbFace(u + dz + dx + dz, v + dz, u + dz + dx + dz + dx, v + dz + dy));
        faces.put("west", bbFace(u + dz + dx, v + dz, u + dz + dx + dz, v + dz + dy));
        faces.put("up", bbFace(u + dz + dx, v + dz, u + dz, v));
        faces.put("down", bbFace(u + dz + dx + dx, v, u + dz + dx, v + dz));
        return faces;
    }

    static Map<String, Object> bbFace(double u0, double v0, double u1, double v1) {
        Map<String, Object> face = new LinkedHashMap<>();
        face.put("uv", rounded(u0, v0, u1, v1));
        face.put("texture", 0.0);
        return face;
    }

    // Finds, for every part and box read from the exported class, the group and the cube it
    // came from in the Blockbench file. This also proves that this tool turns its numbers into
    // Blockbench's the right way: every one of them has to match.
    static void matchBlockbench(Model m, Map<String, Object> file) {
        List<Object> groups = list(file.get("groups")), elements = list(file.get("elements"));
        Set<Object> usedGroups = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Object> usedElements = Collections.newSetFromMap(new IdentityHashMap<>());

        for (Part p : m.parts()) {
            for (Object o : groups) {
                Map<String, Object> group = map(o);
                if (usedGroups.contains(group) || !p.name.equals(group.get("name"))) continue;
                if (!near(doubles(group.get("origin")), bbOrigin(p), 0.002)) continue;
                if (!near(doubles(group.get("rotation")), bbRotation(p), 0.02)) continue;
                p.source = group;
                usedGroups.add(group);
                break;
            }
            if (p.source == null) {
                if (!p.children.isEmpty()) throw new IllegalStateException("part " + p.name + " is not in the Blockbench file");
                p.turnedBox = true;
            }
        }

        for (Box b : m.boxes()) {
            double[] fromTo = bbFromTo(b);
            for (Object o : elements) {
                Map<String, Object> cube = map(o);
                if (usedElements.contains(cube)) continue;
                double[] uv = cube.get("uv_offset") == null ? new double[]{0, 0} : doubles(cube.get("uv_offset"));   // left out when it is 0, 0
                if (!near(uv, new double[]{b.u, b.v}, 0.0)) continue;
                double[] cubeFromTo = new double[6];
                System.arraycopy(doubles(cube.get("from")), 0, cubeFromTo, 0, 3);
                System.arraycopy(doubles(cube.get("to")), 0, cubeFromTo, 3, 3);
                if (!near(cubeFromTo, fromTo, 0.002)) continue;
                double inflate = cube.get("inflate") == null ? 0.0 : (Double) cube.get("inflate");
                if (Math.abs(inflate - b.inflate) > 1.0e-4) continue;
                if (b.part.turnedBox) {
                    double[] turn = bbRotation(b.part);
                    if (!near(doubles(cube.get("rotation")), turn, 0.02)) continue;
                    // The box turns round the same line as its part. (Blockbench puts boxes
                    // with the same turn in one part even when their pivots differ, as long
                    // as they only differ along the axis they turn round.)
                    double[] pivot = doubles(cube.get("origin")), partPivot = bbOrigin(b.part);
                    boolean sameLine = true;
                    for (int axis = 0; axis < 3; axis++) {
                        if (Math.abs(pivot[axis] - partPivot[axis]) <= 0.002) continue;
                        for (int other = 0; other < 3; other++) {
                            if (other != axis && Math.abs(turn[other]) > 0.02) sameLine = false;
                        }
                    }
                    if (!sameLine) continue;
                } else if (!near(doubles(cube.get("rotation")), new double[]{0, 0, 0}, 0.0)) {
                    continue;
                }
                if (!Json.copy(cube.get("faces")).equals(bbFaces(b))) continue;
                b.source = cube;
                b.label = (String) cube.get("name");
                usedElements.add(cube);
                break;
            }
            if (b.source == null) throw new IllegalStateException("a box of " + b.part.name + " is not in the Blockbench file");
        }

        if (usedGroups.size() != groups.size() || usedElements.size() != elements.size()) {
            throw new IllegalStateException("the Blockbench file holds something the exported class does not");
        }
    }

    static String uuid(Model m, String what) {
        return UUID.nameUUIDFromBytes(("ashenrail-" + m.id + "-" + what).getBytes(StandardCharsets.UTF_8)).toString();
    }

    static final class BlockbenchWriter {
        final Model m;
        final Map<String, Object> original;
        final Map<String, Object> cubeTemplate, groupTemplate;
        final Map<String, Boolean> open = new HashMap<>();
        final List<Object> elements = new ArrayList<>(), groups = new ArrayList<>();
        int made;

        BlockbenchWriter(Model m, Map<String, Object> original) {
            this.m = m;
            this.original = original;
            this.cubeTemplate = map(list(original.get("elements")).get(0));
            this.groupTemplate = map(list(original.get("groups")).get(0));
            remember(list(original.get("outliner")));
        }

        // which groups were folded open in the outliner
        void remember(List<Object> nodes) {
            for (Object node : nodes) {
                if (!(node instanceof Map<?, ?>)) continue;
                this.open.put((String) map(node).get("uuid"), (Boolean) map(node).get("isOpen"));
                remember(list(map(node).get("children")));
            }
        }

        String cube(Box b) {
            Map<String, Object> cube = map(Json.copy(b.source != null ? b.source : this.cubeTemplate));
            double[] fromTo = bbFromTo(b);
            Part part = b.part;
            Part group = part.turnedBox ? part.parent : part;

            if (b.source == null) {
                cube.put("name", b.label);
                cube.put("uuid", uuid(this.m, "cube-" + (this.made++)));
                cube.put("color", (double) (this.made % 8));
                cube.put("from", rounded(fromTo[0], fromTo[1], fromTo[2]));
                cube.put("to", rounded(fromTo[3], fromTo[4], fromTo[5]));
                cube.put("origin", rounded(bbOrigin(part.turnedBox ? part : group)));
            } else {
                // a box from Blockbench keeps everything it had there, unless it has moved
                double[] was = doubles(b.source.get("from"));
                double[] move = {fromTo[0] - was[0], fromTo[1] - was[1], fromTo[2] - was[2]};
                if (!near(move, new double[]{0, 0, 0}, 0.002)) {
                    double[] origin = doubles(b.source.get("origin"));
                    cube.put("from", rounded(fromTo[0], fromTo[1], fromTo[2]));
                    cube.put("to", rounded(fromTo[3], fromTo[4], fromTo[5]));
                    cube.put("origin", rounded(origin[0] + move[0], origin[1] + move[1], origin[2] + move[2]));
                }
            }

            if (b.source == null || Math.abs((b.source.get("inflate") == null ? 0.0 : (Double) b.source.get("inflate")) - b.inflate) > 1.0e-4) {
                if (b.inflate != 0.0) cube.put("inflate", Math.rint(b.inflate * 100000.0) / 100000.0);
                else cube.remove("inflate");
            }
            if (b.source == null) {
                if (part.turnedBox) cube.put("rotation", rounded(bbRotation(part)));
                else cube.remove("rotation");
                cube.put("uv_offset", rounded(b.u, b.v));
                cube.put("faces", bbFaces(b));
            }

            this.elements.add(cube);
            return (String) cube.get("uuid");
        }

        Map<String, Object> group(Part p) {
            Map<String, Object> group = map(Json.copy(p.source != null ? p.source : this.groupTemplate));
            if (p.source == null) {
                group.put("name", p.name);
                group.put("uuid", uuid(this.m, "group-" + p.name));
                group.put("selected", false);
                group.put("primary_selected", false);
                group.put("origin", rounded(bbOrigin(p)));
                group.put("rotation", rounded(bbRotation(p)));
            } else if (!near(doubles(p.source.get("origin")), bbOrigin(p), 0.002)) {
                group.put("origin", rounded(bbOrigin(p)));
            }
            group.put("children", new ArrayList<>());
            this.groups.add(group);

            List<Object> children = new ArrayList<>();
            for (Box b : p.boxes) children.add(cube(b));
            for (Part child : p.children) {
                if (child.turnedBox) {
                    for (Box b : child.boxes) children.add(cube(b));
                } else {
                    children.add(group(child));
                }
            }

            Map<String, Object> node = new LinkedHashMap<>();
            node.put("uuid", group.get("uuid"));
            node.put("isOpen", this.open.getOrDefault((String) group.get("uuid"), Boolean.FALSE));
            node.put("children", children);
            return node;
        }

        String write() throws Exception {
            List<Object> outliner = new ArrayList<>();
            for (Part child : this.m.root.children) outliner.add(group(child));

            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(this.m.texture, "png", png);

            Map<String, Object> file = map(Json.copy(this.original));
            file.put("elements", this.elements);
            file.put("groups", this.groups);
            file.put("outliner", outliner);
            Map<String, Object> texture = map(list(file.get("textures")).get(0));
            texture.put("source", "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray()));
            // the picture is inside the file; it no longer comes from a file on disk
            texture.put("saved", false);

            StringBuilder out = new StringBuilder();
            Json.write(out, file);
            return out.toString();
        }
    }

    // ------------------------------------------------------------------------------------
    // the preview picture
    // ------------------------------------------------------------------------------------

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
        // from {x to the right when looking at the front, height, z toward the front} to
        // {screen x, screen y, depth} - a bigger depth is nearer the viewer
        double[] project(double x, double h, double z);
    }

    // looks at the spot (0, centreH, centreZ) of the model
    static View angled(double yawDegrees, double pitchDegrees, double scale, double centreX, double centreY, double centreH, double centreZ) {
        double yaw = Math.toRadians(yawDegrees), pitch = Math.toRadians(pitchDegrees);
        return (x, h, z0) -> {
            double z = z0 - centreZ;
            double rx = x * Math.cos(yaw) - z * Math.sin(yaw);
            double rz = x * Math.sin(yaw) + z * Math.cos(yaw);
            double up = (h - centreH) * Math.cos(pitch) - rz * Math.sin(pitch);
            double toward = (h - centreH) * Math.sin(pitch) + rz * Math.cos(pitch);
            return new double[]{centreX + rx * scale, centreY - up * scale, toward};
        };
    }

    // the same point the game would draw: it shows the model turned half round its z axis
    static double[] seen(Part part, double x, double y, double z) {
        double[] placed = place(part, x, y, z);
        return new double[]{-placed[0], 24.0 - placed[1], placed[2]};
    }

    static void draw(Canvas canvas, Model model, View view) {
        for (Box b : model.boxes()) {
            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);
                if (rect[2] == 0 || rect[3] == 0) continue;

                double[][] st = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                double[][] corners = new double[4][];
                double[] normal = faceNormal(face);
                for (int k = 0; k < 4; k++) {
                    double[] spot = faceSpot(b, face, st[k][0], st[k][1]);
                    // every side is pushed out by the box's inflate
                    double[] grown = new double[3];
                    int[] size = {b.dx, b.dy, b.dz};
                    for (int axis = 0; axis < 3; axis++) {
                        double outward = normal[axis] != 0 ? normal[axis] : (size[axis] == 0 ? 0 : spot[axis] / size[axis] * 2 - 1);
                        grown[axis] = (axis == 0 ? b.x : axis == 1 ? b.y : b.z) + spot[axis] + outward * b.inflate;
                    }
                    double[] world = seen(b.part, grown[0], grown[1], grown[2]);
                    corners[k] = view.project(world[0], world[1], world[2]);
                }

                // which way the side points, for a little shading
                double[] a = seen(b.part, 0, 0, 0), c = seen(b.part, normal[0], normal[1], normal[2]);
                double nx = c[0] - a[0], nh = c[1] - a[1], nz = c[2] - a[2];
                double light = Math.min(1.0, nx * nx * 0.62 + nh * nh * (nh > 0 ? 1.0 : 0.5) + nz * nz * 0.82);

                fill(canvas, model.texture, rect, corners, st, 0, 1, 2, light);
                fill(canvas, model.texture, rect, corners, st, 0, 2, 3, light);
            }
        }
    }

    // Every side of every box, for OverlapCheck: its name, its patch of the texture
    // {u, v, width, height}, where its four corners are (x, h, z), in the order the patch's
    // corners go: top left, top right, bottom right, bottom left, and which way it faces. (That
    // cannot be told from the corners: a flat box's two sides have the same ones.)
    static String faces(Model model) {
        StringBuilder out = new StringBuilder();
        for (Box b : model.boxes()) {
            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);
                if (rect[2] == 0 || rect[3] == 0) continue;

                out.append(b.part.name).append('/').append(b.label).append('/').append(face).append(';');
                out.append(rect[0]).append(' ').append(rect[1]).append(' ').append(rect[2]).append(' ').append(rect[3]).append(';');

                double[][] st = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                double[] normal = faceNormal(face);
                for (int k = 0; k < 4; k++) {
                    double[] spot = faceSpot(b, face, st[k][0], st[k][1]);
                    double[] grown = new double[3];
                    int[] size = {b.dx, b.dy, b.dz};
                    for (int axis = 0; axis < 3; axis++) {
                        double outward = normal[axis] != 0 ? normal[axis] : (size[axis] == 0 ? 0 : spot[axis] / size[axis] * 2 - 1);
                        grown[axis] = (axis == 0 ? b.x : axis == 1 ? b.y : b.z) + spot[axis] + outward * b.inflate;
                    }
                    double[] world = seen(b.part, grown[0], grown[1], grown[2]);
                    out.append(String.format(Locale.ROOT, "%.5f %.5f %.5f ", world[0], world[1], world[2]));
                }

                double[] from = seen(b.part, b.x, b.y, b.z), to = seen(b.part, b.x + normal[0], b.y + normal[1], b.z + normal[2]);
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
                int tu = rect[0] + Math.min(rect[2] - 1, Math.max(0, (int) (s * rect[2])));
                int tv = rect[1] + Math.min(rect[3] - 1, Math.max(0, (int) (t * rect[3])));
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

    // ten views in a grid, each in a cell of its own. the last four look closely at the
    // running gear, at the spot closeZ along the vehicle.
    static BufferedImage preview(Model model, double centreH, double scale, double closeZ, double closeScale) {
        return preview(model, centreH, scale, closeZ, closeScale, false);
    }

    // `one`: only the first of the views (the sheets of colours need no more)
    static BufferedImage preview(Model model, double centreH, double scale, double closeZ, double closeScale, boolean one) {
        int cellW = 760, cellH = 560;
        double[][] views = {
                // yaw, pitch, scale times
                {-38, 22, 1.0},     // front three-quarter
                {142, 22, 1.0},     // rear three-quarter
                {-90, 0, 1.1},      // side
                {0, 0, 1.1},        // front
                {-90, 89.9, 0.9},   // from above
                {-90, -89.9, 0.9},  // from below
                {-60, -12, 1.2},    // low, looking up at the wheels
                {120, -12, 1.2},
                {-90, 0, 0},        // the running gear, close: from the side,
                {-30, 10, 0},       // from in front,
                {-90, -60, 0},      // from underneath,
                {-140, 25, 0},      // and from behind and above
        };
        BufferedImage image = new BufferedImage(cellW * 2, cellH * (views.length / 2), BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < (one ? 1 : views.length); i++) {
            Canvas canvas = new Canvas(cellW, cellH, 0xFF8FB4D9);
            boolean close = views[i][2] == 0;
            draw(canvas, model, close
                    ? angled(views[i][0], views[i][1], closeScale, cellW / 2.0, cellH / 2.0, 8.0, closeZ)
                    : angled(views[i][0], views[i][1], scale * views[i][2], cellW / 2.0, cellH / 2.0, centreH, 0.0));
            image.setRGB((i % 2) * cellW, (i / 2) * cellH, cellW, cellH, canvas.colour, 0, cellW);
        }
        return image;
    }

    // ------------------------------------------------------------------------------------
    // the steam locomotive
    //
    // As drawn: three axles of big wheels, all joined by one rod on each side, fixed under the
    // body. Now: the front axle has small wheels and is a bogie of its own; the two rear axles
    // and the rods that join them are a second bogie; a piston box sits over each front wheel;
    // and every wheel has a flat flange in place of the one made of boxes.
    // ------------------------------------------------------------------------------------

    // The front bogie turns here: on its one axle. That is 5 further forward than the axle was
    // drawn, which puts the front of the piston box over it right behind the bumper plate
    // (the plate under the nose, whose back is 23 from the middle).
    static final double STEAM_FRONT_PIN = 19.0;
    // the block under the floor that the front axle runs through goes forward with it, but
    // only as far as the back of the bumper plate
    static final double STEAM_FRONT_BLOCK_SHIFT = 4.0;
    static final double STEAM_REAR_PIN = -7.0;    // the rear bogie turns here: halfway between its two axles

    static final int[] STEAM_PALETTE = {0x716B6A, 0x686262, 0x605A5A, 0x565050, 0x4C4545, 0x3C3637};

    static String steamLocomotive(Model m) {
        m.palette = STEAM_PALETTE;
        Part root = m.root;

        // --- the couplers every car has, in place of the ones drawn in Blockbench. the
        // locomotive is 3 blocks long: its body ends 24 pixels from its middle.
        addCouplers(m, 24.0);
        // (the front coupler comes out through the plate that carries the buffers, and its
        // head ends exactly in the face of that plate: the plate is made a hair bigger, so
        // that the two do not flicker there)
        boxOf(m.find("buffer"), 14, 5, 1).inflate = 0.02;

        // --- the flanges made of boxes come off the four big wheels, and flat ones go on in
        // their place, in the same groups (flanges2 belongs to wheel2, and so on)
        int flangeNumber = 1;
        for (String n : List.of("2", "", "3", "4")) {
            Part flanges = m.find("flanges" + n);
            flanges.boxes.clear();
            flanges.children.clear();
            double[] at = pivot(m.find("wheel" + n));
            flangeNumber = addFlange(flanges, "flange_r", flangeNumber, Math.signum(at[0]) * BIG_FLANGE_X, BIG_AXLE_H, at[2], 12, 5, BIG_WHEEL, "flange_big");
        }

        // --- the rear bogie: the two rear axles and the rods. its pivot is at the height of
        // the axles, so the model class can turn the rods round them.
        Part rear = addPart(root, "bogie_rear", 0.0, BIG_AXLE_H, STEAM_REAR_PIN);
        for (String name : List.of("wheelandaxle", "wheelandaxle2", "pistonleft", "pistonright")) moveTo(m.find(name), rear);

        // --- the rods now join only the two rear axles: 16 long where they were 30, and the
        // pin that sat on the front wheel is gone. the paint is that of the old rod's rear end.
        for (String name : List.of("pistonleft", "pistonright")) {
            Part rod = m.find(name);
            Box old = boxOf(rod, 1, 2, 30);
            rod.boxes.removeIf(b -> b == old || (b.dz == 2 && b.z > 10.0));
            if (rod.boxes.size() != 2) throw new IllegalStateException("the rods are not as expected");

            double[] at = pivot(rod);
            double x = at[0] + old.x, h = 24.0 - (at[1] + old.y), z = at[2] + old.z;
            Box shorter = addCopy(rod, "rod", name + "_rod", old, 0, 0, 0, x, h - 2.0, z, x + 1.0, h, z + 16.0);
            rod.boxes.remove(shorter);
            rod.boxes.add(0, shorter);
        }

        // --- the front bogie: one axle with small wheels. the axle itself is the old one.
        Part front = addPart(root, "bogie_front", 0.0, SMALL_AXLE_H, STEAM_FRONT_PIN);
        Part axle = m.find("wheelandaxle3");
        remove(m.find("wheel5"));
        remove(m.find("wheel6"));
        moveTo(axle, front);
        axle.y = 0.0;   // down to the height of the small wheels
        axle.z = 0.0;   // and forward, onto the pin

        Part underside = m.find("underside");
        Box frontBlock = null;
        for (Box b : underside.boxes) {
            if (b.dx == 6 && b.dy == 8 && b.dz == 10 && (frontBlock == null || b.z > frontBlock.z)) frontBlock = b;
        }
        if (frontBlock == null) throw new IllegalStateException("the block over the front axle is not as expected");
        frontBlock.z += STEAM_FRONT_BLOCK_SHIFT;

        for (int side = 1; side >= -1; side -= 2) {
            String n = side > 0 ? "5" : "6";
            double z = STEAM_FRONT_PIN, h = SMALL_AXLE_H, x = side * WHEEL_X;
            Part wheel = addPart(axle, "wheel" + n, x, h, z);

            // A solid wheel, with no spokes: eight blocks 2 wide that reach from the axle to
            // the rim, grown so that they meet at the corners (see GROW_2). They are in pairs,
            // one above the axle and one below, in four parts turned 45 degrees from each
            // other. Each pair is a hair bigger than the last, and each lower block a hair
            // bigger than its upper one, so that they do not flicker where they overlap. Each
            // pair has a strip of the dark web with it. (The ore car's wheels are made the
            // same way.)
            Part disc = addPart(wheel, "disc" + n, x, h, z);
            for (int k = 0; k < 4; k++) {
                Part holder = k == 0 ? disc : addTurned(disc, "disc" + n + "_r" + k, x, h, z, k * 45.0);
                addBox(holder, "disc", "disc_up", "wheel_up",
                        x - 0.5, h - GROW_2, z - 1.0, x + 0.5, h - GROW_2 + 3.0, z + 1.0).inflate = GROW_2 + 0.01 * k;
                addBox(holder, "disc", "disc_down", "wheel_down",
                        x - 0.5, h + GROW_2 - 3.0, z - 1.0, x + 0.5, h + GROW_2, z + 1.0).inflate = GROW_2 + 0.01 * k + 0.005;
                // and one strip of the dark web on the outer face
                addWebStrip(holder, side, k, h, z);
            }

            Part flanges = addPart(wheel, "flanges" + n, side * SMALL_FLANGE_X, h, z);
            flangeNumber = addFlange(flanges, "flange_r", flangeNumber, side * SMALL_FLANGE_X, h, z, 7, 3, SMALL_WHEEL, "flange_small");
        }

        // --- a piston box over each front wheel, under the running board. it is part of the
        // body: it does not turn with the bogie. it is painted like the two small piston boxes
        // already on the front of the locomotive (3 x 5 x 4), stretched to 3 x 4 x 8: their
        // gold band at each end, with their red barrel repeated in between.
        Part body = m.find("body");
        for (Box old : new ArrayList<>(body.boxes)) {
            if (old.dx != 3 || old.dy != 5 || old.dz != 4) continue;
            double side = Math.signum(pivot(body)[0] + old.x);
            Box box = addCopy(body, "pistonbox", "pistonbox" + (side < 0 ? "left" : "right"), old, 0, 0, 0,
                    side * 6.5, 10.0, STEAM_FRONT_PIN - 4.0, side * 9.5, 14.0, STEAM_FRONT_PIN + 4.0);
            box.copyRows = new int[]{0, 1, 3, 4};
            box.copyColumns = new int[]{0, 1, 2, 1, 2, 1, 2, 3};

            // the small one itself comes off: the new one has taken its place
            body.boxes.remove(old);
        }

        // --- the fire
        steamFire(m);

        // the bogies first, like the wheels were
        root.children.remove(rear);
        root.children.remove(front);
        root.children.add(0, front);
        root.children.add(1, rear);

        double[] rodAt = {m.find("pistonleft").y, m.find("pistonleft").z};
        StringBuilder numbers = new StringBuilder();
        numbers.append("\t// how far each bogie's pin is from the middle of the locomotive, in blocks. the front bogie\n");
        numbers.append("\t// is the one axle with small wheels, the rear bogie the two axles joined by the rods.\n");
        numbers.append("\tpublic static final double FRONT_BOGIE_OFFSET = ").append(STEAM_FRONT_PIN / 16.0).append("d;\n");
        numbers.append("\tpublic static final double REAR_BOGIE_OFFSET = ").append(-STEAM_REAR_PIN / 16.0).append("d;\n\n");
        numbers.append("\t// where the axles are: this far from the middle of the locomotive toward its nose, in blocks\n");
        numbers.append("\tpublic static final double[] AXLE_OFFSETS = {")
                .append(pivot(m.find("wheelandaxle3"))[2] / 16.0).append("d, ")
                .append(pivot(m.find("wheelandaxle2"))[2] / 16.0).append("d, ")
                .append(pivot(m.find("wheelandaxle"))[2] / 16.0).append("d};\n\n");
        numbers.append("\t// the small front wheels turn this many times faster than the big ones, to roll at the same speed\n");
        numbers.append("\tpublic static final float FRONT_WHEEL_TURNS = ").append(String.format(Locale.ROOT, "%.4f", BIG_WHEEL / SMALL_WHEEL)).append("f;\n\n");
        numbers.append("\t// where a rod is on the rear bogie while it is level with the axles, in pixels from the\n");
        numbers.append("\t// bogie's pivot (down, and toward the front). the model class moves it round from there.\n");
        numbers.append("\tpublic static final float ROD_Y = ").append(num(rodAt[0] + 3.1716).toLowerCase(Locale.ROOT)).append(";\n");
        numbers.append("\tpublic static final float ROD_Z = ").append(num(rodAt[1]).toLowerCase(Locale.ROOT)).append(";\n\n");
        numbers.append("\t// how many pictures of the fire there are\n");
        numbers.append("\tpublic static final int FIRE_PICTURES = ").append(FIRE_PICTURES).append(";\n");
        return numbers.toString();
    }

    // ------------------------------------------------------------------------------------
    // the fire in the steam locomotive's firebox
    //
    // The firebox is painted on the front wall of the cab: a dark arch at the bottom of it,
    // under the two gauges. While the fire is lit, the game draws a picture of it over that
    // arch, at full brightness, and a different one every other tick: FIRE_PICTURES of them,
    // which go round without a jump. Each is a flat box in a part of its own (fire0, fire1 and
    // so on, in the part called firebox), a little in front of the wall. The picture is a pixel
    // bigger than the arch all round: the iron round the fire is lit by it.
    // ------------------------------------------------------------------------------------

    static final int FIRE_PICTURES = 16;
    static final double FIRE_OUT = 0.2;    // how far it stands in front of the wall

    // The arch, as it is painted: F is where the fire is, o the iron round it, . is not drawn.
    // Its top left corner is FIRE_COLUMN along and FIRE_ROW down on the wall.
    static final String[] FIREBOX = {
            "..oooo..",
            ".oFFFFo.",
            "oFFFFFFo",
            "oFFFFFFo",
            "oFFFFFFo",
            "oFFFFFFo",
            "oooooooo",
    };
    static final int FIRE_COLUMN = 4, FIRE_ROW = 5;

    static void steamFire(Model m) {
        Box wall = boxOf(m.find("cab"), 16, 12, 1);
        double[] corner = place(wall.part, wall.x, wall.y, wall.z);
        double x = corner[0] + FIRE_COLUMN, h = 24.0 - corner[1] - FIRE_ROW, z = corner[2] - FIRE_OUT;

        Part wholebody = m.find("wholebody");
        Part firebox = addPart(wholebody, "firebox", 0.0, h, z);
        for (int k = 0; k < FIRE_PICTURES; k++) {
            Part picture = addPart(firebox, "fire" + k, 0.0, h, z);
            Box b = addBox(picture, "fire", "fire", "fire" + k, x, h - FIREBOX.length, z, x + FIREBOX[0].length(), h, z);
            b.over = wall;
        }
    }

    // One pixel of a picture of the fire. (Its hot spots rise: what is at one height in one
    // picture is a pixel higher in the next but one. After FIRE_PICTURES pictures everything is
    // back where it began.)
    static int firePixel(Model m, Box b, int column, int row) {
        char c = FIREBOX[row].charAt(column);
        if (c == '.') return CLEAR;
        int picture = Integer.parseInt(b.uvKey.substring("fire".length()));

        if (c == 'o') {
            // the iron: what is painted there, in the light of the fire
            int[] painted = faceRect(b.over, Face.Z0);
            int argb = m.texture.getRGB(painted[0] + FIRE_COLUMN + column, painted[1] + FIRE_ROW + row);
            double flicker = 0.85 + 0.15 * Math.sin(2.0 * Math.PI * (2.0 * picture / FIRE_PICTURES + noise(column, 3) * 0.3));
            double lit = (row == FIREBOX.length - 1 ? 0.55 : 0.42) * flicker;
            int[] glow = {0xFF, 0x7A, 0x1E};
            int out = 0;
            for (int i = 0; i < 3; i++) {
                double was = (argb >> (16 - 8 * i)) & 0xFF;
                out = (out << 8) | (int) Math.max(0, Math.min(255, was * (1.0 - lit * 0.6) + glow[i] * lit * 0.8));
            }
            return 0xFF000000 | out;
        }

        // the fire: hottest at the bottom and in the middle
        int up = FIREBOX.length - 2 - row;   // 0 for its lowest row
        double fromMiddle = Math.abs(column - 3.5) / 2.5;
        double heat = 1.12 - up * 0.17 - fromMiddle * fromMiddle * 0.22;
        // two layers of hot spots, rising at different speeds
        int slow = Math.floorMod(up * 2 - picture, FIRE_PICTURES), quick = Math.floorMod(up * 2 - picture * 2, FIRE_PICTURES);
        heat += (noise(column * 5 + 1, slow / 2 + 40) - 0.5) * 0.55;
        heat += (noise(column * 3 + 2, quick / 2 + 90) - 0.5) * 0.30;
        if (up == 0) heat = Math.max(heat, 0.62);   // (the bed of coals never goes dark)

        if (heat > 1.06) return 0xFFFFF3B4;
        if (heat > 0.88) return 0xFFFFD34C;
        if (heat > 0.70) return 0xFFFCA022;
        if (heat > 0.52) return 0xFFE86612;
        if (heat > 0.36) return 0xFFB2380C;
        if (heat > 0.22) return 0xFF6E1D0A;
        return 0xFF35110A;
    }

    // ------------------------------------------------------------------------------------
    // the ore car
    //
    // As drawn: two axles of big wheels fixed under a tub. Now: two bogies, each with two
    // axles of small wheels in an iron frame, and a tub that is 4 pixels deeper, so that it
    // still sits just above the wheels.
    // ------------------------------------------------------------------------------------

    static final double ORE_PIN = 11.0;       // each bogie turns this far from the middle of the car
    static final double ORE_AXLES = 4.5;      // from a bogie's pin to each of its two axles
    static final double ORE_DEEPER = 4.0;     // how much deeper the tub is

    static String oreCar(Model m) {
        m.palette = new int[]{0x686060, 0x5A5152, 0x4A4142, 0x3E3637, 0x342D2D, 0x292424};
        Part root = m.root;

        // --- the old wheels and what held them come off. their two axles are kept to paint the new ones.
        Box[] oldAxle = {boxOf(m.find("wheelandaxle"), 16, 2, 2), boxOf(m.find("wheelandaxle2"), 16, 2, 2)};
        remove(m.find("wheelandaxle"));
        remove(m.find("wheelandaxle2"));
        Part underside = m.find("underside");
        underside.boxes.clear();

        // --- the couplers every car has, in place of the ones drawn in Blockbench. the car
        // is 2.5 blocks long: its tub ends 20 pixels from its middle.
        addCouplers(m, 20.0);

        // --- the tub: its floor and the block under it move down, and a band of riveted iron
        // plate (see "plate" in paint) fills the gap all the way round, between corner posts
        // painted like the bottom of the posts above them
        Part body = m.find("wholebody");
        double floorH = 14.0 - ORE_DEEPER;
        boxOf(body, 16, 1, 40).y += ORE_DEEPER;
        boxOf(body, 12, 2, 14).y += ORE_DEEPER;

        for (int side = -1; side <= 1; side += 2) {
            addBox(body, "lowerwall", "plate", "lowerwall",
                    side * 7.0, floorH + 1.0, -20.0, side * 8.0, 15.0, 20.0);
        }
        for (Box wall : new ArrayList<>(body.boxes)) {
            if (wall.dx != 14 || wall.dy != 12 || wall.dz != 1) continue;
            double z = wall.z;   // the body's pivot is in the middle of the car
            addBox(body, "lowerend", "plate", "lowerend",
                    -7.0, floorH + 1.0, z, 7.0, 15.0, z + 1.0);
        }
        for (String name : List.of("cube_r61", "cube_r62")) {
            Part posts = m.find(name);
            double side = Math.signum(pivot(posts)[0]);
            for (Box post : posts.boxes) {
                double z = pivot(posts)[2] + post.z;
                // (a hair bigger than its box, so that it stands proud of the walls it overlaps)
                addCopy(body, "lowerpost", "lowerpost" + name + (z < 0 ? "back" : "front"), post, 0, 12 - ORE_DEEPER, 0,
                        side * 6.0, floorH + 1.0, z, side * 8.0, 15.0, z + 1.0).inflate = 0.02;
            }
        }

        // --- under the floor: a beam from end to end, and a box at each end for the coupler
        // (Each is a hair smaller than its box. Their sides would otherwise lie exactly in the
        // sides of the boxes they touch - the floor's own beam, the couplers - and flicker.)
        addBox(underside, "sill", "sill", "sill", -2.0, floorH - 2.0, -18.0, 2.0, floorH, 18.0).inflate = -0.02;
        for (int end = -1; end <= 1; end += 2) {
            addBox(underside, "draftbox", "draft", "draft", -3.0, 7.0, end * 17.0, 3.0, floorH, end * 20.0).inflate = -0.02;
        }

        // --- the bogies
        int axles = addBogies(m, ORE_PIN, ORE_AXLES, FRAME, oldAxle);

        StringBuilder numbers = new StringBuilder();
        numbers.append("\tpublic static final int AXLE_COUNT = ").append(axles).append(";\n\n");
        numbers.append(bogieNumbers("car", ORE_PIN, ORE_AXLES)).append("\n");
        numbers.append("\t// how much lower the floor of the tub is than it was drawn in Blockbench, in blocks\n");
        numbers.append("\tpublic static final double FLOOR_DROP = ").append(ORE_DEEPER / 16.0).append("d;\n");
        return numbers.toString();
    }

    // ------------------------------------------------------------------------------------
    // bogies
    //
    // The ore car and the tender ride on two bogies each, of one kind: two axles of small solid
    // wheels in an iron side frame, with springs over the middle.
    // ------------------------------------------------------------------------------------

    // Adds a bogie at each end, `pinAt` from the middle of the car, with its axles `apart` from
    // that on each side. `frame` is the drawing of its side frame, and `oldAxle` two axles drawn
    // in Blockbench whose paint the new ones take, or null for axles painted here. Returns how
    // many axles there are.
    static int addBogies(Model m, double pinAt, double apart, String[] frame, Box[] oldAxle) {
        Part root = m.root;
        double long_ = frame[0].length() / 2.0;
        int axleNumber = 1, wheelNumber = 1, turned = 1;
        for (int end = 1; end >= -1; end -= 2) {
            double pin = end * pinAt, h = SMALL_AXLE_H;
            Part bogie = addPart(root, end > 0 ? "bogie_front" : "bogie_rear", 0.0, h, pin);

            // the beam across the middle that the car rests on
            addBox(bogie, "bolster", "bolster", "bolster", -8.0, h + 0.5, pin - 1.0, 8.0, h + 2.5, pin + 1.0);

            for (int side = -1; side <= 1; side += 2) {
                // the side frame, outside the wheels, with the springs in the middle of it.
                // (The frames are drawn for exactly this place: their fourth row is the axles' height.)
                addBox(bogie, "sideframe", "frame", "frame", side * 7.7, h - 2.5, pin - long_, side * 8.7, h + 3.5, pin + long_);
                // (a hair smaller than their box, so as not to lie in the bolster's sides)
                addBox(bogie, "springs", "spring", "spring", side * 7.5, h - 0.5, pin - 1.0, side * 9.5, h + 2.5, pin + 1.0).inflate = -0.02;
            }

            for (int which = 1; which >= -1; which -= 2) {
                double z = pin + which * apart;
                String number = axleNumber == 1 ? "" : String.valueOf(axleNumber);
                Part axle = addPart(bogie, "wheelandaxle" + number, 0.0, h, z);
                if (oldAxle != null) addTwin(axle, "axle", oldAxle[axleNumber % 2], -8.0, h - 1.0, z - 1.0, 8.0, h + 1.0, z + 1.0);
                else addBox(axle, "axle", "axle", "axle", -8.0, h - 1.0, z - 1.0, 8.0, h + 1.0, z + 1.0);
                axleNumber++;

                for (int side = -1; side <= 1; side += 2) {
                    double x = side * WHEEL_X;

                    // the axle box on the end of the axle. it is on the frame: it does not turn.
                    addBox(bogie, "axlebox", "journal", "journal", side * 7.5, h - 1.5, z - 1.5, side * 9.5, h + 1.5, z + 1.5);

                    // A solid wheel: eight blocks 2 wide that reach from the axle to the rim,
                    // grown so that they meet at the corners (see GROW_2). They are in pairs, one
                    // above the axle and one below, in four parts turned 45 degrees from each
                    // other. Each pair is a hair bigger than the last, and each lower block a
                    // hair bigger than its upper one, so that they do not flicker where they
                    // overlap. Each pair has a strip of the flange with it, and a strip of
                    // the dark web on the outer face.
                    Part wheel = addPart(axle, "wheel" + (wheelNumber == 1 ? "" : String.valueOf(wheelNumber)), x, h, z);
                    wheelNumber++;
                    for (int k = 0; k < 4; k++) {
                        Part holder = k == 0 ? wheel : addTurned(wheel, "wheel_r" + (turned++), x, h, z, k * 45.0);
                        addBox(holder, "wheel", "disc_up", "wheel_up",
                                x - 0.5, h - GROW_2, z - 1.0, x + 0.5, h - GROW_2 + 3.0, z + 1.0).inflate = GROW_2 + 0.01 * k;
                        addBox(holder, "wheel", "disc_down", "wheel_down",
                                x - 0.5, h + GROW_2 - 3.0, z - 1.0, x + 0.5, h + GROW_2, z + 1.0).inflate = GROW_2 + 0.01 * k + 0.005;
                        addFlangeStrip(holder, side * SMALL_FLANGE_X, h, z, 7, 3, SMALL_WHEEL, "flange");
                        addWebStrip(holder, side, k, h, z);
                    }
                }
            }
        }

        // the bogies first, like the wheels were
        Part front = m.find("bogie_front"), rear = m.find("bogie_rear");
        root.children.remove(front);
        root.children.remove(rear);
        root.children.add(0, front);
        root.children.add(1, rear);
        return axleNumber - 1;
    }

    // the constants that say where those bogies are, for the class with the boxes
    static String bogieNumbers(String what, double pin, double apart) {
        return "\t// in blocks\n"
                + "\tpublic static final double WHEEL_RADIUS = " + String.format(Locale.ROOT, "%.4f", SMALL_WHEEL / 16.0) + "d;\n\n"
                + "\t// how far each bogie's pin is from the middle of the " + what + ", in blocks\n"
                + "\tpublic static final double BOGIE_OFFSET = " + pin / 16.0 + "d;\n\n"
                + "\t// where the axles are: this far from the middle of the " + what + " toward its front, in blocks\n"
                + "\tpublic static final double[] AXLE_OFFSETS = {"
                + (pin + apart) / 16.0 + "d, " + (pin - apart) / 16.0 + "d, "
                + (-pin + apart) / 16.0 + "d, " + (-pin - apart) / 16.0 + "d};\n";
    }

    // ------------------------------------------------------------------------------------
    // the tender
    //
    // It is not drawn in Blockbench: it is built here, out of the steam locomotive's own paint,
    // so that the two are one engine to look at. Its sides are the locomotive's cab sides made
    // longer - the same red, the same gold frame at the same height - and its running board,
    // buffers and couplers are the locomotive's, at the same heights. Its wheels are the small
    // ones that the locomotive has at the front.
    //
    // It is three quarters as long as the locomotive. The front half is the coal bunker: open
    // at the top, with iron plates standing on its walls to hold more coal, and a chute at the
    // front that points into the locomotive's cab. The rear half is closed, with an iron deck.
    // The coal itself is not in here: the game draws as much of it as there is (see TenderModel,
    // which reads the size of the bunker from the numbers at the end of this).
    // ------------------------------------------------------------------------------------

    static final double TENDER_HALF = 18.0;       // half its length
    static final double TENDER_PIN = 10.5;        // each bogie turns this far from its middle
    static final double TENDER_AXLES = 3.5;       // from a bogie's pin to each of its two axles
    static final double TENDER_FLOOR = 15.0;      // the top of the running board, as on the locomotive
    static final double TENDER_WALL = 27.0;       // the top of its painted sides, as on the cab
    static final double TENDER_BRIM = 29.8;       // the top of the iron plates that stand on them
    static final double BUNKER_BACK = 4.0;        // where the bunker ends, toward the back
    static final double CHUTE_HALF = 3.0;         // the opening for the chute: half as wide as it is ...
    static final double CHUTE_FOOT = 17.0;        // ... from what height ...
    static final double CHUTE_TOP = 23.0;         // ... to what height (the closed chute is as tall)

    static String tender(Model m) {
        m.palette = STEAM_PALETTE;
        Part root = m.root;
        Model steam = m.paintedLike;
        double half = TENDER_HALF, floor = TENDER_FLOOR, wall = TENDER_WALL;

        Part body = addPart(root, "wholebody", 0.0, floor, 0.0);
        Part underside = addPart(root, "underside", 0.0, 10.0, 0.0);

        // --- the running board, and under it the frame: a deep iron beam along each side
        addCopy(body, "base", "base", boxOf(steam.find("body"), 16, 1, 48), 0, 0, 24.0 - half,
                -8.0, floor - 1.0, -half, 8.0, floor, half);
        for (int side = -1; side <= 1; side += 2) {
            addBox(underside, "sill", "tendersill", "tendersill" + side, side * 5.0, 11.0, -half + 1.0, side * 7.0, floor - 1.0, half - 1.0);
        }
        for (int end = -1; end <= 1; end += 2) {
            // what each bogie turns under, and the box the coupler comes out of
            addBox(underside, "pivot", "sill", "pivot", -5.0, 8.0, end * TENDER_PIN - 1.5, 5.0, floor - 1.0, end * TENDER_PIN + 1.5).inflate = -0.02;
            addBox(underside, "draftbox", "draft", "draft", -3.0, 7.0, end * (half - 1.0), 3.0, floor - 1.0, end * (half - 4.0)).inflate = -0.02;
        }

        // --- the painted walls
        for (int side = -1; side <= 1; side += 2) {
            addBox(body, "side", "tenderside", "side" + side, side * 7.0, floor, -half, side * 8.0, wall, half);
        }
        addBox(body, "rear", "tenderrear", "rear", -7.0, floor, -half, 7.0, wall, -half + 1.0);
        // the front wall, in three pieces round the opening for the chute
        addBox(body, "front", "tenderfront", "frontleft", -7.0, floor, half - 1.0, -CHUTE_HALF, wall, half);
        addBox(body, "front", "tenderfront", "frontright", CHUTE_HALF, floor, half - 1.0, 7.0, wall, half);
        addBox(body, "front", "tenderfront", "fronttop", -CHUTE_HALF, CHUTE_TOP, half - 1.0, CHUTE_HALF, wall, half);
        // (and the piece of it under the opening)
        addBox(body, "front", "tenderfront", "frontfoot", -CHUTE_HALF, floor, half - 1.0, CHUTE_HALF, CHUTE_FOOT, half);

        // --- the bunker's back wall, and the deck behind it, with the lid of the water tank
        addBox(body, "bulkhead", "bunker", "bulkhead", -7.0, floor, BUNKER_BACK - 1.0, 7.0, wall - 1.0, BUNKER_BACK);
        addBox(body, "deck", "deck", "deck", -7.0, wall - 1.0, -half + 1.0, 7.0, wall, BUNKER_BACK);
        addBox(body, "hatch", "hatch", "hatch", -3.0, wall, -11.0, 3.0, wall + 1.0, -5.0);
        addBox(body, "hatchlid", "hatchlid", "hatchlid", -2.0, wall + 1.0, -10.0, 2.0, wall + 2.0, -6.0).inflate = -0.2;

        // --- the iron plates that stand on the bunker's walls. each is thinner than the wall
        // it stands on and goes a little way down inside it, so nothing of the two is flush.
        double low = wall - 1.0, high = TENDER_BRIM + 0.2;
        for (int side = -1; side <= 1; side += 2) {
            addBox(body, "coalplate", "coalplate", "coalplate", side * 7.45 - 0.5, low, 2.5, side * 7.45 + 0.5, high, 17.5).inflate = -0.2;
            // The sloping end, down to the deck: three down for every four back. Its upper edge
            // begins at the corner of the straight plate; the rest of it is inside the wall.
            Part slope = addTurned(body, side < 0 ? "slope_r1" : "slope_r2", 0.0, TENDER_BRIM, 2.7, Math.toDegrees(Math.atan2(3.0, 4.0)));
            addBox(slope, "coalslope", "coalplate", "coalslope", side * 7.45 - 0.5, TENDER_BRIM + 0.4 - 4.0, 2.7 + 0.4 - 6.0, side * 7.45 + 0.5, TENDER_BRIM + 0.4, 2.7 + 0.4).inflate = -0.4;
        }
        addBox(body, "coalplatefront", "coalplate", "coalplateend", -8.0, low, 17.0, 8.0, high, 18.0).inflate = -0.2;
        addBox(body, "coalplateback", "coalplate", "coalplateend", -8.0, low, 3.0, 8.0, high, 4.0).inflate = -0.3;

        // --- the chute: a trough that slopes out of the opening, down toward the cab. It is hung
        // from the foot of the opening, and closes by folding up into it (see TenderModel): its
        // floor is a plate as large as the opening, and fills it then. (The plate is a hair larger
        // than that, so that no gap is left round it.)
        double hingeH = CHUTE_FOOT + 0.4, hingeZ = half - 1.25;
        Part chute = addTurned(body, "chute_r1", 0.0, hingeH, hingeZ, CHUTE_SLOPE);
        addBox(chute, "chute", "chute", "chutefloor", -CHUTE_HALF, hingeH - 1.0, hingeZ - 0.4, CHUTE_HALF, hingeH, hingeZ - 0.4 + CHUTE_LONG).inflate = 0.05;
        for (int side = -1; side <= 1; side += 2) {
            addBox(chute, "chuteside", "chute", "chuteside", side * CHUTE_HALF, hingeH, hingeZ - 0.35, side * (CHUTE_HALF - 1.0), hingeH + 2.0, hingeZ - 0.35 + CHUTE_LONG).inflate = -0.1;
        }

        // --- the buffers and the plate that carries them: the locomotive's, at both ends. The
        // ones at the back are the same boxes in a part turned half round.
        for (int end = 1; end >= -1; end -= 2) {
            Part buffers = addPart(root, end > 0 ? "buffersfront" : "buffersback", 0.0, 10.0, 0.0);
            if (end < 0) buffers.yRot = Math.PI;
            double back = half - 24.0;   // from where they are on the locomotive to where they go
            int number = 0;
            for (Part from : List.of(steam.find("body"), steam.find("buffer"))) {
                for (Box old : from.boxes) {
                    if (from.name.equals("body") && !old.label.equals("bumper")) continue;
                    double[] corner = place(from, old.x, old.y, old.z);
                    addCopy(buffers, old.label, "buffers" + (number++), old, 0, 0, 0,
                            corner[0], 24.0 - corner[1] - old.dy, corner[2] + back, corner[0] + old.dx, 24.0 - corner[1], corner[2] + old.dz + back).inflate = old.inflate;
                }
            }
            if (number != 6) throw new IllegalStateException("the locomotive's buffers are not as expected");
        }

        // --- the couplers every car has
        for (String name : List.of("couplerfront", "couplerback")) addPart(root, name, 0.0, 10.0, 0.0);
        addCouplers(m, half);

        // --- the bogies: like the ore car's, a little shorter
        int axles = addBogies(m, TENDER_PIN, TENDER_AXLES, TENDER_FRAME, null);

        StringBuilder numbers = new StringBuilder();
        numbers.append("\tpublic static final int AXLE_COUNT = ").append(axles).append(";\n\n");
        numbers.append(bogieNumbers("tender", TENDER_PIN, TENDER_AXLES));
        numbers.append("\n\t// The coal bunker, in pixels: half as wide as it is, from where to where along the tender\n");
        numbers.append("\t// (toward its nose), and how high its floor and its brim are above the foot of the track.\n");
        numbers.append("\tpublic static final float BUNKER_HALF_WIDTH = 7.0f;\n");
        numbers.append("\tpublic static final float BUNKER_BACK = ").append(BUNKER_BACK).append("f;\n");
        numbers.append("\tpublic static final float BUNKER_FRONT = ").append(half - 1.0).append("f;\n");
        numbers.append("\tpublic static final float BUNKER_FLOOR = ").append(floor).append("f;\n");
        numbers.append("\tpublic static final float BUNKER_BRIM = ").append(TENDER_BRIM).append("f;\n");
        numbers.append("\n\t// The chute: half as wide inside as it is, how far its floor is above its hinge, and how\n");
        numbers.append("\t// far it reaches from there.\n");
        numbers.append("\tpublic static final float CHUTE_HALF_WIDTH = ").append(CHUTE_HALF - 0.9).append("f;\n");
        numbers.append("\tpublic static final float CHUTE_FLOOR = 0.05f;\n");
        numbers.append("\tpublic static final float CHUTE_LONG = ").append(CHUTE_LONG - 0.4).append("f;\n");
        return numbers.toString();
    }

    static final double CHUTE_SLOPE = -20.0;   // (degrees; less than nothing: down toward the front)
    static final double CHUTE_LONG = 6.0;

    // The side frame of a tender bogie: like the ore car's (see FRAME), two pixels shorter.
    static final String[] TENDER_FRAME = {
            "....hhhhhh....",
            "..hhh#SS#hhh..",
            "..JJJ#SS#JJJ..",
            "..JJJ#SS#JJJ..",
            "..JJJ####JJJ..",
            "....dddddd....",
    };

    // The lettering in the gold frame on the tender's sides: the squiggles of the locomotive's
    // cab, spread out over its length. One letter per pixel, two rows, 36 long.
    static final String[] LETTERING = {
            "......X.X...XX..X...XX....X.XX......",
            "......XXX....XXX.....XX...XX.X......",
    };

    // One pixel of the tender's paint, taken from the cab's side on the locomotive: from its
    // outer face, 16 by 12, with the gold frame and the lettering on it. (The frame is on its
    // columns 1 and 13 and its rows 1 and 10; with the end of the cab's front wall beside it,
    // there are two pixels of red outside the frame at each end.) `i` and `row` are the place on
    // the tender's wall, `length` how long that wall is and `margin` how much red it has outside
    // the frame. The red inside is picked from all over the cab's red, row by row, so that no
    // pattern repeats.
    static int cabPaint(Model m, int i, int row, int length, int margin, boolean lettered) {
        Box cab = boxOf(m.paintedLike.find("cabside_r1"), 16, 12, 1);
        int[] outside = faceRect(cab, Face.Z1);
        int pick = (int) (noise(i * 7 + length, row * 13 + 5) * 10.999);   // 0 to 10

        int column = 2 + pick;                                    // the red, or the frame along the top and the bottom
        int down = row;
        if (i < margin) column = 0;                               // the edges
        else if (i >= length - margin) column = 14;
        else if (i == margin) column = 1;                         // the frame at the ends
        else if (i == length - margin - 1) column = 13;
        else if (lettered && (row == 5 || row == 6) && LETTERING[row - 5].charAt(i) == 'X') {
            int[][] gold = {{4, 5}, {6, 5}, {9, 5}, {4, 6}, {5, 6}, {7, 6}, {8, 6}, {10, 6}};
            column = gold[pick % gold.length][0];
            down = gold[pick % gold.length][1];
        } else if (row == 5) down = 4;                            // (not the cab's own lettering)
        else if (row == 6) down = 7;
        return m.paintedLike.texture.getRGB(outside[0] + column, outside[1] + down);
    }

    // Paint with a rivet in it, where a row of them runs down (`here`): the head of one every
    // three pixels, lighter than the paint around it, and its shadow under it.
    static int riveted(int colour, boolean here, int row) {
        if (!here || row % 3 == 0) return colour;
        return shaded(colour, row % 3 == 1 ? 1.38 : 0.8);
    }

    static int shaded(int colour, double by) {
        int r = (int) Math.min(255, ((colour >> 16) & 0xFF) * by);
        int g = (int) Math.min(255, ((colour >> 8) & 0xFF) * by);
        int b = (int) Math.min(255, (colour & 0xFF) * by);
        return (colour & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    // The iron plates round the top of the coal: a bright worn rim along the upper edge, short
    // plates side by side with a dark joint between each two, rivets along the foot of them, and
    // stains all over. Three rows of them can be seen; the fourth is inside the wall.
    static int coalPlate(Model m, Face face, int along, int row, int u, int v) {
        if (face == Face.Y0) return tone(m, along % 5 == 2 ? 3 : (noise(u * 5 + 1, v * 3 + 2) < 0.3 ? 2 : 1), u, v);
        boolean joint = along % 5 == 2;
        if (row == 0) return tone(m, joint ? 2 : (noise(u * 11, v + 9) < 0.3 ? 1 : 0), u, v);
        if (joint) return tone(m, 5, u, v);
        if (row == 2 && along % 5 != 0) return tone(m, along % 5 == 3 || along % 5 == 1 ? 1 : 4, u, v);
        return grit(m, 3, u, v);
    }

    // plain red, picked from all over the inside of the frame
    static int cabRed(Model m, int u, int v) {
        return cabPaint(m, 3 + (int) (noise(u, v) * 29.999), 2 + (int) (noise(v + 77, u) * 7.999), 36, 2, false);
    }

    // ------------------------------------------------------------------------------------

    // ------------------------------------------------------------------------------------
    // colours
    // ------------------------------------------------------------------------------------

    // The steam locomotive is painted red in Blockbench, and there is one in every dye colour:
    // {the colour's name in the game, its paint}. The paints are the colours of the game's own
    // coloured blocks. Red is the plain one: it is the Blockbench texture as it is, and its
    // texture has no colour in its name.
    static final String PLAIN_COLOUR = "red";
    static final Object[][] COLOURS = {
            {"white", 0xE9ECEC}, {"orange", 0xF07613}, {"magenta", 0xBD44B3}, {"light_blue", 0x3AAFD9},
            {"yellow", 0xF8C627}, {"lime", 0x70B919}, {"pink", 0xED8DAC}, {"gray", 0x474F52},
            {"light_gray", 0x8E8E86}, {"cyan", 0x158991}, {"purple", 0x792AAC}, {"blue", 0x35399D},
            {"brown", 0x724728}, {"green", 0x546D1B}, {"red", 0xA12722}, {"black", 0x1D1D21},
    };

    // The ore car is not painted at all in Blockbench: it is dark iron all over. Its tub is
    // what is painted - every box of its body that begins this high above the ground or higher:
    // the walls and the rim. The band under them, the floor and the running gear stay iron. Gray
    // is its plain colour, the one without a name in the files: the same gray as on every other car.
    static final String ORE_PLAIN_COLOUR = "gray";
    static final double TUB_FROM = 14.5;
    // The iron is drawn with a lot of contrast: its rim and ribs are half as bright again as
    // its panels. That much of it in a bright paint glares, so the tub keeps this share of it.
    static final double TUB_CONTRAST = 0.55;

    // which pixels of the ore car's texture are its tub's
    static boolean[][] tubPixels(Model model) {
        boolean[][] tub = new boolean[model.textureWidth][model.textureHeight];
        boolean[][] other = new boolean[model.textureWidth][model.textureHeight];
        for (Box b : model.boxes()) {
            double lowest = Double.MAX_VALUE;
            for (int corner = 0; corner < 8; corner++) {
                lowest = Math.min(lowest, seen(b.part, b.x + ((corner & 1) == 0 ? 0 : b.dx), b.y + ((corner & 2) == 0 ? 0 : b.dy), b.z + ((corner & 4) == 0 ? 0 : b.dz))[1]);
            }
            boolean[][] mine = lowest >= TUB_FROM ? tub : other;
            for (Face face : Face.values()) {
                int[] rect = faceRect(b, face);
                for (int j = 0; j < rect[3]; j++) {
                    for (int i = 0; i < rect[2]; i++) mine[rect[0] + i][rect[1] + j] = true;
                }
            }
        }
        // (a pixel that something else shows as well would paint that too)
        for (int x = 0; x < model.textureWidth; x++) {
            for (int y = 0; y < model.textureHeight; y++) {
                if (tub[x][y] && other[x][y]) throw new IllegalStateException("the tub shares the pixel " + x + ", " + y + " of its texture with another part of the car");
            }
        }
        return tub;
    }

    // Whether a pixel is the locomotive's paint: a strong red. (Its brass is orange-yellow, and
    // everything else on it is gray or brown.)
    static boolean isPaint(int argb) {
        if ((argb >>> 24) == 0) return false;
        float[] hsb = java.awt.Color.RGBtoHSB((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, null);
        float hue = hsb[0] * 360.0f;
        return (hue >= 345.0f || hue <= 10.0f) && hsb[1] >= 0.5f && hsb[2] >= 0.3f;
    }

    // The texture with its paint in another colour. A pixel as bright as the paint is on the
    // whole gets exactly the new colour; lighter and darker ones come out lighter and darker
    // by the same share, so the shading painted in Blockbench is kept. `mask` says which
    // pixels are paint; null: the steam locomotive's reds (see isPaint).
    //
    // `like` is the texture that says how bright the paint is on the whole: usually the same
    // one. (For the tender it is the locomotive's: a red pixel of the one then becomes exactly
    // the same colour as that red pixel does on the other.)
    static BufferedImage repaint(BufferedImage texture, int rgb, boolean[][] mask, BufferedImage like) {
        List<Integer> brightness = new ArrayList<>();
        for (int y = 0; y < like.getHeight(); y++) {
            for (int x = 0; x < like.getWidth(); x++) {
                int argb = like.getRGB(x, y);
                // (how bright a pixel is: of a red its red, and of iron, which is gray, the same)
                if (mask == null ? isPaint(argb) : mask[x][y] && (argb >>> 24) != 0) brightness.add((argb >> 16) & 255);
            }
        }
        Collections.sort(brightness);
        double usual = brightness.get(brightness.size() / 2);

        int[] channel = {(rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255};
        // a light colour is toned down a little, to leave room for its highlights
        double fit = Math.min(1.0, 250.0 / (Math.max(channel[0], Math.max(channel[1], channel[2])) * 1.12));

        BufferedImage out = new BufferedImage(texture.getWidth(), texture.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < texture.getHeight(); y++) {
            for (int x = 0; x < texture.getWidth(); x++) {
                int argb = texture.getRGB(x, y);
                if (mask == null ? isPaint(argb) : mask[x][y] && (argb >>> 24) != 0) {
                    double share = ((argb >> 16) & 255) / usual;
                    if (mask != null) share = 1.0 + (share - 1.0) * TUB_CONTRAST;
                    int painted = 0;
                    for (int c = 0; c < 3; c++) {
                        // (the last part keeps the shading of a very dark colour visible)
                        double value = channel[c] * share * fit + (share - 1.0) * 20.0;
                        painted = (painted << 8) | (int) Math.max(0, Math.min(255, Math.round(value)));
                    }
                    argb = (argb & 0xFF000000) | painted;
                }
                out.setRGB(x, y, argb);
            }
        }
        return out;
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

    // Puts the couplers on a car whose body ends `halfLength` pixels from its middle (half of
    // getCarLength in the car's class), in place of the ones drawn in Blockbench: parts called
    // couplerfront and couplerback, hung where those were. Each has its pivot at its pin, so
    // that the game can turn it toward the car it holds. The two do not share their patches of
    // the texture: the rear one is the front one turned half round, and a box that is only
    // moved would show the same picture the wrong way round.
    static void addCouplers(Model m, double halfLength) {
        for (int end = 1; end >= -1; end -= 2) {
            String name = end > 0 ? "couplerfront" : "couplerback";
            Part old = m.find(name);
            Part parent = old.parent;
            remove(old);

            Part coupler = addPart(parent, name, 0.0, COUPLER_PIN_H, end * halfLength);
            double face = halfLength + COUPLER_REACH;
            for (int i = 0; i < COUPLER_BOXES.size(); i++) {
                String[] named = COUPLER_NAMES.get(i);
                double[] c = COUPLER_BOXES.get(i);
                addBox(coupler, named[0], named[1], (end > 0 ? "coupler_" : "couplerback_") + named[0],
                        end * c[0], c[2], end * (face + c[4]), end * c[1], c[3], end * (face + c[5]));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Path home = Path.of(".").toAbsolutePath().normalize();
        readCoupler(home);
        Path mod = home.resolve(MOD);
        if (!Files.isDirectory(mod)) {
            throw new IllegalStateException("run this from the AshenRail folder (could not find " + mod + ")");
        }
        Path blockbench = home.resolve("model_tools/blockbench");
        Path java = mod.resolve("src/main/java/com/ashenlight/ashenrail");
        Path textures = mod.resolve("src/main/resources/assets/ashenrail/textures/entity");
        Path out = home.resolve("model_tools/out");
        Files.createDirectories(out);

        // {id, the exported class, the Blockbench project, the class to write, what it is}
        String[][] vehicles = {
                {"steam_locomotive", "SteamLocomotiveModel", "SteamLocomotiveModel.bbmodel", "SteamLocomotiveParts", "the steam locomotive"},
                {"ore_car", "OreCarModel", "OreCar.bbmodel", "OreCarParts", "the ore car"},
        };

        Model steamLocomotive = null;
        Map<String, Object> steamProject = null;

        for (String[] vehicle : vehicles) {
            Model model = read(Files.readString(blockbench.resolve(vehicle[1] + ".java.txt")));
            model.id = vehicle[0];
            model.texture = ImageIO.read(blockbench.resolve(vehicle[0] + "_texture.png").toFile());
            if (model.texture.getWidth() != model.textureWidth || model.texture.getHeight() != model.textureHeight) {
                throw new IllegalStateException("the texture of " + vehicle[0] + " is not the size its model says");
            }
            BufferedImage argb = new BufferedImage(model.textureWidth, model.textureHeight, BufferedImage.TYPE_INT_ARGB);
            argb.getGraphics().drawImage(model.texture, 0, 0, null);
            model.texture = argb;

            Map<String, Object> project = map(Json.parse(Files.readString(blockbench.resolve(vehicle[2]))));
            matchBlockbench(model, project);
            findFreeAreas(model);
            int before = model.boxes().size();

            String numbers = vehicle[0].equals("steam_locomotive") ? steamLocomotive(model) : oreCar(model);
            paintNewBoxes(model);

            // (the ore car's bare iron, which each of its colours is painted on)
            BufferedImage iron = model.texture;
            boolean[][] tub = null;
            if (vehicle[0].equals("ore_car")) {
                tub = tubPixels(model);
                for (Object[] colour : COLOURS) {
                    if (colour[0].equals(ORE_PLAIN_COLOUR)) model.texture = repaint(iron, (Integer) colour[1], tub, iron);
                }
            }

            String parts = partsJava(model, vehicle[3], vehicle[4], vehicle[1], numbers);
            checkJava(model, parts);

            Files.writeString(java.resolve(vehicle[3] + ".java"), parts);
            ImageIO.write(model.texture, "png", textures.resolve(vehicle[0] + "_texture.png").toFile());
            Files.writeString(out.resolve(vehicle[0] + ".bbmodel"), new BlockbenchWriter(model, project).write());
            Files.writeString(out.resolve(vehicle[0] + "_faces.txt"), faces(model));
            boolean steam = vehicle[0].equals("steam_locomotive");
            ImageIO.write(steam ? preview(model, 20.0, 9.0, 5.0, 19.0) : preview(model, 15.0, 11.0, ORE_PIN, 30.0),
                    "png", out.resolve(vehicle[0] + "_preview.png").toFile());

            if (steam) {
                writeColours(model, model.texture, textures, out);
                steamLocomotive = model;
                steamProject = project;
            } else {
                // the same car with its tub in each of the other colours, and a picture of them all
                BufferedImage plain = model.texture;
                BufferedImage sheet = new BufferedImage(4 * 380, 4 * 280, BufferedImage.TYPE_INT_ARGB);
                for (int i = 0; i < COLOURS.length; i++) {
                    String name = (String) COLOURS[i][0];
                    if (!name.equals(ORE_PLAIN_COLOUR)) {
                        model.texture = repaint(iron, (Integer) COLOURS[i][1], tub, iron);
                        ImageIO.write(model.texture, "png", textures.resolve(name + "_ore_car_texture.png").toFile());
                    }
                    sheet.getGraphics().drawImage(preview(model, 15.0, 11.0, ORE_PIN, 30.0, true).getSubimage(0, 0, 760, 560),
                            (i % 4) * 380, (i / 4) * 280, 380, 280, null);
                    model.texture = plain;
                }
                ImageIO.write(sheet, "png", out.resolve("ore_car_colours.png").toFile());
            }

            System.out.println(vehicle[0] + ": " + before + " boxes from Blockbench, " + model.boxes().size() + " boxes in " + model.parts().size() + " parts now");
        }

        // the tender, built out of the locomotive's paint
        Model tender = new Model();
        tender.id = "tender";
        tender.textureWidth = 256;
        tender.textureHeight = 256;
        tender.texture = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        tender.paintedLike = steamLocomotive;
        tender.free.add(new int[]{0, 0, 256, 256});
        String numbers = tender(tender);
        paintNewBoxes(tender);

        String parts = partsJava(tender, "TenderParts", "the tender", "TenderModel", numbers);
        checkJava(tender, parts);
        Files.writeString(java.resolve("TenderParts.java"), parts);
        ImageIO.write(tender.texture, "png", textures.resolve("tender_texture.png").toFile());

        // (its Blockbench file is the locomotive's, with everything in it changed)
        Map<String, Object> project = map(Json.copy(steamProject));
        project.put("name", "TenderModel");
        map(project.get("resolution")).put("width", (double) tender.textureWidth);
        map(project.get("resolution")).put("height", (double) tender.textureHeight);
        Map<String, Object> picture = map(list(project.get("textures")).get(0));
        picture.put("name", "TenderTexture.png");
        picture.put("relative_path", "TenderTexture.png");
        picture.put("uuid", uuid(tender, "texture"));
        for (String size : List.of("width", "uv_width")) picture.put(size, (double) tender.textureWidth);
        for (String size : List.of("height", "uv_height")) picture.put(size, (double) tender.textureHeight);
        Files.writeString(out.resolve("tender.bbmodel"), new BlockbenchWriter(tender, project).write());

        Files.writeString(out.resolve("tender_faces.txt"), faces(tender));
        ImageIO.write(preview(tender, 17.0, 11.0, TENDER_PIN, 30.0), "png", out.resolve("tender_preview.png").toFile());
        writeColours(tender, steamLocomotive.texture, textures, out);
        System.out.println("tender: " + tender.boxes().size() + " boxes in " + tender.parts().size() + " parts");
    }

    // The same vehicle in each of the other colours of the steam locomotive, and a picture of
    // them all. `like` is the locomotive's own texture (see repaint).
    static void writeColours(Model model, BufferedImage like, Path textures, Path out) throws Exception {
        BufferedImage red = model.texture;
        BufferedImage sheet = new BufferedImage(4 * 380, 4 * 280, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < COLOURS.length; i++) {
            String name = (String) COLOURS[i][0];
            if (!name.equals(PLAIN_COLOUR)) {
                model.texture = repaint(red, (Integer) COLOURS[i][1], null, like);
                ImageIO.write(model.texture, "png", textures.resolve(name + "_" + model.id + "_texture.png").toFile());
            }
            // (the front three-quarter view is the top left of the preview)
            boolean steam = model.id.equals("steam_locomotive");
            sheet.getGraphics().drawImage((steam ? preview(model, 20.0, 9.0, 5.0, 19.0, true) : preview(model, 17.0, 11.0, TENDER_PIN, 30.0, true)).getSubimage(0, 0, 760, 560),
                    (i % 4) * 380, (i / 4) * 280, 380, 280, null);
            model.texture = red;
        }
        ImageIO.write(sheet, "png", out.resolve(model.id + "_colours.png").toFile());
    }
}
