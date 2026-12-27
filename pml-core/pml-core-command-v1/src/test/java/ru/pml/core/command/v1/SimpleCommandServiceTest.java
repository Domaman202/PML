package ru.pml.core.command.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SimpleCommandServiceTest {

    static final class Sender implements CommandSender {
        final List<String> messages = new ArrayList<String>();
        final boolean allowed;
        Sender(boolean allowed) { this.allowed = allowed; }
        @Override public String name() { return "tester"; }
        @Override public void sendMessage(String message) { messages.add(message); }
        @Override public boolean hasPermission(String permission) { return allowed; }
        @Override public boolean isConsole() { return true; }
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
}
