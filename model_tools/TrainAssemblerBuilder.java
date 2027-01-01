import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// Builds the train assembler: the model and the texture of the block, the hazard plates it lays on
// the track, and the panel of its menu.
//
// Run it from the AshenRail folder:
//
//     java model_tools/TrainAssemblerBuilder.java
//
// It writes, into the mod's resources:
//     models/block/train_assembler.json, models/item/train_assembler.json, blockstates/train_assembler.json
//     textures/block/train_assembler.png      the block
//     textures/block/hazard_plate.png         the plates on the track (see HazardPlates.java)
//     textures/gui/train_assembler.png        the panel of the menu (see TrainAssemblerScreen.java)
// and model_tools/out/train_assembler_preview.png, which shows what the block looks like.
//
// To change the shape, edit build(). To change the colours or the painted details, edit paint().
//
// Measurements are in pixels (16 to a block): x is east, y is up, z is south. The front of the
// machine is its north side.
public class TrainAssemblerBuilder {
    static final String ASSETS = "forge-1.20.1-47.4.10-mdk/src/main/resources/assets/ashenrail/";
    static final int TEX = 64;

    // ------------------------------------------------------------------------------------
    // the shape
    // ------------------------------------------------------------------------------------

    enum Face { NORTH, SOUTH, WEST, EAST, UP, DOWN }

    static final class Box {
        String material;
        double[] from, to;
        // turned about this axis ('x', 'y' or 0 for not at all), by this much, around this point
        char axis;
        double angle;
        double[] origin;
        // (sides that are never seen are left out)
        List<Face> hidden = new ArrayList<>();
        int[][] patch = new int[6][];   // for each side: where it is on the texture {u, v, width, height}

        Box turned(char axis, double angle, double ox, double oy, double oz) {
            this.axis = axis;
            this.angle = angle;
            this.origin = new double[]{ox, oy, oz};
            return this;
        }

        Box without(Face... faces) {
            this.hidden.addAll(Arrays.asList(faces));
            return this;
        }
    }

    static final List<Box> BOXES = new ArrayList<>();

    static Box box(String material, double x0, double y0, double z0, double x1, double y1, double z1) {
        Box b = new Box();
        b.material = material;
        b.from = new double[]{x0, y0, z0};
        b.to = new double[]{x1, y1, z1};
        BOXES.add(b);
        return b;
    }

    static final double TABLE = 11.0;   // the top of the table

    static void build() {
        // the plinth, the machine in it, and a post at each corner
        box("plinth", 0, 0, 0, 16, 2, 16);
        box("body", 1, 2, 1, 15, 9, 15).without(Face.UP, Face.DOWN);
        for (int x = 0; x <= 14; x += 14) {
            for (int z = 0; z <= 14; z += 14) box("post", x, 2, z, x + 2, 9, z + 2).without(Face.UP, Face.DOWN);
        }
        box("table", 0, 9, 0, 16, TABLE, 16);

        // the front: a control panel
        box("console", 4, 3, 0.25, 12, 8, 1).without(Face.SOUTH);

        // the left side: a cog wheel, two square plates crossed
        box("cog", 0.1, 3, 5.5, 1, 8, 10.5).without(Face.EAST);
        box("cog2", 0.25, 3, 5.5, 1, 8, 10.5).turned('x', 45, 0.5, 5.5, 8).without(Face.EAST);
        box("hub", -0.25, 4.5, 7, 0.1, 6.5, 9).without(Face.EAST);

        // the right side: two copper pipes
        box("pipe", 15, 2, 4, 16, 9, 5.5).without(Face.WEST, Face.UP, Face.DOWN);
        box("pipe", 15, 2, 6.5, 16, 9, 8).without(Face.WEST, Face.UP, Face.DOWN);

        // on the table: a blueprint on another one, two that are rolled up, and a pencil
        box("under_sheet", 2.5, TABLE, 1.5, 12.5, TABLE + 0.15, 9.5).turned('y', -22.5, 8, 11, 6).without(Face.DOWN);
        box("sheet", 1, TABLE, 1.5, 13, TABLE + 0.4, 10.5).without(Face.DOWN);
        box("roll", 1, TABLE, 12.5, 11, TABLE + 2, 14.5).without(Face.DOWN);
        box("roll2", 2, TABLE, 10.9, 9, TABLE + 1.4, 12.3).turned('y', -22.5, 5, 11, 11.5).without(Face.DOWN);
        box("pencil", 9.5, TABLE + 0.4, 8.5, 12.5, TABLE + 1, 9.1).turned('y', 22.5, 11, 11, 9).without(Face.DOWN);

        // and an arm that reaches over them, with a tool on its end
        box("foot", 12, TABLE, 11.5, 15.5, TABLE + 1, 15).without(Face.DOWN);
        box("arm", 13, TABLE + 1, 12.5, 14.5, 16, 14).without(Face.DOWN);
        // (the beam ends at the back of the head: inside it, their tops would be in the same place)
        box("beam", 13, 14.5, 6, 14.5, 16, 12.5).without(Face.SOUTH, Face.NORTH);
        box("head", 12.5, 13.5, 3.5, 15, 16, 6);
        box("nozzle", 13.25, 12.25, 4.25, 14.25, 13.5, 5.25).without(Face.UP);
    }

