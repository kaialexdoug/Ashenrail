import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

// Draws the railroad pole's item picture: a wooden pole with a short iron hook at the top, in
// the colours and the manner of the game's own iron tools.
//
// It stands in the picture where the game's tools do: the pole runs up the same diagonal as the
// handle of the iron hoe (its end in the same two pixels at the bottom left), and the picture
// leaves the same empty pixels round it as the hoe and the axe: 2 left, 2 right, 1 above and
// 1 below. The hook is on the side the hoe's blade is on, and shorter than that blade. Like on
// those tools, every pixel of iron has a dark edge: grey above and to the left of it, nearly
// black under it and to the right.
//
// Run it from the AshenRail folder:
//
//     java model_tools/RailroadPoleIcon.java
//
// It writes:
//     <mod>/src/main/resources/assets/ashenrail/textures/item/railroad_pole.png
//     model_tools/out/railroad_pole_preview.png     the same, 16 times bigger
//
// To change the picture, change the letters in PICTURE: each letter is one pixel, in the colour
// it stands for in the list under it. A dot is a see-through pixel.
public class RailroadPoleIcon {
    static final String MOD = "forge-1.20.1-47.4.10-mdk";

    static final String[] PICTURE = picture();

    static String[] picture() {
        return new String[]{
                "................",
                ".........aaa....",
                "........abcca...",
                ".......ackkkek..",
                "........k..aek..",
                "..........ack...",
                ".........aek....",
                "........fhi.....",
                ".......fgi......",
                "......fhi.......",
                ".....fgi........",
                "....fhi.........",
                "...fgi..........",
                "..fhi...........",
                "..ii............",
                "................",
        };
    }

    // the iron of the game's iron tools, and the wood of their handles
    static int colour(char letter) {
        switch (letter) {
            case 'a': return 0xFF444444;   // iron: the dark edge on the lit side
            case 'b': return 0xFFFFFFFF;   // iron: the shine
            case 'c': return 0xFFD8D8D8;   // iron
            case 'e': return 0xFFC1C1C1;   // iron, in shade
            case 'k': return 0xFF181818;   // iron: the dark edge underneath and on the right
            case 'f': return 0xFF493615;   // wood: the dark edge on the lit side
            case 'g': return 0xFF684E1E;   // wood
            case 'h': return 0xFF896727;   // wood, lit
            case 'i': return 0xFF281E0B;   // wood: the dark edge underneath and on the right
            default: return 0;
        }
    }

    public static void main(String[] args) throws Exception {
        BufferedImage picture = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            if (PICTURE[y].length() != 16) throw new IllegalStateException("row " + y + " is not 16 pixels wide");
            for (int x = 0; x < 16; x++) picture.setRGB(x, y, colour(PICTURE[y].charAt(x)));
        }

        File texture = new File(MOD + "/src/main/resources/assets/ashenrail/textures/item/railroad_pole.png");
        ImageIO.write(picture, "png", texture);

        // the preview: each pixel 16 by 16, on the grey of an inventory slot
        int scale = 16;
        BufferedImage preview = new BufferedImage(16 * scale, 16 * scale, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16 * scale; y++) {
            for (int x = 0; x < 16 * scale; x++) {
                int argb = picture.getRGB(x / scale, y / scale);
                preview.setRGB(x, y, (argb >>> 24) == 0 ? 0xFF8B8B8B : argb);
            }
        }
        ImageIO.write(preview, "png", new File("model_tools/out/railroad_pole_preview.png"));
        System.out.println("wrote " + texture.getPath());
    }
}
