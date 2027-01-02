package com.ashenlight.ashenrail;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

// Draws a train car's item as the car itself, the way the game draws a chest's item as a chest:
// the same model and texture as the car on the track, standing still. The model is fitted into
// the one-block box that an item is drawn in - its middle in the middle, its longest side one
// block long - and from there models/item/train_car.json turns and sizes it for the inventory,
// the hand and so on, as a block's model does for a block.
public class TrainCarItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static TrainCarItemRenderer instance;

    // one model for each car, with where its middle is and how long its longest side is (blocks)
    private record Fitted(EntityModel<?> model, ResourceLocation texture, Vector3f middle, float size) {}

    private static final Map<String, Fitted> MODELS = new HashMap<>();

    private TrainCarItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    // (made when an item is first drawn: the game has everything this needs by then)
    public static TrainCarItemRenderer get() {
        if (instance == null) instance = new TrainCarItemRenderer();
        return instance;
    }

    // The models are made from the game's model layers, which are made again when resources are
    // reloaded (F3 + T): the ones kept here are dropped then, and made again when next drawn.
    public static void forgetModels() {
        MODELS.clear();
    }

    private static Fitted fit(String car) {
        EntityModelSet layers = Minecraft.getInstance().getEntityModels();

        // (a car's colour comes before its name: "blue_steam_locomotive")
        ModelPart root;
        EntityModel<?> model;
        if (car.endsWith("ore_car")) {
            root = layers.bakeLayer(OreCarModel.LAYER_LOCATION);
            model = new OreCarModel<>(root);
        } else if (car.endsWith("tender")) {
            root = layers.bakeLayer(TenderModel.LAYER_LOCATION);
            model = new TenderModel<>(root);
        } else if (car.endsWith("single_cab_electric_locomotive")) {
            root = layers.bakeLayer(ElectricLocomotiveModel.SINGLE_CAB);
            model = new ElectricLocomotiveModel<>(root);
        } else if (car.endsWith("electric_locomotive")) {
            root = layers.bakeLayer(ElectricLocomotiveModel.LAYER_LOCATION);
            model = new ElectricLocomotiveModel<>(root);
        } else if (car.endsWith("diesel_locomotive")) {
            root = layers.bakeLayer(DieselLocomotiveModel.LAYER_LOCATION);
            model = new DieselLocomotiveModel<>(root);
        } else if (car.endsWith("iron_passenger_car")) {
            root = layers.bakeLayer(PassengerCarModel.IRON);
            model = new PassengerCarModel<>(root);
        } else if (car.endsWith("passenger_car")) {
            // (any of the wooden ones: "oak_passenger_car")
            root = layers.bakeLayer(PassengerCarModel.WOODEN);
            model = new PassengerCarModel<>(root);
        } else if (car.endsWith("box_car")) {
            root = layers.bakeLayer(FreightCarModel.BOX_CAR);
            model = new FreightCarModel<>(root);
        } else if (car.endsWith("tank_car")) {
            root = layers.bakeLayer(FreightCarModel.TANK_CAR);
            model = new FreightCarModel<>(root);
        } else {
            root = layers.bakeLayer(SteamLocomotiveModel.LAYER_LOCATION);
            model = new SteamLocomotiveModel<>(root);
        }

        // the box that holds every corner of every box of the model
        Vector3f low = new Vector3f(Float.MAX_VALUE);
        Vector3f high = new Vector3f(-Float.MAX_VALUE);
        root.visit(new PoseStack(), (pose, path, index, cube) -> {
            for (int corner = 0; corner < 8; corner++) {
                Vector3f point = new Vector3f(
                        ((corner & 1) == 0 ? cube.minX : cube.maxX) / 16.0f,
                        ((corner & 2) == 0 ? cube.minY : cube.maxY) / 16.0f,
                        ((corner & 4) == 0 ? cube.minZ : cube.maxZ) / 16.0f);
                pose.pose().transformPosition(point);
                low.min(point);
                high.max(point);
            }
        });

        Vector3f middle = new Vector3f(low).add(high).mul(0.5f);
        Vector3f sides = new Vector3f(high).sub(low);
        float size = Math.max(sides.x, Math.max(sides.y, sides.z));

        ResourceLocation texture = new ResourceLocation(AshenRail.MODID, "textures/entity/" + car + "_texture.png");
        return new Fitted(model, texture, middle, size);
    }

    // Draws a car in a menu (the train assembler's), with its middle at (x, y) and its longest side `size`
    // pixels long. `yaw` turns it round, and `pitch` is how far from above it is seen. `car` is what
    // the item of the car is called.
    public static void drawInMenu(GuiGraphics graphics, String car, int x, int y, float size, float yaw, float pitch) {
        Fitted fitted = MODELS.computeIfAbsent(car, TrainCarItemRenderer::fit);
        float scale = size / fitted.size;

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 150.0f);
        // (on the screen y goes down, as it does in a model, and z toward the viewer)
        pose.mulPoseMatrix(new Matrix4f().scaling(scale, scale, -scale));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-fitted.middle.x, -fitted.middle.y, -fitted.middle.z);

        Lighting.setupForEntityInInventory();
        fitted.model.renderToBuffer(pose, graphics.bufferSource().getBuffer(fitted.model.renderType(fitted.texture)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ResourceLocation item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (item == null) return;

        // (the items are named after their cars, and so are the cars' textures: a coloured
        // locomotive's item and texture both have the colour in the name)
        Fitted car = MODELS.computeIfAbsent(item.getPath(), TrainCarItemRenderer::fit);

        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.scale(1.0f / car.size, 1.0f / car.size, 1.0f / car.size);
        // (models are built upside down: see TrainCarRenderer)
        pose.mulPose(Axis.ZP.rotationDegrees(180.0f));
        pose.translate(-car.middle.x, -car.middle.y, -car.middle.z);

        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(buffers, car.model.renderType(car.texture), false, stack.hasFoil());
        car.model.renderToBuffer(pose, consumer, light, overlay, 1.0f, 1.0f, 1.0f, 1.0f);
        pose.popPose();
    }
}
