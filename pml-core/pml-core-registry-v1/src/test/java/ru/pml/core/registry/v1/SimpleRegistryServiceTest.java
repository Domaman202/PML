package ru.pml.core.registry.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.registry.v1.Registrar;
import ru.pml.api.registry.v1.RegistryEntry;
import ru.pml.api.registry.v1.RegistryView;
import ru.pml.api.registry.v1.ResourceKey;

import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SimpleRegistryServiceTest {

    @Test
    void registerAndLookup() {
        SimpleRegistryService svc = new SimpleRegistryService();
        Identifier reg = Identifier.mc("item");

        Registrar<String> regItems = svc.<String>registrarOrThrow(reg);
        RegistryEntry<String> copper = regItems.register(Identifier.of("example", "copper_ingot"), () -> "COPPER");

        assertEquals(Identifier.of("example", "copper_ingot"), copper.id());
        assertEquals("COPPER", copper.get());
        assertTrue(copper.isBound());

        RegistryView<String> view = svc.<String>registryOrThrow(reg);
        assertTrue(view.contains(Identifier.of("example", "copper_ingot")));
        assertEquals("COPPER", view.require(Identifier.of("example", "copper_ingot")));
        assertEquals(1, view.size());
        assertTrue(view.ids().contains(Identifier.of("example", "copper_ingot")));

        ResourceKey<String> key = ResourceKey.of(reg, Identifier.of("example", "copper_ingot"));
        assertEquals(Optional.of("COPPER"), svc.get(key));
    }

    @Test
    void duplicateRejected() {
        SimpleRegistryService svc = new SimpleRegistryService();
        Identifier reg = Identifier.mc("block");
        Registrar<String> r = svc.<String>registrarOrThrow(reg);
        r.register(Identifier.of("example", "tin_ore"), () -> "TIN");
        assertThrows(IllegalArgumentException.class, () -> r.register(Identifier.of("example", "tin_ore"), () -> "TIN2"));
    }

    @Test
    void freezeBlocksRegistration() {
        SimpleRegistryService svc = new SimpleRegistryService();
        Identifier reg = Identifier.mc("block");
        Registrar<String> r = svc.<String>registrarOrThrow(reg);
        r.register(Identifier.of("example", "a"), () -> "A");
        svc.freeze(reg);
        assertTrue(r.isFrozen());
        assertFalse(r.canRegister());
        assertThrows(IllegalStateException.class, () -> r.register(Identifier.of("example", "b"), () -> "B"));
    }

    @Test
    void missingRequireThrows() {
        SimpleRegistryService svc = new SimpleRegistryService();
        Identifier reg = Identifier.mc("menu");
        svc.<String>registrarOrThrow(reg);
        RegistryView<String> view = svc.<String>registryOrThrow(reg);
        assertThrows(NoSuchElementException.class, () -> view.require(Identifier.of("example", "missing")));
    }
}
