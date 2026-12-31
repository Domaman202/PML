package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.world.entity.LivingEntity;

final class FabricLivingEntity extends FabricEntity implements ru.pml.api.entity.v1.LivingEntity {
    private final LivingEntity living;

    FabricLivingEntity(LivingEntity living) {
        super(living);
        this.living = living;
    }

    @Override public double health() { try { return living.getHealth(); } catch (Throwable t) { return 0; } }
    @Override public double maxHealth() { try { return living.getMaxHealth(); } catch (Throwable t) { return 20; } }
    @Override public void health(double value) { try { living.setHealth((float) Math.max(0, Math.min(maxHealth(), value))); } catch (Throwable ignored) {} }
    @Override public void damage(double amount) { try { living.hurt(living.damageSources().generic(), (float) Math.max(0, amount)); } catch (Throwable ignored) {} }
    @Override public void heal(double amount) { try { living.heal((float) Math.max(0, amount)); } catch (Throwable ignored) {} }
    @Override public boolean isDead() { try { return living.isDeadOrDying(); } catch (Throwable t) { return false; } }
}
