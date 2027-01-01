package com.ashenlight.ashenrail;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Draws a heap of something: the cargo in an ore car. It looks like what it is a heap of.
//
// Of a block, it has the picture of the block's top, one pixel of it for every pixel of the car. An
// item's picture is mostly see-through, and a surface of it would be full of holes: so a picture is
// made for it, of a great many of the item lying on top of each other. They are half as large as a
// block there, as items are when they lie on the ground.
public final class CargoPile {

    private CargoPile() {}

    // What a heap looks like: a picture that goes on and on, and covers `size` pixels of the car
    // each way. It is either a sprite of the game's own, or one that was made here.
    private record Look(ResourceLocation texture, TextureAtlasSprite sprite, int size, int tint) {
        float u(float across) {
            return this.sprite == null ? across / this.size : this.sprite.getU(across * 16.0f / this.size);
        }

        float v(float along) {
            return this.sprite == null ? along / this.size : this.sprite.getV(along * 16.0f / this.size);
        }
    }

    private record Kind(Item item, CompoundTag tag) {}

    // a sprite of an item, and the colour the game gives it
    private record Layer(TextureAtlasSprite sprite, int tint) {}

    private static final Map<Kind, Look> LOOKS = new HashMap<>();

    // (the pictures are made from the game's sprites, which change when resources are reloaded)
    public static void forgetLooks() {
        for (Look look : LOOKS.values()) {
            if (look.sprite == null) Minecraft.getInstance().getTextureManager().release(look.texture);
        }
        LOOKS.clear();
    }

    // ---- drawing it ------------------------------------------------------------------------

    // The heap of one layer: a flat surface from wall to wall, and steps of a pixel on top of it.
    // (x across the car, z along it, both from its middle, in pixels; `height` is above `floor`, a
    // height that is 0 in the pose that is handed over, where heights count downward.)
    public static void draw(ItemStack cargo, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
                            float floor, float height, float halfWidth, float halfLength, float[][] steps) {
        Look look = LOOKS.computeIfAbsent(new Kind(cargo.getItem(), cargo.getTag()), kind -> lookOf(cargo));
        Sides sides = new Sides(poseStack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(look.texture)), look, light, overlay, floor);

