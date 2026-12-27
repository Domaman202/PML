package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.lifecycle.v1.ClientEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.EventOwnership;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.lifecycle.v1.ServerEvents;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.MutableModRegistry;
import ru.pml.loader.api.Pml;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.UniversalMod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Оркестратор жизненного цикла: адаптер передаёт найденные моды через loadAll. */
public final class ModLoader {

    private enum State { NEW, STARTING, STARTED, RELOADING, SHUTDOWN }

    private final PlatformContext ctx;
    private final Logger log;
    private final List<ModContainer> mods;
    private final Object lifecycleLock = new Object();
    private State state = State.NEW;

    /** Опубликовано через volatile — адаптер читает результат без блокировки. */
    private volatile DependencyResolver.Resolution lastResolution;

    /** Создаёт загрузчик модов. @param ctx контекст платформы (не {@code null}) */
    public ModLoader(@NotNull PlatformContext ctx) {
        this.ctx = ctx;
        this.log = ctx.service(Logger.class);
        this.mods = new CopyOnWriteArrayList<ModContainer>();
    }

    /** Загружает список модов с дефолтным provided-набором. @param found найденные моды */
    public void loadAll(@Nullable List<ModContainer> found) {
        Map<String, String> provided = new HashMap<String, String>();
        provided.put(Pml.ID, Pml.VERSION);
        loadAll(found, provided);
    }

    /** {@code provided} — версии внешних компонентов (как минимум сам PML). */
    /** Загружает список модов. @param found найденные моды @param provided доступные внешние версии (id -> version) */
    public void loadAll(@Nullable List<ModContainer> found, @Nullable Map<String, String> provided) {
        synchronized (lifecycleLock) {
            if (state != State.NEW) {
                throw new IllegalStateException("Mods cannot be loaded after start()/shutdown()");
            }
        }
        // Как и при reload: null вместо списка модов или карты версий считается пустым значением.
        List<ModContainer> effectiveFound = found == null
                ? Collections.<ModContainer>emptyList() : found;
        Map<String, String> effectiveProvided = provided == null
                ? defaultProvided() : provided;
        DependencyResolver.Resolution resolution =
                new DependencyResolver().resolve(effectiveFound, effectiveProvided, log);
        lastResolution = resolution;
        if (!resolution.ok()) {
            log.warn("PML: dependency resolution reported " + resolution.errors().size()
                    + " error(s); invalid mods are skipped. See lastResolution().");
        }

        // Блокировка только вокруг check-then-act: один и тот же id не попадёт в список дважды.
        synchronized (lifecycleLock) {
            if (state != State.NEW) {
                throw new IllegalStateException("Mods cannot be loaded after start()/shutdown()");
            }
            installResolved(resolution);
        }
    }

    private void installResolved(DependencyResolver.Resolution resolution) {
        Set<String> known = new HashSet<String>();
        for (ModContainer container : mods) {
            known.add(container.metadata().id());
        }
        List<ModContainer> fresh = new ArrayList<ModContainer>();
        for (ModContainer container : resolution.ordered()) {
            if (known.add(container.metadata().id())) {
                fresh.add(container);
            }
        }
        mods.addAll(fresh);
        ctx.optionalService(MutableModRegistry.class)
                .ifPresent(registry -> registry.install(fresh));
    }

    /** Результат последней проверки зависимостей — адаптер может решить, падать или нет. */
    /** @return результат последнего разрешения зависимостей (может быть {@code null} до loadAll) */
    public @Nullable DependencyResolver.Resolution lastResolution() {
        return lastResolution;
    }

    /**
     * Однократный запуск; параллельные вызовы не приведут к двойной инициализации.
     * Код модов выполняется в потоке вызова — на Folia адаптер обязан вызвать
     * этот метод на main/region-потоке, как и для обычного жизненного цикла.
     */
    /** Запускает загруженные моды (однократно). */
    public void start() {
        List<ModContainer> snapshot;
        synchronized (lifecycleLock) {
            if (state == State.SHUTDOWN) {
                throw new IllegalStateException("Cannot start a shut down ModLoader");
            }
            if (state != State.NEW) {
                return;
            }
            state = State.STARTING;
            snapshot = new ArrayList<ModContainer>(mods);
        }

        startMods(snapshot);

        synchronized (lifecycleLock) {
            if (state == State.STARTING) {
                state = State.STARTED;
            }
        }
    }