    // ------------------------------------------------------------------------------------
    // the paint
    // ------------------------------------------------------------------------------------

    // lightest first
    static final int[] IRON = {0xC9CDD1, 0xAEB3B8, 0x93989E, 0x7A7F85, 0x5E6368};
    static final int[] DARK = {0x676B72, 0x53575D, 0x43474C, 0x34373B, 0x26282B};
    static final int[] YELLOW = {0xF7CC3A, 0xEFBE2A, 0xD9A51F};
    static final int[] BLACK = {0x2C2D30, 0x232427, 0x1B1C1E};
    static final int[] COPPER = {0xE08E6B, 0xC8714F, 0xA8573A, 0x86432C};
    static final int[] BLUE = {0x4D82CF, 0x3A6DBB, 0x315FA6, 0x274D89};
    static final int INK = 0xE6EEF8, INK_FAINT = 0x9DBBE4;

    static double noise(int a, int b, int seed) {
        int n = a * 374761393 + b * 668265263 + seed * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;
        return (n & 0xFFFF) / 65535.0;
    }

    // a shade of a palette, now and then one lighter or darker
    static int shade(int[] palette, int level, int a, int b, int seed) {
        double roll = noise(a, b, seed);
        int offset = roll < 0.12 ? -1 : (roll > 0.88 ? 1 : 0);
        return palette[Math.max(0, Math.min(palette.length - 1, level + offset))];
    }

    // The front panel: a screen with a drawing on it, a round gauge, and lamps over a row of switches.
    static final String[] CONSOLE = {
            "ffffffff",
            "fbbbfGwf",
            "fwwbfwkf",
            "fbwwffff",
            "ffRrYgff",
    };

    // the blueprint on top: a locomotive, drawn in white
    static final String[] SHEET = {
            "ooooooooooo.",
            "o.........oo",
            "o.WWW..W...o",
            "o.W.W..W.f.o",
            "o.WWWWWWWW.o",
            "o.W..f...W.o",
            "o.WWWWWWWWWo",
            "o..W.W..W..o",
            "oooooooooooo",
    };

