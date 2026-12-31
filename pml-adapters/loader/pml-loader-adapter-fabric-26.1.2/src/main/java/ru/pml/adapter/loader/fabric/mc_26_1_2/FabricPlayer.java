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
        try { return p.level().getServer(); } catch (Throwable ignored) { return server == null ? null : server.get(); }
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
        } catch (Throwable t) {
            Player.super.sendActionBar(message);
        }
    }

    @Override
    public void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        try {
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(Math.max(0, fadeInTicks), Math.max(0, stayTicks), Math.max(0, fadeOutTicks)));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(FabricTexts.toMinecraft(title == null ? Text.empty() : title)));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(FabricTexts.toMinecraft(subtitle == null ? Text.empty() : subtitle)));
        } catch (Throwable t) {
            Player.super.sendTitle(title, subtitle, fadeInTicks, stayTicks, fadeOutTicks);
        }
    }

    @Override
    public void clearTitle() {
        try { p.connection.send(new net.minecraft.network.protocol.game.ClientboundClearTitlesPacket(false)); } catch (Throwable ignored) {}
    }

    @Override
    public void kick(@NotNull Text reason) {
        try { p.connection.disconnect(FabricTexts.toMinecraft(reason == null ? Text.empty() : reason)); } catch (Throwable ignored) {}
    }

    @Override
    public void playSound(@NotNull Identifier key, float volume, float pitch) {
        try {
            net.minecraft.resources.Identifier id = FabricIdentifiers.toMinecraft(key);
            net.minecraft.sounds.SoundEvent ev = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
            p.playSound(ev, volume, pitch);
        } catch (Throwable ignored) {}
    }

    @Override
    public @NotNull Optional<Position> position() {
        try {
            ServerLevel level = (ServerLevel) p.level();
            Identifier world = FabricIdentifiers.fromMinecraft(level.dimension().identifier());
            return Optional.of(new Position(world, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public @NotNull Optional<Identifier> worldName() {
        try {
            ServerLevel level = (ServerLevel) p.level();
            return Optional.of(FabricIdentifiers.fromMinecraft(level.dimension().identifier()));
        } catch (Throwable t) {
            return Optional.empty();
        }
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
        try {
            Objects.requireNonNull(position, "position");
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
        } catch (Throwable t) {
            return false;
        }
    }

    @Override public boolean isValid() { try { return !p.isRemoved(); } catch (Throwable t) { return true; } }
    @Override public void remove() { try { p.discard(); } catch (Throwable ignored) {} }

    @Override public double health() { try { return p.getHealth(); } catch (Throwable t) { return 0; } }
    @Override public double maxHealth() { try { return p.getMaxHealth(); } catch (Throwable t) { return 20; } }
    @Override public void health(double value) { try { p.setHealth((float) Math.max(0, Math.min(maxHealth(), value))); } catch (Throwable ignored) {} }
    @Override public void damage(double amount) { try { p.hurt(p.damageSources().generic(), (float) Math.max(0, amount)); } catch (Throwable ignored) {} }
    @Override public void heal(double amount) { try { p.heal((float) Math.max(0, amount)); } catch (Throwable ignored) {} }
    @Override public boolean isDead() { try { return p.isDeadOrDying(); } catch (Throwable t) { return false; } }

    @Override
    public @NotNull GameMode gameMode() {
        try {
            net.minecraft.world.level.GameType t = p.gameMode.getGameModeForPlayer();
            return fromMcGameType(t);
        } catch (Throwable t) {
            return GameMode.SURVIVAL;
        }
    }

    @Override
    public void gameMode(@NotNull GameMode mode) {
        try { p.setGameMode(toMcGameType(mode == null ? GameMode.SURVIVAL : mode)); } catch (Throwable ignored) {}
    }

    @Override public int foodLevel() { try { return p.getFoodData().getFoodLevel(); } catch (Throwable t) { return 20; } }
    @Override public void foodLevel(int value) { try { p.getFoodData().setFoodLevel(Math.max(0, Math.min(20, value))); } catch (Throwable ignored) {} }
    @Override public float saturation() { try { return p.getFoodData().getSaturationLevel(); } catch (Throwable t) { return 0f; } }
    @Override public void saturation(float value) { try { p.getFoodData().setSaturation(Math.max(0f, value)); } catch (Throwable ignored) {} }
    @Override public int experienceLevel() { try { return p.experienceLevel; } catch (Throwable t) { return 0; } }
    @Override public void experienceLevel(int value) { try { p.setExperienceLevels(Math.max(0, value)); } catch (Throwable ignored) {} }

    @Override
    public boolean giveItem(@NotNull ItemStack stack) {
        try {
            net.minecraft.world.item.ItemStack mc = FabricInventoryService.toNative(stack, p.level().registryAccess());
            if (mc.isEmpty()) return false;
            boolean ok = p.getInventory().add(mc);
            p.containerMenu.broadcastChanges();
            return ok;
        } catch (Throwable t) {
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
        } catch (Throwable t) {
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
        } catch (Throwable ignored) {}
    }

    @Override
    public void syncInventory() {
        try { p.containerMenu.broadcastChanges(); } catch (Throwable ignored) {}
    }

    @Override
    public void closeInventory() {
        try { p.closeContainer(); } catch (Throwable ignored) {}
    }

    @Override
    public boolean isOperator() {
        try {
            MinecraftServer srv = srv();
            if (srv == null) return false;
            return srv.getPlayerList().isOp(new NameAndId(p.getUUID(), p.getGameProfile().name()));
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void setOperator(boolean value) {
        try {
            MinecraftServer srv = srv();
            if (srv == null) return;
            NameAndId id = new NameAndId(p.getUUID(), p.getGameProfile().name());
            if (value) srv.getPlayerList().op(id); else srv.getPlayerList().deop(id);
            srv.getPlayerList().sendPlayerPermissionLevel(p);
        } catch (Throwable ignored) {}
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
