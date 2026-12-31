package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;

final class FoliaLivingEntity extends FoliaEntity implements ru.pml.api.entity.v1.LivingEntity {
    private final LivingEntity living;

    FoliaLivingEntity(LivingEntity living) {
        super(living);
        this.living = living;
    }

    @Override public double health() { try { return living.getHealth(); } catch (Throwable t) { return 0; } }
    @Override public double maxHealth() { try { return living.getAttribute(Attribute.MAX_HEALTH) != null ? living.getAttribute(Attribute.MAX_HEALTH).getValue() : 20; } catch (Throwable t) { return 20; } }
    @Override public void health(double value) { try { living.setHealth(Math.max(0, Math.min(maxHealth(), value))); } catch (Throwable ignored) {} }
    @Override public void damage(double amount) { try { living.damage(Math.max(0, amount)); } catch (Throwable ignored) {} }
    @Override public void heal(double amount) { try { living.setHealth(Math.min(maxHealth(), living.getHealth() + Math.max(0, amount))); } catch (Throwable ignored) {} }
    @Override public boolean isDead() { try { return living.isDead(); } catch (Throwable t) { return false; } }
}
