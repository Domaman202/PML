package ru.pml.core.command.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SimpleCommandServiceTest {

    static final class Sender implements CommandSender {
        final List<String> messages = new ArrayList<String>();
        final boolean allowed;
        final UUID uuid;
        Sender(boolean allowed) { this(allowed, null); }
        Sender(boolean allowed, UUID uuid) { this.allowed = allowed; this.uuid = uuid; }
        @Override public String name() { return "tester"; }
        @Override public void sendMessage(String message) { messages.add(message); }
        @Override public boolean hasPermission(String permission) { return allowed; }
        @Override public boolean isConsole() { return uuid == null; }
        @Override public UUID uniqueId() { return uuid; }
    }

    @Test
    void dispatchesTypedArgsAndSuggests() {
        SimpleCommandService svc = new SimpleCommandService();
        final int[] sum = {0};
        svc.register(CommandSpec.builder("t")
                .then(CommandSpec.builder("add")
                        .arg(CommandArg.integer("a"))
                        .arg(CommandArg.integer("b"))
                        .executes(ctx -> sum[0] = ctx.getInt("a") + ctx.getInt("b"))
                        .build())
                .then(CommandSpec.builder("flag")
                        .arg(CommandArg.bool("v"))
                        .executes(ctx -> ctx.reply("BOOL=" + ctx.getBool("v")))
                        .build())
                .build());

        Sender ok = new Sender(true);
        assertTrue(svc.dispatch(ok, "t", Arrays.asList("add", "2", "3")));
        assertEquals(5, sum[0]);

        Sender bad = new Sender(true);
        assertTrue(svc.dispatch(bad, "t", Arrays.asList("add", "x", "3")));
        assertTrue(bad.messages.get(0).contains("ожидалось целое число"));
        assertTrue(bad.messages.get(1).contains("Использование:"));

        Sender flag = new Sender(true);
        assertTrue(svc.dispatch(flag, "t", Arrays.asList("flag", "true")));
        assertEquals("BOOL=true", flag.messages.get(0));

        List<String> suggestions = svc.suggest(ok, "t", Arrays.asList("flag", ""));
        assertTrue(suggestions.contains("true"));
        assertTrue(suggestions.contains("false"));
    }

    @Test
    void parsesDoubleUuidAndChoice() {
        SimpleCommandService svc = new SimpleCommandService();
        final Object[] seen = new Object[4];
        svc.register(CommandSpec.builder("x")
                .then(CommandSpec.builder("double")
                        .arg(CommandArg.doubleArg("n"))
                        .executes(ctx -> {
                            seen[0] = ctx.get("n");
                            ctx.reply("D=" + ctx.get("n"));
                        })
                        .build())
                .then(CommandSpec.builder("uuid")
                        .arg(CommandArg.uuid("id"))
                        .executes(ctx -> {
                            seen[1] = ctx.get("id");
                            ctx.reply("U=" + ctx.get("id"));
                        })
                        .build())
                .then(CommandSpec.builder("mode")
                        .arg(CommandArg.choice("m", Arrays.asList("Alpha", "Beta", "Gamma")))
                        .executes(ctx -> {
                            seen[2] = ctx.get("m");
                            seen[3] = ctx.senderId();
                            ctx.reply("M=" + ctx.getString("m"));
                        })
                        .build())
                .build());

        Sender ok = new Sender(true);
        assertTrue(svc.dispatch(ok, "x", Arrays.asList("double", "3.5")));
        assertEquals(Double.valueOf(3.5d), seen[0]);
        assertEquals("D=3.5", ok.messages.get(0));

        UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        Sender ok2 = new Sender(true);
        assertTrue(svc.dispatch(ok2, "x", Arrays.asList("uuid", id.toString())));
        assertEquals(id, seen[1]);
        assertEquals("U=" + id, ok2.messages.get(0));

        UUID senderId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        Sender player = new Sender(true, senderId);
        assertTrue(svc.dispatch(player, "x", Arrays.asList("mode", "beta")));
        assertEquals("Beta", seen[2]); // canonical choice
        assertEquals(senderId, seen[3]);
        assertEquals("M=Beta", player.messages.get(0));
    }

    @Test
    void reportsParseErrorsForNewTypesAndSuggestsChoices() {
        SimpleCommandService svc = new SimpleCommandService();
        svc.register(CommandSpec.builder("x")
                .then(CommandSpec.builder("double")
                        .arg(CommandArg.decimal("n"))
                        .executes(ctx -> ctx.reply("ok"))
                        .build())
                .then(CommandSpec.builder("uuid")
                        .arg(CommandArg.uuid("id"))
                        .executes(ctx -> ctx.reply("ok"))
                        .build())
                .then(CommandSpec.builder("mode")
                        .arg(CommandArg.choice("m", Arrays.asList("Alpha", "Beta")))
                        .executes(ctx -> ctx.reply("ok"))
                        .build())
                .build());

        Sender badDouble = new Sender(true);
        assertTrue(svc.dispatch(badDouble, "x", Arrays.asList("double", "nope")));
        assertTrue(badDouble.messages.get(0).contains("ожидалось дробное число"));
        assertTrue(badDouble.messages.get(1).contains("Использование:"));

        Sender badUuid = new Sender(true);
        assertTrue(svc.dispatch(badUuid, "x", Arrays.asList("uuid", "not-a-uuid")));
        assertTrue(badUuid.messages.get(0).contains("ожидался UUID"));

        Sender badChoice = new Sender(true);
        assertTrue(svc.dispatch(badChoice, "x", Arrays.asList("mode", "Delta")));
        assertTrue(badChoice.messages.get(0).contains("ожидалось одно из"));
        assertTrue(badChoice.messages.get(0).contains("Alpha"));

        Sender ok = new Sender(true);
        List<String> suggestions = svc.suggest(ok, "x", Arrays.asList("mode", ""));
        assertTrue(suggestions.contains("Alpha"));
        assertTrue(suggestions.contains("Beta"));

        // partial prefix filtering is done by service
        List<String> filtered = svc.suggest(ok, "x", Arrays.asList("mode", "A"));
        assertTrue(filtered.contains("Alpha"));
        assertFalse(filtered.contains("Beta"));
    }

    @Test
    void senderDefaultsAreBackwardCompatible() {
        CommandSender console = new CommandSender() {
            @Override public String name() { return "Console"; }
            @Override public void sendMessage(String message) { }
            @Override public boolean hasPermission(String permission) { return true; }
            @Override public boolean isConsole() { return true; }
        };
        assertNull(console.uniqueId());
        assertEquals("Console", console.displayName());
        assertTrue(console.isPlayer() == false);
    }

    @Test
    void contextHelpersWorkThroughDispatch() {
        SimpleCommandService svc = new SimpleCommandService();
        final Object[] seen = new Object[6];
        svc.register(CommandSpec.builder("who")
                .executes(ctx -> {
                    seen[0] = Boolean.valueOf(ctx.isPlayer());
                    seen[1] = Boolean.valueOf(ctx.isConsole());
                    seen[2] = ctx.senderName();
                    ctx.requirePlayer(); // should pass for player
                    seen[3] = "player-ok";
                    ctx.reply("OK");
                })
                .build());

        Sender player = new Sender(true, UUID.fromString("00000000-0000-0000-0000-000000000002"));
        assertTrue(svc.dispatch(player, "who", Arrays.<String>asList()));
        assertEquals(Boolean.TRUE, seen[0]);
        assertEquals(Boolean.FALSE, seen[1]);
        assertEquals("tester", seen[2]);
        assertEquals("player-ok", seen[3]);
        assertEquals("OK", player.messages.get(0));

        // requireConsole should fail for player
        SimpleCommandService svc2 = new SimpleCommandService();
        svc2.register(CommandSpec.builder("consoleonly")
                .executes(ctx -> {
                    ctx.requireConsole();
                    ctx.reply("NOPE");
                })
                .build());
        Sender player2 = new Sender(true, UUID.fromString("00000000-0000-0000-0000-000000000003"));
        assertTrue(svc2.dispatch(player2, "consoleonly", Arrays.<String>asList()));
        assertTrue(player2.messages.get(0).contains("Ошибка выполнения команды"));
        assertTrue(player2.messages.get(0).contains("только для консоли"));

        // console sender
        SimpleCommandService svc3 = new SimpleCommandService();
        svc3.register(CommandSpec.builder("playeronly")
                .executes(ctx -> {
                    seen[4] = Boolean.valueOf(ctx.isPlayer());
                    seen[5] = Boolean.valueOf(ctx.isConsole());
                    ctx.requirePlayer();
                    ctx.reply("NOPE");
                })
                .build());
        Sender console = new Sender(true);
        assertTrue(svc3.dispatch(console, "playeronly", Arrays.<String>asList()));
        assertEquals(Boolean.FALSE, seen[4]);
        assertEquals(Boolean.TRUE, seen[5]);
        assertTrue(console.messages.get(0).contains("Ошибка выполнения команды"));
        assertTrue(console.messages.get(0).contains("только для игрока"));
    }

    @Test
    void missingArgsShowsUsageAndHelpHint() {
        SimpleCommandService svc = new SimpleCommandService();
        svc.register(CommandSpec.builder("ping")
                .arg(CommandArg.string("name"))
                .executes(ctx -> ctx.reply("pong " + ctx.getString("name")))
                .build());

        Sender s = new Sender(true);
        assertTrue(svc.dispatch(s, "ping", Arrays.<String>asList()));
        assertTrue(s.messages.get(0).contains("Недостаточно аргументов"));
        assertTrue(s.messages.get(1).contains("Использование:"));
        assertTrue(s.messages.get(2).contains("help"));
    }
}
