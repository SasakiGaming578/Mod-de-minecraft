package com.ejemplo.elementos;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

public class ElementalSlime extends Slime {
    public ElementalSlime(EntityType<? extends ElementalSlime> type, Level level) { super(type, level); }

    public Element element() {
        String path = ForgeRegistries.ENTITY_TYPES.getKey(getType()).getPath();
        return Element.valueOf(path.replace("slime_", "").toUpperCase(java.util.Locale.ROOT));
    }

    /** Los elementos distintos se odian. */
    private boolean isEnemy(LivingEntity e) {
        if (e instanceof ElementalSlime s) return s.element() != element();
        if (e instanceof Companion c) return c.element() != element();
        return false;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isEnemy));
    }

    @Override
    public void push(Entity other) {
        super.push(other);
        if (other instanceof LivingEntity e && isEnemy(e) && isDealsDamage()) dealDamage(e);
    }
}
