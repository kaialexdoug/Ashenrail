import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// Paints the panels of the train menus, the steam locomotive's and every other car's, in the plain gray style of the
// game's own panels:  java model_tools/SteamMenuTexture.java   (from the top folder of the project)
//
// The other cars' is the panel (176 by 206), with the places for the player's things, and to the right of it the
// pieces that TrainMenuScreen lays over it: the tank's rim and its back, and the box for the picture of the car.
//
// The steam locomotive's picture is 256 by 256. The panel is its top left 176 by 240: places for the fuel and for the
// player's things, an arrow, the back of the boiler's tank, and a flame that is out. To the right of it are
// the pieces that SteamLocomotiveScreen lays over it: the tank's rim with its measuring lines, the
// flame alight, and the faint piece of coal. The numbers here are the same as in that class and in
// SteamLocomotiveMenu.
public class SteamMenuTexture {
    static final String OUT = "forge-1.20.1-47.4.10-mdk/src/main/resources/assets/ashenrail/textures/gui/";

    static final int WIDTH = 176, HEIGHT = 240, CAR_HEIGHT = 206;
    static final int BLACK = 0xFF000000, FACE = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, DARK = 0xFF555555, SLOT = 0xFF8B8B8B, SLOT_DARK = 0xFF373737;

    static final int FUEL_X = 18, FUEL_Y = 94, INVENTORY_X = 8;
    static final int TANK_X = 112, TANK_Y = 7, TANK_WIDTH = 56, TANK_HEIGHT = 70, TANK_U = 176, TANK_V = 0;
    static final int BACK_V = 72, BOX_V = 144;
    static final int FLAME_X = 120, FLAME_Y = 82, FLAME_SIZE = 40, FLAME_U = 176, FLAME_V = 80;
    static final int HINT_U = 176, HINT_V = 128;

    static BufferedImage image;

    public static void main(String[] args) throws Exception {
        image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        panel(HEIGHT);
        slot(FUEL_X, FUEL_Y, 26);
        arrow(60, 94);
        tank(TANK_X, TANK_Y, 0xFF2B2F36, 0xFF31353D);
        flame(FLAME_X, FLAME_Y, false);
        flame(FLAME_U, FLAME_V, true);
        coalHint();
        save("steam_locomotive.png");

        // (black oil is to be seen in this tank: its back is lighter)
        image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        panel(CAR_HEIGHT);
        tank(TANK_U, BACK_V, 0xFF70767F, 0xFF7B818A);
        sunk(TANK_U, BOX_V, TANK_WIDTH, TANK_HEIGHT, BLACK);
        save("train_menu.png");
    }

    static void save(String name) throws Exception {
        File file = new File(OUT + name);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println("wrote " + file);
    }

