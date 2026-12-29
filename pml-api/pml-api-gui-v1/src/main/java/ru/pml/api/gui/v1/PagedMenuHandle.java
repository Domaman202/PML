package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.gui.v1.MenuHandle;

/** MenuHandle с состоянием страницы (для пагинированных меню). */
public interface PagedMenuHandle extends MenuHandle {
    int page();
    int totalPages();
    void page(int page);
    void nextPage();
    void previousPage();
    /** Запустить авто-refresh (тики). Возвращает handle для остановки. */
    @NotNull AutoCloseable startAutoRefresh(int periodTicks, @NotNull Runnable refreshAction);
}
