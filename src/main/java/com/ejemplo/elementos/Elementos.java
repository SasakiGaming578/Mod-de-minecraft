package com.ejemplo.elementos;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import java.util.*;

@Mod(Elementos.ID)
public class Elementos {
    public static final String ID = "elementos";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final Map<Element, RegistryObject<EntityType<ElementalSlime>>> SLIMES = new EnumMap<>(Element.class);
    public static final RegistryObject<EntityType<Companion>> COMPANION = ENTITIES.register("companero",
            () -> EntityType.Builder.of(Companion::new, MobCategory.CREATURE).sized(0.6f, 1.95f).build("companero"));

    static {
        for (Element e : Element.values()) {
            String name = "slime_" + e.id();
            SLIMES.put(e, ENTITIES.register(name, () -> {
                var b = EntityType.Builder.<ElementalSlime>of(ElementalSlime::new, MobCategory.MONSTER).sized(2.04f, 2.04f);
                if (e == Element.FUEGO) b.fireImmune();
                return b.build(name);
            }));
        }
    }

    public Elementos() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::spawns);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(COMPANION.get(), Companion.attributes().build());
        SLIMES.values().forEach(s -> event.put(s.get(), Monster.createMonsterAttributes().build()));
    }

    private void spawns(SpawnPlacementRegisterEvent event) {
        event.register(COMPANION.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mob::checkMobSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        SLIMES.values().forEach(s -> event.register(s.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
    }
}