    // The colour of a place on one side of a box: i across and j down it, as it is seen from outside,
    // of w by h pixels. (Of a side that faces up: i to the east and j to the south.)
    static int paint(String material, Face face, int i, int j, int w, int h) {
        boolean top = face == Face.UP, under = face == Face.DOWN;
        int seed = material.hashCode() + face.ordinal();
        boolean edge = i == 0 || i == w - 1;

        switch (material) {
            case "plinth":
                if (under) return shade(DARK, 4, i, j, seed);
                if (top) return shade(DARK, 1, i, j, seed);
                // black and yellow all round
                return Math.floorMod(i + j, 4) < 2 ? shade(YELLOW, 1, i, j, seed) : shade(BLACK, 1, i, j, seed);

            case "body": {
                // plates of dark iron, and on the back a grille
                if (j == 0) return shade(DARK, 4, i, j, seed);               // the shadow of the table
                if (face == Face.SOUTH && i >= 3 && i < w - 3 && j >= 2 && j < h - 1) {
                    return j % 2 == 0 ? BLACK[2] : shade(DARK, 1, i, j, seed);
                }
                if (face == Face.EAST && i >= 2 && i < 5 && j >= 2 && j < h - 1) return j % 2 == 0 ? BLACK[2] : DARK[0];
                if (j == h - 1) return shade(DARK, 3, i, j, seed);
                return shade(DARK, 2, i, j, seed);
            }

            case "post":
                // a bolt at each end
                if ((j == 1 || j == h - 2) && i == 0) return IRON[0];
                return shade(IRON, i == 0 ? 2 : 3, i, j, seed);

            case "table":
                if (under) return shade(DARK, 4, i, j, seed);
                if (top) {
                    if (edge || j == 0 || j == h - 1) return shade(IRON, 1, i, j, seed);
                    return shade(IRON, 3, i, j, seed);
                }
                if (j == 1) return shade(IRON, 4, i, j, seed);
                return i % 5 == 2 ? IRON[0] : shade(IRON, 2, i, j, seed);

            case "console":
                if (face != Face.NORTH) return shade(IRON, top ? 1 : 4, i, j, seed);
                return switch (CONSOLE[j].charAt(i)) {
                    case 'f' -> shade(IRON, j == 0 ? 1 : 2, i, j, seed);
                    case 'b' -> BLUE[3];
                    case 'G' -> 0xF2F3F4;
                    case 'w' -> INK;
                    case 'k' -> 0xC23A2B;
                    case 'R' -> 0xE0442F;
                    case 'r' -> 0x8C2A1E;
                    case 'Y' -> YELLOW[0];
                    default -> 0x57B84E;
                };

            case "cog":
            case "cog2": {
                if (face != Face.WEST) return shade(IRON, 4, i, j, seed);
                boolean hole = (i == 1 || i == 3) && (j == 1 || j == 3) && material.equals("cog");
                return hole ? DARK[4] : shade(IRON, edge || j == 0 || j == h - 1 ? 1 : 2, i, j, seed);
            }

            case "hub":
                return i == 0 && j == 0 ? COPPER[0] : COPPER[face == Face.WEST ? 1 : 2];

            case "pipe":
                if (j == 1 || j == h - 2) return COPPER[3];                   // a clamp
                return shade(COPPER, i == 0 ? 0 : 1, i, j, seed);

            case "under_sheet":
                return top ? (edge || j == 0 || j == h - 1 ? INK_FAINT : BLUE[3]) : INK_FAINT;

            case "sheet":
                if (!top) return INK_FAINT;
                return switch (SHEET[j].charAt(i)) {
                    case 'o' -> INK_FAINT;
                    case 'W' -> INK;
                    case 'f' -> BLUE[0];
                    default -> shade(BLUE, 2, i, j, seed);
                };

            case "roll":
            case "roll2": {
                // rolled up with the drawing outside, and a band around it
                if (face == Face.WEST || face == Face.EAST) return i == j ? BLUE[3] : INK;
                if (i == w / 2) return 0xC23A2B;
                if (edge) return INK_FAINT;
                int[] across = top ? new int[]{1, 0} : new int[]{1, 2};
                return BLUE[across[Math.min(j, 1)]];
            }

            case "pencil":
                return face == Face.EAST || (top || face == Face.NORTH || face == Face.SOUTH) && i == w - 1 ? BLACK[1] : YELLOW[top ? 0 : 2];

            case "foot":
                return shade(DARK, top ? 0 : 2, i, j, seed);

            case "arm":
            case "beam":
                // bare metal, with a dark bolt at each end of the beam
                if (material.equals("beam") && !top && !under && j == 0 && (i == 1 || i == w - 2)) return IRON[4];
                if (under || !top && j == h - 1) return shade(IRON, 3, i, j, seed);
                return shade(IRON, top ? 0 : 1, i, j, seed);

            case "head":
                if (under) return DARK[4];
                if (!top && j == h - 1) return DARK[3];
                return shade(IRON, top ? 1 : 2, i, j, seed);

            case "nozzle":
                return under ? 0xFF8A3C : COPPER[j == 0 ? 2 : 1];

            default:
                return 0xFF00FF;
        }
    }

