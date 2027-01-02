import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Looks for flicker ("z-fighting") in the vehicle models: two sides of boxes that lie in the
// same plane, on top of each other, and are painted differently there. The game cannot tell
// which of the two is in front, so the place flickers between them as the camera moves.
//
// Two sides that are painted the same flicker too if the game lights them differently, which
// it does by the way a side faces: one that faces up gets all of the light and one that faces
// down 40% of it. (Two that face opposite ways sideways get the same.) So a flat box that
// lies level, whose upper and lower sides are in one place, flickers between light and dark
// unless only one of the two is painted.
//
// It reads what the two model tools write for it (model_tools/out/<vehicle>_faces.txt: every
// side of every box, where its corners are, which way it faces and which patch of the texture
// it shows) and the
// textures the game uses. Run it after them, from the AshenRail folder:
//
//     java model_tools/OverlapCheck.java
//
// For every pair of sides it reports how much of them overlaps with different colours, where
// that is (x across, h above the ground, z along; in pixels), and whether the place can be
// seen at all or is shut inside the model. Sides that are not quite in one plane, but so close
// that they flicker from a distance, are reported as "close" with how far apart they are.
// "contrast" is how different the two colours are on average (0 to 255): a low one is two
// shades of the same paint, which hardly shows.
public class OverlapCheck {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";

    // sides nearer to each other than this (in pixels) flicker when seen from some way off
    static final double CLOSE = 0.015;
    static final int PER_PIXEL = 3;   // samples across one pixel of the texture
    static boolean WHY = false;       // also say from where each flicker can be seen