    private void startMods(List<ModContainer> snapshot) {
        EventBus bus = EventBus.of(ctx);
        bus.post(new LifecycleEvents.Init(ctx));

        for (ModContainer container : snapshot) {
            log.info("PML: loading " + container.metadata().id()
                    + " v" + container.metadata().version());
            EventOwnership.setCurrent(container.metadata().id());
            try {
                for (UniversalMod mod : container.mods()) {
                    try {
                        mod.onInit(ctx);
                    } catch (Throwable t) {
                        log.error("PML: failed to load " + container.metadata().id(), t);
                    }
                }
            } finally {
                EventOwnership.setCurrent(null);
            }
        }

        if (ctx.side().isServer()) {
            for (ModContainer container : snapshot) {
                safeStart(container, true);
            }
            bus.post(new ServerEvents.Ready(ctx));
        } else {
            for (ModContainer container : snapshot) {
                safeStart(container, false);
            }
            bus.post(new ClientEvents.Ready(ctx));
        }
    }

    private void safeStart(ModContainer container, boolean server) {
        EventOwnership.setCurrent(container.metadata().id());
        try {
            for (UniversalMod mod : container.mods()) {
                try {
                    if (server) {
                        mod.onServerStart(ctx);
                    } else {
                        mod.onClientStart(ctx);
                    }
                } catch (Throwable t) {
                    log.error("PML: failed to start " + container.metadata().id(), t);
                }
            }
        } finally {
            EventOwnership.setCurrent(null);
        }
    }

    /**
     * Мягкая перезагрузка во время игры: не пересоздаёт классы и не трогает classloader.
     * Вызывает {@link UniversalMod#onReload(PlatformContext)} на уже загруженных
     * экземплярах модов. Безопасна для слушателей/сервисов, зарегистрированных в onInit.
     */
    /** Мягкая перезагрузка без пересоздания классов. */
    public void softReload() {
        softReload(null);
    }

    /**
     * Мягкая перезагрузка одного мода по id (или всех, если {@code modId == null}).
     *
     * @param modId id мода или {@code null} для всех
     * @return {@code true}, если перезагрузка выполнена (для конкретного id — если мод найден)
     */
    public boolean softReload(@Nullable String modId) {
        List<ModContainer> snapshot;
        synchronized (lifecycleLock) {
            if (state != State.STARTED) {
                throw new IllegalStateException("Mods can be soft-reloaded only when started");
            }
            state = State.RELOADING;
            snapshot = new ArrayList<ModContainer>(mods);
        }
        try {
            if (modId != null) {
                boolean exists = false;
                for (ModContainer container : snapshot) {
                    if (modId.equals(container.metadata().id())) { exists = true; break; }
                }
                if (!exists) return false;
            }
            EventBus bus = EventBus.of(ctx);
            bus.post(new LifecycleEvents.Reloading(ctx));
            boolean found = false;
            for (ModContainer container : snapshot) {
                if (modId != null && !modId.equals(container.metadata().id())) {
                    continue;
                }
                found = true;
                // Снимаем слушатели, зарегистрированные этим модом (owner = modId), чтобы избежать утечек при reload.
                bus.unsubscribeAll(container.metadata().id());
                log.info("PML: reloading " + container.metadata().id()
                        + " v" + container.metadata().version());
                EventOwnership.setCurrent(container.metadata().id());
                try {
                    for (UniversalMod mod : container.mods()) {
                        try {
                            mod.onReload(ctx);
                        } catch (Throwable t) {
                            log.error("PML: failed to reload " + container.metadata().id(), t);
                        }
                    }
                } finally {
                    EventOwnership.setCurrent(null);
                }
            }
            if (modId != null && !found) {
                return false;
            }
            bus.post(new LifecycleEvents.Reloaded(ctx));
            return true;
        } finally {
            synchronized (lifecycleLock) {
                if (state == State.RELOADING) {
                    state = State.STARTED;
                }
            }
        }
    }

