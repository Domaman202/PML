package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.entity.v1.GameMode;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.item.v1.EquipmentSlot;
import ru.pml.api.server.v1.Position;
import ru.pml.api.text.v1.Text;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

final class FoliaPlayer implements ru.pml.api.entity.v1.Player {
    private final Player p;
    FoliaPlayer(Player p) { this.p = p; }
    static ru.pml.api.entity.v1.Player wrap(Player p) { return new FoliaPlayer(p); }

    private void runOnEntity(Runnable r) {
        // Paper/Folia: entity scheduler отсутствует на не-Folia серверах (LinkageError).
        try {
            p.getScheduler().execute(FoliaPmlLoaderAdapter.plugin(), r, null, 0L);
            return;
        } catch (LinkageError | IllegalStateException | UnsupportedOperationException ignored) {}
        try { Bukkit.getScheduler().runTask(FoliaPmlLoaderAdapter.plugin(), r); }
        catch (IllegalStateException | UnsupportedOperationException t) { r.run(); }
    }

    @Override public @NotNull UUID uniqueId() { return p.getUniqueId(); }
    @Override public @NotNull String name() { return p.getName(); }
    @Override public @NotNull Object handle() { return p; }

    @Override public void sendMessage(String message) { p.sendMessage(message == null ? "" : message); }
    @Override public void sendMessage(Text message) {
        // Fallback на plain text для серверов без Adventure API у игрока.
        try { p.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); }
        catch (LinkageError | IllegalStateException t) { sendMessage(message == null ? "" : message.toPlain()); }
    }

    @Override
    public void sendActionBar(@NotNull Text message) {
        try { p.sendActionBar(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); }
        catch (LinkageError | IllegalStateException t) { ru.pml.api.entity.v1.Player.super.sendActionBar(message); }
    }

    @Override
    public void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        try {
            net.kyori.adventure.title.Title.Times times = net.kyori.adventure.title.Title.Times.times(
                    Duration.ofMillis(Math.max(0, fadeInTicks) * 50L),
                    Duration.ofMillis(Math.max(0, stayTicks) * 50L),
                    Duration.ofMillis(Math.max(0, fadeOutTicks) * 50L));
            p.showTitle(net.kyori.adventure.title.Title.title(
                    FoliaTexts.toAdventure(title == null ? Text.empty() : title),
                    FoliaTexts.toAdventure(subtitle == null ? Text.empty() : subtitle),
                    times));
        } catch (LinkageError | IllegalStateException t) {
            ru.pml.api.entity.v1.Player.super.sendTitle(title, subtitle, fadeInTicks, stayTicks, fadeOutTicks);
        }
    }

    @Override public void clearTitle() { p.clearTitle(); }

    @Override
    public void kick(@NotNull Text reason) {
        runOnEntity(() -> {
            try { p.kick(FoliaTexts.toAdventure(reason == null ? Text.empty() : reason)); }
            catch (IllegalStateException ignored) {}
        });
    }

    @Override
    public void playSound(@NotNull Identifier key, float volume, float pitch) {
        // Некорректный key пользовательского API не является валидным Adventure Key.
        try {
            net.kyori.adventure.key.Key k = net.kyori.adventure.key.Key.key(key.toString());
            p.playSound(net.kyori.adventure.sound.Sound.sound(k, net.kyori.adventure.sound.Sound.Source.MASTER, volume, pitch));
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public @NotNull Optional<Position> position() {
        // Folia: getLocation вне потока владельца бросает IllegalStateException.
        try {
            Location l = p.getLocation();
            if (l == null || l.getWorld() == null) return Optional.empty();
            return Optional.of(new Position(Identifier.of(l.getWorld().getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        } catch (IllegalStateException t) { return Optional.empty(); }
    }

    @Override
    public @NotNull Optional<Identifier> worldName() {
        try { return p.getWorld() == null ? Optional.empty() : Optional.of(Identifier.of(p.getWorld().getName())); }
        catch (IllegalStateException t) { return Optional.empty(); }
    }

    @Override public @NotNull Identifier typeId() { return Identifier.mc("player"); }
    @Override public @NotNull Optional<Identifier> worldId() { return worldName(); }

    @Override
    public boolean teleport(@NotNull Position position) {
        if (position == null) return false;
        // Некорректные ID/позиция или вызов вне нужного региона: IllegalArgumentException / IllegalStateException.
        try {
            World w = Bukkit.getWorld(position.world().toString());
            if (w == null) w = Bukkit.getWorld(position.world().path());
            if (w == null) return false;
            Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
            // Folia: prefer async teleport; sync cross-region teleport is unsafe.
            p.teleportAsync(loc);
            return true;
        } catch (IllegalArgumentException | IllegalStateException | LinkageError t) { return false; }
    }

    @Override public boolean isValid() { return p.isValid() && !p.isDead(); }
    @Override public void remove() {
        try { p.remove(); } catch (IllegalStateException ignored) {}
    }

    @Override public double health() { return p.getHealth(); }
    @Override public double maxHealth() {
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : 20;
    }
    @Override public void health(double value) { final double v=value; runOnEntity(() -> {
        try { p.setHealth(Math.max(0, Math.min(maxHealth(), v))); }
        catch (IllegalArgumentException | IllegalStateException ignored) {}
    }); }
    @Override public void damage(double amount) { final double a=amount; runOnEntity(() -> {
        try { p.damage(Math.max(0, a)); } catch (IllegalStateException ignored) {}
    }); }
    @Override public void heal(double amount) { final double a=amount; runOnEntity(() -> {
        try { p.setHealth(Math.min(maxHealth(), p.getHealth() + Math.max(0, a))); }
        catch (IllegalArgumentException | IllegalStateException ignored) {}
    }); }
    @Override public boolean isDead() { return p.isDead(); }

    @Override
    public @NotNull GameMode gameMode() {
        switch (p.getGameMode()) {
            case CREATIVE: return GameMode.CREATIVE;
            case ADVENTURE: return GameMode.ADVENTURE;
            case SPECTATOR: return GameMode.SPECTATOR;
            case SURVIVAL:
            default: return GameMode.SURVIVAL;
        }
    }

    @Override
    public void gameMode(@NotNull GameMode mode) {
        final GameMode gm = (mode == null ? GameMode.SURVIVAL : mode);
        runOnEntity(() -> {
            switch (gm) {
                case CREATIVE: p.setGameMode(org.bukkit.GameMode.CREATIVE); break;
                case ADVENTURE: p.setGameMode(org.bukkit.GameMode.ADVENTURE); break;
                case SPECTATOR: p.setGameMode(org.bukkit.GameMode.SPECTATOR); break;
                case SURVIVAL:
                default: p.setGameMode(org.bukkit.GameMode.SURVIVAL); break;
            }
        });
    }

    @Override public int foodLevel() { return p.getFoodLevel(); }
    @Override public void foodLevel(int value) { final int v=value; runOnEntity(() -> p.setFoodLevel(Math.max(0, Math.min(20, v)))); }
    @Override public float saturation() { return p.getSaturation(); }
    @Override public void saturation(float value) { final float v=value; runOnEntity(() -> p.setSaturation(Math.max(0f, v))); }
    @Override public int experienceLevel() { return p.getLevel(); }
    @Override public void experienceLevel(int value) { final int v=value; runOnEntity(() -> p.setLevel(Math.max(0, v))); }

    @Override
    public boolean giveItem(@NotNull ItemStack stack) {
        org.bukkit.inventory.ItemStack it = FoliaInventoryService.toNative(stack);
        if (it == null) return false;
        runOnEntity(() -> {
            try { p.getInventory().addItem(it); }
            catch (IllegalArgumentException | IllegalStateException ignored) {}
        });
        return true; // best-effort: scheduled on entity thread
    }

    @Override
    public @NotNull Optional<ItemStack> getEquipment(@NotNull EquipmentSlot slot) {
        org.bukkit.inventory.ItemStack it = getEquipmentBukkit(slot);
        if (it == null || it.getType() == org.bukkit.Material.AIR) return Optional.empty();
        return Optional.of(FoliaInventoryService.fromNative(it));
    }

    @Override
    public void setEquipment(@NotNull EquipmentSlot slot, ItemStack stack) {
        org.bukkit.inventory.ItemStack it = (stack == null) ? null : FoliaInventoryService.toNative(stack);
        runOnEntity(() -> {
            try { setEquipmentBukkit(slot, it); }
            catch (IllegalArgumentException | IllegalStateException ignored) {}
        });
    }

    @Override public void closeInventory() {
        runOnEntity(() -> {
            try { p.closeInventory(); } catch (IllegalStateException ignored) {}
        });
    }

    @Override public boolean isOperator() { return p.isOp(); }
    @Override public void setOperator(boolean value) {
        try { p.setOp(value); } catch (IllegalStateException ignored) {}
    }

    private org.bukkit.inventory.ItemStack getEquipmentBukkit(EquipmentSlot slot) {
        if (slot == null) return null;
        switch (slot) {
            case MAIN_HAND: return p.getInventory().getItemInMainHand();
            case OFF_HAND: return p.getInventory().getItemInOffHand();
            case HELMET: return p.getInventory().getHelmet();
            case CHESTPLATE: return p.getInventory().getChestplate();
            case LEGGINGS: return p.getInventory().getLeggings();
            case BOOTS: return p.getInventory().getBoots();
            default: return null;
        }
    }

    private void setEquipmentBukkit(EquipmentSlot slot, org.bukkit.inventory.ItemStack it) {
        if (slot == null) return;
        switch (slot) {
            case MAIN_HAND: p.getInventory().setItemInMainHand(it); break;
            case OFF_HAND: p.getInventory().setItemInOffHand(it); break;
            case HELMET: p.getInventory().setHelmet(it); break;
            case CHESTPLATE: p.getInventory().setChestplate(it); break;
            case LEGGINGS: p.getInventory().setLeggings(it); break;
            case BOOTS: p.getInventory().setBoots(it); break;
            default: break;
        }
    }
}
