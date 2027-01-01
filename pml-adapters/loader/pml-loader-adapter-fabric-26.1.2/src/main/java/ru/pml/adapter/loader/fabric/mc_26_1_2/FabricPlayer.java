package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.entity.v1.GameMode;
import ru.pml.api.entity.v1.Player;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.item.v1.EquipmentSlot;
import ru.pml.api.server.v1.Position;
import ru.pml.api.text.v1.Text;

import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

final class FabricPlayer implements Player {
    private final Supplier<MinecraftServer> server;
    private final ServerPlayer p;

    FabricPlayer(Supplier<MinecraftServer> server, ServerPlayer player) {
        this.server = server;
        this.p = player;
    }

    static Player wrap(Supplier<MinecraftServer> server, ServerPlayer player) {
        return new FabricPlayer(server, player);
    }

    private MinecraftServer srv() {
        MinecraftServer s = p.level().getServer();
        return s != null ? s : (server == null ? null : server.get());
    }

    @Override public @NotNull UUID uniqueId() { return p.getUUID(); }
    @Override public @NotNull String name() { return p.getGameProfile().name(); }
    @Override public @NotNull Object handle() { return p; }

    @Override public void sendMessage(String message) { p.sendSystemMessage(Component.literal(message == null ? "" : message)); }
    @Override public void sendMessage(Text message) { p.sendSystemMessage(FabricTexts.toMinecraft(message == null ? Text.empty() : message)); }

