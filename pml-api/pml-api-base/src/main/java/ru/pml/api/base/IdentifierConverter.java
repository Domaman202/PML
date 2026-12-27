package ru.pml.api.base;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Платформозависимый мост между {@link Identifier} PML и нативным идентификатором
 * Minecraft (например {@code net.minecraft.util.Identifier} / {@code ResourceLocation}).
 *
 * <p>Нужен когда mixin-интерфейс на нативный Identifier недоступен: адаптер
 * регистрирует конвертер, а код мода гоняет значения через него.
 * При наличии mixin-привязки конвертер обычно не нужен — нативный объект уже
 * реализует {@link Identifier}.</p>
 *
 * <h2>Контракт</h2>
 * <ul>
 *   <li><b>Null:</b> {@code fromNative(null)} возвращает {@link Identifier#empty()}
 *       (отсутствующее/не заданное нативное значение). {@code toNative(null)}
 *       обязан бросить {@link IllegalArgumentException} — null не является
 *       допустимым идентификатором для конвертации.</li>
 *   <li><b>Пустой идентификатор:</b> {@link Identifier#empty()} — PML-сентинел
 *       «нет id» (например, пустой слот). У Minecraft обычно нет нативного
 *       пустого ResourceLocation, поэтому {@code toNative(Identifier.empty())}
 *       по умолчанию должен бросать {@link IllegalArgumentException}. Адаптер
 *       может задокументировать платформенное исключение, только если на целевой
 *       платформе реально существует безопасное представление пустого id.</li>
 *   <li><b>Неверный тип:</b> {@code fromNative} бросает
 *       {@link IllegalArgumentException}, если {@code nativeId} не является
 *       поддерживаемым нативным типом идентификатора (и не {@link Identifier}).
 *       Не рекомендуется «угадывать» значение через {@code String.valueOf} для
 *       произвольных объектов.</li>
 *   <li><b>Round-trip:</b> для непустого идентификатора, допустимого на целевой
 *       платформе, должно выполняться
 *       {@code fromNative(toNative(id)).matches(id)}. Обратное направление
 *       ({@code toNative(fromNative(native))}) должно давать значение,
 *       эквивалентное исходному нативному идентификатору по правилам платформы.
 *       Для {@link Identifier#empty()} round-trip не гарантируется.</li>
 *   <li><b>Fast-path:</b> если переданный {@code id} уже является нативным
 *       идентификатором целевой платформы (в т.ч. когда mixin делает нативный
 *       Identifier реализацией {@link Identifier}), {@code toNative} может
 *       вернуть его как есть. {@link #asIdentifier(Object)} уже делает fast-path
 *       для любого {@link Identifier}.</li>
 *   <li><b>Регистрация:</b> модуль {@code api:base} не зависит от loader/runtime.
 *       Адаптер регистрирует реализацию как сервис
 *       {@code PlatformContext.service(IdentifierConverter.class)} (вне этого
 *       модуля); потребители получают её через контекст платформы.</li>
 * </ul>
 */
public interface IdentifierConverter {

    /**
     * Преобразует PML-идентификатор в нативный идентификатор платформы.
     *
     * @param id непустой PML-идентификатор (не {@code null}, не {@link Identifier#empty()})
     * @return нативный Identifier целевой платформы (никогда {@code null})
     * @throws IllegalArgumentException если {@code id == null}, {@code id.isEmpty()}
     *                                  или id нельзя представить на целевой платформе
     */
    @NotNull
    Object toNative(@NotNull Identifier id);

    /**
     * Преобразует нативный идентификатор платформы в PML-идентификатор.
     *
     * @param nativeId нативный Identifier целевой платформы, совместимая
     *                 реализация {@link Identifier}, или {@code null}
     * @return PML-идентификатор; {@link Identifier#empty()} для {@code null}
     * @throws IllegalArgumentException если тип {@code nativeId} не поддерживается
     */
    @NotNull
    Identifier fromNative(@Nullable Object nativeId);

    /**
     * Безопасное преобразование в PML {@link Identifier}.
     *
     * <p>{@code null} -> {@link Identifier#empty()}. Если {@code nativeId} уже
     * является {@link Identifier}, возвращает его без конвертации (fast-path).
     * Иначе делегирует в {@link #fromNative(Object)}.</p>
     *
     * @param nativeId нативный id, {@link Identifier} или {@code null}
     * @return PML-идентификатор (не {@code null})
     * @throws IllegalArgumentException если тип {@code nativeId} не поддерживается
     */
    default @NotNull Identifier asIdentifier(@Nullable Object nativeId) {
        if (nativeId == null) {
            return Identifier.empty();
        }
        if (nativeId instanceof Identifier) {
            return (Identifier) nativeId;
        }
        return fromNative(nativeId);
    }
}
