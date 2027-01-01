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

/**
 * Базовая реализация игрока для Bukkit-совместимых серверов (Paper, Folia, Purpur и др.).
 * Не содержит специфики для Folia (региональный планировщик, teleportAsync и т.д.).
 * Все попытки планирования без Folia выполняются в текущем потоке.
 */
public class BukkitPlayer implements ru.pml.api.entity.v1.Player {
    protected final Player p;

    BukkitPlayer(Player p) {
        this.p = p;
    }

    static ru.pml.api.entity.v1.Player wrap(Player p) {
        return new BukkitPlayer(p);
    }

    @Override
    public @NotNull UUID uniqueId() {
        return p.getUniqueId();
    }

    @Override
    public @NotNull String name() {
        return p.getName();
    }

    @Override
    public @NotNull Object handle() {
        return p;
    }

    @Override
    public void sendMessage(String message) {
        p.sendMessage(message == null ? "" : message);
    }

    @Override
    public void sendMessage(Text message) {
        p.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message));
    }

    @Override
    public void sendActionBar(@NotNull Text message) {
        p.sendActionBar(FoliaTexts.toAdventure(message == null ? Text.empty() : message));
    }

    @Override
    public void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        net.kyori.adventure.title.Title.Times times = net.kyori.adventure.title.Title.Times.times(
                Duration.ofMillis(Math.max(0, fadeInTicks) * 50L),
                Duration.ofMillis(Math.max(0, stayTicks) * 50L),
                Duration.ofMillis(Math.max(0, fadeOutTicks) * 50L));
        p.showTitle(net.kyori.adventure.title.Title.title(
                FoliaTexts.toAdventure(title == null ? Text.empty() : title),
                FoliaTexts.toAdventure(subtitle == null ? Text.empty() : subtitle),
                times));
    }

    @Override
    public void clearTitle() {
        p.clearTitle();
    }

    @Override
    public void kick(@NotNull Text reason) {
        p.kick(FoliaTexts.toAdventure(reason == null ? Text.empty() : reason));
    }

    @Override
    public void playSound(@NotNull Identifier key, float volume, float pitch) {
        net.kyori.adventure.key.Key k = net.kyori.adventure.key.Key.key(key.toString());
        p.playSound(net.kyori.adventure.sound.Sound.sound(k, net.kyori.adventure.sound.Sound.Source.MASTER, volume, pitch));
    }

    @Override
    public @NotNull Optional<Position> position() {
        Location l = p.getLocation();
        if (l == null || l.getWorld() == null) return Optional.empty();
        return Optional.of(new Position(Identifier.of(l.getWorld().getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
    }

    @Override
    public @NotNull Optional<Identifier> worldName() {
        return p.getWorld() == null ? Optional.empty() : Optional.of(Identifier.of(p.getWorld().getName()));
    }

    @Override
    public @NotNull Identifier typeId() {
        return Identifier.mc("player");
    }

    @Override
    public @NotNull Optional<Identifier> worldId() {
        return worldName();
    }

    @Override
    public boolean teleport(@NotNull Position position) {
        if (position == null) return false;
        World w = Bukkit.getWorld(position.world().toString());
        if (w == null) w = Bukkit.getWorld(position.world().path());
        if (w == null) return false;
        Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
        p.teleport(loc);
        return true;
    }

    @Override
    public boolean isValid() {
        return p.isValid() && !p.isDead();
    }

    @Override
    public void remove() {
        p.remove();
    }

    @Override
    public double health() {
        return p.getHealth();
    }

    @Override
    public double maxHealth() {
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : 20;
    }

    @Override
    public void health(double value) {
        p.setHealth(Math.max(0, Math.min(maxHealth(), value)));
    }

    @Override
    public void damage(double amount) {
        p.damage(Math.max(0, amount));
    }

    @Override
    public void heal(double amount) {
        p.setHealth(Math.min(maxHealth(), p.getHealth() + Math.max(0, amount)));
    }

    @Override
    public boolean isDead() {
        return p.isDead();
    }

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
        p.setGameMode(org.bukkit.GameMode.valueOf(gm.name()));
    }

    @Override
    public int foodLevel() {
        return p.getFoodLevel();
    }

    @Override
    public void foodLevel(int value) {
        p.setFoodLevel(Math.max(0, Math.min(20, value)));
    }

    @Override
    public float saturation() {
        return p.getSaturation();
    }

    @Override
    public void saturation(float value) {
        p.setSaturation(Math.max(0f, value));
    }

    @Override
    public int experienceLevel() {
        return p.getLevel();
    }

    @Override
    public void experienceLevel(int value) {
        p.setLevel(Math.max(0, value));
    }

    @Override
    public boolean giveItem(@NotNull ItemStack stack) {
        org.bukkit.inventory.ItemStack it = FoliaInventoryService.toNative(stack);
        if (it == null) return false;
        p.getInventory().addItem(it);
        return true;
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
        setEquipmentBukkit(slot, it);
    }

    @Override
    public void closeInventory() {
        p.closeInventory();
    }

    @Override
    public boolean isOperator() {
        return p.isOp();
    }

    @Override
    public void setOperator(boolean value) {
        p.setOp(value);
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

    /**
     * Выполняет задачу в контексте игрока.
     * По умолчанию (без Folia) выполняет в текущем потоке.
     */
    protected void runOnEntity(Runnable r) {
        r.run();
    }
}