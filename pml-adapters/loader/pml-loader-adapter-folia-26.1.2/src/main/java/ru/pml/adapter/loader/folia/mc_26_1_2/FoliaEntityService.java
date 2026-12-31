package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.entity.v1.Entity;
import ru.pml.core.entity.v1.AbstractEntityService;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class FoliaEntityService extends AbstractEntityService {
    private final Plugin plugin;

    FoliaEntityService(Plugin plugin) {
        this.plugin = plugin;
    }
    @Override
    public @NotNull Collection<? extends ru.pml.api.entity.v1.Player> onlinePlayers() {
        try {
            List<ru.pml.api.entity.v1.Player> out = new ArrayList<ru.pml.api.entity.v1.Player>();
            for (Player p : Bukkit.getOnlinePlayers()) out.add(FoliaPlayer.wrap(plugin, p));
            return out;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    @Override
    public @NotNull Optional<Entity> entity(@NotNull UUID uuid) {
        Optional<ru.pml.api.entity.v1.Player> p = player(uuid);
        if (p.isPresent()) return Optional.<Entity>of(p.get());
        try {
            org.bukkit.entity.Entity e = Bukkit.getEntity(uuid);
            if (e != null) {
                ru.pml.api.entity.v1.Entity wrapped = FoliaEntity.wrap(plugin, e);
                if (wrapped != null) return Optional.of(wrapped);
            }
        } catch (Throwable ignored) {}
        return Optional.empty();
    }
}
