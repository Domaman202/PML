package ru.pml.api.item.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.text.v1.Text;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Сервис для работы с предметами/стаками.
 *
 * <p>Портируемое представление стака — {@link ru.pml.api.inventory.v1.ItemStack}.
 * Этот сервис предоставляет конвертацию между portable-моделью и нативным представлением платформы,
 * а также утилиты для типовых операций.</p>
 *
 * <p>Thread-contract: методы помечены {@link AnyThread}. Реализации должны быть безопасны к вызову
 * с любого потока; операции, требующие платформенного потока, выполняются адаптером безопасно.</p>
 */
@Stable
public interface ItemService {
    /** Получает сервис из контекста или бросает исключение. */
    static @NotNull ItemService of(@NotNull PlatformContext ctx) { return ctx.service(ItemService.class); }

    /** Получает сервис из контекста, если зарегистрирован. */
    static @NotNull Optional<ItemService> optional(@NotNull PlatformContext ctx) { return ctx.optionalService(ItemService.class); }

    /** Создаёт переносимый стак. */
    @AnyThread
    default @NotNull ItemStack create(@NotNull Identifier id, int count) {
        return ItemStack.of(id, count);
    }

    /** Проверяет, что нативный предмет пуст/air/null. */
    @AnyThread
    boolean isEmpty(@Nullable Object nativeStack);

    /** Проверяет, что переносимый стак пуст/air. */
    @AnyThread
    default boolean isEmpty(@Nullable ItemStack stack) {
        return stack == null || stack.count() <= 0 || isAir(stack.id());
    }

    /** @return true если id соответствует air. */
    @AnyThread
    boolean isAir(@NotNull Identifier itemId);

    /** Максимальный размер стака для предмета (best-effort). */
    @AnyThread
    int maxStackSize(@NotNull Identifier itemId);

    /** Конвертирует нативный стак платформы в переносимый {@link ItemStack}. */
    @AnyThread
    @NotNull Optional<ItemStack> toPortable(@Nullable Object nativeStack);

    /**
     * Конвертирует переносимый стак в нативный стак платформы.
     *
     * @return нативный стак или empty, если item id неизвестен/не поддерживается
     */
    @AnyThread
    @NotNull Optional<Object> toNative(@Nullable ItemStack stack);

    /** Проверяет, можно ли объединить два переносимых стака (same item + совместимые метаданные). */
    @AnyThread
    boolean canMerge(@NotNull ItemStack a, @NotNull ItemStack b);

    /** Проверяет, относится ли нативный стак к указанному item id. */
    @AnyThread
    boolean isSameItem(@Nullable Object nativeStack, @NotNull Identifier itemId);

    /** Возвращает отображаемое имя предмета (best-effort). */
    @AnyThread
    @NotNull Text displayName(@NotNull ItemStack stack);

    /** Создаёт копию нативного стака (если поддерживается). */
    @AnyThread
    @NotNull Optional<Object> copyNative(@Nullable Object nativeStack);
}
