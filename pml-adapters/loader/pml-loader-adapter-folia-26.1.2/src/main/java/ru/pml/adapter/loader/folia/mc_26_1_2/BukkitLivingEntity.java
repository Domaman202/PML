package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;

final class BukkitLivingEntity extends BukkitEntity implements ru.pml.api.entity.v1.LivingEntity {
    private final LivingEntity living;

    BukkitLivingEntity(LivingEntity living) {
        super(living);
        this.living = living;
    }

    static ru.pml.api.entity.v1.Entity wrap(LivingEntity living) {
        return new BukkitLivingEntity(living);
    }

    @Override public double health() { return living.getHealth(); }
    @Override public double maxHealth() {
        AttributeInstance attr = living.getAttribute(Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : 20;
    }
    @Override public void health(double value) { final double v=value; runOnEntity(() -> living.setHealth(Math.max(0, Math.min(maxHealth(), v)))); }
    @Override public void damage(double amount) { final double a=amount; runOnEntity(() -> living.damage(Math.max(0, a))); }
    @Override public void heal(double amount) { final double a=amount; runOnEntity(() -> living.setHealth(Math.min(maxHealth(), living.getHealth() + Math.max(0, a)))); }
    @Override public boolean isDead() { return living.isDead(); }
}