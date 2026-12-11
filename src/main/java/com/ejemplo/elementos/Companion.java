package com.ejemplo.elementos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Companero o companera ADULTO. Los hijos nacen como ninos y nunca pueden ser pareja. */
public class Companion extends TamableAnimal {
    public enum Task { SEGUIR, ESPERAR, RECOGER, COSECHAR }
    public static final String[] SPECIES = {"humano", "elfo", "goblin"};

    private static EntityDataAccessor<Integer> data() { return SynchedEntityData.defineId(Companion.class, EntityDataSerializers.INT); }
    private static final EntityDataAccessor<Integer> SKIN = data(), HAIR = data(), EYES = data(),
            ELEMENT = data(), SPEC = data(), FEMALE = data(), HEIGHT = data();

    private int friendship, energy, cooldown;
    private boolean partner, bornInGame;
    private Task task = Task.SEGUIR;

    public Companion(EntityType<? extends Companion> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 4);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SKIN, 0xE0AC88); entityData.define(HAIR, 0x553311); entityData.define(EYES, 0x3366AA);
        entityData.define(ELEMENT, 0); entityData.define(SPEC, 0); entityData.define(FEMALE, 1);
        entityData.define(HEIGHT, 100);
    }

    public int skin() { return entityData.get(SKIN); }
    public int hair() { return entityData.get(HAIR); }
    public int eyes() { return entityData.get(EYES); }
    public boolean female() { return entityData.get(FEMALE) == 1; }
    public float height() { return entityData.get(HEIGHT) / 100f; }
    public Element element() { return Element.values()[entityData.get(ELEMENT)]; }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason,
                                        SpawnGroupData group, CompoundTag tag) {
        RandomSource r = level.getRandom();
        String biome = level.getBiome(blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("");
        int element = r.nextInt(4);
        for (Element e : Element.values()) if (biome.endsWith(e.id())) element = e.ordinal();
        int species = r.nextInt(SPECIES.length);
        entityData.set(ELEMENT, element);
        entityData.set(SPEC, species);
        entityData.set(FEMALE, r.nextInt(2));
        entityData.set(SKIN, species == 2 ? Mth.hsvToRgb(0.27f + r.nextFloat() * 0.08f, 0.55f, 0.65f)
                : Mth.hsvToRgb(0.07f, 0.2f + r.nextFloat() * 0.4f, 0.45f + r.nextFloat() * 0.55f));
        entityData.set(HAIR, Mth.hsvToRgb(r.nextFloat(), 0.65f, 0.25f + r.nextFloat() * 0.7f));
        entityData.set(EYES, Mth.hsvToRgb(r.nextFloat(), 0.8f, 0.75f));
        entityData.set(HEIGHT, species == 2 ? 75 + r.nextInt(8) : 94 + r.nextInt(13));
        return super.finalizeSpawn(level, diff, reason, group, tag);
    }

    private boolean working() { return task == Task.RECOGER || task == Task.COSECHAR; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 8f, 3f, false) {
            @Override public boolean canUse() { return task == Task.SEGUIR && super.canUse(); }
            @Override public boolean canContinueToUse() { return task == Task.SEGUIR && super.canContinueToUse(); }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override public boolean canUse() { return !working() && super.canUse(); }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, ElementalSlime.class, 10, true, false,
                e -> !isBaby() && ((ElementalSlime) e).element() != element()));
    }

    private void say(Player p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    private void consume(Player p, ItemStack stack) {
        if (!p.getAbilities().instabuild) stack.shrink(1);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        boolean mine = isTame() && isOwnedBy(player);

        if (!isTame()) {
            if (stack.isEdible()) {
                consume(player, stack);
                friendship += 20;
                if (friendship >= 100) { tame(player); say(player, "Quiere unirse a ti."); }
                else say(player, "Amistad: " + friendship + "/100");
            } else say(player, "Ofrecele comida para ganar su amistad.");
        } else if (!mine) {
            say(player, "Ya viaja con otra persona.");
        } else if (stack.is(Items.EMERALD) && !partner) {
            if (isBaby() || bornInGame) say(player, "Es de tu familia.");
            else if (friendship < 200) say(player, "Aun no esta listo/a. Confianza: " + friendship + "/200");
            else { consume(player, stack); partner = true; say(player, "Ha aceptado ser tu pareja."); }
        } else if (stack.is(Items.CAKE) && partner) {
            haveChild((ServerPlayer) player, stack);
        } else if (stack.isEdible()) {
            consume(player, stack);
            energy = Math.min(100, energy + 25);
            friendship = Math.min(200, friendship + 10);
            heal(6);
            say(player, "Energia " + energy + "/100, confianza " + friendship + "/200");
        } else if (stack.isEmpty()) {
            task = Task.values()[(task.ordinal() + 1) % (isBaby() ? 2 : 4)];
            setOrderedToSit(task == Task.ESPERAR);
            setInSittingPose(false);
            getNavigation().stop();
            say(player, "Tarea: " + task + " (energia " + energy + ")");
        }
        return InteractionResult.CONSUME;
    }

    private int mix(int a, int b) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int c = (((a >> shift) & 255) + ((b >> shift) & 255)) / 2 + random.nextInt(21) - 10;
            out |= Mth.clamp(c, 0, 255) << shift;
        }
        return out;
    }

    private void haveChild(ServerPlayer player, ItemStack cake) {
        CompoundTag me = Razas.data(player);
        if (!me.contains("raza")) { say(player, "Primero elige tu raza con /raza"); return; }
        if (me.getBoolean("mujer") == female()) { say(player, "Para tener hijos se necesitan un hombre y una mujer."); return; }
        if (cooldown > 0) { say(player, "Todavia es pronto."); return; }
        Companion child = Elementos.COMPANION.get().create(level());
        if (child == null) return;
        consume(player, cake);
        child.entityData.set(SKIN, mix(skin(), me.getInt("piel")));
        child.entityData.set(HAIR, mix(hair(), me.getInt("pelo")));
        child.entityData.set(EYES, random.nextBoolean() ? eyes() : me.getInt("ojos"));
        child.entityData.set(HEIGHT, (entityData.get(HEIGHT) + me.getInt("altura")) / 2);
        child.entityData.set(ELEMENT, entityData.get(ELEMENT));
        child.entityData.set(SPEC, entityData.get(SPEC));
        child.entityData.set(FEMALE, random.nextInt(2));
        child.bornInGame = true;
        child.setAge(-24000);
        child.tame(player);
        child.moveTo(getX(), getY(), getZ(), 0, 0);
        level().addFreshEntity(child);
        cooldown = 24000;
        ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY() + 2, getZ(), 8, 0.5, 0.3, 0.5, 0);
        say(player, "Ha nacido tu " + (child.female() ? "hija" : "hijo") + ".");
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        if (!isTame() || isBaby() || !working() || energy <= 0 || tickCount % 10 != 0) return;
        if (!(getOwner() instanceof Player owner)) return;
        if (task == Task.RECOGER) {
            for (ItemEntity item : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(10))) {
                if (distanceTo(item) > 2) { getNavigation().moveTo(item, 1.0); return; }
                ItemStack s = item.getItem().copy();
                if (owner.getInventory().add(s)) { item.discard(); energy--; return; }
            }
        } else {
            for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), 8, 2, 8)) {
                BlockState state = level().getBlockState(pos);
                if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
                    if (pos.distSqr(blockPosition()) > 4) getNavigation().moveTo(pos.getX(), pos.getY(), pos.getZ(), 1.0);
                    else {
                        level().destroyBlock(pos, true);
                        level().setBlockAndUpdate(pos, crop.getStateForAge(0));
                        energy--;
                    }
                    return;
                }
            }
        }
    }

    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
    @Override public boolean removeWhenFarAway(double d) { return false; }

    private static final String[] KEYS = {"Skin", "Hair", "Eyes", "Element", "Species", "Female", "Height"};
    private static EntityDataAccessor<?>[] accessors() { return new EntityDataAccessor<?>[]{SKIN, HAIR, EYES, ELEMENT, SPEC, FEMALE, HEIGHT}; }

    @Override
    @SuppressWarnings("unchecked")
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        var a = accessors();
        for (int i = 0; i < KEYS.length; i++) tag.putInt(KEYS[i], entityData.get((EntityDataAccessor<Integer>) a[i]));
        tag.putInt("Friendship", friendship); tag.putInt("Energy", energy); tag.putInt("Cooldown", cooldown);
        tag.putBoolean("Partner", partner); tag.putBoolean("Born", bornInGame); tag.putInt("Task", task.ordinal());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        var a = accessors();
        for (int i = 0; i < KEYS.length; i++)
            if (tag.contains(KEYS[i])) entityData.set((EntityDataAccessor<Integer>) a[i], tag.getInt(KEYS[i]));
        friendship = tag.getInt("Friendship"); energy = tag.getInt("Energy"); cooldown = tag.getInt("Cooldown");
        partner = tag.getBoolean("Partner"); bornInGame = tag.getBoolean("Born");
        task = Task.values()[tag.getInt("Task")];
    }
}