    // ------------------------------------------------------------------------------------
    // laying the sides out on the texture
    // ------------------------------------------------------------------------------------

    // how wide and how tall a side is
    static double[] size(Box b, Face face) {
        double dx = b.to[0] - b.from[0], dy = b.to[1] - b.from[1], dz = b.to[2] - b.from[2];
        return switch (face) {
            case NORTH, SOUTH -> new double[]{dx, dy};
            case WEST, EAST -> new double[]{dz, dy};
            default -> new double[]{dx, dz};
        };
    }

    record Side(Box box, Face face, int w, int h) {}

    static BufferedImage layOutAndPaint() {
        List<Side> sides = new ArrayList<>();
        for (Box b : BOXES) {
            for (Face face : Face.values()) {
                if (b.hidden.contains(face)) continue;
                double[] size = size(b, face);
                sides.add(new Side(b, face, Math.max(1, (int) Math.round(size[0])), Math.max(1, (int) Math.round(size[1]))));
            }
        }
        sides.sort((a, b) -> a.h != b.h ? Integer.compare(b.h, a.h) : Integer.compare(b.w, a.w));

        BufferedImage image = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
        // (the sides of boxes that are painted alike share their place)
        java.util.Map<String, int[]> done = new java.util.HashMap<>();
        int u = 0, v = 0, rowHeight = 0;
        for (Side side : sides) {
            String key = side.box.material + side.face + side.w + "x" + side.h;
            int[] patch = done.get(key);
            if (patch == null) {
                if (u + side.w > TEX) {
                    u = 0;
                    v += rowHeight;
                    rowHeight = 0;
                }
                if (v + side.h > TEX) throw new IllegalStateException("the texture is too small");
                patch = new int[]{u, v, side.w, side.h};
                done.put(key, patch);
                for (int j = 0; j < side.h; j++) {
                    for (int i = 0; i < side.w; i++) {
                        image.setRGB(u + i, v + j, 0xFF000000 | paint(side.box.material, side.face, i, j, side.w, side.h));
                    }
                }
                u += side.w;
                rowHeight = Math.max(rowHeight, side.h);
            }
            side.box.patch[side.face.ordinal()] = patch;
        }
        System.out.println("the texture is filled down to row " + (v + rowHeight) + " of " + TEX);
        return image;
    }

    // ------------------------------------------------------------------------------------
    // the files
    // ------------------------------------------------------------------------------------

