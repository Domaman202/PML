package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Простой per-key кулдаун (хранит timestamp окончания в миллисекундах).
 * <p>
 * Не глобальный: состояние хранится в экземпляре.
 */
public final class CommandCooldowns {

    public interface Clock {
        long nowMillis();
    }

    private static final Clock SYSTEM_CLOCK = new Clock() {
        @Override
        public long nowMillis() {
            return System.currentTimeMillis();
        }
    };

    private final Map<String, Long> untilByKey = new HashMap<String, Long>();
    private final Clock clock;

    public CommandCooldowns() {
        this(SYSTEM_CLOCK);
    }

    public CommandCooldowns(@NotNull Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Проверяет, истёк ли кулдаун для ключа.
     *
     * @param key ключ (например, UUID игрока или имя команды)
     * @return {@code true}, если кулдауна нет или он истёк
     */
    public boolean check(@NotNull String key) {
        return remainingMillis(key) <= 0L;
    }

    /**
     * @return оставшееся время кулдауна в миллисекундах (0, если готово)
     */
    public long remainingMillis(@NotNull String key) {
        String k = requireKey(key);
        Long until = untilByKey.get(k);
        if (until == null) return 0L;
        long remaining = until.longValue() - clock.nowMillis();
        if (remaining <= 0L) {
            untilByKey.remove(k);
            return 0L;
        }
        return remaining;
    }

    /**
     * Устанавливает кулдаун для ключа.
     *
     * @param key ключ
     * @param cooldownMillis длительность кулдауна в миллисекундах
     */
    public void set(@NotNull String key, long cooldownMillis) {
        String k = requireKey(key);
        if (cooldownMillis <= 0L) {
            untilByKey.remove(k);
            return;
        }
        untilByKey.put(k, Long.valueOf(clock.nowMillis() + cooldownMillis));
    }

    /** Удаляет кулдаун для ключа. */
    public void clear(@NotNull String key) {
        untilByKey.remove(requireKey(key));
    }

    private static String requireKey(String key) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("key must not be null/empty");
        }
        return key;
    }
}
