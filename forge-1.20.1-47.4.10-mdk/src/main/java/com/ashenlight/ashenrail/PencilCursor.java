package com.ashenlight.ashenrail;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

// The mouse pointer as a pencil, over a name that can be written anew. (It is the computer's own pointer
// that changes, so it is as quick as ever.)
final class PencilCursor {
    // the pencil on the picture: it writes with the corner at the bottom left
    private static final int U = 80, V = 0, SIZE = 16;
    private static final int MOST_TIMES = 3;

    private static long cursor = 0L;
    private static int madeFor = 0;
    private static boolean shown = false;

    private PencilCursor() {}

    static void show(ResourceLocation picture, boolean show) {
        if (show == shown) return;
        shown = show;
        long window = Minecraft.getInstance().getWindow().getWindow();
        GLFW.glfwSetCursor(window, show ? get(picture) : 0L);
    }

    // as big as the things of the menus are, up to a point
    private static long get(ResourceLocation picture) {
        int times = Math.max(1, Math.min(MOST_TIMES, (int) Minecraft.getInstance().getWindow().getGuiScale()));
        if (madeFor == times) return cursor;
        if (cursor != 0L) GLFW.glfwDestroyCursor(cursor);
        cursor = 0L;
        madeFor = times;

        try (InputStream in = Minecraft.getInstance().getResourceManager().open(picture); NativeImage image = NativeImage.read(in);
             GLFWImage made = GLFWImage.malloc()) {
            int size = SIZE * times;
            ByteBuffer pixels = BufferUtils.createByteBuffer(size * size * 4);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    // (the game keeps a pixel's red in the lowest byte, which is the order the pointer wants them in)
                    int pixel = image.getPixelRGBA(U + x / times, V + y / times);
                    for (int shift = 0; shift < 32; shift += 8) pixels.put((byte) (pixel >> shift));
                }
            }
            pixels.flip();
            made.set(size, size, pixels);
            cursor = GLFW.glfwCreateCursor(made, 0, size - 1);
        } catch (IOException e) {
            // (then the pointer stays what it is)
            cursor = 0L;
        }
        return cursor;
    }
}
