package com.example.mustangmod;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(MustangMod.MODID)
public class MustangMod {
    public static final String MODID = "mustangmod";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<MustangEntity>> MUSTANG =
            ENTITIES.register("mustang", () -> EntityType.Builder.<MustangEntity>of(MustangEntity::new, MobCategory.MISC)
                    .sized(2.4f, 1.5f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    // Altura del asiento: si el jugador queda muy alto o muy bajo, cambiá este numero.
                    .passengerAttachments(MustangEntity.SEAT_HEIGHT)
                    .build("mustang"));

    public static final DeferredItem<MustangItem> MUSTANG_ITEM =
            ITEMS.register("mustang", () -> new MustangItem(new Item.Properties().stacksTo(1)));

    public MustangMod(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(this::addToCreativeTab);
    }

    private void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(MUSTANG_ITEM.get());
        }
    }
}
