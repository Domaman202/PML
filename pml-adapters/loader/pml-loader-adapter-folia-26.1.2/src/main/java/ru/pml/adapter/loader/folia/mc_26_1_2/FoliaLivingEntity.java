package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;

final class FoliaLivingEntity extends FoliaEntity implements ru.pml.api.entity.v1.LivingEntity {
    private final LivingEntity living;

    FoliaLivingEntity(LivingEntity living) {
        super(living);
        this.living = living;
    }

    @Override public double health() { return living.getHealth(); }
    @Override public double maxHealth() {
        AttributeInstance attr = living.getAttribute(Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : 20;
    }
    @Override public void health(double value) { final double v=value; runOnEntity(() -> {
        try { living.setHealth(Math.max(0, Math.min(maxHealth(), v))); }
        catch (IllegalArgumentException | IllegalStateException ignored) {}
    }); }
    @Override public void damage(double amount) { final double a=amount; runOnEntity(() -> {
        try { living.damage(Math.max(0, a)); }
        catch (IllegalStateException ignored) {}
    }); }
    @Override public void heal(double amount) { final double a=amount; runOnEntity(() -> {
        try { living.setHealth(Math.min(maxHealth(), living.getHealth() + Math.max(0, a))); }
        catch (IllegalArgumentException | IllegalStateException ignored) {}
    }); }
    @Override public boolean isDead() { return living.isDead(); }
}
