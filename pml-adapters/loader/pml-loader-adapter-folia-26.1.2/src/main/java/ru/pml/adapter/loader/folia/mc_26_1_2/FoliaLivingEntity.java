package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.Plugin;

final class FoliaLivingEntity extends FoliaEntity implements ru.pml.api.entity.v1.LivingEntity {
    private final LivingEntity living;

    FoliaLivingEntity(Plugin plugin, LivingEntity living) {
        super(plugin, living);
        this.living = living;
    }

    @Override public double health() { try { return living.getHealth(); } catch (Throwable t) { return 0; } }
    @Override public double maxHealth() { try { return living.getAttribute(Attribute.MAX_HEALTH) != null ? living.getAttribute(Attribute.MAX_HEALTH).getValue() : 20; } catch (Throwable t) { return 20; } }
    @Override public void health(double value) { final double v=value; runOnEntity(() -> { try { living.setHealth(Math.max(0, Math.min(maxHealth(), v))); } catch (Throwable ignored) {} }); }
    @Override public void damage(double amount) { final double a=amount; runOnEntity(() -> { try { living.damage(Math.max(0, a)); } catch (Throwable ignored) {} }); }
    @Override public void heal(double amount) { final double a=amount; runOnEntity(() -> { try { living.setHealth(Math.min(maxHealth(), living.getHealth() + Math.max(0, a))); } catch (Throwable ignored) {} }); }
    @Override public boolean isDead() { try { return living.isDead(); } catch (Throwable t) { return false; } }
}