    /**
     * Полная перезагрузка: завершает текущие экземпляры модов, очищает реестр
     * (и опционально шину событий), заново резолвит и запускает переданный набор.
     *
     * <p>Для подхвата нового кода адаптер должен передать контейнеры, созданные
     * новым ClassLoader'ом. Слушатели, зарегистрированные адаптером на шине,
     * при {@code clearEventBus=true} будут удалены — адаптеру нужно
     * зарегистрировать их заново.</p>
     */
    /** Полная перезагрузка с новым набором модов. @param found новые моды @param provided доступные версии @param clearEventBus очищать ли шину событий */
    public void reload(@Nullable List<ModContainer> found, @Nullable Map<String, String> provided, boolean clearEventBus) {
        List<ModContainer> oldSnapshot;
        synchronized (lifecycleLock) {
            if (state != State.STARTED) {
                throw new IllegalStateException("Mods can be reloaded only when started");
            }
            state = State.RELOADING;
            oldSnapshot = new ArrayList<ModContainer>(mods);
        }
        try {
            EventBus bus = EventBus.of(ctx);
            bus.post(new LifecycleEvents.Reloading(ctx));
            shutdownMods(oldSnapshot);

            synchronized (lifecycleLock) {
                mods.clear();
                ctx.optionalService(MutableModRegistry.class)
                        .ifPresent(MutableModRegistry::clear);
            }
            if (clearEventBus) {
                EventBus.of(ctx).clear();
            }

            Map<String, String> effectiveProvided = provided == null
                    ? defaultProvided() : provided;
            DependencyResolver.Resolution resolution =
                    new DependencyResolver().resolve(found, effectiveProvided, log);
            lastResolution = resolution;
            if (!resolution.ok()) {
                log.warn("PML: dependency resolution reported " + resolution.errors().size()
                        + " error(s) during reload; invalid mods are skipped. See lastResolution().");
            }
            synchronized (lifecycleLock) {
                installResolved(resolution);
            }

            startMods(new ArrayList<ModContainer>(mods));
            EventBus.of(ctx).post(new LifecycleEvents.Reloaded(ctx));
        } finally {
            synchronized (lifecycleLock) {
                if (state == State.RELOADING) {
                    state = State.STARTED;
                }
            }
        }
    }

    public void reload(List<ModContainer> found) {
        reload(found, defaultProvided(), false);
    }

    private static Map<String, String> defaultProvided() {
        Map<String, String> provided = new HashMap<String, String>();
        provided.put(Pml.ID, Pml.VERSION);
        return provided;
    }

    private void shutdownMods(List<ModContainer> snapshot) {
        EventBus bus = null;
        try { bus = EventBus.of(ctx); } catch (Throwable ignored) { }
        // Deterministic disable/shutdown order: reverse of resolved start order.
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            ModContainer container = snapshot.get(i);
            if (bus != null) {
                try { bus.unsubscribeAll(container.metadata().id()); } catch (Throwable ignored) { }
            }
            EventOwnership.setCurrent(container.metadata().id());
            try {
                for (int j = container.mods().size() - 1; j >= 0; j--) {
                    UniversalMod mod = container.mods().get(j);
                    try {
                        mod.onShutdown();
                    } catch (Throwable t) {
                        log.error("PML: failed to shut down " + container.metadata().id(), t);
                    }
                }
            } finally {
                EventOwnership.setCurrent(null);
            }
        }
    }

    /** Однократное завершение; параллельные вызовы безопасны. */
    public void shutdown() {
        List<ModContainer> snapshot;
        synchronized (lifecycleLock) {
            if (state == State.SHUTDOWN) {
                return;
            }
            if (state == State.STARTING || state == State.RELOADING) {
                throw new IllegalStateException("Cannot shutdown while lifecycle transition is in progress");
            }
            state = State.SHUTDOWN;
            snapshot = new ArrayList<ModContainer>(mods);
        }
        shutdownMods(snapshot);
        EventBus.of(ctx).post(new LifecycleEvents.Shutdown());
    }

    public List<ModContainer> mods() {
        return Collections.unmodifiableList(mods);
    }
}
