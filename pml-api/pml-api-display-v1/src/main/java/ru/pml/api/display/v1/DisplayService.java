package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Портируемый сервис отображения: bossbar, tablist, sidebar.
 *
 * <p>Контракт (best-effort, platform-specific реализация): методы предназначены для вызова с корректным
 * platform player handle; {@code remove*} операции должны быть идемпотентными; {@code setSidebar} заменяет
 * предыдущий sidebar игрока.</p>
 */
@Stable
public interface DisplayService {

    /**
     * Возвращает обязательный сервис отображения.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис отображения (никогда не {@code null})
     */
    static @NotNull DisplayService of(@NotNull PlatformContext ctx) {
        return ctx.service(DisplayService.class);
    }

    /**
     * Возвращает необязательный сервис отображения.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис отображения, если он зарегистрирован
     */
    static @NotNull Optional<DisplayService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(DisplayService.class);
    }

    /**
     * Создаёт новый bossbar.
     *
     * @param title заголовок
     * @param color цвет
     * @param style стиль
     * @return новый bossbar
     */
    @NotNull
    BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style);

    /**
     * Открывает/создаёт bossbar-handle (alias для {@link #createBossBar}).
     */
    default @NotNull BossBar openBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        return createBossBar(title, color, style);
    }

    /**
     * Устанавливает header/footer tablist для игрока.
     *
     * @param player игрок
     * @param header заголовок (верхняя часть tablist)
     * @param footer футер (нижняя часть tablist)
     */
    void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer);

    /**
     * Устанавливает sidebar для игрока.
     *
     * @param player  игрок
     * @param sidebar модель sidebar
     */
    void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar);

    /**
     * Удаляет sidebar у игрока.
     *
     * @param player игрок
     */
    void removeSidebar(@NotNull PlayerAudience player);

    /**
     * Очищает header/footer tablist у игрока.
     *
     * @param player игрок
     */
    default void removeTabList(@NotNull PlayerAudience player) {
        setTabList(player, Text.empty(), Text.empty());
    }

    /**
     * Открывает мутабельный tablist-handle для игрока.
     */
    default @NotNull LiveTabList openTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
        return new DefaultLiveTabList(this, player, header, footer);
    }

    /**
     * Открывает мутабельный sidebar для игрока.
     *
     * <p>Реализация по умолчанию использует {@link #setSidebar(PlayerAudience, Sidebar)}
     * при каждом изменении. Платформы могут переопределить для более эффективного обновления.</p>
     *
     * @param player игрок
     * @param sidebar начальное состояние
     * @return live-handle sidebar (никогда не {@code null})
     */
    default @NotNull LiveSidebar openSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        return new DefaultLiveSidebar(this, player, sidebar);
    }

    /**
     * Отправляет action bar игроку (удобный shortcut).
     */
    default void sendActionBar(@NotNull PlayerAudience player, @NotNull Text text) {
        if (player == null) throw new IllegalArgumentException("player must not be null");
        player.sendActionBar(text == null ? Text.empty() : text);
    }

    /**
     * Открывает мутабельный actionbar-handle для игрока.
     */
    default @NotNull LiveActionBar openActionBar(@NotNull PlayerAudience player, @NotNull Text text) {
        return new DefaultLiveActionBar(player, text);
    }

    /**
     * Дефолтная мутабельная обёртка поверх {@link #setSidebar}/{@link #removeSidebar}.
     */
    final class DefaultLiveSidebar implements LiveSidebar {
        private final DisplayService service;
        private final PlayerAudience player;
        private Text title;
        private final List<Text> lines = new ArrayList<Text>();
        private boolean removed;

        DefaultLiveSidebar(@NotNull DisplayService service, @NotNull PlayerAudience player, @NotNull Sidebar initial) {
            this.service = Objects.requireNonNull(service, "service");
            this.player = Objects.requireNonNull(player, "player");
            Sidebar init = initial == null ? Sidebar.of(Text.empty()) : initial;
            this.title = init.title();
            this.lines.addAll(init.lines());
            this.service.setSidebar(this.player, snapshot());
        }

        @Override
        public synchronized @NotNull Text title() { return title; }

        @Override
        public synchronized void setTitle(@NotNull Text title) {
            if (removed) return;
            this.title = title == null ? Text.empty() : title;
            service.setSidebar(player, snapshotLocked());
        }

        @Override
        public synchronized @NotNull List<Text> lines() {
            return Collections.unmodifiableList(new ArrayList<Text>(lines));
        }

        @Override
        public synchronized void setLine(int index, @NotNull Text line) {
            if (removed) return;
            if (index < 0 || index >= lines.size()) throw new IndexOutOfBoundsException("sidebar line index: " + index);
            lines.set(index, line == null ? Text.empty() : line);
            service.setSidebar(player, snapshotLocked());
        }

        @Override
        public synchronized void addLine(@NotNull Text line) {
            if (removed) return;
            lines.add(line == null ? Text.empty() : line);
            service.setSidebar(player, snapshotLocked());
        }

        @Override
        public synchronized void removeLine(int index) {
            if (removed) return;
            if (index < 0 || index >= lines.size()) throw new IndexOutOfBoundsException("sidebar line index: " + index);
            lines.remove(index);
            service.setSidebar(player, snapshotLocked());
        }

        @Override
        public synchronized void clearLines() {
            if (removed) return;
            lines.clear();
            service.setSidebar(player, snapshotLocked());
        }

        @Override
        public synchronized void setLines(@NotNull Collection<? extends Text> newLines) {
            if (removed) return;
            lines.clear();
            if (newLines != null) {
                for (Text line : newLines) lines.add(line == null ? Text.empty() : line);
            }
            service.setSidebar(player, snapshotLocked());
        }

        @Override
        public synchronized void remove() {
            if (removed) return;
            removed = true;
            service.removeSidebar(player);
        }

        @Override
        public synchronized boolean isRemoved() { return removed; }

        @Override
        public synchronized @NotNull Sidebar snapshot() { return snapshotLocked(); }

        private Sidebar snapshotLocked() {
            return Sidebar.of(title, new ArrayList<Text>(lines));
        }
    }

    /**
     * Дефолтный мутабельный tablist-handle.
     */
    final class DefaultLiveTabList implements LiveTabList {
        private final DisplayService service;
        private final PlayerAudience player;
        private Text header;
        private Text footer;
        private boolean removed;

        DefaultLiveTabList(@NotNull DisplayService service, @NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
            this.service = Objects.requireNonNull(service, "service");
            this.player = Objects.requireNonNull(player, "player");
            this.header = header == null ? Text.empty() : header;
            this.footer = footer == null ? Text.empty() : footer;
            this.service.setTabList(this.player, this.header, this.footer);
        }

        @Override public synchronized @NotNull Text header() { return header; }
        @Override public synchronized @NotNull Text footer() { return footer; }

        @Override
        public synchronized void setHeader(@NotNull Text header) {
            if (removed) return;
            this.header = header == null ? Text.empty() : header;
            service.setTabList(player, this.header, this.footer);
        }

        @Override
        public synchronized void setFooter(@NotNull Text footer) {
            if (removed) return;
            this.footer = footer == null ? Text.empty() : footer;
            service.setTabList(player, this.header, this.footer);
        }

        @Override
        public synchronized void set(@NotNull Text header, @NotNull Text footer) {
            if (removed) return;
            this.header = header == null ? Text.empty() : header;
            this.footer = footer == null ? Text.empty() : footer;
            service.setTabList(player, this.header, this.footer);
        }

        @Override
        public synchronized void clear() { set(Text.empty(), Text.empty()); }

        @Override
        public synchronized void remove() {
            if (removed) return;
            removed = true;
            service.removeTabList(player);
        }

        @Override
        public synchronized boolean isRemoved() { return removed; }
    }

    /**
     * Дефолтный мутабельный actionbar-handle.
     */
    final class DefaultLiveActionBar implements LiveActionBar {
        private final PlayerAudience player;
        private Text text;
        private boolean removed;

        DefaultLiveActionBar(@NotNull PlayerAudience player, @NotNull Text initial) {
            this.player = Objects.requireNonNull(player, "player");
            this.text = initial == null ? Text.empty() : initial;
            this.player.sendActionBar(this.text);
        }

        @Override
        public synchronized @NotNull Text text() { return text; }

        @Override
        public synchronized void setText(@NotNull Text text) {
            if (removed) return;
            this.text = text == null ? Text.empty() : text;
            player.sendActionBar(this.text);
        }

        @Override
        public synchronized void clear() {
            if (removed) return;
            this.text = Text.empty();
            player.sendActionBar(this.text);
        }

        @Override
        public synchronized void remove() {
            if (removed) return;
            removed = true;
            this.text = Text.empty();
            try { player.sendActionBar(this.text); } catch (Throwable ignored) {}
        }

        @Override
        public synchronized boolean isRemoved() { return removed; }
    }
}