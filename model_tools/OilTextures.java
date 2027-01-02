import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// Paints everything that oil looks like, and oil shale:  java model_tools/OilTextures.java   (from the
// top folder of the project)
//
//   block/oil_still.png     oil standing still, 16 by 16, and slowly stirring: its frames one under the other
//   block/oil_flow.png      oil flowing, 32 by 32: streaks that run down
//   misc/inside_oil.png     what someone sees whose eyes are in it
//   item/oil_bucket_fluid.png   the oil in the bucket and running down it, laid over the game's own picture
//                           of an empty one
//   block/oil_shale.png     oil shale from the side: its layers
//   block/oil_shale_top.png ... and from above: the face that it splits along
//
// Oil is black, with a few shades of a very dark blue gray on it, as the sky shows on real oil. Oil shale is
// dark gray where it has split, nearly black between its layers, and olive brown where it has weathered.
public class OilTextures {
    static final String OUT = "forge-1.20.1-47.4.10-mdk/src/main/resources/assets/ashenrail/textures/";

    // from the darkest to the shine on it
    static final int[] SHADES = {0xFF060608, 0xFF0A0A0D, 0xFF0F0F14, 0xFF17171E, 0xFF23232D};
    static final int FRAMES = 32;

    public static void main(String[] args) throws Exception {
        BufferedImage still = new BufferedImage(16, 16 * FRAMES, BufferedImage.TYPE_INT_ARGB);
        for (int frame = 0; frame < FRAMES; frame++) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                still.setRGB(x, frame * 16 + y, shade(stirred(x / 16.0, y / 16.0, frame / (double) FRAMES)));
            }
        }
        save(still, "block/oil_still.png");

        // (each frame is the one before, a pixel further down)
        BufferedImage flow = new BufferedImage(32, 32 * FRAMES, BufferedImage.TYPE_INT_ARGB);
        for (int frame = 0; frame < FRAMES; frame++) {
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                flow.setRGB(x, frame * 32 + y, shade(streaks(x / 16.0, Math.floorMod(y - frame, 32) / 32.0)));
            }
        }
        save(flow, "block/oil_flow.png");

        BufferedImage inside = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            int light = 5 + (int) Math.round(3.0 * stirred(x / 64.0, y / 64.0, 0.3));
            inside.setRGB(x, y, 0xFF000000 | light << 16 | light << 8 | light + 1);
        }
        save(inside, "misc/inside_oil.png");

        bucket();
        save(shaleSide(), "block/oil_shale.png");
        save(shaleTop(), "block/oil_shale_top.png");
    }

    // Waves that run across each other. All of them fit a whole number of times into the picture and
    // into the time the frames take, so that it goes on without a seam. About -1 to 1.
    static double stirred(double x, double y, double time) {
        double turn = Math.PI * 2.0;
        double bend = 0.16 * Math.sin(turn * (y + time)) + 0.1 * Math.sin(turn * (2 * x - time));
        double waves = Math.sin(turn * (x + y + bend + time)) + 0.8 * Math.sin(turn * (2 * y - x + bend - time))
                + 0.6 * Math.sin(turn * (2 * x + y - 2 * bend + 2 * time));
        return waves / 2.4;
    }

    // long and narrow, and never straight
    static double streaks(double x, double y) {
        double turn = Math.PI * 2.0;
        double bend = 0.14 * Math.sin(turn * y) + 0.07 * Math.sin(turn * (2 * y + x));
        double waves = Math.sin(turn * (2 * x + bend * 2)) + 0.8 * Math.sin(turn * (3 * x + y + bend)) + 0.6 * Math.sin(turn * (x - 2 * y));
        return waves / 2.4;
    }

    static int shade(double value) {
        return SHADES[value > 0.82 ? 4 : value > 0.55 ? 3 : value > 0.1 ? 2 : value > -0.4 ? 1 : 0];
    }

    // where the game's other full buckets have what is in them, and what has run over the edge below that
    static final String[] BUCKET = {
            "....abccbbaa....",
            "...abdecbbcba...",
            "....abcbbbba....",
            "....bbacbbab....",
            "....b.ab.b.b....",
            "....d..b...d....",
            ".......d........",
            "................",
            ".......b........",
    };

    static void bucket() throws Exception {
        BufferedImage bucket = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int row = 0; row < BUCKET.length; row++) for (int x = 0; x < 16; x++) {
            int colour = switch (BUCKET[row].charAt(x)) {
                case 'a' -> 0xFF0A0A0D;
                case 'b' -> 0xFF121217;
                case 'c' -> 0xFF1D1D26;
                case 'd' -> 0xFF2E2E3A;
                case 'e' -> 0xFF4A4A5A;
                default -> 0;
            };
            if (colour != 0) bucket.setRGB(x, 3 + row, colour);
        }
        save(bucket, "item/oil_bucket_fluid.png");
    }

    // ---- oil shale ------------------------------------------------------------------------------------

    static final int CRACK = 0xFF1E1E19;
    // each from dark to light: split, and weathered
    static final int[] GRAY = {0xFF2E2E29, 0xFF3C3C37, 0xFF464641, 0xFF50504A, 0xFF5E5E57};
    static final int[] OLIVE = {0xFF353328, 0xFF454334, 0xFF504D3B, 0xFF5B5743, 0xFF6A6650};

    // The seams between its layers, from left to right: how far down each is, in pixels (as far on the
    // left as on the right, so that it goes on in the next block), and how open it is there: wide (#),
    // narrow (-), or closed, so that the two layers are one (.).
    static final String[][] SEAMS = {
            {"0000001111100000", "..--.....-##-..."},
            {"2222333333322222", "###-..-####--.-#"},
            {"5555555666666555", "-.-####--####-.-"},
            {"8887777888888888", "##-..-###-.--###"},
            {"bbbbbbbbaaaaabbb", ".-#####-..-###-."},
            {"dddddeeeeeeedddd", "#--..-####-..-##"},
    };
    // which of the layers under them are weathered, and where
    static final String[] WEATHERED = {
            "................",
            "...oooooooooo...",
            "................",
            "...........ooo..",
            "ooo....ooooooooo",
            "................",
    };

    static double noise(int a, int b, int seed) {
        int n = a * 374761393 + b * 668265263 + seed * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;
        return (n & 0xFFFF) / 65535.0;
    }

    static BufferedImage shaleSide() {
        BufferedImage side = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 16; x++) for (int layer = 0; layer < SEAMS.length; layer++) {
            int next = (layer + 1) % SEAMS.length;
            int top = seam(layer, x), bottom = seam(next, x) + (next == 0 ? 16 : 0);
            int[] shades = WEATHERED[layer].charAt(x) == 'o' ? OLIVE : GRAY;

            char open = SEAMS[layer][1].charAt(x);
            if (open != '.') side.setRGB(x, top, open == '#' ? CRACK : shades[0]);
            for (int y = open == '.' ? top : top + 1; y < bottom; y++) {
                // (streaks along the layer, five pixels or so long. Its upper edge catches the light.)
                double streak = noise((x + y * 7) / 5 % 4, y % 16, 3);
                int shade = (streak < 0.35 ? 1 : 2) + (y == top + 1 && open != '.' ? 1 : 0) + (noise(x, y % 16, 9) > 0.93 ? 1 : 0);
                side.setRGB(x, y % 16, shades[shade]);
            }
        }
        return side;
    }

    static int seam(int number, int x) {
        return Character.digit(SEAMS[number][0].charAt(x), 16);
    }

    // It has split along one layer, and here and there along the next one below.
    static BufferedImage shaleTop() {
        BufferedImage top = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean low = low(x, y);
            int[] shades = noise(x / 2, y / 2, 22) + (low ? 0.45 : 0.0) > 0.8 ? OLIVE : GRAY;
            double grain = noise(x, y, 21);
            int colour = shades[grain < 0.2 ? 1 : grain > 0.86 ? 3 : 2];
            // (light from the top left: where it steps down away from that there is a shadow)
            if (low && (!low(x - 1, y) || !low(x, y - 1))) colour = noise(x / 2, y / 2, 23) < 0.45 ? CRACK : shades[0];
            else if (!low && (low(x + 1, y) || low(x, y + 1))) colour = shades[noise(x, y, 24) < 0.4 ? 4 : 3];
            top.setRGB(x, y, colour);
        }
        return top;
    }

    // (waves that fit into the picture, as for the oil)
    static boolean low(int x, int y) {
        double turn = Math.PI * 2.0 / 16.0;
        return Math.sin(turn * (x + y) + 1.3 * Math.sin(turn * y + 0.6)) + 0.45 * Math.sin(turn * (3 * x - y)) > 0.45;
    }

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(OUT + name);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println("wrote " + file);
    }
}
