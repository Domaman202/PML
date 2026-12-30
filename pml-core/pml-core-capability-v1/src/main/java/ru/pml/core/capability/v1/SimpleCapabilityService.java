package ru.pml.core.capability.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.capability.v1.Capability;
import ru.pml.api.capability.v1.CapabilityProvider;
import ru.pml.api.capability.v1.CapabilityService;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Простая thread-safe реализация {@link CapabilityService}.
 *
 * <p>Порядок разрешения: последний зарегистрированный провайдер проверяется первым (LIFO).
 * Исключения/ошибки конкретного провайдера игнорируются, чтобы не ломать остальные lookup'ы.</p>
 */
public final class SimpleCapabilityService implements CapabilityService {
    private final CopyOnWriteArrayList<CapabilityProvider> providers = new CopyOnWriteArrayList<CapabilityProvider>();

    @Override
    public void registerProvider(@NotNull CapabilityProvider provider) {
        providers.addIfAbsent(Objects.requireNonNull(provider, "provider"));
    }

    @Override
    public boolean unregisterProvider(@NotNull CapabilityProvider provider) {
        if (provider == null) return false;
        return providers.remove(provider);
    }

    @Override
    public <T> @NotNull Optional<T> get(@NotNull Capability<T> capability, @NotNull Object target, @Nullable Object side) {
        Objects.requireNonNull(capability, "capability");
        Objects.requireNonNull(target, "target");
        for (int i = providers.size() - 1; i >= 0; i--) {
            CapabilityProvider p = providers.get(i);
            try {
                Optional<T> v = p.getCapability(capability, target, side);
                if (v != null && v.isPresent()) return v;
            } catch (Throwable ignored) {
                // provider mismatch / bug shouldn't break all lookups
            }
        }
        return Optional.empty();
    }

    /** @return текущее количество зарегистрированных провайдеров. */
    public int providerCount() { return providers.size(); }
}
