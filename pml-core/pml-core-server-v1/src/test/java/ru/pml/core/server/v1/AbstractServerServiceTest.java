package ru.pml.core.server.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AbstractServerServiceTest {

    @Test
    void broadcastTextSendsToConsoleAndPlayers() {
        RecordingAudience console = new RecordingAudience("Console");
        RecordingPlayer p1 = new RecordingPlayer(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Alex");
        RecordingPlayer p2 = new RecordingPlayer(UUID.fromString("00000000-0000-0000-0000-000000000002"), "Bob");
        TestServer server = new TestServer(console, Arrays.<Audience>asList(p1, p2));

        server.broadcast(Text.literal("hello").bold());

        assertEquals(Collections.singletonList("hello"), console.plainMessages);
        assertEquals(Collections.singletonList("hello"), p1.plainMessages);
        assertEquals(Collections.singletonList("hello"), p2.plainMessages);
        // убедимся, что был использован Text overload (fallback toPlain)
        assertEquals(1, console.textMessages.size());
        assertEquals("hello", console.textMessages.get(0).toPlain());
    }

    @Test
    void broadcastStringSendsLiteral() {
        RecordingAudience console = new RecordingAudience("Console");
        RecordingPlayer p1 = new RecordingPlayer(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Alex");
        TestServer server = new TestServer(console, Collections.<Audience>singletonList(p1));

        server.broadcast("hi");

        assertEquals(Collections.singletonList("hi"), console.plainMessages);
        assertEquals(Collections.singletonList("hi"), p1.plainMessages);
    }

    @Test
    void onlineCountAndPlayerLookup() {
        RecordingAudience console = new RecordingAudience("Console");
        UUID uuid = UUID.fromString("00000000-0000-0000-0000-00000000000a");
        RecordingPlayer p1 = new RecordingPlayer(uuid, "Alex");
        RecordingPlayer p2 = new RecordingPlayer(UUID.fromString("00000000-0000-0000-0000-00000000000b"), "Bob");
        TestServer server = new TestServer(console, Arrays.<Audience>asList(p1, p2));

        assertEquals(2, server.onlineCount());

        Optional<Audience> byName = server.player("alex");
        assertTrue(byName.isPresent());
        assertSame(p1, byName.get());

        Optional<Audience> byUuid = server.player(uuid);
        assertTrue(byUuid.isPresent());
        assertSame(p1, byUuid.get());

        assertFalse(server.player("nobody").isPresent());
        assertFalse(server.player(UUID.fromString("00000000-0000-0000-0000-0000000000ff")).isPresent());
    }

    @Test
    void audienceTextDefaultFallsBackToPlain() {
        RecordingAudience audience = new RecordingAudience("X");
        audience.sendMessage(Text.literal("plain"));
        assertEquals(Collections.singletonList("plain"), audience.plainMessages);
    }

    @Test
    void audienceActionBarTextDefaultsToSendMessage() {
        RecordingAudience audience = new RecordingAudience("X");
        audience.sendActionBar(Text.literal("bar").bold());

        assertEquals(Collections.singletonList("bar"), audience.plainMessages);
        assertEquals(1, audience.textMessages.size());
        assertEquals("bar", audience.textMessages.get(0).toPlain());
    }

    @Test
    void audienceActionBarStringDefaultsToSendMessage() {
        RecordingAudience audience = new RecordingAudience("X");
        audience.sendActionBar("bar2");

        assertEquals(Collections.singletonList("bar2"), audience.plainMessages);
        assertEquals(1, audience.textMessages.size());
        assertEquals("bar2", audience.textMessages.get(0).toPlain());
    }

    @Test
    void audienceClearTitleDefaultIsNoOp() {
        RecordingAudience audience = new RecordingAudience("X");
        assertDoesNotThrow(new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                audience.clearTitle();
            }
        });
        assertTrue(audience.plainMessages.isEmpty());
    }

    @Test
    void playerSendTitleDefaultsToTitleAndSubtitleMessages() {
        RecordingPlayer player = new RecordingPlayer(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Alex");
        player.sendTitle(Text.literal("Hello"), Text.literal("World"), 10, 70, 20);

        assertEquals(Arrays.asList("Hello", "World"), player.plainMessages);
        assertEquals(2, player.textMessages.size());
        assertEquals("Hello", player.textMessages.get(0).toPlain());
        assertEquals("World", player.textMessages.get(1).toPlain());
    }

    @Test
    void playerDefaultsForKickAndPlaySoundAreNoOp() {
        RecordingPlayer player = new RecordingPlayer(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Alex");

        assertDoesNotThrow(new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                player.kick(Text.literal("bye"));
            }
        });
        assertDoesNotThrow(new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                player.playSound(Identifier.of("minecraft:entity.player.levelup"), 1.0f, 1.0f);
            }
        });

        assertTrue(player.plainMessages.isEmpty());
        assertTrue(player.textMessages.isEmpty());
    }

    @Test
    void minimalAudienceUsesDefaults() {
        final List<String> messages = new ArrayList<String>();
        Audience audience = new Audience() {
            @Override
            public String name() {
                return "Min";
            }

            @Override
            public void sendMessage(String message) {
                messages.add(message);
            }
        };

        audience.sendActionBar(Text.literal("ab"));
        audience.sendActionBar("ab2");
        audience.clearTitle();

        assertEquals(Arrays.asList("ab", "ab2"), messages);
    }

    @Test
    void minimalPlayerUsesDefaults() {
        final List<String> messages = new ArrayList<String>();
        PlayerAudience player = new PlayerAudience() {
            @Override
            public UUID uniqueId() {
                return UUID.fromString("00000000-0000-0000-0000-000000000099");
            }

            @Override
            public String name() {
                return "MinP";
            }

            @Override
            public void sendMessage(String message) {
                messages.add(message);
            }
        };

        player.sendTitle(Text.literal("T"), Text.literal("S"), 1, 2, 3);
        player.kick(Text.literal("reason"));
        player.playSound(Identifier.of("minecraft:block.note_block.pling"), 0.5f, 2.0f);

        assertEquals(Arrays.asList("T", "S"), messages);
    }

    private static final class TestServer extends AbstractServerService {
        private final Audience console;
        private final Collection<? extends Audience> players;

        private TestServer(Audience console, Collection<? extends Audience> players) {
            this.console = console;
            this.players = players;
        }

        @Override
        public Audience console() {
            return console;
        }

        @Override
        public Collection<? extends Audience> onlinePlayers() {
            return players;
        }
    }

    private static class RecordingAudience implements Audience {
        final String name;
        final List<String> plainMessages = new ArrayList<String>();
        final List<Text> textMessages = new ArrayList<Text>();

        private RecordingAudience(String name) {
            this.name = name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void sendMessage(String message) {
            plainMessages.add(message);
        }

        @Override
        public void sendMessage(Text message) {
            textMessages.add(message);
            Audience.super.sendMessage(message);
        }
    }

    private static final class RecordingPlayer extends RecordingAudience implements PlayerAudience {
        private final UUID uuid;

        private RecordingPlayer(UUID uuid, String name) {
            super(name);
            this.uuid = uuid;
        }

        @Override
        public UUID uniqueId() {
            return uuid;
        }
    }
}
