package ru.pml.core.display.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.text.v1.Text;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class SidebarTest {

    @Test
    void builderCreatesImmutableSidebar() {
        Sidebar sidebar = Sidebar.builder()
                .title(Text.literal("Title"))
                .line(Text.literal("l1"))
                .line(Text.literal("l2"))
                .build();

        assertEquals("Title", sidebar.title().toPlain());
        assertEquals(2, sidebar.lines().size());
        assertEquals("l1", sidebar.lines().get(0).toPlain());
        assertEquals("l2", sidebar.lines().get(1).toPlain());

        assertThrows(UnsupportedOperationException.class, () -> sidebar.lines().add(Text.literal("x")));
    }

    @Test
    void factoryOfSupportsVarargsAndList() {
        Text t = Text.literal("T");
        Text a = Text.literal("a");
        Text b = Text.literal("b");

        Sidebar fromVarargs = Sidebar.of(t, a, b);
        Sidebar fromList = Sidebar.of(t, Arrays.asList(a, b));

        assertEquals(fromVarargs, fromList);
        assertEquals(fromVarargs.hashCode(), fromList.hashCode());
        assertEquals(2, fromVarargs.lines().size());
        assertEquals("a", fromVarargs.lines().get(0).toPlain());
        assertEquals("b", fromVarargs.lines().get(1).toPlain());
    }

    @Test
    void toBuilderCopiesModel() {
        Sidebar base = Sidebar.builder()
                .title(Text.literal("Base"))
                .line(Text.literal("one"))
                .build();

        Sidebar modified = base.toBuilder()
                .title(Text.literal("Changed"))
                .line(Text.literal("two"))
                .build();

        assertEquals("Base", base.title().toPlain());
        assertEquals(1, base.lines().size());
        assertEquals("Changed", modified.title().toPlain());
        assertEquals(2, modified.lines().size());
        assertEquals("one", modified.lines().get(0).toPlain());
        assertEquals("two", modified.lines().get(1).toPlain());
    }

    @Test
    void builderValidatesNulls() {
        assertThrows(NullPointerException.class, () -> Sidebar.builder().title(null));
        assertThrows(NullPointerException.class, () -> Sidebar.builder().line(null));
        assertThrows(NullPointerException.class, () -> Sidebar.builder().lines(null));
        assertThrows(NullPointerException.class, () -> Sidebar.builder().lines(Arrays.asList(Text.literal("ok"), null)));
    }

    @Test
    void emptyDefaults() {
        Sidebar sidebar = Sidebar.builder().build();
        assertEquals("", sidebar.title().toPlain());
        assertTrue(sidebar.lines().isEmpty());
    }
}
