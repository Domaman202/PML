package ru.pml.adapter.loader.folia.mc_26_1_2;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.server.ServerCommandEvent;
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.PlayerEvents;
import ru.pml.api.lifecycle.v1.EntityEvents;
import ru.pml.api.lifecycle.v1.WorldEvents;
import ru.pml.api.base.Identifier;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import ru.pml.loader.api.PlatformContext;

final class FoliaPmlEventBridge implements Listener {

    private final PlatformContext context;

    FoliaPmlEventBridge(PlatformContext context) {
        this.context = context;
    }

    private EventBus bus() {
        return context.service(EventBus.class);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        bus().post(new PlayerEvents.Join(
                context,
                event.getPlayer().getUniqueId(),
                event.getPlayer().getName(),
                event.getPlayer()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        bus().post(new PlayerEvents.Quit(
                context,
                event.getPlayer().getUniqueId(),
                event.getPlayer().getName(),
                event.getPlayer()
        ));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        String message = PlainTextComponentSerializer.plainText().serialize(event.message());
        PlayerEvents.Chat pml = new PlayerEvents.Chat(
                context,
                event.getPlayer().getUniqueId(),
                event.getPlayer().getName(),
                event.getPlayer(),
                message
        );
        bus().post(pml);
        if (pml.isCancelled()) {
            event.setCancelled(true);
            return;
        }
        String updated = pml.message();
        if (updated != null && !updated.equals(message)) {
            event.message(Component.text(updated));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        String raw = event.getMessage();
        String commandLine = raw == null ? "" : raw.startsWith("/") ? raw.substring(1) : raw;
        CommandEvents.Dispatch pml = new CommandEvents.Dispatch(
                context,
                event.getPlayer(),
                event.getPlayer().getName(),
                commandLine
        );
        bus().post(pml);
        if (pml.isCancelled()) {
            event.setCancelled(true);
            return;
        }
        String updated = pml.commandLine();
        if (updated != null && !updated.equals(commandLine)) {
            String newRaw = updated.startsWith("/") ? updated : "/" + updated;
            event.setMessage(newRaw);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent event) {
        String commandLine = event.getCommand() == null ? "" : event.getCommand();
        CommandEvents.Dispatch pml = new CommandEvents.Dispatch(
                context,
                event.getSender(),
                event.getSender().getName(),
                commandLine
        );
        bus().post(pml);
        if (pml.isCancelled()) {
            event.setCancelled(true);
            return;
        }
        String updated = pml.commandLine();
        if (updated != null && !updated.equals(commandLine)) {
            event.setCommand(updated.startsWith("/") ? updated.substring(1) : updated);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        String msg;
        try { msg = event.getDeathMessage(); } catch (Throwable t) { msg = ""; }
        bus().post(new PlayerEvents.Death(context, player.getUniqueId(), player.getName(), player, msg));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        bus().post(new PlayerEvents.Respawn(context, player.getUniqueId(), player.getName(), player));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        try {
            Player p = event.getPlayer();
            Identifier worldId = Identifier.of(event.getBlock().getWorld().getName());
            Identifier blockId = Identifier.of(event.getBlock().getType().getKey().toString());
            WorldEvents.BlockBreak pml = new WorldEvents.BlockBreak(context, worldId,
                    event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ(),
                    blockId, p == null ? null : p.getUniqueId(), p);
            bus().post(pml);
            if (pml.isCancelled()) event.setCancelled(true);
        } catch (Throwable ignored) {}
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        try {
            Player p = event.getPlayer();
            Identifier worldId = Identifier.of(event.getBlock().getWorld().getName());
            Identifier blockId = Identifier.of(event.getBlock().getType().getKey().toString());
            WorldEvents.BlockPlace pml = new WorldEvents.BlockPlace(context, worldId,
                    event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ(),
                    blockId, p == null ? null : p.getUniqueId(), p);
            bus().post(pml);
            if (pml.isCancelled()) event.setCancelled(true);
        } catch (Throwable ignored) {}
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        try {
            org.bukkit.entity.Entity e = event.getEntity();
            if (e instanceof Player) return;
            Identifier worldId = Identifier.of(e.getWorld().getName());
            Identifier typeId = Identifier.of(e.getType().getKey().toString());
            bus().post(new EntityEvents.Spawn(context, e.getUniqueId(), typeId, worldId, e));
        } catch (Throwable ignored) {}
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        try {
            org.bukkit.entity.Entity e = event.getEntity();
            if (e instanceof Player) return;
            Identifier worldId = Identifier.of(e.getWorld().getName());
            Identifier typeId = Identifier.of(e.getType().getKey().toString());
            bus().post(new EntityEvents.Remove(context, e.getUniqueId(), typeId, worldId, e));
        } catch (Throwable ignored) {}
    }
}
