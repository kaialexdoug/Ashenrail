import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

// Draws the pictures for stations and train schedules:
//   - the Station Marker, a red three-cornered flag on a stick
//   - the plate that it puts on a track: a white square with a black cross
//   - the small pictures in the schedule's menu: the arrows, the trash can, the loop, the plus, the arrow
//     into a box, and the pencil that the pointer turns into over a route's name
//
// Run it from the AshenRail folder:
//
//     java model_tools/StationTextures.java
//
// It writes, under <mod>/src/main/resources/assets/ashenrail/textures:
//     item/station_marker.png, block/station_plate.png, gui/schedule.png
// and model_tools/out/station_preview.png, the three of them 12 times bigger.
//
// To change a picture, change its letters: each letter is one pixel, in the colour it stands for in
// colour(). A dot is a see-through pixel.
public class StationTextures {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";

    // (the stick leans as the game's own tools do, and has the colours of their handles)
    static final String[] MARKER = {
            "................",
            "....hi..........",
            "....grrr........",
            "....hRRRrr......",
            "....gRRRRRrr....",
            "....hRRRRRRRrr..",
            "....gRRRRRRRRRr.",
            "....hRRRRRRRdd..",
            "....gRRRRRdd....",
            "....hRRRdd......",
            "....gddd........",
            "....hi..........",
            "....gi..........",
            "....hi..........",
            "....gi..........",
            "....fi..........",
    };

    // The plate is the ten by ten pixels in the middle; the row round them is the edge of it, which
    // is seen from the side.
    static final String[] PLATE = {
            "ssssssssssssssss",
            "ssssssssssssssss",
            "ssssssssssssssss",
            "sssWwwwwwwwwwsss",
            "ssswKKwwwwKKwsss",
            "ssswKKKwwKKKwsss",
            "ssswwKKKKKKwwsss",
            "ssswwwKKKKwwwsss",
            "ssswwwKKKKwwwsss",
            "ssswwKKKKKKwwsss",
            "ssswKKKwwKKKwsss",
            "ssswKKwwwwKKwsss",
            "sssvwwwwwwwwvsss",
            "ssssssssssssssss",
            "ssssssssssssssss",
            "ssssssssssssssss",
    };

    // 11 by 12, like those in the train assembler's list: on a small button
    static final String[] UP = {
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
    };
    static final String[] DOWN = {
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
    };
    static final String[] TRASH = {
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
    };
    // 14 by 14: two arrows that run round after each other
    static final String[] LOOP = {
            "..............",
            "..............",
            ".......#......",
            "...######.....",
            "..#######.#...",
            "..##...#..##..",
            "..##......##..",
            "..##......##..",
            "..##..#...##..",
            "...#.#######..",
            ".....######...",
            "......#.......",
            "..............",
            "..............",
    };
    static final String[] PLUS = {
            "..............",
            "..............",
            "..............",
            "......##......",
            "......##......",
            "......##......",
            "...########...",
            "...########...",
            "......##......",
            "......##......",
            "......##......",
            "..............",
            "..............",
            "..............",
    };
    // an arrow that points into a box
    static final String[] IMPORT = {
            "..............",
            "..............",
            "......##......",
            "......##......",
            "......##......",
            "..##..##..##..",
            "..#.######.#..",
            "..#..####..#..",
            "..#...##...#..",
            "..#........#..",
            "..#........#..",
            "..##########..",
            "..............",
            "..............",
    };
    // the pencil writes with its bottom left corner
    static final String[] PENCIL = {
            "................",
            "...........kk...",
            "..........kWWk..",
            ".........kWWWWk.",
            "........kWkWWWk.",
            ".......kWWWkWk..",
            "......kWWWWWk...",
            ".....kWWWWWk....",
            "....kWWWWWk.....",
            "...kWWWWWk......",
            "..kWWWWWk.......",
            "..kWWWWk........",
            ".kWWWWk.........",
            ".kWWkk..........",
            ".kkk............",
            "................",
    };

    static int colour(char letter) {
        switch (letter) {
            case 'R': return 0xFFD3281E;   // the flag
            case 'r': return 0xFFF0584A;   // ... lit, at its upper edge
            case 'd': return 0xFF8E1712;   // ... in shade, at its lower edge
            case 'f': return 0xFF493615;   // wood, as of the handles of the game's tools
            case 'g': return 0xFF684E1E;
            case 'h': return 0xFF896727;
            case 'i': return 0xFF281E0B;
            case 'W': return 0xFFFFFFFF;   // the plate
            case 'w': return 0xFFECECE8;
            case 'v': return 0xFFD8D8D2;
            case 's': return 0xFFA9A9A2;   // ... its sides
            case 'K': return 0xFF1B1B1B;   // the cross
            case 'k': return 0xFF202020;   // the pencil's edge
            default: return 0;
        }
    }

