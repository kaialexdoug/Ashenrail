package com.ashenlight.ashenrail;

import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.sounds.SoundEvent;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;


import static com.ashenlight.ashenrail.ModEntities.ENTITIES;
import static com.ashenlight.ashenrail.TrainCarRenderer.*;

// (the id here is the one in META-INF/mods.toml)
@Mod(AshenRail.MODID)
public class AshenRail
{
    public static final String MODID = "ashenrail";

    // what the mod adds to the game, by kind
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, MODID);
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, MODID);
    // deferred register for block entities
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    // deferred register for sounds
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // blocks
    // Train track, and powered train track - train track with a third rail, which redstone
    // switches on and electric locomotives run from. There is one of each for every material
    // its sleepers can be made of, and for every slab it can be bolted to instead (see TrackMaterial
    // for what they are called in the files).
    public static final Map<TrackMaterial, RegistryObject<Block>> TRAIN_TRACKS = tracksOfEveryMaterial(false);
    public static final Map<TrackMaterial, RegistryObject<Block>> POWERED_TRAIN_TRACKS = tracksOfEveryMaterial(true);
    // the invisible blocks that sit under a curved piece of track. it has no item: curves are
    // made by linking two tracks with the track item.
    public static final RegistryObject<Block> TRACK_FILLER = BLOCKS.register("track_filler", TrackFillerBlock::new);
    // the machine that builds train cars
    public static final RegistryObject<Block> TRAIN_ASSEMBLER = BLOCKS.register("train_assembler", TrainAssemblerBlock::new);
    // Oil shale: a dark rock in thin layers, as hard as deepslate. It can be laid on its side, as a log can.
    public static final RegistryObject<Block> OIL_SHALE = BLOCKS.register("oil_shale", () -> new RotatedPillarBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(3.0f, 6.0f).sound(SoundType.TUFF)));
    // Broken stone for under the tracks, in two colors (see BallastItem).
    public static final RegistryObject<Block> RAILROAD_BALLAST = BLOCKS.register("railroad_ballast", () -> ballastBlock(MapColor.STONE));
    public static final RegistryObject<Block> DEEPSLATE_RAILROAD_BALLAST = BLOCKS.register("deepslate_railroad_ballast", () -> ballastBlock(MapColor.DEEPSLATE));

    private static Block ballastBlock(MapColor color) {
        return new Block(BlockBehaviour.Properties.of().mapColor(color).strength(0.8f).sound(SoundType.GRAVEL));
    }

    // liquids
    // Oil, which the diesel locomotive runs on: a source of it, and what flows from one. It spreads
    // as far as water does, at half the speed. (Water takes a step every 5 ticks, lava every 30.) No
    // new sources of it form.
    public static final RegistryObject<FluidType> OIL_TYPE = FLUID_TYPES.register("oil", OilFluidType::new);
    public static final RegistryObject<FlowingFluid> OIL = FLUIDS.register("oil", () -> new ForgeFlowingFluid.Source(oilProperties()));
    public static final RegistryObject<FlowingFluid> FLOWING_OIL = FLUIDS.register("flowing_oil", () -> new ForgeFlowingFluid.Flowing(oilProperties()));
    public static final RegistryObject<LiquidBlock> OIL_BLOCK = BLOCKS.register("oil", () -> new OilBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK).replaceable().noCollission().strength(100.0f)
            .pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY)));

    private static ForgeFlowingFluid.Properties oilProperties() {
        return new ForgeFlowingFluid.Properties(OIL_TYPE, OIL, FLOWING_OIL)
                .block(OIL_BLOCK).bucket(OIL_BUCKET).tickRate(10).slopeFindDistance(3).explosionResistance(100.0f);
    }

    // block entities
    public static final RegistryObject<BlockEntityType<TrackCurveBlockEntity>> TRACK_CURVE_BLOCK_ENTITY = BLOCK_ENTITIES.register("track_curve",
            () -> BlockEntityType.Builder.of(TrackCurveBlockEntity::new, TRACK_FILLER.get()).build(null));
    public static final RegistryObject<BlockEntityType<TrainAssemblerBlockEntity>> TRAIN_ASSEMBLER_BLOCK_ENTITY = BLOCK_ENTITIES.register("train_assembler",
            () -> BlockEntityType.Builder.of(TrainAssemblerBlockEntity::new, TRAIN_ASSEMBLER.get()).build(null));

    // official items (and block items)
    // The locomotives come in every dye colour, with an item for each. The colour a locomotive
    // had before the others were added keeps the plain id ("steam_locomotive" is the red one,
    // "electric_locomotive" the gray one, "diesel_locomotive" the red one); the others have
    // their colour in front, like
    // "blue_steam_locomotive" (see TrainCar.coloredId).
    public static final Map<DyeColor, RegistryObject<Item>> STEAM_LOCOMOTIVE_ITEMS = inEveryColor("steam_locomotive", ModEntities.STEAM_LOCOMOTIVE, DyeColor.RED);
    // (the electric one with two cabs, and the one with a single cab)
    public static final Map<DyeColor, RegistryObject<Item>> ELECTRIC_LOCOMOTIVE_ITEMS = inEveryColor("electric_locomotive", ModEntities.ELECTRIC_LOCOMOTIVE, DyeColor.GRAY);
    public static final Map<DyeColor, RegistryObject<Item>> SINGLE_CAB_ELECTRIC_LOCOMOTIVE_ITEMS = inEveryColor("single_cab_electric_locomotive", ModEntities.ELECTRIC_LOCOMOTIVE, DyeColor.GRAY, 1);
    public static final Map<DyeColor, RegistryObject<Item>> DIESEL_LOCOMOTIVE_ITEMS = inEveryColor("diesel_locomotive", ModEntities.DIESEL_LOCOMOTIVE, DyeColor.RED);
    public static final RegistryObject<Item> STEAM_LOCOMOTIVE_ITEM = STEAM_LOCOMOTIVE_ITEMS.get(DyeColor.RED);
    public static final RegistryObject<Item> ELECTRIC_LOCOMOTIVE_ITEM = ELECTRIC_LOCOMOTIVE_ITEMS.get(DyeColor.GRAY);
    public static final RegistryObject<Item> DIESEL_LOCOMOTIVE_ITEM = DIESEL_LOCOMOTIVE_ITEMS.get(DyeColor.RED);
    // (the ore car too: "ore_car" is the gray one)
    public static final Map<DyeColor, RegistryObject<Item>> ORE_CAR_ITEMS = inEveryColor("ore_car", ModEntities.ORE_CAR, DyeColor.GRAY);
    public static final RegistryObject<Item> ORE_CAR_ITEM = ORE_CAR_ITEMS.get(DyeColor.GRAY);
    // (and the iron passenger car: "iron_passenger_car" is the red one)
    public static final Map<DyeColor, RegistryObject<Item>> IRON_PASSENGER_CAR_ITEMS = inEveryColor("iron_passenger_car", ModEntities.IRON_PASSENGER_CAR, DyeColor.RED);
    public static final RegistryObject<Item> IRON_PASSENGER_CAR_ITEM = IRON_PASSENGER_CAR_ITEMS.get(DyeColor.RED);
    // (the wooden passenger cars come in every wood instead: "oak_passenger_car")
    public static final Map<CarWood, RegistryObject<Item>> WOODEN_PASSENGER_CAR_ITEMS = inEveryWood(ModEntities.WOODEN_PASSENGER_CAR);
    // (and the steam locomotive's tender: "tender" is the red one, as the locomotive's plain one is)
    public static final Map<DyeColor, RegistryObject<Item>> TENDER_ITEMS = inEveryColor("tender", ModEntities.TENDER, DyeColor.RED);
    // (and the other freight cars: "box_car" is the red one, and "tank_car" the black one)
    public static final Map<DyeColor, RegistryObject<Item>> BOX_CAR_ITEMS = inEveryColor("box_car", ModEntities.BOX_CAR, DyeColor.RED);
    public static final Map<DyeColor, RegistryObject<Item>> TANK_CAR_ITEMS = inEveryColor("tank_car", ModEntities.TANK_CAR, DyeColor.BLACK);
    public static final RegistryObject<Item> TRAIN_ASSEMBLER_ITEM = ITEMS.register("train_assembler",
            () -> new TrainAssemblerItem(TRAIN_ASSEMBLER.get(), new Item.Properties()));
    // the railroad pole, for uncoupling cars (see RailroadPoleItem)
    public static final RegistryObject<Item> RAILROAD_POLE = ITEMS.register("railroad_pole",
            () -> new RailroadPoleItem(new Item.Properties().stacksTo(1)));
    // the flag that makes a place on a track a station (see StationMarkerItem)
    public static final RegistryObject<Item> STATION_MARKER = ITEMS.register("station_marker",
            () -> new StationMarkerItem(new Item.Properties()));
    public static final RegistryObject<Item> OIL_BUCKET = ITEMS.register("oil_bucket",
            () -> new BucketItem(OIL, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final RegistryObject<Item> OIL_SHALE_ITEM = ITEMS.register("oil_shale", () -> new BlockItem(OIL_SHALE.get(), new Item.Properties()));
    public static final RegistryObject<Item> RAILROAD_BALLAST_ITEM = ITEMS.register("railroad_ballast",
            () -> new BallastItem(RAILROAD_BALLAST.get(), BallastKind.STONE, new Item.Properties()));
    public static final RegistryObject<Item> DEEPSLATE_RAILROAD_BALLAST_ITEM = ITEMS.register("deepslate_railroad_ballast",
            () -> new BallastItem(DEEPSLATE_RAILROAD_BALLAST.get(), BallastKind.DEEPSLATE, new Item.Properties()));
    public static final Map<TrackMaterial, RegistryObject<Item>> TRAIN_TRACK_ITEMS = itemsOf(TRAIN_TRACKS, false);
    public static final Map<TrackMaterial, RegistryObject<Item>> POWERED_TRAIN_TRACK_ITEMS = itemsOf(POWERED_TRAIN_TRACKS, true);

    // sounds
    // the four clacks of a car's wheels over a joint in the rails, closer together the faster the car
    // is (see TrainCar.playTrackClack). Each is one of five recordings, by chance.
    public static final RegistryObject<SoundEvent> TRACK_CLACK_SLOW_SOUND = SOUNDS.register("track_clack_slow",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "track_clack_slow")));
    public static final RegistryObject<SoundEvent> TRACK_CLACK_SOUND = SOUNDS.register("track_clack",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "track_clack")));
    public static final RegistryObject<SoundEvent> TRACK_CLACK_BRISK_SOUND = SOUNDS.register("track_clack_brisk",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "track_clack_brisk")));
    public static final RegistryObject<SoundEvent> TRACK_CLACK_FAST_SOUND = SOUNDS.register("track_clack_fast",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "track_clack_fast")));
    // a car that is broken: the assembler's puff of steam, and heard as far away as that
    public static final RegistryObject<SoundEvent> CAR_BREAK_SOUND = SOUNDS.register("car_break",
            () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(AshenRail.MODID, "car_break"), 48.0f));
    // oil that flows
    public static final RegistryObject<SoundEvent> OIL_FLOW_SOUND = SOUNDS.register("oil_flow",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "oil_flow")));
    // someone who gets into it, and who moves through it
    public static final RegistryObject<SoundEvent> OIL_SPLASH_SOUND = SOUNDS.register("oil_splash",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "oil_splash")));
    public static final RegistryObject<SoundEvent> OIL_SWIM_SOUND = SOUNDS.register("oil_swim",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "oil_swim")));

    // the steam locomotive's whistle and the other locomotives' horns: each a short sound
    // that repeats for as long as the horn key is held (see HornSounds)
    public static final RegistryObject<SoundEvent> STEAM_WHISTLE_SOUND = SOUNDS.register("steam_whistle",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "steam_whistle")));
    public static final RegistryObject<SoundEvent> ELECTRIC_HORN_SOUND = SOUNDS.register("electric_horn",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "electric_horn")));
    public static final RegistryObject<SoundEvent> DIESEL_HORN_SOUND = SOUNDS.register("diesel_horn",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "diesel_horn")));
    // one huff of the steam locomotive (see SteamChuff)
    public static final RegistryObject<SoundEvent> STEAM_CHUFF_SOUND = SOUNDS.register("steam_chuff",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "steam_chuff")));
    // the train assembler at work (see TrainAssemblerBlockEntity). They are heard as far away as
    // sounds.json says they carry.
    public static final RegistryObject<SoundEvent> ASSEMBLER_HAMMER_SOUND = SOUNDS.register("assembler_hammer",
            () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(AshenRail.MODID, "assembler_hammer"), 48.0f));
    public static final RegistryObject<SoundEvent> ASSEMBLER_STEAM_SOUND = SOUNDS.register("assembler_steam",
            () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(AshenRail.MODID, "assembler_steam"), 48.0f));

    // particles
    // a spark from under a wheel (see WheelSparks). false: like most particles it is only drawn
    // near the player, and not at all for players who have set their particles to minimal.
    public static final RegistryObject<SimpleParticleType> WHEEL_SPARK = PARTICLES.register("wheel_spark", () -> new SimpleParticleType(false));
    // what comes out of the steam locomotive's chimney: the dark smoke of its fire, and the
    // light gray steam of its whistle (see SteamPuffParticle)
    public static final RegistryObject<SimpleParticleType> CHIMNEY_SMOKE = PARTICLES.register("chimney_smoke", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> WHISTLE_STEAM = PARTICLES.register("whistle_steam", () -> new SimpleParticleType(false));
    // the little exhaust of the diesel locomotive (the same particle, thinner and shorter-lived)
    public static final RegistryObject<SimpleParticleType> DIESEL_EXHAUST = PARTICLES.register("diesel_exhaust", () -> new SimpleParticleType(false));

    // menus
    // the train menu, and that of the steam locomotive, which holds its fuel
    public static final RegistryObject<MenuType<TrainMenu>> TRAIN_MENU = MENUS.register("train_menu",
            () -> IForgeMenuType.create(TrainMenu::new));
    public static final RegistryObject<MenuType<SteamLocomotiveMenu>> STEAM_LOCOMOTIVE_MENU = MENUS.register("steam_locomotive",
            () -> IForgeMenuType.create(SteamLocomotiveMenu::new));
    public static final RegistryObject<MenuType<TrainAssemblerMenu>> TRAIN_ASSEMBLER_MENU = MENUS.register("train_assembler",
            () -> IForgeMenuType.create(TrainAssemblerMenu::new));

    // The mod's own tab in the creative inventory, after the combat tab. (The items of the cars are
    // not in it: cars come from the train assembler. A car that is broken still gives its item.)
    public static final RegistryObject<CreativeModeTab> ASHENRAIL_TAB = CREATIVE_MODE_TABS.register("ashenrail_tab", () -> CreativeModeTab.builder()
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .title(Component.translatable("creativetab.ashenrail.ashen_rail"))
            .icon(() -> STEAM_LOCOMOTIVE_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(TRAIN_ASSEMBLER_ITEM.get());
                output.accept(RAILROAD_POLE.get());
                output.accept(STATION_MARKER.get());
                output.accept(OIL_BUCKET.get());
                output.accept(OIL_SHALE_ITEM.get());
                output.accept(RAILROAD_BALLAST_ITEM.get());
                output.accept(DEEPSLATE_RAILROAD_BALLAST_ITEM.get());
                // (those with sleepers first, and then the slab tracks)
                for (boolean slab : new boolean[] {false, true}) {
                    for (boolean powered : new boolean[] {false, true}) {
                        for (TrackMaterial material : TrackMaterial.values()) {
                            if (material.isSlab() == slab) output.accept(trackItem(material, powered));
                        }
                    }
                }
            }).build());

    // registers the item of a car once for each dye colour
    private static Map<DyeColor, RegistryObject<Item>> inEveryColor(String car, RegistryObject<? extends EntityType<? extends TrainCar>> type, DyeColor plain) {
        return inEveryColor(car, type, plain, 0);
    }

    // (`form`: which of the car's forms, by the number its blueprint has for it)
    private static Map<DyeColor, RegistryObject<Item>> inEveryColor(String car, RegistryObject<? extends EntityType<? extends TrainCar>> type, DyeColor plain, int form) {
        Map<DyeColor, RegistryObject<Item>> items = new EnumMap<>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            items.put(color, ITEMS.register(TrainCar.coloredId(car, color, plain),
                    () -> new TrainCarItem(type, form * DyeColor.values().length + color.getId(), new Item.Properties().stacksTo(1))));
        }
        return items;
    }

    // ... and once for each wood
    private static Map<CarWood, RegistryObject<Item>> inEveryWood(RegistryObject<? extends EntityType<? extends TrainCar>> type) {
        Map<CarWood, RegistryObject<Item>> items = new EnumMap<>(CarWood.class);
        for (CarWood wood : CarWood.values()) {
            items.put(wood, ITEMS.register(wood.carId(), () -> new TrainCarItem(type, wood.ordinal(), new Item.Properties().stacksTo(1))));
        }
        return items;
    }

    // registers the train track (or the powered train track) once for each sleeper material
    private static Map<TrackMaterial, RegistryObject<Block>> tracksOfEveryMaterial(boolean powered) {
        Map<TrackMaterial, RegistryObject<Block>> tracks = new EnumMap<>(TrackMaterial.class);
        for (TrackMaterial material : TrackMaterial.values()) {
            tracks.put(material, BLOCKS.register(material.trackId(powered),
                    () -> powered ? new PoweredTrackBlock(material) : new TrackBlock(material)));
        }
        return tracks;
    }

    // ... and the item of each
    private static Map<TrackMaterial, RegistryObject<Item>> itemsOf(Map<TrackMaterial, RegistryObject<Block>> tracks, boolean powered) {
        Map<TrackMaterial, RegistryObject<Item>> items = new EnumMap<>(TrackMaterial.class);
        for (TrackMaterial material : TrackMaterial.values()) {
            items.put(material, ITEMS.register(material.trackId(powered),
                    () -> new TrackItem(tracks.get(material).get(), new Item.Properties())));
        }
        return items;
    }

    // the track with sleepers of a material, plain or powered
    public static Block trackBlock(TrackMaterial material, boolean powered) {
        return (powered ? POWERED_TRAIN_TRACKS : TRAIN_TRACKS).get(material).get();
    }

    public static Item trackItem(TrackMaterial material, boolean powered) {
        return (powered ? POWERED_TRAIN_TRACK_ITEMS : TRAIN_TRACK_ITEMS).get(material).get();
    }

    public AshenRail(FMLJavaModLoadingContext context)
    {
        IEventBus modEventBus = context.getModEventBus();

        modEventBus.addListener(this::commonSetup);

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        SOUNDS.register(modEventBus);
        PARTICLES.register(modEventBus);
        MENUS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);

        ENTITIES.register(modEventBus);

        // each player's own settings (config/ashenrail-client.toml)
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        // and those that are everyone's (config/ashenrail-common.toml)
        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
    }

    private void commonSetup(final FMLCommonSetupEvent event)
    {
        NetworkPacket.register();
        event.enqueueWork(TrainChunks::register);
    }
}
