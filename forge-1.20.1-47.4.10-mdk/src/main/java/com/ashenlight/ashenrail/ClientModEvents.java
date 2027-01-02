package com.ashenlight.ashenrail;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = AshenRail.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {
    public static final KeyMapping REVERSE_KEY = new KeyMapping(
            "key.ashenrail.reverse",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_R,
            "key.categories.ashenrail"
    );

    // The horn of the locomotive you are riding, for as long as the key is held. (It was on
    // Left Control until the power switch took that key. The game remembers every player's
    // keys by their names, and would have left this one on Left Control for everybody who had
    // it there: so it has a new name, and starts on X for everybody.)
    public static final KeyMapping HORN_KEY = new KeyMapping(
            "key.ashenrail.sound_horn",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_X,
            "key.categories.ashenrail"
    );

    // The switch of the locomotive you are driving: on, off. (Left Control is also the game's
    // own key for sprinting, which does nothing while riding; both work. The game's Controls
    // screen marks the two as sharing a key, and either can be changed.)
    public static final KeyMapping POWER_KEY = new KeyMapping(
            "key.ashenrail.power",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_LCONTROL,
            "key.categories.ashenrail"
    );

    // the menu of the train you are riding (see TrainMenuScreen)
    public static final KeyMapping MENU_KEY = new KeyMapping(
            "key.ashenrail.train_menu",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_G,
            "key.categories.ashenrail"
    );

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(REVERSE_KEY);
        event.register(HORN_KEY);
        event.register(POWER_KEY);
        event.register(MENU_KEY);
    }

    // the driving lever on the left of the screen, the steering arrows above the hotbar, the red
    // words in the middle, and what is in the car that is looked at
    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("driving_lever", LeverHud.OVERLAY);
        event.registerAboveAll("steering_arrows", SteerHud.OVERLAY);
        event.registerAboveAll("notice", NoticeHud.OVERLAY);
        event.registerAboveAll("zone", ZoneHud.OVERLAY);
        event.registerAboveAll("cargo", CargoHud.OVERLAY);
    }

    // the shape of the ballast under the tracks
    @SubscribeEvent
    public static void registerModelLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register("track_ballast", new TrackBallastModel.Loader());
    }

    // The game makes a model for every state that a track can be in, though each of them has all the parts
    // for all the states in it. They are many: so all the states of a track share one of those models. That is
    // part of another, which draws the curves that run over the track as well; so do the blocks of curves.
    @SubscribeEvent
    public static void shareTrackModels(ModelEvent.ModifyBakingResult event) {
        Set<BakedModel> replaced = Collections.newSetFromMap(new IdentityHashMap<>());
        for (TrackMaterial material : TrackMaterial.values()) {
            for (boolean powered : new boolean[] {false, true}) {
                Block track = AshenRail.trackBlock(material, powered);
                BakedModel shared = event.getModels().get(BlockModelShaper.stateToModelLocation(track.defaultBlockState()));
                if (!(shared instanceof MultiPartBakedModel parts)) continue;
                BakedModel withCurves = new TrackCurveModel(shared);
                for (BlockState state : track.getStateDefinition().getPossibleStates()) {
                    // (it notes down which parts a state has when it is first asked, and is asked by several
                    // threads at once, which only goes well when there is nothing left to note down)
                    parts.getSelectors(state);
                    replaced.add(event.getModels().put(BlockModelShaper.stateToModelLocation(state), withCurves));
                }
            }
        }
        for (BlockState state : AshenRail.TRACK_FILLER.get().getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (place, own) -> new TrackCurveModel(own));
        }

        // (the game goes on keeping all the models it has made, in a list of its own: a hundred megabytes of these,
        // that nothing asks for again)
        Map<?, BakedModel> made = ObfuscationReflectionHelper.getPrivateValue(ModelBakery.class, event.getModelBakery(), "f_119213_");
        if (made != null) made.values().removeAll(replaced);
    }

    // rain and snow stop on the roofs of cars
    @SubscribeEvent
    public static void registerWeather(RegisterDimensionSpecialEffectsEvent event) {
        event.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, new WeatherOverCars());
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AshenRail.WHEEL_SPARK.get(), WheelSparkParticle.Provider::new);
        event.registerSpriteSet(AshenRail.CHIMNEY_SMOKE.get(), SteamPuffParticle.Smoke::new);
        event.registerSpriteSet(AshenRail.WHISTLE_STEAM.get(), SteamPuffParticle.Steam::new);
        event.registerSpriteSet(AshenRail.DIESEL_EXHAUST.get(), SteamPuffParticle.Exhaust::new);
    }

    // the car items keep models of their own, which have to be made again after a reload
    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> TrainCarItemRenderer.forgetModels());
        // ... and so do the heaps in ore cars, of pictures
        event.registerReloadListener((ResourceManagerReloadListener) manager -> CargoPile.forgetLooks());
    }

    // what the train menus and the train assembler's menu look like, and the settings screen, which the Config
    // button of this mod in the game's Mods list opens
    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(AshenRail.TRAIN_MENU.get(), TrainMenuScreen::new));
        event.enqueueWork(() -> MenuScreens.register(AshenRail.STEAM_LOCOMOTIVE_MENU.get(), SteamLocomotiveScreen::new));
        event.enqueueWork(() -> MenuScreens.register(AshenRail.TRAIN_ASSEMBLER_MENU.get(), TrainAssemblerScreen::new));

        ModList.get().getModContainerById(AshenRail.MODID).ifPresent(mod -> mod.registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new SettingsScreen(parent))));

        // Create's settings menu shows this mod's settings too, in rows of its own: tidy those.
        // (Create's settings screens are in its Ponder library.)
        if (ModList.get().isLoaded("ponder")) {
            MinecraftForge.EVENT_BUS.register(CreateSettingsLook.class);
        }
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        // official models
        event.registerLayerDefinition(SteamLocomotiveTest.LAYER_LOCATION, SteamLocomotiveTest::createBodyLayer);
        event.registerLayerDefinition(SteamLocomotiveModel.LAYER_LOCATION, SteamLocomotiveParts::createBodyLayer);
        event.registerLayerDefinition(OreCarModel.LAYER_LOCATION, OreCarParts::createBodyLayer);
        event.registerLayerDefinition(TenderModel.LAYER_LOCATION, TenderParts::createBodyLayer);
        event.registerLayerDefinition(ElectricLocomotiveModel.LAYER_LOCATION, ElectricLocomotiveParts::createBodyLayer);
        event.registerLayerDefinition(ElectricLocomotiveModel.SINGLE_CAB, SingleCabElectricLocomotiveParts::createBodyLayer);
        event.registerLayerDefinition(DieselLocomotiveModel.LAYER_LOCATION, DieselLocomotiveParts::createBodyLayer);
        event.registerLayerDefinition(PassengerCarModel.IRON, IronPassengerCarParts::createBodyLayer);
        event.registerLayerDefinition(PassengerCarModel.WOODEN, WoodenPassengerCarParts::createBodyLayer);
        event.registerLayerDefinition(FreightCarModel.BOX_CAR, BoxCarParts::createBodyLayer);
        event.registerLayerDefinition(FreightCarModel.TANK_CAR, TankCarParts::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.STEAM_LOCOMOTIVE.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.ORE_CAR.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.TENDER.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.ELECTRIC_LOCOMOTIVE.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.DIESEL_LOCOMOTIVE.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.IRON_PASSENGER_CAR.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.WOODEN_PASSENGER_CAR.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.BOX_CAR.get(), TrainCarRenderer::new);
        event.registerEntityRenderer(ModEntities.TANK_CAR.get(), TrainCarRenderer::new);
    }
}
