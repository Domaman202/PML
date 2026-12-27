package ru.pml.core.permission.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;

import static org.junit.jupiter.api.Assertions.*;

class DefaultPermissionServiceTest {
    @Test
    void resolvesWithSourceAndDefault() {
        DefaultPermissionService svc = new DefaultPermissionService();
        assertTrue(svc.check("user", "pml.command", PermissionDefault.TRUE));
        PermissionDecision d = svc.resolve("user", "pml.command", PermissionDefault.OP);
        assertFalse(d.allowed());
        assertEquals("pml.command", d.node());
        assertEquals(PermissionDefault.OP, d.defaultValue());
        assertNotNull(d.source());
        assertTrue(d.source().contains("fallback") || d.source().contains("default"));
    }
}
