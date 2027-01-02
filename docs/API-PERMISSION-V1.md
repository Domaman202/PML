# PML API — PermissionService (v1)

## Назначение

`PermissionService` предоставляет портативные проверки прав для PML. Адаптер (Fabrik, Folia/Paper и т.д.) реализует этот интерфейс, подключая платформенную систему прав (Bukkit `Permission`, Fabric permissions и т.д.) к единому PML API.

## Контракт разрешения

Рекомдуемый порядок приоритета при разрешении права:

1. Явное решение платформы (allow/deny) —最高 приоритет
2. Явное решение PML-групп / assignment'ов
3. Platform / vanilla default
4. `PermissionDefault` — fallback

Реализации должны возвращать согласованный результат из `check()` и `resolve()`.

## Интерфейс

```java
@Stable
public interface PermissionService {
    // --- Проверки ---
    boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue);
    default boolean check(@NotNull Object subject, @NotNull String node) { ... }
    default @NotNull PermissionDecision resolve(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) { ... }
    default @NotNull PermissionDecision resolve(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) { ... }
    default @NotNull PermissionDecision hasPermission(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) { ... }
    default boolean check(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) { ... }
    default boolean hasPermission(@NotNull PermissionContext context, @NotNull String node) { ... }

    // --- Группы ---
    default @NotNull Collection<String> groups(@NotNull Object subject) { ... }
    default @NotNull Collection<PermissionGroup> groups() { ... }
    default void defineGroup(@NotNull PermissionGroup group) throws Exception { ... }
    default void assignGroup(@NotNull String subjectKey, @NotNull String group) throws Exception { ... }
    default void unassignGroup(@NotNull String subjectKey, @NotNull String group) throws Exception { ... }
    default void removeGroup(@NotNull String name) throws Exception { ... }
    default @NotNull Map<String, Set<String>> assignments() { ... }

    // --- Состояние ---
    default void saveState() throws Exception { ... }
    default void loadState() throws Exception { ... }
    default @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) { ... }
}
```

## `throws Exception` на методах состояния

Методы `saveState()` и `loadState()` объявляют `throws Exception`. Это deliberate решение:

- Сохранение/загрузка состояния работает с файловой системой (`IOException`).
- Реализация может бросать checked исключение, если диск недоступен, файл заблокирован и т.д.
- Адаптер, вызывающий эти методы, должен либо объявлять `throws Exception`, либо оборачивать в `RuntimeException` (см. примеры в `FoliaPmlLoaderAdapter` и `FabricPmlLoaderAdapter`).

### Почему не `throws IOException`

`IOException` слишком узок: реализация может бросить и другие checked исключения (например, `SecurityException`, `GeneralSecurityException`). `throws Exception` даёт гибкость реализациям без изменения сигнатуры интерфейса.

### Групповые методы (`defineGroup`, `assignGroup`, `unassignGroup`, `removeGroup`)

**Не объявляют `throws Exception`.** Это in-memory операции. Если вызванный внутри них `saveState()` не удался, исключение ловится внутри реализации и логируется — вызывающая сторона неforced обрабатывать checked исключение.

### Почему не `throws IOException`

`IOException` слишком узок: реализация может бросить и другие checked исключения (например, `SecurityException`, `GeneralSecurityException`). `throws Exception` даёт гибкость реализациям без изменения сигнатуры интерфейса.

### Групповые методы (`defineGroup`, `assignGroup`, `unassignGroup`, `removeGroup`)

**Не объявляют `throws Exception`.** Это in-memory операции. Если вызванный внутри них `saveState()` не удался, исключение ловится внутри реализации и логируется — вызывающая сторона неforced обрабатывать checked исключение.

### Пример вызова в адаптере (проброс)

```java
// FoliaPmlLoaderAdapter.onEnable() — метод сам объявляет throws Exception
permissionService.loadState();
permissionService.saveState();
```

### Пример вызова в адаптере (обёртка в RuntimeException)

```java
// FabricPmlLoaderAdapter.onInitialize() — не может бросать checked исключение,
try {
    permissionService.loadState();
} catch (Exception e) {
    Logger.get("PML").warn("Failed to load permission state", e);
}
```

## Реализации по умолчанию

Все методы имеют `default`-реализации, которые являются no-op или делегируют в `check()`. Адаптер переопределяет только те, которые нужны.

| Метод | Default-реализация |
|-------|-------------------|
| `check(subject, node, defaultValue)` | абстрактный (обязателен к реализации) |
| `resolve(...)` |建立 на базе `check()` + `resolveInfo()` |
| `register(...)`, `nodes()` | пустые / пустая коллекция |
| `defineGroup(...)`, `assignGroup(...)`, ... | no-op, `throws Exception` |
| `saveState()`, `loadState()` | no-op, `throws Exception` |
| `assignments()` | пустая карта |
| `resolveInfo(...)` | `"allowed (default)"` / `"denied (default)"` |

## Связанные классы

- `PermissionNode` — метаданные ноды (имя, default value, описание)
- `PermissionGroup` — группа прав для наследования
- `PermissionDecision` — структурированное решение (allowed, source, defaultValue, node, trace)
- `PermissionDefault` — `TRUE`, `FALSE`, `OP`, `NOT_OP`
- `PermissionContext` — контекст проверки (субъект, мир, группы)

## Для адаптера

1. Реализуйте `check(subject, node, defaultValue)` — основная точка входа.
2. При необходимости реализуйте `defineGroup`/`assignGroup`/`unassignGroup`/`removeGroup` для управления группами.
3. Реализуйте `saveState()`/`loadState()` если нужно сохранять назначения между перезапусками.
4. Вызывайте эти методы с учётом `throws Exception` — либо пробрасывайте, либо оборачивайте в `RuntimeException` с логом.
