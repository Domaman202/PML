package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.entity.v1.Entity;
import ru.pml.api.entity.v1.Player;
import ru.pml.core.entity.v1.AbstractEntityService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

final class FabricEntityService extends AbstractEntityService {
    private final Supplier<MinecraftServer> server;

    FabricEntityService(Supplier<MinecraftServer> server) {
        this.server = server;
    }

    @Override
    public @NotNull Collection<? extends Player> onlinePlayers() {
        MinecraftServer s = server.get();
        if (s == null) return Collections.emptyList();
        List<Player> out = new ArrayList<Player>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            out.add(FabricPlayer.wrap(server, p));
        }
        return out;
    }

    @Override
    public @NotNull Optional<Entity> entity(@NotNull UUID uuid) {
        // Non-player entity wrappers are not implemented yet; support players explicitly.
        return super.entity(uuid);
    }
}
