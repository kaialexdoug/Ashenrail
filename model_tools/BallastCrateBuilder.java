import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Builds the track ballast crate: an open box of gray metal with black and yellow stripes round its top,
// full of broken rock.
//
// Run it from the AshenRail folder:
//
//     java model_tools/BallastCrateBuilder.java
//
// It writes, into the mod's resources:
//     models/block/track_ballast_crate.json, models/item/track_ballast_crate.json, blockstates/track_ballast_crate.json
//     textures/block/track_ballast_crate.png
// and model_tools/out/track_ballast_crate_preview.png, which shows what the block looks like.
//
// To change the shape, edit build(). To change the colours or the painted details, edit paint().
// Measurements are in pixels (16 to a block): x is east, y is up, z is south. All four sides are alike.
public class BallastCrateBuilder {
    static final String ASSETS = "forge-1.20.1-47.4.10-mdk/src/main/resources/assets/ashenrail/";
    static final String NAME = "track_ballast_crate";
    static final int TEX = 64;

    enum Face { NORTH, SOUTH, WEST, EAST, UP, DOWN }

    static final class Box {
        String material;
        double[] from, to;
        // (sides that are never seen are left out)
        List<Face> hidden = new ArrayList<>();
        int[][] patch = new int[6][];   // for each side: where it is on the texture {u, v, width, height}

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

    // how high the ballast lies in it, just below the rim, and how thick its walls are
    static final double BED = 15.0, WALL = 2.0;

    static void build() {
        box("base", 0, 0, 0, 16, 2, 16);
        // the four sides, a little behind the posts at the corners and the frame on top
        box("side", 2, 2, 0.5, 14, 11, 1).without(Face.UP, Face.DOWN, Face.SOUTH, Face.WEST, Face.EAST);
        box("side", 2, 2, 15, 14, 11, 15.5).without(Face.UP, Face.DOWN, Face.NORTH, Face.WEST, Face.EAST);
        box("side", 0.5, 2, 2, 1, 11, 14).without(Face.UP, Face.DOWN, Face.NORTH, Face.SOUTH, Face.EAST);
        box("side", 15, 2, 2, 15.5, 11, 14).without(Face.UP, Face.DOWN, Face.NORTH, Face.SOUTH, Face.WEST);
        for (int x = 0; x <= 14; x += 14) {
            for (int z = 0; z <= 14; z += 14) box("post", x, 2, z, x + 2, 11, z + 2).without(Face.UP, Face.DOWN);
        }
        // the frame, with the stripes on it. (Two of its bars lie between the other two.)
        box("frame", 0, 11, 0, 16, 16, WALL);
        box("frame", 0, 11, 16 - WALL, 16, 16, 16);
        box("frame", 0, 11, WALL, WALL, 16, 16 - WALL).without(Face.NORTH, Face.SOUTH);
        box("frame", 16 - WALL, 11, WALL, 16, 16, 16 - WALL).without(Face.NORTH, Face.SOUTH);

        box("bed", WALL, BED - 1, WALL, 16 - WALL, BED, 16 - WALL).without(Face.DOWN, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST);
    }

    // ------------------------------------------------------------------------------------
    // the paint (lightest first; the metal and the stripes are those of the train assembler)
    // ------------------------------------------------------------------------------------

    static final int[] IRON = {0xC9CDD1, 0xAEB3B8, 0x93989E, 0x7A7F85, 0x5E6368};
    static final int[] DARK = {0x676B72, 0x53575D, 0x43474C, 0x34373B, 0x26282B};
    static final int[] YELLOW = {0xF7CC3A, 0xEFBE2A, 0xD9A51F};
    static final int[] BLACK = {0x2C2D30, 0x232427, 0x1B1C1E};
    // broken rock: light gray, gray with a little blue, with a little brown, and a dark one, each from its
    // lit side to its shadow
    static final int[][] ROCK = {
            {0xB0B2B3, 0x9B9EA0, 0x85888A, 0x6A6C6F},
            {0x9DA1A5, 0x888C91, 0x73777C, 0x5A5E63},
            {0xA29D96, 0x8D8882, 0x78736D, 0x5D5A55},
            {0x85888B, 0x717477, 0x5F6265, 0x4B4E51},
    };
    static final int GAP = 0x3A3C3F;

