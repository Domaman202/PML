package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.world.entity.LivingEntity;

final class FabricLivingEntity extends FabricEntity implements ru.pml.api.entity.v1.LivingEntity {
    private final LivingEntity living;

    FabricLivingEntity(LivingEntity living) {
        super(living);
        this.living = living;
    }

    @Override public double health() { return living.getHealth(); }
    @Override public double maxHealth() { return living.getMaxHealth(); }
    @Override public void health(double value) { living.setHealth((float) Math.max(0, Math.min(maxHealth(), value))); }
    @Override public void damage(double amount) { living.hurt(living.damageSources().generic(), (float) Math.max(0, amount)); }
    @Override public void heal(double amount) { living.heal((float) Math.max(0, amount)); }
    @Override public boolean isDead() { return living.isDeadOrDying(); }
}