    static void fill(int x0, int y0, int x1, int y1, int colour) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) image.setRGB(x, y, colour);
    }

    // the panel itself: a black outline with its corners off, light at the top left, dark at the
    // bottom right; and the places for the player's things along the bottom of it
    static void panel(int height) {
        fill(2, 0, WIDTH - 2, height, BLACK);
        fill(0, 2, WIDTH, height - 2, BLACK);
        fill(1, 1, WIDTH - 1, height - 1, BLACK);
        fill(2, 1, WIDTH - 3, 3, LIGHT);
        fill(1, 2, 3, height - 3, LIGHT);
        fill(3, height - 3, WIDTH - 2, height - 1, DARK);
        fill(WIDTH - 3, 3, WIDTH - 1, height - 2, DARK);
        fill(3, 3, WIDTH - 3, height - 3, FACE);
        image.setRGB(3, 3, LIGHT);
        image.setRGB(WIDTH - 4, height - 4, DARK);
        image.setRGB(2, height - 3, FACE);
        image.setRGB(WIDTH - 3, 2, FACE);
        for (int column = 0; column < 9; column++) {
            for (int row = 0; row < 3; row++) slot(INVENTORY_X + column * 18, height - 82 + row * 18, 18);
            slot(INVENTORY_X + column * 18, height - 24, 18);
        }
    }

    // a place for a stack: x and y are where the stack is drawn, 16 by 16; size is with the rim
    static void slot(int x, int y, int size) {
        int before = (size - 16) / 2;
        sunk(x - before, y - before, size, size, SLOT);
    }

    // a hollow in the panel
    static void sunk(int x0, int y0, int width, int height, int colour) {
        int x1 = x0 + width, y1 = y0 + height;
        fill(x0, y0, x1, y1, colour);
        fill(x0, y0, x1 - 1, y0 + 1, SLOT_DARK);
        fill(x0, y0, x0 + 1, y1 - 1, SLOT_DARK);
        fill(x0 + 1, y1 - 1, x1, y1, LIGHT);
        fill(x1 - 1, y0 + 1, x1, y1, LIGHT);
    }

    // from the fuel to the flame. it is there to be looked at: it never fills up.
    static void arrow(int x, int y) {
        for (int row = 0; row < 15; row++) {
            int half = 7 - Math.abs(row - 7);
            fill(x + 26, y + row, x + 27 + half, y + row + 1, SLOT);
            if (row >= 5 && row <= 9) fill(x, y + row, x + 26, y + row + 1, SLOT);
        }
    }

    // How far the tank's outline is in from its sides, for each of the rows from its top or bottom.
    static final int[] ROUND = {6, 4, 3, 2, 1, 1};

    static int inset(int row) {
        int fromEnd = Math.min(row, TANK_HEIGHT - 1 - row);
        return fromEnd < ROUND.length ? ROUND[fromEnd] : 0;
    }

    // The tank. Its back, in two shades, goes where it is told; its rim, with everything outside of its glass,
    // is a piece of its own, which goes over the liquid and cuts its corners round.
    static void tank(int x0, int y0, int backLeft, int backRight) {
        for (int row = 0; row < TANK_HEIGHT; row++) {
            for (int column = 0; column < TANK_WIDTH; column++) {
                int fromSide = Math.min(column, TANK_WIDTH - 1 - column);
                int depth = depth(column, row);
                if (depth < 0) {
                    // (over the water's corners, the panel again)
                    if (fromSide < 8 && (row < 8 || row >= TANK_HEIGHT - 8)) image.setRGB(TANK_U + column, TANK_V + row, FACE);
                    continue;
                }
                boolean sunny = column + row * TANK_WIDTH / TANK_HEIGHT < TANK_WIDTH;
                int rim = depth == 0 ? SLOT_DARK : depth == 1 ? (sunny ? 0xFFB5B5B5 : 0xFF7A7A7A) : depth == 2 ? 0xFF8B8B8B : depth == 3 ? SLOT_DARK : 0;
                if (rim != 0) image.setRGB(TANK_U + column, TANK_V + row, rim);
                else image.setRGB(x0 + column, y0 + row, column < TANK_WIDTH / 2 ? backLeft : backRight);
            }
        }
        // The lines, from the left: a long one at the bottom, the middle and the top (0, 3 and 6
        // buckets), a shorter one for each other bucket, and a short one for each half. The glass
        // is 60 pixels high for 6 buckets.
        int bottom = TANK_HEIGHT - 5;
        for (int half = 0; half <= 12; half++) {
            int length = half % 6 == 0 ? 22 : half % 2 == 0 ? 13 : 7;
            int y = Math.max(5, Math.min(bottom - 1, bottom - half * 5));
            for (int column = 4; column < 4 + length; column++) {
                if (depth(column, y) > 3) image.setRGB(TANK_U + column, TANK_V + y, 0xFFE6E6E6);
            }
        }
    }

    // how many pixels a place in the tank is from the outside of it, or -1 outside
    static int depth(int column, int row) {
        for (int depth = 0; depth < 5; depth++) {
            boolean inside = true;
            for (int[] step : new int[][]{{depth, 0}, {-depth, 0}, {0, depth}, {0, -depth}}) {
                int c = column + step[0], r = row + step[1];
                if (r < 0 || r >= TANK_HEIGHT || c < inset(r) || c >= TANK_WIDTH - inset(r)) inside = false;
            }
            if (!inside) return depth - 1;
        }
        return 4;
    }

    // The flame: wavy strands side by side, like those of the furnace's flame, but twice as many and
    // drawn finer. For each: where it stands, how high it reaches, half its width, how far it sways,
    // and where in its sway it begins.
    static final double[][] STRANDS = {
            {3.2, 29, 2.3, 1.2, 0.4}, {9.8, 37, 2.5, 1.3, 1.3}, {16.2, 27, 2.3, 1.2, 0.1},
            {22.6, 39, 2.6, 1.4, 0.9}, {29.2, 31, 2.4, 1.3, 1.9}, {35.4, 35, 2.4, 1.2, 0.7},
    };
    // its colours by how hot it is: nothing, red, orange, yellow, white
    static final int[] HEAT = {0, 0xFFD94B42, 0xFFFF9D0A, 0xFFFFE02A, 0xFFFFFFF2};

    // how hot the flame is at a place in it: an index into HEAT
    static int heat(int column, int row) {
        double x = column + 0.5, up = FLAME_SIZE - row - 0.5;
        int hottest = 0;
        for (double[] strand : STRANDS) {
            double t = up / strand[1];   // 0 at its foot, 1 at its tip
            if (t >= 1.0) continue;

            double turn = strand[4] + up * 0.40;
            double sway = Math.sin(turn) * strand[3] * Math.min(1.0, 0.35 + t);
            // (it swells and narrows on its way up, where it bends)
            double half = Math.max(0.55, strand[2] * Math.pow(1.0 - t, 0.42) * (1.0 + 0.24 * Math.sin(turn * 2.0 + 0.8)));
            double aside = x - strand[0] - sway;
            double inside = 1.0 - Math.abs(aside) / half;
            if (inside <= 0.0) continue;

            // hottest in the middle and at the foot, and redder on the side that it bends away from
            double heat = inside * (1.12 - 0.75 * t) + 0.30 - t * 0.36
                    - 0.17 * Math.signum(Math.cos(turn)) * Math.signum(aside) * Math.min(1.0, 0.3 + t);
            hottest = Math.max(hottest, heat > 0.84 ? 4 : heat > 0.55 ? 3 : heat > 0.25 ? 2 : 1);
        }
        return hottest;
    }

    // Alight, or out: that is its shape in gray, a pixel to the right. (The one that is alight is laid
    // over the one that is out, which is its shadow then, and what is left where it has burned down.)
    static void flame(int x, int y, boolean lit) {
        for (int row = 0; row < FLAME_SIZE; row++) {
            for (int column = 0; column < FLAME_SIZE; column++) {
                int heat = heat(column, row);
                if (heat == 0) continue;
                if (lit) image.setRGB(x + column, y + row, HEAT[heat]);
                else image.setRGB(x + column + 1, y + row, SLOT);
            }
        }
    }

    // A piece of coal, as the game's own one looks, but faint: its outline (#), lighter toward the top
    // left and darker toward the bottom right (a, b, c), with a few glints (h).
    static final String[] COAL = {
            "................",
            "................",
            ".....####.......",
            "....#aaaa#......",
            "...#aahaab#.....",
            "...#haaaabb#....",
            "...#abbaaaab#...",
            "..#aaabahaaab#..",
            "..#ahaaaaaabb#..",
            "..#aaaaabbabbb#.",
            "..#aabbaabcbbc#.",
            "..#bababbccbcc#.",
            "...#bbccbccbc#..",
            "....#bcccc###...",
            ".....####.......",
            "................",
    };

    static void coalHint() {
        for (int row = 0; row < 16; row++) {
            for (int column = 0; column < 16; column++) {
                int colour = switch (COAL[row].charAt(column)) {
                    case '#' -> 0xFF5C5C5C;
                    case 'h' -> 0xFF9A9A9A;
                    case 'a' -> 0xFF808080;
                    case 'b' -> 0xFF767676;
                    case 'c' -> 0xFF6C6C6C;
                    default -> 0;
                };
                if (colour != 0) image.setRGB(HINT_U + column, HINT_V + row, colour);
            }
        }
    }
}
