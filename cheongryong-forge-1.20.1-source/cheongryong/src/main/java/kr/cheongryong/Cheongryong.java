package kr.cheongryong;

import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import software.bernie.geckolib.GeckoLib;

@Mod("cheongryong")
public class Cheongryong {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "cheongryong");
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "cheongryong");
    public static final RegistryObject<EntityType<DragonBoss>> DRAGON = ENTITIES.register("dragon",
        () -> EntityType.Builder.of(DragonBoss::new, MobCategory.MONSTER).sized(4f, 7f).clientTrackingRange(10).fireImmune().build("dragon"));
    static final RegistryObject<Item> EGG = ITEMS.register("dragon_spawn_egg",
        () -> new ForgeSpawnEggItem(DRAGON, 0x1246b8, 0x8fe8ff, new Item.Properties()));

    public Cheongryong() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        GeckoLib.initialize();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DRAGON.get(), DragonBoss.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG);
        });
    }
}