        sides.top(-halfWidth, -halfLength, halfWidth, halfLength, height);
        for (int step = 0; step < steps.length; step++) {
            sides.step(steps[step][0], steps[step][1], steps[step][2], steps[step][3], height + step, height + step + 1.0f);
        }
    }

    // puts down sides of the heap, each with the piece of the picture that belongs to its place
    private record Sides(PoseStack.Pose pose, VertexConsumer consumer, Look look, int light, int overlay, float floor) {
        private void corner(float x, float h, float z, float u, float v, float nx, float up, float nz) {
            this.consumer.vertex(this.pose.pose(), x / 16.0f, (this.floor - h) / 16.0f, z / 16.0f)
                    .color(this.look.tint >> 16 & 0xFF, this.look.tint >> 8 & 0xFF, this.look.tint & 0xFF, 255)
                    .uv(this.look.u(u), this.look.v(v))
                    .overlayCoords(this.overlay)
                    .uv2(this.light)
                    .normal(this.pose.normal(), nx, -up, nz)
                    .endVertex();
        }

        // the borders between one picture and the next: there is one 8 pixels from the middle
        private float tileStart(float at) {
            return (float) Math.floor((at + 8.0f) / this.look.size) * this.look.size - 8.0f;
        }

        void top(float x0, float z0, float x1, float z1, float h) {
            for (float tz = this.tileStart(z0); tz < z1; tz += this.look.size) {
                float a0 = Math.max(z0, tz), a1 = Math.min(z1, tz + this.look.size);
                for (float tx = this.tileStart(x0); tx < x1; tx += this.look.size) {
                    float b0 = Math.max(x0, tx), b1 = Math.min(x1, tx + this.look.size);
                    corner(b0, h, a0, b0 - tx, a0 - tz, 0, 1, 0);
                    corner(b0, h, a1, b0 - tx, a1 - tz, 0, 1, 0);
                    corner(b1, h, a1, b1 - tx, a1 - tz, 0, 1, 0);
                    corner(b1, h, a0, b1 - tx, a0 - tz, 0, 1, 0);
                }
            }
        }

        // A step: its top, and its four sides. (A side has the same pixels as the edge of the top
        // that it hangs from.)
        void step(float x0, float z0, float x1, float z1, float h0, float h1) {
            top(x0, z0, x1, z1, h1);
            for (int end = 0; end < 2; end++) {
                float z = end == 0 ? z0 : z1, nz = end == 0 ? -1 : 1;
                float v = (end == 0 ? z0 + 0.1f : z1 - 0.9f) - this.tileStart(end == 0 ? z0 + 0.1f : z1 - 0.9f);
                for (float tx = this.tileStart(x0); tx < x1; tx += this.look.size) {
                    float b0 = Math.max(x0, tx), b1 = Math.min(x1, tx + this.look.size);
                    corner(b0, h0, z, b0 - tx, v + 0.8f, 0, 0, nz);
                    corner(b0, h1, z, b0 - tx, v, 0, 0, nz);
                    corner(b1, h1, z, b1 - tx, v, 0, 0, nz);
                    corner(b1, h0, z, b1 - tx, v + 0.8f, 0, 0, nz);
                }

                float x = end == 0 ? x0 : x1, nx = end == 0 ? -1 : 1;
                float u = (end == 0 ? x0 + 0.1f : x1 - 0.9f) - this.tileStart(end == 0 ? x0 + 0.1f : x1 - 0.9f);
                for (float tz = this.tileStart(z0); tz < z1; tz += this.look.size) {
                    float a0 = Math.max(z0, tz), a1 = Math.min(z1, tz + this.look.size);
                    corner(x, h0, a0, u + 0.8f, a0 - tz, nx, 0, 0);
                    corner(x, h1, a0, u, a0 - tz, nx, 0, 0);
                    corner(x, h1, a1, u, a1 - tz, nx, 0, 0);
                    corner(x, h0, a1, u + 0.8f, a1 - tz, nx, 0, 0);
                }
            }
        }
    }

    // ---- what something looks like ---------------------------------------------------------

    private static final ResourceLocation PLAIN = new ResourceLocation("block/dirt");

    private static Look lookOf(ItemStack cargo) {
        List<Layer> layers = layersOf(cargo);
        for (Layer layer : layers) {
            if (isWhole(layer.sprite)) return ofSprite(layer);
        }

        int[] piece = piece(layers);
        int seen = 0;
        for (int pixel : piece) if (pixel != 0) seen++;
        // (something that cannot be seen at all: a heap of dirt)
        if (seen == 0) return ofSprite(new Layer(Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(PLAIN), -1));

        NativeImage heap = heapOf(piece);
        ResourceLocation texture = Minecraft.getInstance().getTextureManager().register("ashenrail_cargo", new DynamicTexture(heap));
        return new Look(texture, null, HEAP / 2, -1);
    }

    private static Look ofSprite(Layer layer) {
        return new Look(layer.sprite.atlasLocation(), layer.sprite, 16, layer.tint);
    }

    // The sprites that something is drawn with, as it is seen from above when it is a block, and
    // from the front when it is an item, the lowest one first.
    private static List<Layer> layersOf(ItemStack cargo) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getItemRenderer().getModel(cargo, null, null, 0);
        Direction side = model.isGui3d() ? Direction.UP : Direction.SOUTH;
        RandomSource random = RandomSource.create();

        // (in the order they come, each once)
        Map<TextureAtlasSprite, Layer> layers = new LinkedHashMap<>();
        if (!model.isCustomRenderer()) {
            for (BakedModel pass : model.getRenderPasses(cargo, false)) {
                List<BakedQuad> quads = new ArrayList<>();
                random.setSeed(42L);
                quads.addAll(pass.getQuads(null, side, random));
                random.setSeed(42L);
                quads.addAll(pass.getQuads(null, null, random));
                for (BakedQuad quad : quads) {
                    if (quad.getDirection() != side) continue;
                    int tint = quad.isTinted() ? minecraft.getItemColors().getColor(cargo, quad.getTintIndex()) : -1;
                    layers.putIfAbsent(quad.getSprite(), new Layer(quad.getSprite(), tint));
                }
            }
        }
        // (things like chests have no sides of this kind, but a picture for when they break)
        if (layers.isEmpty()) return List.of(new Layer(model.getParticleIcon(), -1));
        return new ArrayList<>(layers.values());
    }

    // how much of a pixel has to be there for the game to draw it, out of 255
    private static final int SEEN = 26;

    private static boolean isWhole(TextureAtlasSprite sprite) {
        for (int y = 0; y < sprite.contents().height(); y++) {
            for (int x = 0; x < sprite.contents().width(); x++) {
                if ((sprite.getPixelRGBA(0, x, y) >>> 24) < SEEN) return false;
            }
        }
        return true;
    }

    // The picture of one piece, 16 by 16: 0 where it is see-through. (The game keeps the colours of
    // a pixel the other way round: alpha, blue, green, red. They stay that way.)
    private static int[] piece(List<Layer> layers) {
        int[] piece = new int[256];
        for (Layer layer : layers) {
            int wide = layer.sprite.contents().width(), high = layer.sprite.contents().height();
            for (int i = 0; i < 256; i++) {
                int pixel = layer.sprite.getPixelRGBA(0, (i % 16) * wide / 16, (i / 16) * high / 16);
                int alpha = pixel >>> 24;
                if (alpha < SEEN) continue;

                int red = (pixel & 0xFF) * (layer.tint >> 16 & 0xFF) / 255;
                int green = (pixel >> 8 & 0xFF) * (layer.tint >> 8 & 0xFF) / 255;
                int blue = (pixel >> 16 & 0xFF) * (layer.tint & 0xFF) / 255;
                int under = piece[i];
                if (under != 0) {
                    red = (red * alpha + (under & 0xFF) * (255 - alpha)) / 255;
                    green = (green * alpha + (under >> 8 & 0xFF) * (255 - alpha)) / 255;
                    blue = (blue * alpha + (under >> 16 & 0xFF) * (255 - alpha)) / 255;
                }
                piece[i] = 0xFF000000 | blue << 16 | green << 8 | red;
            }
        }
        return piece;
    }

    // how wide the picture of a heap is, how many pieces are put down on it at least, and at most
    private static final int HEAP = 64;
    private static final int FEWEST = 90, MOST = 2500;

    // A heap of a great many pieces: one after the other is put down somewhere, turned some way,
    // until there is no gap left. The ones at the bottom are darker.
    private static NativeImage heapOf(int[] piece) {
        RandomSource random = RandomSource.create(1872L);
        List<int[]> places = new ArrayList<>();
        boolean[] covered = new boolean[HEAP * HEAP];
        int gaps = covered.length;
        while (places.size() < FEWEST || (gaps > 0 && places.size() < MOST)) {
            int[] place = {random.nextInt(HEAP), random.nextInt(HEAP), random.nextInt(8)};
            places.add(place);
            for (int i = 0; i < 256; i++) {
                if (piece[turned(i, place[2])] == 0) continue;
                int at = heapPixel(place, i);
                if (!covered[at]) gaps--;
                covered[at] = true;
            }
        }

        int[] heap = new int[HEAP * HEAP];
        long red = 0, green = 0, blue = 0, seen = 0;
        for (int pixel : piece) {
            if (pixel == 0) continue;
            red += pixel & 0xFF;
            green += pixel >> 8 & 0xFF;
            blue += pixel >> 16 & 0xFF;
            seen++;
        }
        Arrays.fill(heap, shaded(0xFF000000 | (int) (blue / seen) << 16 | (int) (green / seen) << 8 | (int) (red / seen), 0.6f));

        for (int n = 0; n < places.size(); n++) {
            // (only the last ones are seen whole: the light is for those)
            float light = Math.max(0.62f, 1.0f - (places.size() - 1 - n) * 0.008f);
            for (int i = 0; i < 256; i++) {
                int pixel = piece[turned(i, places.get(n)[2])];
                if (pixel != 0) heap[heapPixel(places.get(n), i)] = shaded(pixel, light);
            }
        }

        NativeImage image = new NativeImage(HEAP, HEAP, false);
        for (int at = 0; at < heap.length; at++) image.setPixelRGBA(at % HEAP, at / HEAP, heap[at]);
        return image;
    }

    // where pixel i of a piece comes to lie (what goes over an edge comes back in on the other side)
    private static int heapPixel(int[] place, int i) {
        return (place[1] + i / 16) % HEAP * HEAP + (place[0] + i % 16) % HEAP;
    }

    // which pixel of the picture is at i when it is turned one of eight ways
    private static int turned(int i, int way) {
        int x = i % 16, y = i / 16;
        if ((way & 1) != 0) x = 15 - x;
        if ((way & 2) != 0) y = 15 - y;
        return (way & 4) != 0 ? x * 16 + y : y * 16 + x;
    }

    private static int shaded(int pixel, float light) {
        int red = (int) ((pixel & 0xFF) * light), green = (int) ((pixel >> 8 & 0xFF) * light), blue = (int) ((pixel >> 16 & 0xFF) * light);
        return 0xFF000000 | blue << 16 | green << 8 | red;
    }
}