    @Override
    public void sendActionBar(@NotNull Text message) {
        try {
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(FabricTexts.toMinecraft(message == null ? Text.empty() : message)));
        } catch (IllegalArgumentException | IllegalStateException t) {
            Player.super.sendActionBar(message);
        }
    }

    @Override
    public void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        try {
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(Math.max(0, fadeInTicks), Math.max(0, stayTicks), Math.max(0, fadeOutTicks)));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(FabricTexts.toMinecraft(title == null ? Text.empty() : title)));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(FabricTexts.toMinecraft(subtitle == null ? Text.empty() : subtitle)));
        } catch (IllegalArgumentException | IllegalStateException t) {
            Player.super.sendTitle(title, subtitle, fadeInTicks, stayTicks, fadeOutTicks);
        }
    }

    @Override
    public void clearTitle() {
        try { p.connection.send(new net.minecraft.network.protocol.game.ClientboundClearTitlesPacket(false)); }
        catch (IllegalArgumentException | IllegalStateException ignored) {}
    }

    @Override
    public void kick(@NotNull Text reason) {
        try { p.connection.disconnect(FabricTexts.toMinecraft(reason == null ? Text.empty() : reason)); }
        catch (IllegalArgumentException | IllegalStateException ignored) {}
    }

    @Override
    public void playSound(@NotNull Identifier key, float volume, float pitch) {
        try {
            net.minecraft.resources.Identifier id = FabricIdentifiers.toMinecraft(key);
            net.minecraft.sounds.SoundEvent ev = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
            p.playSound(ev, volume, pitch);
        } catch (IllegalArgumentException | IllegalStateException ignored) {}
    }

    @Override
    public @NotNull Optional<Position> position() {
        ServerLevel level = (ServerLevel) p.level();
        Identifier world = FabricIdentifiers.fromMinecraft(level.dimension().identifier());
        return Optional.of(new Position(world, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
    }

    @Override
    public @NotNull Optional<Identifier> worldName() {
        ServerLevel level = (ServerLevel) p.level();
        return Optional.of(FabricIdentifiers.fromMinecraft(level.dimension().identifier()));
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
        Objects.requireNonNull(position, "position");
        try {
            MinecraftServer srv = srv();
            if (srv == null) return false;
            ServerLevel target = null;
            for (ServerLevel level : srv.getAllLevels()) {
                if (FabricIdentifiers.fromMinecraft(level.dimension().identifier()).equals(position.world())) {
                    target = level;
                    break;
                }
            }
            if (target == null) return false;
            p.teleportTo(target, position.x(), position.y(), position.z(), Collections.emptySet(), position.yaw(), position.pitch(), false);
            return true;
        } catch (IllegalArgumentException | IllegalStateException t) {
            return false;
        }
    }

    @Override public boolean isValid() { return !p.isRemoved(); }
    @Override public void remove() { p.discard(); }

    @Override public double health() { return p.getHealth(); }
    @Override public double maxHealth() { return p.getMaxHealth(); }
    @Override public void health(double value) { p.setHealth((float) Math.max(0, Math.min(maxHealth(), value))); }
    @Override public void damage(double amount) { p.hurt(p.damageSources().generic(), (float) Math.max(0, amount)); }
    @Override public void heal(double amount) { p.heal((float) Math.max(0, amount)); }
    @Override public boolean isDead() { return p.isDeadOrDying(); }

    @Override
    public @NotNull GameMode gameMode() {
        net.minecraft.world.level.GameType t = p.gameMode.getGameModeForPlayer();
        return fromMcGameType(t);
    }

    @Override
    public void gameMode(@NotNull GameMode mode) {
        p.setGameMode(toMcGameType(mode == null ? GameMode.SURVIVAL : mode));
    }

    @Override public int foodLevel() { return p.getFoodData().getFoodLevel(); }
    @Override public void foodLevel(int value) { p.getFoodData().setFoodLevel(Math.max(0, Math.min(20, value))); }
    @Override public float saturation() { return p.getFoodData().getSaturationLevel(); }
    @Override public void saturation(float value) { p.getFoodData().setSaturation(Math.max(0f, value)); }
    @Override public int experienceLevel() { return p.experienceLevel; }
    @Override public void experienceLevel(int value) { p.setExperienceLevels(Math.max(0, value)); }

    @Override
    public boolean giveItem(@NotNull ItemStack stack) {
        try {
            net.minecraft.world.item.ItemStack mc = FabricInventoryService.toNative(stack, p.level().registryAccess());
            if (mc.isEmpty()) return false;
            boolean ok = p.getInventory().add(mc);
            p.containerMenu.broadcastChanges();
            return ok;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    public @NotNull Optional<ItemStack> getEquipment(@NotNull EquipmentSlot slot) {
        try {
            net.minecraft.world.entity.EquipmentSlot mc = toMcSlot(slot);
            if (mc == null) return Optional.empty();
            net.minecraft.world.item.ItemStack it = p.getItemBySlot(mc);
            if (it == null || it.isEmpty()) return Optional.empty();
            return Optional.of(FabricInventoryService.fromNative(it));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public void setEquipment(@NotNull EquipmentSlot slot, ItemStack stack) {
        try {
            net.minecraft.world.entity.EquipmentSlot mc = toMcSlot(slot);
            if (mc == null) return;
            net.minecraft.world.item.ItemStack it = (stack == null) ? net.minecraft.world.item.ItemStack.EMPTY : FabricInventoryService.toNative(stack, p.level().registryAccess());
            p.setItemSlot(mc, it);
            p.containerMenu.broadcastChanges();
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public void syncInventory() {
        p.containerMenu.broadcastChanges();
    }

    @Override
    public void closeInventory() {
        p.closeContainer();
    }

    @Override
    public boolean isOperator() {
        MinecraftServer srv = srv();
        if (srv == null) return false;
        return srv.getPlayerList().isOp(new NameAndId(p.getUUID(), p.getGameProfile().name()));
    }

    @Override
    public void setOperator(boolean value) {
        MinecraftServer srv = srv();
        if (srv == null) return;
        NameAndId id = new NameAndId(p.getUUID(), p.getGameProfile().name());
        if (value) srv.getPlayerList().op(id); else srv.getPlayerList().deop(id);
        srv.getPlayerList().sendPlayerPermissionLevel(p);
    }

    private static net.minecraft.world.entity.EquipmentSlot toMcSlot(EquipmentSlot slot) {
        if (slot == null) return null;
        switch (slot) {
            case MAIN_HAND: return net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            case OFF_HAND: return net.minecraft.world.entity.EquipmentSlot.OFFHAND;
            case HELMET: return net.minecraft.world.entity.EquipmentSlot.HEAD;
            case CHESTPLATE: return net.minecraft.world.entity.EquipmentSlot.CHEST;
            case LEGGINGS: return net.minecraft.world.entity.EquipmentSlot.LEGS;
            case BOOTS: return net.minecraft.world.entity.EquipmentSlot.FEET;
            default: return null;
        }
    }

    private static GameMode fromMcGameType(net.minecraft.world.level.GameType t) {
        if (t == null) return GameMode.SURVIVAL;
        switch (t) {
            case CREATIVE: return GameMode.CREATIVE;
            case ADVENTURE: return GameMode.ADVENTURE;
            case SPECTATOR: return GameMode.SPECTATOR;
            case SURVIVAL:
            default: return GameMode.SURVIVAL;
        }
    }

    private static net.minecraft.world.level.GameType toMcGameType(GameMode mode) {
        switch (mode) {
            case CREATIVE: return net.minecraft.world.level.GameType.CREATIVE;
            case ADVENTURE: return net.minecraft.world.level.GameType.ADVENTURE;
            case SPECTATOR: return net.minecraft.world.level.GameType.SPECTATOR;
            case SURVIVAL:
            default: return net.minecraft.world.level.GameType.SURVIVAL;
        }
    }
}
