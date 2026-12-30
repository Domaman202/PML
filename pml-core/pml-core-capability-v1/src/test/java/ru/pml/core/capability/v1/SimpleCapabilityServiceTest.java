package ru.pml.core.capability.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.capability.v1.Capabilities;
import ru.pml.api.capability.v1.Capability;
import ru.pml.api.capability.v1.CapabilityProvider;
import ru.pml.api.capability.v1.EnergyStorage;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SimpleCapabilityServiceTest {

    @Test
    void registersAndResolvesCapability() {
        SimpleCapabilityService svc = new SimpleCapabilityService();
        final EnergyStorage storage = new EnergyStorage() {
            long a = 10;
            @Override public long amount() { return a; }
            @Override public long capacity() { return 100; }
            @Override public long insert(long maxAmount, boolean simulate) { long m = Math.min(maxAmount, capacity() - a); if (!simulate) a += m; return m; }
            @Override public long extract(long maxAmount, boolean simulate) { long m = Math.min(maxAmount, a); if (!simulate) a -= m; return m; }
        };

        svc.registerProvider(new CapabilityProvider() {
            @Override
            public <T> Optional<T> getCapability(Capability<T> capability, Object target, Object side) {
                if ("machine".equals(target) && capability.equals(Capabilities.ENERGY)) {
                    return Optional.of(capability.cast(storage));
                }
                return Optional.empty();
            }
        });

        Optional<EnergyStorage> got = svc.get(Capabilities.ENERGY, "machine");
        assertTrue(got.isPresent());
        assertEquals(10, got.get().amount());
        assertEquals(5, got.get().insert(5, false));
        assertEquals(15, got.get().amount());
        assertFalse(svc.get(Capabilities.ENERGY, "other").isPresent());
    }

    @Test
    void customCapability() {
        SimpleCapabilityService svc = new SimpleCapabilityService();
        Capability<String> cap = Capability.of(Identifier.of("example", "name"), String.class);
        svc.registerProvider(new CapabilityProvider() {
            @Override public <T> Optional<T> getCapability(Capability<T> capability, Object target, Object side) {
                if (capability.equals(cap) && target instanceof Integer) return Optional.of(capability.cast("n=" + target));
                return Optional.empty();
            }
        });
        assertEquals("n=7", svc.get(cap, Integer.valueOf(7)).orElse(null));
    }
}
