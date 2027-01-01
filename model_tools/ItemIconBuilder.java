import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Draws the inventory icons of the vehicles that RollingStockBuilder makes (the steam
// locomotive, the ore car and the tender): the vehicle seen from the side, one texture pixel per icon pixel,
// on a see-through background. It reads the boxes straight out of the class that holds them
// (SteamLocomotiveParts, OreCarParts: Blockbench's export as model_tools/RollingStockBuilder.java
// leaves it) and colours them from the entity texture, so the icon always matches the vehicle.
// Run it again after RollingStockBuilder.
//
// Run it from the AshenRail folder:
//
//     java model_tools/ItemIconBuilder.java
//
// It writes, for every line in VEHICLES:
//     <mod>/src/main/resources/assets/ashenrail/textures/item/<item id>.png
//
// To add a vehicle, add a line to VEHICLES and run it again. Each icon also needs a small
// models/item/<item id>.json next to the others, which is written by hand.
//
// (The electric locomotive is not in the list: model_tools/ElectricLocoBuilder.java builds its
// model, and draws its icon the same way while it is at it.)
public class ItemIconBuilder {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";
    static final int SIZE = 64;   // the icon is SIZE x SIZE pixels

    // {class that holds the boxes, entity texture, item id}
    static final String[][] VEHICLES = {
            {"SteamLocomotiveParts", "steam_locomotive_texture", "steam_locomotive"},
            {"OreCarParts", "ore_car_texture", "ore_car"},
            {"TenderParts", "tender_texture", "tender"},
    };

    // ------------------------------------------------------------------------------------
    // reading the model class
    // ------------------------------------------------------------------------------------

    static final class Part {
        Part parent;
        double x, y, z;            // where the part sits inside its parent
        double xRot, yRot, zRot;   // how it is turned, in radians
    }

    static final class Box {
        Part part;
        double u, v;               // where its patch of the texture starts
        double x, y, z, dx, dy, dz;
        double grow;               // the CubeDeformation: how far every side is pushed out
        boolean mirror;
    }

    static final class Model {
        final List<Box> boxes = new ArrayList<>();
        int textureWidth, textureHeight;
    }

    // one part: PartDefinition <name> = <parent>.addOrReplaceChild(...);
    static final Pattern PART = Pattern.compile("PartDefinition (\\w+) = (\\w+)\\.addOrReplaceChild\\((.*?);", Pattern.DOTALL);

    // the pieces inside it, in the order they are written
    static final Pattern STEP = Pattern.compile(
            "\\.texOffs\\(([^()]*)\\)"
                    + "|\\.mirror\\((false)?\\)"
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

    static Model read(String source) {
        Model model = new Model();
        Map<String, Part> parts = new HashMap<>();

        Matcher partMatch = PART.matcher(source);
        while (partMatch.find()) {
            Part part = new Part();
            part.parent = parts.get(partMatch.group(2));   // nothing for the root, which is right
            parts.put(partMatch.group(1), part);

            double u = 0, v = 0;
            boolean mirror = false;

            Matcher step = STEP.matcher(partMatch.group(3));
            while (step.find()) {
                String found = step.group();
                if (found.startsWith(".texOffs")) {
                    double[] n = numbers(step.group(1));
                    u = n[0];
                    v = n[1];
                } else if (found.startsWith(".mirror")) {
                    mirror = step.group(2) == null;
                } else if (found.startsWith(".addBox")) {
                    double[] n = numbers(step.group(3));
                    if (n.length != 6) throw new IllegalStateException("a box this tool cannot read: " + found);
                    Box box = new Box();
                    box.part = part;
                    box.u = u;
                    box.v = v;
                    box.x = n[0];
                    box.y = n[1];
                    box.z = n[2];
                    box.dx = n[3];
                    box.dy = n[4];
                    box.dz = n[5];
                    box.grow = step.group(4) == null ? 0.0 : numbers(step.group(4))[0];
                    box.mirror = mirror;
                    model.boxes.add(box);
                } else {
                    double[] n = numbers(step.group(6));
                    switch (step.group(5)) {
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
        if (parts.size() != count(source, ".addOrReplaceChild(")) throw new IllegalStateException("could not read every part");
        if (model.boxes.size() != count(source, ".addBox(")) throw new IllegalStateException("could not read every box");

        Matcher size = TEXTURE_SIZE.matcher(source);
        if (!size.find()) throw new IllegalStateException("could not find the texture size");
        model.textureWidth = Integer.parseInt(size.group(1));
        model.textureHeight = Integer.parseInt(size.group(2));
        return model;
    }

    // ------------------------------------------------------------------------------------
    // drawing
    // ------------------------------------------------------------------------------------

    // a corner of a box, moved to where its part (and the parts above it) put it
    static double[] place(Part p, double x, double y, double z) {
        for (; p != null; p = p.parent) {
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

    // drawn large first, then cut down to the icon
    static final int ROOM = 256;

    static final class Canvas {
        final int[] colour = new int[ROOM * ROOM];
        final double[] depth = new double[ROOM * ROOM];

        Canvas() {
            Arrays.fill(depth, Double.NEGATIVE_INFINITY);
        }
    }

    // Looking at the vehicle from its side with the front (+z) on the right. In model space y
    // already points down, like the rows of a picture. Returns {picture x, picture y, depth,
    // texture u, texture v}; a bigger depth is nearer the viewer.
    static double[] corner(Box box, double[] at, double u, double v) {
        double[] placed = place(box.part, at[0], at[1], at[2]);
        return new double[]{ROOM / 2.0 + placed[2], ROOM / 2.0 + placed[1], placed[0], u, v};
    }

    // one side of a box. the game gives its four corners these corners of the texture patch:
    // (u1, v0), (u0, v0), (u0, v1), (u1, v1)
    static void face(Canvas canvas, BufferedImage texture, Model model, Box box,
                     double[] a, double[] b, double[] c, double[] d, double u0, double v0, double u1, double v1) {
        double[][] p = {corner(box, a, u1, v0), corner(box, b, u0, v0), corner(box, c, u0, v1), corner(box, d, u1, v1)};
        double[] patch = {Math.min(u0, u1), Math.min(v0, v1), Math.max(u0, u1), Math.max(v0, v1)};
        fill(canvas, texture, model, patch, p[0], p[1], p[2]);
        fill(canvas, texture, model, patch, p[0], p[2], p[3]);
    }

    static void fill(Canvas canvas, BufferedImage texture, Model model, double[] patch, double[] a, double[] b, double[] c) {
        double area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
        if (Math.abs(area) < 1.0e-9) return;   // seen edge-on

        int minX = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int maxX = (int) Math.min(ROOM - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int minY = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int maxY = (int) Math.min(ROOM - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));

        // the texture file may be bigger than the model says (a high resolution texture)
        double scaleU = texture.getWidth() / (double) model.textureWidth;
        double scaleV = texture.getHeight() / (double) model.textureHeight;

        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                double px = x + 0.5, py = y + 0.5;
                double wa = ((b[0] - px) * (c[1] - py) - (c[0] - px) * (b[1] - py)) / area;
                double wb = ((c[0] - px) * (a[1] - py) - (a[0] - px) * (c[1] - py)) / area;
                double wc = 1.0 - wa - wb;
                if (wa < 0.0 || wb < 0.0 || wc < 0.0) continue;

                double depth = wa * a[2] + wb * b[2] + wc * c[2];
                int at = y * ROOM + x;
                if (depth <= canvas.depth[at]) continue;

                // stay inside this side's own patch of the texture
                double u = Math.min(Math.max(wa * a[3] + wb * b[3] + wc * c[3], patch[0]), patch[2] - 0.001);
                double v = Math.min(Math.max(wa * a[4] + wb * b[4] + wc * c[4], patch[1]), patch[3] - 0.001);
                int tu = (int) Math.floor(u * scaleU), tv = (int) Math.floor(v * scaleV);
                if (tu < 0 || tv < 0 || tu >= texture.getWidth() || tv >= texture.getHeight()) continue;

                int argb = texture.getRGB(tu, tv);
                if ((argb >>> 24) < 26) continue;   // see-through, like the game's cutout

                canvas.colour[at] = 0xFF000000 | argb;
                canvas.depth[at] = depth;
            }
        }
    }

    static BufferedImage icon(Model model, BufferedImage texture) {
        Canvas canvas = new Canvas();

        for (Box box : model.boxes) {
            double x0 = box.x - box.grow, y0 = box.y - box.grow, z0 = box.z - box.grow;
            double x1 = box.x + box.dx + box.grow, y1 = box.y + box.dy + box.grow, z1 = box.z + box.dz + box.grow;
            if (box.mirror) {
                double t = x0; x0 = x1; x1 = t;
            }

            // the corners and the texture patches, laid out the way the game does it
            double[] nnn = {x0, y0, z0}, pnn = {x1, y0, z0}, ppn = {x1, y1, z0}, npn = {x0, y1, z0};
            double[] nnp = {x0, y0, z1}, pnp = {x1, y0, z1}, ppp = {x1, y1, z1}, npp = {x0, y1, z1};

            double u0 = box.u, u1 = u0 + box.dz, u2 = u1 + box.dx, u3 = u2 + box.dx, u4 = u2 + box.dz, u5 = u4 + box.dx;
            double v0 = box.v, v1 = v0 + box.dz, v2 = v1 + box.dy;

            face(canvas, texture, model, box, pnp, nnp, nnn, pnn, u1, v0, u2, v1);   // the y0 side
            face(canvas, texture, model, box, ppn, npn, npp, ppp, u2, v1, u3, v0);   // the y1 side
            face(canvas, texture, model, box, nnn, nnp, npp, npn, u0, v1, u1, v2);   // the x0 side
            face(canvas, texture, model, box, pnn, nnn, npn, ppn, u1, v1, u2, v2);   // the z0 side
            face(canvas, texture, model, box, pnp, pnn, ppn, ppp, u2, v1, u4, v2);   // the x1 side
            face(canvas, texture, model, box, nnp, pnp, ppp, npp, u4, v1, u5, v2);   // the z1 side
        }

        // find what was drawn and put it in the middle of the icon
        int minX = ROOM, minY = ROOM, maxX = -1, maxY = -1;
        for (int y = 0; y < ROOM; y++) {
            for (int x = 0; x < ROOM; x++) {
                if (canvas.colour[y * ROOM + x] == 0) continue;
                minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            }
        }
        int width = maxX - minX + 1, height = maxY - minY + 1;
        if (maxX < 0) throw new IllegalStateException("nothing was drawn");
        if (width > SIZE || height > SIZE) {
            throw new IllegalStateException("the vehicle is " + width + " x " + height + " pixels, too big for a " + SIZE + " pixel icon");
        }

        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        int left = (SIZE - width) / 2, top = (SIZE - height) / 2;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(left + x, top + y, canvas.colour[(minY + y) * ROOM + minX + x]);
            }
        }
        return image;
    }

    // ------------------------------------------------------------------------------------

    public static void main(String[] args) throws Exception {
        Path home = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path mod = home.resolve(MOD);
        if (!Files.isDirectory(mod)) {
            throw new IllegalStateException("run this from the AshenRail folder (could not find " + mod + ")");
        }

        Path assets = mod.resolve("src/main/resources/assets/ashenrail");
        Files.createDirectories(assets.resolve("textures/item"));

        for (String[] vehicle : VEHICLES) {
            Path modelClass = mod.resolve("src/main/java/com/ashenlight/ashenrail/" + vehicle[0] + ".java");
            Path entityTexture = assets.resolve("textures/entity/" + vehicle[1] + ".png");
            Path itemTexture = assets.resolve("textures/item/" + vehicle[2] + ".png");

            Model model = read(Files.readString(modelClass));
            BufferedImage texture = ImageIO.read(entityTexture.toFile());
            ImageIO.write(icon(model, texture), "png", itemTexture.toFile());

            System.out.println(vehicle[0] + ": " + model.boxes.size() + " boxes, wrote " + itemTexture);
        }
    }
}