    // The ballast from above: sharp stones of all sizes, lying close. a to d are the four shades of the first
    // rock, e to h those of the second, and so on; a dot is a gap between the stones.
    static final String[] BALLAST = {
            "bg.i.ddo.nnn",
            "cij.ff.enno.",
            "djjkfgeffppa",
            "ekllh.fghmma",
            "fee.mm.h.mnn",
            "hef.mnoefno.",
            "ffgmnopff..n",
            "cemno.fghmnm",
            "efgo.ff.nnon",
            "fghifghh..e.",
            "o.iijhmmeefg",
            ".abjk.mn.fgh",
    };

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

    // The colour of a place on one side of a box: i across and j down it, as it is seen from outside,
    // of w by h pixels. (Of a side that faces up: i to the east and j to the south.) start: how far from the
    // crate's left edge the side begins, or -1 if it is not on the crate's outside.
    static int paint(String material, Face face, int i, int j, int w, int h, int start) {
        boolean top = face == Face.UP, under = face == Face.DOWN;
        int seed = material.hashCode();

        switch (material) {
            case "base":
                if (under) return shade(DARK, 3, i, j, seed);
                return shade(DARK, j == 0 ? 1 : 3, i, j, seed);

            case "side": {
                // a pressed sheet: upright ribs, each light on its left and dark on its right, under the
                // shadow of the frame; some of the paint has run off at the bottom
                if (j == 0) return shade(DARK, 2, i, j, seed);
                int rib = i % 4;
                int level = rib == 1 ? 1 : rib == 2 ? 2 : rib == 3 ? 4 : 3;
                // (a scratch here and there)
                return IRON[Math.min(4, level + (j == h - 1 || noise(i, j, seed) < 0.06 ? 1 : 0))];
            }

            case "post":
                // a bolt at each end
                if ((j == 1 || j == h - 2) && i == 0) return IRON[0];
                return shade(IRON, i == 0 ? 2 : 3, i, j, seed);

            case "frame": {
                if (top) return shade(IRON, 1, i, j, seed);
                if (under) return DARK[3];
                // the stripes, between two edges of metal
                if (j == 0) return shade(IRON, 1, i, j, seed);
                if (start < 0) return shade(DARK, 2, i, j, seed);
                boolean yellow = Math.floorMod(start + i + j, 8) < 4;
                // (worn here and there)
                if (noise(start + i, j, 8) < 0.04) return yellow ? 0xB98F22 : 0x3B3D41;
                return yellow ? shade(YELLOW, 1, i, j, seed) : shade(BLACK, 1, i, j, seed);
            }

            case "bed": {
                char c = BALLAST[j].charAt(i);
                return c == '.' ? GAP : ROCK[(c - 'a') / 4][(c - 'a') % 4];
            }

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

    record Side(Box box, Face face, int w, int h) {
        int start() {
            double start = switch (this.face) {
                case NORTH -> this.box.from[2] == 0 ? 16 - this.box.to[0] : -1;
                case SOUTH -> this.box.to[2] == 16 ? this.box.from[0] : -1;
                case WEST -> this.box.from[0] == 0 ? this.box.from[2] : -1;
                case EAST -> this.box.to[0] == 16 ? 16 - this.box.to[2] : -1;
                default -> -1;
            };
            return (int) start;
        }
    }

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
        // (sides that are painted alike share their place)
        Map<String, int[]> done = new HashMap<>();
        int u = 0, v = 0, rowHeight = 0;
        for (Side side : sides) {
            String kind = side.face == Face.UP || side.face == Face.DOWN ? side.face.name() : "ROUND";
            String key = side.box.material + kind + side.w + "x" + side.h + (side.box.material.equals("frame") ? "from" + side.start() : "");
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
                        image.setRGB(u + i, v + j, 0xFF000000 | paint(side.box.material, side.face, i, j, side.w, side.h, side.start()));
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

    static String at(double[] p) {
        return "[" + num(p[0]) + ", " + num(p[1]) + ", " + num(p[2]) + "]";
    }

    static String modelJson() {
        List<String> elements = new ArrayList<>();
        for (Box b : BOXES) {
            StringBuilder out = new StringBuilder("    {\n      \"name\": \"" + b.material + "\",\n");
            out.append("      \"from\": ").append(at(b.from)).append(",\n      \"to\": ").append(at(b.to)).append(",\n");
            List<String> faces = new ArrayList<>();
            for (Face face : Face.values()) {
                int[] p = b.patch[face.ordinal()];
                if (p == null) continue;
                double scale = 16.0 / TEX;
                faces.add("        \"" + face.name().toLowerCase(Locale.ROOT) + "\": {\"uv\": [" + num(p[0] * scale) + ", " + num(p[1] * scale) + ", "
                        + num((p[0] + p[2]) * scale) + ", " + num((p[1] + p[3]) * scale) + "], \"texture\": \"#all\""
                        + (face == Face.DOWN && b.from[1] == 0.0 ? ", \"cullface\": \"down\"" : "") + "}");
            }
            elements.add(out + "      \"faces\": {\n" + String.join(",\n", faces) + "\n      }\n    }");
        }
        return "{\n  \"parent\": \"block/block\",\n  \"textures\": {\n    \"all\": \"ashenrail:block/" + NAME + "\",\n"
                + "    \"particle\": \"minecraft:block/iron_block\"\n  },\n  \"elements\": [\n" + String.join(",\n", elements) + "\n  ]\n}\n";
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
    // the preview picture
    // ------------------------------------------------------------------------------------

    // the corners of a side as its picture goes: top left, top right, bottom right, bottom left
    static double[][] corners(Box b, Face face) {
        double x0 = b.from[0], y0 = b.from[1], z0 = b.from[2], x1 = b.to[0], y1 = b.to[1], z1 = b.to[2];
        return switch (face) {
            case NORTH -> new double[][]{{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}};
            case SOUTH -> new double[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}};
            case WEST -> new double[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}};
            case EAST -> new double[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}};
            case UP -> new double[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
            case DOWN -> new double[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}};
        };
    }

    static final double[] LIGHT = {0.8, 0.8, 0.6, 0.6, 1.0, 0.5};

    // seen from a corner, from as far up as `pitch` degrees
    static void draw(BufferedImage out, BufferedImage texture, int midX, int midY, double size, double yaw, double pitch) {
        double[][] depth = new double[out.getHeight()][out.getWidth()];
        for (double[] row : depth) Arrays.fill(row, -1e9);
        double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw)), cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
        for (Box b : BOXES) for (Face face : Face.values()) {
            int[] patch = b.patch[face.ordinal()];
            if (patch == null) continue;
            double[][] c = corners(b, face), p = new double[4][];
            for (int k = 0; k < 4; k++) {
                double x = c[k][0] - 8, y = c[k][1] - 8, z = c[k][2] - 8;
                double across = x * cy + z * sy, toward = z * cy - x * sy;
                p[k] = new double[]{midX + across * size, midY - (y * cp - toward * sp) * size, y * sp + toward * cp};
            }
            // (sides that face away are not seen)
            if ((p[1][0] - p[0][0]) * (p[3][1] - p[0][1]) - (p[1][1] - p[0][1]) * (p[3][0] - p[0][0]) <= 0) continue;
            int steps = (int) (size * 24);
            for (int s = 0; s < steps; s++) for (int t = 0; t < steps; t++) {
                double fs = (s + 0.5) / steps, ft = (t + 0.5) / steps;
                double[] q = new double[3];
                for (int k = 0; k < 3; k++) q[k] = p[0][k] + (p[1][k] - p[0][k]) * fs + (p[3][k] - p[0][k]) * ft;
                int px = (int) q[0], py = (int) q[1];
                if (px < 0 || py < 0 || px >= out.getWidth() || py >= out.getHeight() || q[2] <= depth[py][px]) continue;
                depth[py][px] = q[2];
                int colour = texture.getRGB(patch[0] + (int) (fs * patch[2]), patch[1] + (int) (ft * patch[3]));
                double light = LIGHT[face.ordinal()];
                out.setRGB(px, py, 0xFF000000 | (int) ((colour >> 16 & 255) * light) << 16 | (int) ((colour >> 8 & 255) * light) << 8 | (int) ((colour & 255) * light));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        build();
        BufferedImage texture = layOutAndPaint();
        write(ASSETS + "textures/block/" + NAME + ".png", texture);
        write(ASSETS + "models/block/" + NAME + ".json", modelJson());
        write(ASSETS + "models/item/" + NAME + ".json", "{\n  \"parent\": \"ashenrail:block/" + NAME + "\"\n}\n");
        write(ASSETS + "blockstates/" + NAME + ".json", "{\n  \"variants\": {\n    \"\": {\"model\": \"ashenrail:block/" + NAME + "\"}\n  }\n}\n");

        BufferedImage preview = new BufferedImage(1000, 560, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 560; y++) for (int x = 0; x < 1000; x++) preview.setRGB(x, y, 0xFF8FB4D9);
        draw(preview, texture, 250, 290, 18, 35, 30);
        draw(preview, texture, 740, 290, 18, 20, 60);
        write("model_tools/out/" + NAME + "_preview.png", preview);
    }
}