    static String num(double value) {
        return String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    static String modelJson() {
        StringBuilder out = new StringBuilder();
        out.append("{\n  \"parent\": \"block/block\",\n  \"textures\": {\n    \"all\": \"ashenrail:block/train_assembler\",\n")
                .append("    \"particle\": \"minecraft:block/iron_block\"\n  },\n  \"elements\": [\n");
        for (int n = 0; n < BOXES.size(); n++) {
            Box b = BOXES.get(n);
            out.append("    {\n      \"name\": \"").append(b.material).append("\",\n");
            out.append("      \"from\": [").append(num(b.from[0])).append(", ").append(num(b.from[1])).append(", ").append(num(b.from[2])).append("],\n");
            out.append("      \"to\": [").append(num(b.to[0])).append(", ").append(num(b.to[1])).append(", ").append(num(b.to[2])).append("],\n");
            if (b.axis != 0) {
                out.append("      \"rotation\": {\"origin\": [").append(num(b.origin[0])).append(", ").append(num(b.origin[1])).append(", ").append(num(b.origin[2]))
                        .append("], \"axis\": \"").append(b.axis).append("\", \"angle\": ").append(num(b.angle)).append("},\n");
            }
            out.append("      \"faces\": {\n");
            List<String> faces = new ArrayList<>();
            for (Face face : Face.values()) {
                int[] p = b.patch[face.ordinal()];
                if (p == null) continue;
                double scale = 16.0 / TEX;
                // (the underside of a block is seen mirrored: its v goes from south to north)
                faces.add("        \"" + face.name().toLowerCase(Locale.ROOT) + "\": {\"uv\": [" + num(p[0] * scale) + ", " + num(p[1] * scale) + ", "
                        + num((p[0] + p[2]) * scale) + ", " + num((p[1] + p[3]) * scale) + "], \"texture\": \"#all\""
                        + (face == Face.DOWN && b.from[1] == 0.0 ? ", \"cullface\": \"down\"" : "") + "}");
            }
            out.append(String.join(",\n", faces)).append("\n      }\n    }").append(n < BOXES.size() - 1 ? "," : "").append("\n");
        }
        return out.append("  ]\n}\n").toString();
    }

    static void write(String file, String text) throws Exception {
        Path path = Path.of(file);
        Files.createDirectories(path.getParent());
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
        System.out.println("wrote " + file);
    }

    static void write(String file, BufferedImage image) throws Exception {
        File out = new File(file);
        out.getParentFile().mkdirs();
        ImageIO.write(image, "png", out);
        System.out.println("wrote " + file);
    }

    // ------------------------------------------------------------------------------------
    // the hazard plate
    // ------------------------------------------------------------------------------------

    static final int PLATE_WIDTH = 10;      // pixels across the track, as in HazardPlates.java

    // One block's length of plate. Down the picture is back along the track: its top row is the front. The
    // stripes are arrow heads, which point to the front. What is beside the plate is its edge.
    static BufferedImage hazardPlate() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        int from = (16 - PLATE_WIDTH) / 2;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int along = 15 - y;
                double across = Math.abs(x - 7.5);
                int colour;
                if (x < from || x >= 16 - from) {
                    colour = shade(DARK, 3, x, y, 5);
                } else {
                    boolean yellow = Math.floorMod(along + (int) across, 8) < 4;
                    colour = yellow ? shade(YELLOW, 1, x, y, 6) : shade(BLACK, 1, x, y, 7);
                    // worn here and there
                    if (noise(x, y, 8) < 0.05) colour = yellow ? 0xB98F22 : 0x3B3D41;
                }
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        return image;
    }

    // ------------------------------------------------------------------------------------
    // the panel of the menu: the numbers are the same as in TrainAssemblerScreen and -Menu
    // ------------------------------------------------------------------------------------

    static final int WIDTH = 347, HEIGHT = 238, PICTURE_WIDTH = 512, PICTURE_HEIGHT = 256;
    static final int OUTLINE = 0xFF000000, FACE = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, SHADE = 0xFF555555, SLOT = 0xFF8B8B8B, SLOT_DARK = 0xFF373737;
    static final int INVENTORY_X = 179, INVENTORY_Y = 156, HOTBAR_Y = 214;
    static final int NAME_X = 7, NAME_Y = 7, NAME_WIDTH = 166, NAME_HEIGHT = 14;
    static final int LIST_X = 8, LIST_Y = 38, LIST_WIDTH = 164, LIST_HEIGHT = 12 * 16, BAR_WIDTH = 6;
    static final int CAR_X = 178, CAR_WIDTH = 162, VIEW_Y = 23, VIEW_HEIGHT = 59, NEEDS_Y = 101, NEEDS_HEIGHT = 33;
    static final int ICON_U = 352, ICON_V = 0, ICON_WIDTH = 11, ICON_HEIGHT = 12;

