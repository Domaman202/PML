package ru.pml.core.command.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.command.v1.CommandCooldowns;

import static org.junit.jupiter.api.Assertions.*;

class CommandCooldownsTest {

    @Test
    void checkRemainingAndSet() {
        final long[] now = {1000L};
        CommandCooldowns cooldowns = new CommandCooldowns(new CommandCooldowns.Clock() {
            @Override
            public long nowMillis() {
                return now[0];
            }
        });

        assertTrue(cooldowns.check("k"));
        assertEquals(0L, cooldowns.remainingMillis("k"));

        cooldowns.set("k", 500L);
        assertFalse(cooldowns.check("k"));
        assertEquals(500L, cooldowns.remainingMillis("k"));

        now[0] = 1300L;
        assertFalse(cooldowns.check("k"));
        assertEquals(200L, cooldowns.remainingMillis("k"));

        now[0] = 1500L;
        assertTrue(cooldowns.check("k"));
        assertEquals(0L, cooldowns.remainingMillis("k"));

        // set <= 0 clears
        cooldowns.set("k", 100L);
        assertFalse(cooldowns.check("k"));
        cooldowns.set("k", 0L);
        assertTrue(cooldowns.check("k"));

        cooldowns.set("k2", 100L);
        cooldowns.clear("k2");
        assertTrue(cooldowns.check("k2"));
    }

    @Test
    void validatesKey() {
        CommandCooldowns cooldowns = new CommandCooldowns();
        assertThrows(IllegalArgumentException.class, () -> cooldowns.check(""));
        assertThrows(IllegalArgumentException.class, () -> cooldowns.set(null, 10L));
    }
}
