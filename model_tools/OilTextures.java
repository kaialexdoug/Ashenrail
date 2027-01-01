import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// Paints everything that oil looks like:  java model_tools/OilTextures.java   (from the top folder of
// the project)
//
//   block/oil_still.png     oil standing still, 16 by 16, and slowly stirring: its frames one under the other
//   block/oil_flow.png      oil flowing, 32 by 32: streaks that run down
//   misc/inside_oil.png     what someone sees whose eyes are in it
//   item/oil_bucket_fluid.png   the oil in the bucket, laid over the game's own picture of an empty one
//
// It is black, with a few shades of a very dark blue gray on it, as the sky shows on real oil.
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

    // where the game's other full buckets have what is in them
    static final String[] BUCKET = {
            "....abccbbaa....",
            "...abdecbbcba...",
            ".....abbba......",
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

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(OUT + name);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println("wrote " + file);
    }
}
