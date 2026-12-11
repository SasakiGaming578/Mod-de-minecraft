package com.ejemplo.elementos;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;

@Mod.EventBusSubscriber(modid = Elementos.ID)
public class Razas {
    private static final List<String> RACES = List.of("humano", "demonio", "vampiro", "bruja", "orco");
    private static final List<String> GENDERS = List.of("hombre", "mujer");

    public static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, saved);
        return saved;
    }

    private static void ask(Player p) {
        p.sendSystemMessage(Component.literal("Elige tu raza y genero (haz clic):"));
        for (String race : RACES) {
            MutableComponent line = Component.literal(race + ": ");
            for (String g : GENDERS)
                line.append(Component.literal("[" + g + "] ").withStyle(s -> s.withColor(0x55FFFF)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/raza " + race + " " + g))));
            p.sendSystemMessage(line);
        }
    }

    private static void effect(Player p, MobEffect e) {
        p.addEffect(new MobEffectInstance(e, MobEffectInstance.INFINITE_DURATION, 0, false, false));
    }

    private static void apply(Player p) {
        String race = data(p).getString("raza");
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(race.equals("orco") ? 28 : 20);
        switch (race) {
            case "demonio" -> effect(p, MobEffects.FIRE_RESISTANCE);
            case "vampiro" -> { effect(p, MobEffects.NIGHT_VISION); effect(p, MobEffects.MOVEMENT_SPEED); }
            case "bruja" -> effect(p, MobEffects.REGENERATION);
            case "orco" -> effect(p, MobEffects.DAMAGE_BOOST);
            case "humano" -> effect(p, MobEffects.LUCK);
            default -> { }
        }
    }

    private static int choose(ServerPlayer p, String race, String gender) {
        if (!RACES.contains(race) || !GENDERS.contains(gender)) { ask(p); return 0; }
        CompoundTag d = data(p);
        if (d.contains("raza")) { p.sendSystemMessage(Component.literal("Ya elegiste.")); return 0; }
        var r = p.getRandom();
        d.putString("raza", race);
        d.putBoolean("mujer", gender.equals("mujer"));
        d.putInt("piel", switch (race) { case "demonio" -> 0xB03A3A; case "vampiro" -> 0xE8E2EA;
            case "orco" -> 0x6B8E3A; case "bruja" -> 0xC9B8A0; default -> 0xD9A07C; });
        d.putInt("pelo", Mth.hsvToRgb(r.nextFloat(), 0.6f, 0.5f));
        d.putInt("ojos", Mth.hsvToRgb(r.nextFloat(), 0.8f, 0.75f));
        d.putInt("altura", race.equals("orco") ? 108 : 100);
        apply(p);
        p.sendSystemMessage(Component.literal("Ahora eres " + race + " (" + gender + ")."));
        return 1;
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("raza")
            .then(Commands.argument("raza", StringArgumentType.word())
            .then(Commands.argument("genero", StringArgumentType.word())
            .executes(c -> choose(c.getSource().getPlayerOrException(),
                    StringArgumentType.getString(c, "raza"), StringArgumentType.getString(c, "genero"))))));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (data(e.getEntity()).contains("raza")) apply(e.getEntity()); else ask(e.getEntity());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) { apply(e.getEntity()); }
}