    static final class Side {
        String name;
        int u, v, w, h;
        double[] o, eu, ev, n;     // a corner, the two edges from it, and a line square to the side
        double[] out;              // the way the side faces (n, or the opposite of it)
        double lu, lv, d;
        double[] low = new double[3], high = new double[3];
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] minus(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static double[] along(double[] from, double[] direction, double distance) {
        return new double[]{from[0] + direction[0] * distance, from[1] + direction[1] * distance, from[2] + direction[2] * distance};
    }

    static List<Side> read(Path file) throws Exception {
        List<Side> sides = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank()) continue;
            String[] fields = line.split(";");
            String[] rect = fields[1].trim().split(" ");
            String[] numbers = fields[2].trim().split(" ");

            Side s = new Side();
            s.name = fields[0];
            s.u = Integer.parseInt(rect[0]);
            s.v = Integer.parseInt(rect[1]);
            s.w = Integer.parseInt(rect[2]);
            s.h = Integer.parseInt(rect[3]);

            double[][] p = new double[4][3];
            for (int k = 0; k < 4; k++) {
                for (int axis = 0; axis < 3; axis++) p[k][axis] = Double.parseDouble(numbers[k * 3 + axis]);
            }
            s.o = p[0];
            s.eu = minus(p[1], p[0]);
            s.ev = minus(p[3], p[0]);
            s.lu = Math.sqrt(dot(s.eu, s.eu));
            s.lv = Math.sqrt(dot(s.ev, s.ev));
            if (s.lu < 1.0e-6 || s.lv < 1.0e-6) continue;

            double[] cross = {s.eu[1] * s.ev[2] - s.eu[2] * s.ev[1], s.eu[2] * s.ev[0] - s.eu[0] * s.ev[2], s.eu[0] * s.ev[1] - s.eu[1] * s.ev[0]};
            double length = Math.sqrt(dot(cross, cross));
            s.n = new double[]{cross[0] / length, cross[1] / length, cross[2] / length};
            s.d = dot(s.n, s.o);

            String[] way = fields[3].trim().split(" ");
            s.out = new double[]{Double.parseDouble(way[0]), Double.parseDouble(way[1]), Double.parseDouble(way[2])};

            for (int axis = 0; axis < 3; axis++) {
                s.low[axis] = Double.MAX_VALUE;
                s.high[axis] = -Double.MAX_VALUE;
                for (int k = 0; k < 4; k++) {
                    s.low[axis] = Math.min(s.low[axis], p[k][axis]);
                    s.high[axis] = Math.max(s.high[axis], p[k][axis]);
                }
            }
            sides.add(s);
        }
        return sides;
    }

    // the colour a side shows at (s, t) of its patch, or 0 where it is see-through
    static int colour(BufferedImage texture, Side side, double s, double t) {
        int i = Math.max(0, Math.min(side.w - 1, (int) Math.floor(s * side.w)));
        int j = Math.max(0, Math.min(side.h - 1, (int) Math.floor(t * side.h)));
        int argb = texture.getRGB(side.u + i, side.v + j);
        return (argb >>> 24) < 26 ? 0 : (argb | 0xFF000000);
    }

    // where a ray from `from` going `direction` meets a side, as a distance; or -1
    static double hit(BufferedImage texture, Side side, double[] from, double[] direction) {
        double facing = dot(side.n, direction);
        if (Math.abs(facing) < 1.0e-9) return -1;
        double distance = (side.d - dot(side.n, from)) / facing;
        if (distance < 1.0e-4) return -1;

        double[] q = minus(along(from, direction, distance), side.o);
        double s = dot(q, side.eu) / (side.lu * side.lu), t = dot(q, side.ev) / (side.lv * side.lv);
        // (a hair generous, so that a ray cannot slip out between two sides of a box along
        // the edge where they meet)
        if (s < -0.002 || s > 1.002 || t < -0.002 || t > 1.002) return -1;
        return colour(texture, side, s, t) == 0 ? -1 : distance;
    }

    // Can a spot be seen from the side that `normal` points to? Rays are sent out from just
    // off it in every direction on that side: if one gets away without meeting anything solid,
    // someone standing out there can look back along it. (Rays that leave at less than 20
    // degrees to the surface do not count: from there it is seen edge on, as a sliver.)
    static boolean seen(BufferedImage texture, List<Side> sides, double[] spot, double[] normal) {
        // (starting just clear of the pair itself, and no further: a cover that stands a fiftieth
        // of a pixel proud of them - the posts on the ore car's corners do - still counts)
        double[] from = along(spot, normal, CLOSE + 0.003);

        // two directions square to the normal
        double[] other = Math.abs(normal[0]) < 0.9 ? new double[]{1, 0, 0} : new double[]{0, 1, 0};
        double[] a = {normal[1] * other[2] - normal[2] * other[1], normal[2] * other[0] - normal[0] * other[2], normal[0] * other[1] - normal[1] * other[0]};
        double la = Math.sqrt(dot(a, a));
        a = new double[]{a[0] / la, a[1] / la, a[2] / la};
        double[] b = {normal[1] * a[2] - normal[2] * a[1], normal[2] * a[0] - normal[0] * a[2], normal[0] * a[1] - normal[1] * a[0]};

        for (int rise = 20; rise <= 90; rise += 5) {
            int turns = rise == 90 ? 1 : 36;
            for (int turn = 0; turn < turns; turn++) {
                double up = Math.sin(Math.toRadians(rise)), flat = Math.cos(Math.toRadians(rise));
                double angle = Math.toRadians(turn * 10.0 + rise);
                double[] direction = new double[3];
                for (int axis = 0; axis < 3; axis++) {
                    direction[axis] = normal[axis] * up + (a[axis] * Math.cos(angle) + b[axis] * Math.sin(angle)) * flat;
                }

                boolean blocked = false;
                for (Side side : sides) {
                    if (hit(texture, side, from, direction) >= 0) {
                        blocked = true;
                        break;
                    }
                }
                if (!blocked) {
                    escape = String.format(Locale.ROOT, "from [x %.3f, h %.3f, z %.3f] toward [%.2f, %.2f, %.2f]",
                            from[0], from[1], from[2], direction[0], direction[1], direction[2]);
                    return true;
                }
            }
        }
        return false;
    }

    // How much of the light the game gives a side that faces this way, as far as that depends
    // on how much it faces up or down (h is up). The game's two lights come from above, one
    // from each side: for two sides back to back, what they add from the side is the same.
    static double light(double[] normal) {
        return Math.min(1.0, 0.4 + 2 * 0.6 * Math.max(0.0, normal[1]) / Math.sqrt(0.2 * 0.2 + 1.0 + 0.7 * 0.7));
    }

    static int lit(int colour, double light) {
        return ((int) Math.round(((colour >> 16) & 0xFF) * light) << 16)
                | ((int) Math.round(((colour >> 8) & 0xFF) * light) << 8)
                | (int) Math.round((colour & 0xFF) * light);
    }

    // the way out that the last spot found to be seen was seen through (shown with "why")
    static String escape = "";

    static final class Found {
        String what;
        double area, gap, contrast;
        boolean sameWay, visible;
        String escape = "";
        double[] where;
        int pairs = 1;
    }

    static String plain(String name) {
        // wheels, axles and the like come in numbered sets: report each kind once
        return name.replaceAll("\\d+", "#");
    }

    static void check(String vehicle, Path faces, Path textureFile) throws Exception {
        List<Side> sides = read(faces);
        BufferedImage texture = ImageIO.read(textureFile.toFile());
        Map<String, Found> found = new LinkedHashMap<>();

        for (int first = 0; first < sides.size(); first++) {
            Side a = sides.get(first);
            for (int second = first + 1; second < sides.size(); second++) {
                Side b = sides.get(second);

                double facing = dot(a.n, b.n);
                if (Math.abs(facing) < 0.99999) continue;
                double gap = dot(a.n, b.o) - a.d;
                if (Math.abs(gap) > CLOSE) continue;

                boolean apart = false;
                for (int axis = 0; axis < 3; axis++) {
                    if (a.low[axis] > b.high[axis] + 0.02 || b.low[axis] > a.high[axis] + 0.02) apart = true;
                }
                if (apart) continue;

                // sides that face up and down are not lit alike (see light)
                double lightA = light(a.out), lightB = light(b.out);
                boolean litAlike = Math.abs(lightA - lightB) < 0.02;

                int different = 0;
                double contrast = 0;
                double[] sum = new double[3];
                List<double[]> spots = new ArrayList<>();
                int across = a.w * PER_PIXEL, down = a.h * PER_PIXEL;
                for (int j = 0; j < down; j++) {
                    for (int i = 0; i < across; i++) {
                        double s = (i + 0.5) / across, t = (j + 0.5) / down;
                        int colourA = colour(texture, a, s, t);
                        if (colourA == 0) continue;

                        double[] spot = along(along(a.o, a.eu, s), a.ev, t);
                        double[] q = minus(spot, b.o);
                        double bs = dot(q, b.eu) / (b.lu * b.lu), bt = dot(q, b.ev) / (b.lv * b.lv);
                        if (bs <= 0.001 || bs >= 0.999 || bt <= 0.001 || bt >= 0.999) continue;

                        int colourB = colour(texture, b, bs, bt);
                        if (colourB == 0 || (colourB == colourA && litAlike)) continue;
                        if (!litAlike) {
                            colourA = lit(colourA, lightA);
                            colourB = lit(colourB, lightB);
                        }

                        different++;
                        contrast += (Math.abs(((colourA >> 16) & 0xFF) - ((colourB >> 16) & 0xFF))
                                + Math.abs(((colourA >> 8) & 0xFF) - ((colourB >> 8) & 0xFF))
                                + Math.abs((colourA & 0xFF) - (colourB & 0xFF))) / 3.0;
                        for (int axis = 0; axis < 3; axis++) sum[axis] += spot[axis];
                        if (different % 7 == 1 && spots.size() < 12) spots.add(spot);
                    }
                }
                if (different == 0) continue;

                // (the area of one sample is not one pixel of the texture if the side is inflated)
                double area = different * (a.lu / across) * (a.lv / down);
                if (area < 0.05) continue;

                boolean visible = false;
                for (double[] spot : spots) {
                    if (seen(texture, sides, spot, a.n) || seen(texture, sides, spot, new double[]{-a.n[0], -a.n[1], -a.n[2]})) {
                        visible = true;
                        break;
                    }
                }

                Found f = new Found();
                f.what = plain(a.name) + "  and  " + plain(b.name);
                f.area = area;
                f.gap = gap;
                f.contrast = contrast / different;
                f.sameWay = dot(a.out, b.out) > 0;
                f.visible = visible;
                if (visible) f.escape = escape;
                f.where = new double[]{sum[0] / different, sum[1] / different, sum[2] / different};

                String key = f.what + (Math.abs(gap) < 1.0e-4 ? " same" : " close") + visible;
                Found before = found.get(key);
                if (before == null) found.put(key, f);
                else {
                    before.pairs++;
                    before.area = Math.max(before.area, area);
                    before.contrast = Math.max(before.contrast, f.contrast);
                }
            }
        }

        List<Found> all = new ArrayList<>(found.values());
        all.sort((x, y) -> x.visible != y.visible ? (x.visible ? -1 : 1) : Double.compare(y.area, x.area));

        int visible = 0;
        for (Found f : all) if (f.visible) visible++;
        System.out.println(vehicle + ": " + sides.size() + " sides, " + visible + " kinds of flicker that can be seen, "
                + (all.size() - visible) + " shut inside the model");
        for (Found f : all) {
            System.out.println(String.format(Locale.ROOT, "  %s %-6s %6.2f px2  contrast %3.0f  %s  [x %.1f, h %.1f, z %.1f]%s%s",
                    f.visible ? "SEEN  " : "hidden",
                    Math.abs(f.gap) < 1.0e-4 ? "same" : String.format(Locale.ROOT, "%.3f", Math.abs(f.gap)),
                    f.area, f.contrast, f.what, f.where[0], f.where[1], f.where[2],
                    f.sameWay ? "" : "  (back to back)",
                    f.pairs > 1 ? "  x" + f.pairs : ""));
            if (WHY && f.visible) System.out.println("           seen " + f.escape);
        }
    }

    public static void main(String[] args) throws Exception {
        // java model_tools/OverlapCheck.java [why] [the vehicles to look at, if not all of them]
        List<String> asked = new ArrayList<>(List.of(args));
        WHY = asked.remove("why");
        Path home = Path.of(".").toAbsolutePath().normalize();
        Path out = home.resolve("model_tools/out");
        Path textures = home.resolve(MOD).resolve("src/main/resources/assets/ashenrail/textures/entity");

        for (String vehicle : new String[]{"steam_locomotive", "ore_car", "tender", "electric_locomotive", "single_cab_electric_locomotive", "diesel_locomotive", "iron_passenger_car", "box_car", "tank_car"}) {
            if (!asked.isEmpty() && !asked.contains(vehicle)) continue;
            Path faces = out.resolve(vehicle + "_faces.txt");
            if (!Files.exists(faces)) {
                System.out.println(vehicle + ": run the model tools first (there is no " + faces + ")");
                continue;
            }
            check(vehicle, faces, textures.resolve(vehicle + "_texture.png"));
        }

        // the wooden passenger cars are one model, but each leaves other parts of it see-through
        for (String wood : new String[]{"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"}) {
            String vehicle = wood + "_passenger_car";
            if (!asked.isEmpty() && !asked.contains(vehicle) && !asked.contains("wooden_passenger_car")) continue;
            check(vehicle, out.resolve("wooden_passenger_car_faces.txt"), textures.resolve(vehicle + "_texture.png"));
        }
    }
}
