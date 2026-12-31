package ru.pml.core.entity.v1;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.entity.v1.Entity;
import ru.pml.api.entity.v1.GameMode;
import ru.pml.api.entity.v1.Player;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.item.v1.EquipmentSlot;
import ru.pml.api.server.v1.Position;

import java.util.Arrays;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AbstractEntityServiceTest {
    static final class FakePlayer implements Player {
        private final UUID id;
        private final String name;
        private final Identifier world;
        FakePlayer(UUID id, String name, String world) { this.id = id; this.name = name; this.world = Identifier.of(world); }
        @Override public @NotNull UUID uniqueId() { return id; }
        @Override public @NotNull String name() { return name; }
        @Override public @NotNull Identifier typeId() { return Identifier.mc("player"); }
        @Override public @NotNull Optional<Position> position() { return Optional.empty(); }
        @Override public @NotNull Optional<Identifier> worldId() { return Optional.of(world); }
        @Override public boolean teleport(@NotNull Position position) { return false; }
        @Override public boolean isValid() { return true; }
        @Override public void remove() { }
        @Override public @NotNull Object handle() { return this; }
        @Override public double health() { return 20; }
        @Override public double maxHealth() { return 20; }
        @Override public void health(double value) { }
        @Override public void damage(double amount) { }
        @Override public void heal(double amount) { }
        @Override public boolean isDead() { return false; }
        @Override public @NotNull GameMode gameMode() { return GameMode.SURVIVAL; }
        @Override public void gameMode(@NotNull GameMode mode) { }
        @Override public int foodLevel() { return 20; }
        @Override public void foodLevel(int value) { }
        @Override public float saturation() { return 5; }
        @Override public void saturation(float value) { }
        @Override public int experienceLevel() { return 0; }
        @Override public void experienceLevel(int value) { }
        @Override public boolean giveItem(@NotNull ItemStack stack) { return false; }
        @Override public @NotNull Optional<ItemStack> getEquipment(@NotNull EquipmentSlot slot) { return Optional.empty(); }
        @Override public void setEquipment(@NotNull EquipmentSlot slot, ItemStack stack) { }
        @Override public void sendMessage(String message) { }
        @Override public void sendMessage(ru.pml.api.text.v1.Text message) { }
    }

    static final class TestService extends AbstractEntityService {
        private final Collection<Player> players;
        TestService(Player... players) { this.players = Arrays.asList(players); }
        @Override public @NotNull Collection<? extends Player> onlinePlayers() { return players; }
    }

    @Test
    void findsByUuidAndNameCaseInsensitive() {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(id, "DomamaN", "minecraft:overworld");
        TestService svc = new TestService(p);
        assertTrue(svc.player(id).isPresent());
        assertTrue(svc.player("domaman").isPresent());
        assertFalse(svc.player("other").isPresent());
        assertTrue(svc.entity(id).isPresent());
    }

    @Test
    void filtersByWorld() {
        FakePlayer p1 = new FakePlayer(UUID.randomUUID(), "A", "minecraft:overworld");
        FakePlayer p2 = new FakePlayer(UUID.randomUUID(), "B", "minecraft:the_nether");
        TestService svc = new TestService(p1, p2);
        assertEquals(1, svc.players(Identifier.mc("overworld")).size());
        assertEquals("A", svc.players(Identifier.mc("overworld")).iterator().next().name());
    }
}