    static BufferedImage picture(String[] rows) {
        BufferedImage picture = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        put(picture, rows, 0, 0);
        return picture;
    }

    static void put(BufferedImage onto, String[] rows, int x0, int y0) {
        for (int y = 0; y < rows.length; y++) {
            if (rows[y].length() != rows[0].length()) throw new IllegalStateException("row " + y + " is not as wide as the first");
            for (int x = 0; x < rows[y].length(); x++) onto.setRGB(x0 + x, y0 + y, colour(rows[y].charAt(x)));
        }
    }

    // A small button with a drawing on it. looks: 0 by itself, 1 under the pointer, 2 no use now
    static void button(BufferedImage onto, String[] rows, int x0, int y0, int looks, boolean red) {
        int width = rows[0].length(), height = rows.length;
        int face = looks == 2 ? 0xFF4A4A4A : red ? (looks == 1 ? 0xFFF0554A : 0xFFC62A20) : (looks == 1 ? 0xFFA9B6D6 : 0xFF8B8B8B);
        int light = looks == 2 ? 0xFF565656 : red ? (looks == 1 ? 0xFFFF8A80 : 0xFFD9594F) : (looks == 1 ? 0xFFDCE4F7 : 0xFFBDBDBD);
        int dark = looks == 2 ? 0xFF404040 : red ? 0xFF7A120C : 0xFF555555;
        int drawing = looks == 2 ? 0xFF6E6E6E : 0xFFFFFFFF;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = x == 0 || y == 0 || x == width - 1 || y == height - 1 ? 0xFF000000
                        : x == width - 2 || y == height - 2 ? dark : x == 1 || y == 1 ? light : face;
                if (rows[y].charAt(x) == '#') argb = drawing;
                onto.setRGB(x0 + x, y0 + y, argb);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        File textures = new File(MOD + "/src/main/resources/assets/ashenrail/textures");
        BufferedImage marker = picture(MARKER), plate = picture(PLATE);
        ImageIO.write(marker, "png", new File(textures, "item/station_marker.png"));
        ImageIO.write(plate, "png", new File(textures, "block/station_plate.png"));

        // a column for each button, and in it how it looks by itself, under the pointer, and when it is no
        // use; the loop has two columns, one for off and one for on
        BufferedImage menu = new BufferedImage(128, 64, BufferedImage.TYPE_INT_ARGB);
        for (int looks = 0; looks < 3; looks++) {
            button(menu, UP, 0, looks * 12, looks, false);
            button(menu, DOWN, 11, looks * 12, looks, false);
            button(menu, TRASH, 22, looks * 12, looks, true);
            button(menu, PLUS, 36, looks * 14, looks, false);
            button(menu, LOOP, 50, looks * 14, looks, false);
            button(menu, IMPORT, 96, looks * 14, looks, false);
            // (on: in the yellow that the chosen route is marked with)
            button(menu, LOOP, 64, looks * 14, looks, false);
            for (int y = 0; y < 14; y++) for (int x = 0; x < 14; x++) {
                if (LOOP[y].charAt(x) == '#' && looks < 2) menu.setRGB(64 + x, looks * 14 + y, 0xFFFFE04A);
            }
        }
        put(menu, PENCIL, 80, 0);
        ImageIO.write(menu, "png", new File(textures, "gui/schedule.png"));

        // the preview: each pixel 12 by 12, on the grey of an inventory slot
        int scale = 12;
        BufferedImage preview = new BufferedImage((128) * scale, (64 + 20) * scale, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < preview.getHeight(); y++) {
            for (int x = 0; x < preview.getWidth(); x++) {
                int px = x / scale, py = y / scale, argb = 0;
                if (py < 16 && px < 16) argb = marker.getRGB(px, py);
                else if (py < 16 && px >= 20 && px < 36) argb = plate.getRGB(px - 20, py);
                else if (py >= 20) argb = menu.getRGB(px, py - 20);
                preview.setRGB(x, y, (argb >>> 24) == 0 ? 0xFF8B8B8B : argb);
            }
        }
        new File("model_tools/out").mkdirs();
        ImageIO.write(preview, "png", new File("model_tools/out/station_preview.png"));
        System.out.println("wrote the pictures for stations and schedules");
    }
}
