package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

// What is in the ore car or the tank car that the player looks at: "120/1872 Cobblestone". It is
// written under the crosshair, and under the red words that are sometimes there (see NoticeHud).
public final class CargoHud {

    private CargoHud() {}

    public static final IGuiOverlay OVERLAY = CargoHud::render;

    private static final int WHITE = 0xFFFFFF;
    private static final int BELOW = 24;       // from the middle of the screen to the words
    // from how far away it can be read, in blocks
    private static final double SIGHT = 8.0d;

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || !(lookedAt(minecraft, partialTick) instanceof Cargo cargo)) return;

        Component name = cargo.getCargoName();
        Component text = name == null
                ? Component.translatable("gui.ashenrail.cargo.empty", cargo.getCargoAmount(), cargo.getCargoRoom())
                : Component.translatable("gui.ashenrail.cargo", cargo.getCargoAmount(), cargo.getCargoRoom(), name);
        graphics.drawCenteredString(gui.getFont(), text, screenWidth / 2, screenHeight / 2 + BELOW, WHITE);
    }

    // what the crosshair is on, if that is not a block. (The game finds this too, but only as far
    // as the player's hands reach - and for whoever sits in a car it is mostly that car, which their
    // eyes are inside of.)
    private static Entity lookedAt(Minecraft minecraft, float partialTick) {
        Entity viewer = minecraft.getCameraEntity();
        if (viewer == null || minecraft.level == null) return null;

        Vec3 from = viewer.getEyePosition(partialTick), way = viewer.getViewVector(partialTick);
        HitResult block = viewer.pick(SIGHT, partialTick, false);
        double far = block.getType() == HitResult.Type.MISS ? SIGHT * SIGHT : block.getLocation().distanceToSqr(from);

        AABB around = viewer.getBoundingBox().expandTowards(way.scale(SIGHT)).inflate(1.0d);
        EntityHitResult met = ProjectileUtil.getEntityHitResult(viewer, from, from.add(way.scale(SIGHT)), around,
                entity -> !entity.isSpectator() && entity.isPickable() && entity != viewer.getVehicle(), far);
        return met == null ? null : met.getEntity();
    }
}