    static BufferedImage panel;

    static void fill(int x0, int y0, int x1, int y1, int colour) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) panel.setRGB(x, y, colour);
    }

    // something let into the panel: dark at the top left, light at the bottom right
    static void sunk(int x, int y, int width, int height, int colour) {
        fill(x, y, x + width, y + height, colour);
        fill(x, y, x + width - 1, y + 1, SLOT_DARK);
        fill(x, y, x + 1, y + height - 1, SLOT_DARK);
        fill(x + 1, y + height - 1, x + width, y + height, LIGHT);
        fill(x + width - 1, y + 1, x + width, y + height, LIGHT);
    }

    static BufferedImage menuPanel() {
        panel = new BufferedImage(PICTURE_WIDTH, PICTURE_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        // (as the game's own panels: a black outline with its corners off, light at the top left)
        fill(2, 0, WIDTH - 2, HEIGHT, OUTLINE);
        fill(0, 2, WIDTH, HEIGHT - 2, OUTLINE);
        fill(1, 1, WIDTH - 1, HEIGHT - 1, OUTLINE);
        fill(2, 1, WIDTH - 3, 3, LIGHT);
        fill(1, 2, 3, HEIGHT - 3, LIGHT);
        fill(3, HEIGHT - 3, WIDTH - 2, HEIGHT - 1, SHADE);
        fill(WIDTH - 3, 3, WIDTH - 1, HEIGHT - 2, SHADE);
        fill(3, 3, WIDTH - 3, HEIGHT - 3, FACE);
        panel.setRGB(3, 3, LIGHT);
        panel.setRGB(WIDTH - 4, HEIGHT - 4, SHADE);
        panel.setRGB(2, HEIGHT - 3, FACE);
        panel.setRGB(WIDTH - 3, 2, FACE);

        // the train: its name, and the list of its cars, which is dark, with a groove for its bar
        sunk(NAME_X, NAME_Y, NAME_WIDTH, NAME_HEIGHT, 0xFF101010);
        sunk(LIST_X - 1, LIST_Y - 1, LIST_WIDTH + 2, LIST_HEIGHT + 2, 0xFF3A3A3A);
        fill(LIST_X + LIST_WIDTH - BAR_WIDTH, LIST_Y, LIST_X + LIST_WIDTH, LIST_Y + LIST_HEIGHT, 0xFF262626);
        // the car to add: the car itself, and what it is made of
        sunk(CAR_X, VIEW_Y, CAR_WIDTH, VIEW_HEIGHT, 0xFF000000);
        sunk(CAR_X, NEEDS_Y - 1, CAR_WIDTH, NEEDS_HEIGHT + 2, 0xFFB4B4B4);
        for (int column = 0; column < 9; column++) {
            for (int row = 0; row < 3; row++) sunk(INVENTORY_X - 1 + column * 18, INVENTORY_Y - 1 + row * 18, 18, 18, SLOT);
            sunk(INVENTORY_X - 1 + column * 18, HOTBAR_Y - 1, 18, 18, SLOT);
        }
        for (int icon = 0; icon < 3; icon++) for (int looks = 0; looks < 3; looks++) icon(icon, looks);
        return panel;
    }

    // The buttons in the list, 11 by 12: two arrows, and a trash can.
    static final String[][] ICONS = {
            {
                    "...........",
                    "...........",
                    "...........",
                    ".....#.....",
                    "....###....",
                    "...#####...",
                    "..#######..",
                    ".....#.....",
                    ".....#.....",
                    "...........",
                    "...........",
                    "...........",
            },
            {
                    "...........",
                    "...........",
                    "...........",
                    ".....#.....",
                    ".....#.....",
                    "..#######..",
                    "...#####...",
                    "....###....",
                    ".....#.....",
                    "...........",
                    "...........",
                    "...........",
            },
            {
                    "...........",
                    "...........",
                    ".....#.....",
                    "...#####...",
                    "...........",
                    "...#####...",
                    "...#.#.#...",
                    "...#.#.#...",
                    "...#####...",
                    "...........",
                    "...........",
                    "...........",
            },
    };

    // looks: 0 by itself, 1 under the pointer, 2 when it is no use
    static void icon(int icon, int looks) {
        boolean red = icon == 2;
        int face = looks == 2 ? 0xFF4A4A4A : red ? (looks == 1 ? 0xFFF0554A : 0xFFC62A20) : (looks == 1 ? 0xFFA9B6D6 : 0xFF8B8B8B);
        int light = looks == 2 ? 0xFF565656 : red ? (looks == 1 ? 0xFFFF8A80 : 0xFFD9594F) : (looks == 1 ? 0xFFDCE4F7 : 0xFFBDBDBD);
        int dark = looks == 2 ? 0xFF404040 : red ? 0xFF7A120C : 0xFF555555;
        int drawing = looks == 2 ? 0xFF6E6E6E : 0xFFFFFFFF;

        int x0 = ICON_U + icon * ICON_WIDTH, y0 = ICON_V + looks * ICON_HEIGHT, x1 = x0 + ICON_WIDTH, y1 = y0 + ICON_HEIGHT;
        fill(x0, y0, x1, y1, OUTLINE);
        fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, dark);
        fill(x0 + 1, y0 + 1, x1 - 2, y1 - 2, light);
        fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, face);
        for (int y = 0; y < ICON_HEIGHT; y++) {
            for (int x = 0; x < ICON_WIDTH; x++) {
                if (ICONS[icon][y].charAt(x) == '#') panel.setRGB(x0 + x, y0 + y, drawing);
            }
        }
    }

    // ------------------------------------------------------------------------------------
    // the preview picture
    // ------------------------------------------------------------------------------------

    // the corners of a side as its picture goes: top left, top right, bottom right, bottom left
    static double[][] corners(Box b, Face face) {
        double x0 = b.from[0], y0 = b.from[1], z0 = b.from[2], x1 = b.to[0], y1 = b.to[1], z1 = b.to[2];
        double[][] c = switch (face) {
            case NORTH -> new double[][]{{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}};
            case SOUTH -> new double[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}};
            case WEST -> new double[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}};
            case EAST -> new double[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}};
            case UP -> new double[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
            case DOWN -> new double[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}};
        };
        if (b.axis == 0) return c;
        double cos = Math.cos(Math.toRadians(b.angle)), sin = Math.sin(Math.toRadians(b.angle));
        for (double[] p : c) {
            double x = p[0] - b.origin[0], y = p[1] - b.origin[1], z = p[2] - b.origin[2];
            double[] q = b.axis == 'x' ? new double[]{x, y * cos - z * sin, y * sin + z * cos} : new double[]{x * cos + z * sin, y, z * cos - x * sin};
            for (int k = 0; k < 3; k++) p[k] = q[k] + b.origin[k];
        }
        return c;
    }

    static void view(BufferedImage out, BufferedImage texture, double yaw, double pitch, double scale, int left, int top, int size) {
        double[] depth = new double[size * size];
        Arrays.fill(depth, -1.0e9);
        double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw)), cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
        for (Box b : BOXES) {
            for (Face face : Face.values()) {
                int[] patch = b.patch[face.ordinal()];
                if (patch == null) continue;
                double[][] c = corners(b, face);
                double light = switch (face) { case UP -> 1.0; case DOWN -> 0.5; case NORTH, SOUTH -> 0.8; default -> 0.6; };
                double[][] s = new double[4][];
                for (int k = 0; k < 4; k++) {
                    double x = c[k][0] - 8, y = c[k][1] - 8, z = c[k][2] - 8;
                    double rx = x * cy - z * sy, rz = x * sy + z * cy;
                    // (seen from the north, which has east on the left)
                    s[k] = new double[]{size / 2.0 - rx * scale, size / 2.0 - (y * cp - -rz * -sp) * scale, -rz * cp + y * sp};
                    s[k][1] = size / 2.0 - (y * cp + rz * sp) * scale;
                }
                for (int[] t : new int[][]{{0, 1, 2}, {0, 2, 3}}) {
                    double[] p = s[t[0]], q = s[t[1]], r = s[t[2]];
                    double area = (q[0] - p[0]) * (r[1] - p[1]) - (r[0] - p[0]) * (q[1] - p[1]);
                    if (Math.abs(area) < 1.0e-9) continue;
                    double[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                    for (int py = 0; py < size; py++) {
                        for (int px = 0; px < size; px++) {
                            double fx = px + 0.5, fy = py + 0.5;
                            double wq = ((fx - p[0]) * (r[1] - p[1]) - (r[0] - p[0]) * (fy - p[1])) / area;
                            double wr = ((q[0] - p[0]) * (fy - p[1]) - (fx - p[0]) * (q[1] - p[1])) / area;
                            double wp = 1.0 - wq - wr;
                            if (wp < -1e-9 || wq < -1e-9 || wr < -1e-9) continue;
                            double d = p[2] * wp + q[2] * wq + r[2] * wr;
                            if (d <= depth[py * size + px]) continue;
                            depth[py * size + px] = d;
                            double u = uv[t[0]][0] * wp + uv[t[1]][0] * wq + uv[t[2]][0] * wr, v = uv[t[0]][1] * wp + uv[t[1]][1] * wq + uv[t[2]][1] * wr;
                            int rgb = texture.getRGB(patch[0] + Math.min(patch[2] - 1, (int) (u * patch[2])), patch[1] + Math.min(patch[3] - 1, (int) (v * patch[3])));
                            int shaded = 0;
                            for (int shift = 16; shift >= 0; shift -= 8) shaded = (shaded << 8) | (int) (((rgb >> shift) & 255) * light);
                            out.setRGB(left + px, top + py, 0xFF000000 | shaded);
                        }
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (!new File(ASSETS).isDirectory()) throw new IllegalStateException("run this from the AshenRail folder");
        build();
        BufferedImage texture = layOutAndPaint();

        write(ASSETS + "textures/block/train_assembler.png", texture);
        write(ASSETS + "models/block/train_assembler.json", modelJson());
        write(ASSETS + "models/item/train_assembler.json", "{\n  \"parent\": \"ashenrail:block/train_assembler\"\n}\n");
        String model = "{\"model\": \"ashenrail:block/train_assembler\"";
        write(ASSETS + "blockstates/train_assembler.json", "{\n  \"variants\": {\n"
                + "    \"facing=north\": " + model + "},\n"
                + "    \"facing=east\": " + model + ", \"y\": 90},\n"
                + "    \"facing=south\": " + model + ", \"y\": 180},\n"
                + "    \"facing=west\": " + model + ", \"y\": 270}\n  }\n}\n");
        write(ASSETS + "textures/block/hazard_plate.png", hazardPlate());
        write(ASSETS + "textures/gui/train_assembler.png", menuPanel());

        BufferedImage preview = new BufferedImage(1440, 960, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 960; y++) for (int x = 0; x < 1440; x++) preview.setRGB(x, y, 0xFF8FB4D9);
        view(preview, texture, 35, 30, 20, 0, 0, 480);
        view(preview, texture, -35, 30, 20, 480, 0, 480);
        view(preview, texture, 145, 30, 20, 960, 0, 480);
        view(preview, texture, 0, 12, 22, 0, 480, 480);
        view(preview, texture, 20, 62, 20, 480, 480, 480);
        view(preview, texture, -100, 20, 20, 960, 480, 480);
        write("model_tools/out/train_assembler_preview.png", preview);
    }
}
