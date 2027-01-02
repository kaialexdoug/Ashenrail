package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.BoxCar;
import com.ashenlight.ashenrail.traincarvariants.DieselLocomotive;
import com.ashenlight.ashenrail.traincarvariants.ElectricLocomotive;
import com.ashenlight.ashenrail.traincarvariants.IronPassengerCar;
import com.ashenlight.ashenrail.traincarvariants.WoodenPassengerCar;
import com.ashenlight.ashenrail.traincarvariants.OreCar;
import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.ashenlight.ashenrail.traincarvariants.TankCar;
import com.ashenlight.ashenrail.traincarvariants.Tender;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AshenRail.MODID);

    public static final RegistryObject<EntityType<SteamLocomotive>> STEAM_LOCOMOTIVE = ENTITIES.register("steam_locomotive", () -> EntityType.Builder.<SteamLocomotive>of(SteamLocomotive::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("steam_locomotive"));

    public static final RegistryObject<EntityType<ElectricLocomotive>> ELECTRIC_LOCOMOTIVE = ENTITIES.register("electric_locomotive", () -> EntityType.Builder.<ElectricLocomotive>of(ElectricLocomotive::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("electric_locomotive"));

    public static final RegistryObject<EntityType<DieselLocomotive>> DIESEL_LOCOMOTIVE = ENTITIES.register("diesel_locomotive", () -> EntityType.Builder.<DieselLocomotive>of(DieselLocomotive::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("diesel_locomotive"));

    public static final RegistryObject<EntityType<OreCar>> ORE_CAR = ENTITIES.register("ore_car", () -> EntityType.Builder.<OreCar>of(OreCar::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("ore_car"));

    public static final RegistryObject<EntityType<Tender>> TENDER = ENTITIES.register("tender", () -> EntityType.Builder.<Tender>of(Tender::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("tender"));

    public static final RegistryObject<EntityType<IronPassengerCar>> IRON_PASSENGER_CAR = ENTITIES.register("iron_passenger_car", () -> EntityType.Builder.<IronPassengerCar>of(IronPassengerCar::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("iron_passenger_car"));

    public static final RegistryObject<EntityType<WoodenPassengerCar>> WOODEN_PASSENGER_CAR = ENTITIES.register("wooden_passenger_car", () -> EntityType.Builder.<WoodenPassengerCar>of(WoodenPassengerCar::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("wooden_passenger_car"));

    public static final RegistryObject<EntityType<BoxCar>> BOX_CAR = ENTITIES.register("box_car", () -> EntityType.Builder.<BoxCar>of(BoxCar::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("box_car"));

    public static final RegistryObject<EntityType<TankCar>> TANK_CAR = ENTITIES.register("tank_car", () -> EntityType.Builder.<TankCar>of(TankCar::new, MobCategory.MISC)
            .sized(1.5f, 1.5f)
            .build("tank_car"));
}

