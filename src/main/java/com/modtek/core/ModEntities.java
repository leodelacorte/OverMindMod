package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AiDroneEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    private ModEntities() {}

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ModTek.MOD_ID);

    public static final RegistryObject<EntityType<AiDroneEntity>> AI_DRONE = ENTITIES.register("ai_drone",
            () -> EntityType.Builder.<AiDroneEntity>of(AiDroneEntity::new, MobCategory.MISC)
                    .sized(0.75f, 0.45f)
                    .clientTrackingRange(64)
                    .updateInterval(2)
                    .fireImmune()
                    .noSave()
                    .build("ai_drone"));

    public static final RegistryObject<EntityType<AiAndroidEntity>> AI_ANDROID = ENTITIES.register("ai_android",
            () -> EntityType.Builder.<AiAndroidEntity>of(AiAndroidEntity::new, MobCategory.MISC)
                    .sized(0.62f, 1.88f)
                    .clientTrackingRange(64)
                    .updateInterval(2)
                    .fireImmune()
                    .build("ai_android"));

    public static final RegistryObject<EntityType<com.modtek.colony.AntEntity>> ANT = ENTITIES.register("ant",
            () -> EntityType.Builder.<com.modtek.colony.AntEntity>of(com.modtek.colony.AntEntity::new, MobCategory.MISC)
                    .sized(0.55f, 0.45f).clientTrackingRange(48).updateInterval(2).fireImmune().build("ant"));

    public static final RegistryObject<EntityType<com.modtek.robotics.WorkerRobotEntity>> WORKER_ROBOT = ENTITIES.register("worker_robot",
            () -> EntityType.Builder.<com.modtek.robotics.WorkerRobotEntity>of(com.modtek.robotics.WorkerRobotEntity::new, MobCategory.MISC)
                    .sized(0.7f, 1.05f)
                    .clientTrackingRange(8)
                    .build("worker_robot"));

    public static final RegistryObject<EntityType<com.modtek.surgery.HumanBodyEntity>> HUMAN_BODY = ENTITIES.register("human_body",
            () -> EntityType.Builder.<com.modtek.surgery.HumanBodyEntity>of(com.modtek.surgery.HumanBodyEntity::new, MobCategory.MISC)
                    .sized(1.2f, 0.45f)
                    .clientTrackingRange(10)
                    .fireImmune()
                    .build("human_body"));

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ANT.get(), com.modtek.colony.AntEntity.createAttributes().build());
        event.put(WORKER_ROBOT.get(), com.modtek.robotics.WorkerRobotEntity.createAttributes().build());
        event.put(AI_ANDROID.get(), AiAndroidEntity.createAttributes().build());
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }
}
