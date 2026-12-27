package ru.pml.core.display.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.display.v1.BossBar;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryDisplayServiceTest {

    @Test
    void createBossBarStoresAndUpdatesState() {
        InMemoryDisplayService service = new InMemoryDisplayService();
        BossBar bar = service.createBossBar(Text.literal("Boss"), BossBarColor.RED, BossBarStyle.SOLID);

        assertNotNull(bar);
        assertEquals("Boss", bar.getTitle().toPlain());
        assertEquals(BossBarColor.RED, bar.getColor());
        assertEquals(BossBarStyle.SOLID, bar.getStyle());
        assertEquals(1.0f, bar.getProgress(), 0.0001f);

        bar.setTitle(Text.literal("New"));
        bar.setProgress(0.5f);
        bar.setColor(BossBarColor.BLUE);
        bar.setStyle(BossBarStyle.SEGMENTED_10);

        assertEquals("New", bar.getTitle().toPlain());
        assertEquals(0.5f, bar.getProgress(), 0.0001f);
        assertEquals(BossBarColor.BLUE, bar.getColor());
        assertEquals(BossBarStyle.SEGMENTED_10, bar.getStyle());

        assertEquals(1, service.bossBars().size());
        assertSame(bar, service.bossBars().get(0));
    }

    @Test
    void bossBarProgressIsClampedAndViewersManaged() {
        InMemoryDisplayService service = new InMemoryDisplayService();
        InMemoryBossBar bar = (InMemoryBossBar) service.createBossBar(
                Text.literal("Boss"), BossBarColor.GREEN, BossBarStyle.SEGMENTED_6);

        bar.setProgress(2.0f);
        assertEquals(1.0f, bar.getProgress(), 0.0001f);
        bar.setProgress(-1.0f);
        assertEquals(0.0f, bar.getProgress(), 0.0001f);

        PlayerAudience p1 = new TestPlayer(UUID.randomUUID(), "p1");
        PlayerAudience p2 = new TestPlayer(UUID.randomUUID(), "p2");

        bar.addViewer(p1);
        bar.addViewer(p2);
        assertEquals(2, bar.viewers().size());
        assertTrue(bar.viewers().contains(p1));
        assertTrue(bar.viewers().contains(p2));

        bar.removeViewer(p1);
        assertEquals(1, bar.viewers().size());
        assertFalse(bar.viewers().contains(p1));

        bar.clearViewers();
        assertTrue(bar.viewers().isEmpty());

        bar.addViewer(p2);
        assertFalse(bar.isRemoved());
        bar.remove();
        assertTrue(bar.isRemoved());
        assertTrue(bar.viewers().isEmpty());
    }

    @Test
    void tabListAndSidebarAreStoredPerPlayer() {
        InMemoryDisplayService service = new InMemoryDisplayService();
        UUID id = UUID.randomUUID();
        PlayerAudience player = new TestPlayer(id, "p1");

        service.setTabList(player, Text.literal("H"), Text.literal("F"));
        assertNotNull(service.tabList(id));
        assertEquals("H", service.tabList(id).header().toPlain());
        assertEquals("F", service.tabList(id).footer().toPlain());

        Sidebar sidebar = Sidebar.of(Text.literal("Title"), Text.literal("line"));
        service.setSidebar(player, sidebar);
        assertSame(sidebar, service.sidebar(id));

        service.removeSidebar(player);
        assertNull(service.sidebar(id));

        // tab list remains independently stored
        assertNotNull(service.tabList(id));
    }

    @Test
    void noopServiceIsSafe() {
        NoopDisplayService noop = NoopDisplayService.INSTANCE;
        PlayerAudience player = new TestPlayer(UUID.randomUUID(), "p");

        BossBar bar = noop.createBossBar(Text.literal("t"), BossBarColor.PURPLE, BossBarStyle.SEGMENTED_20);
        assertNotNull(bar);
        assertEquals("t", bar.getTitle().toPlain());

        assertDoesNotThrow(() -> noop.setTabList(player, Text.literal("h"), Text.literal("f")));
        assertDoesNotThrow(() -> noop.setSidebar(player, Sidebar.of(Text.literal("s"))));
        assertDoesNotThrow(() -> noop.removeSidebar(player));
    }

    private static final class TestPlayer implements PlayerAudience {
        private final UUID id;
        private final String name;

        private TestPlayer(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public UUID uniqueId() {
            return id;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void sendMessage(String message) {
            // no-op
        }
    }
}
