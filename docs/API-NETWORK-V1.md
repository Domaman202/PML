# PML API — Network v1 (Payloads, PayloadCodec, NetworkService)

## Назначение

Сетевой слой PML обеспечивает кросс-платформенную передачу данных по именованным каналам (`Identifier`). Используется Bukkit plugin messaging на Folia/Paper и Fabric networking на Fabric. Слой абстрагирует платформу и предоставляет типизированные codecs.

## Основные компоненты

| Класс/интерфейс | Назначение |
|-----------------|------------|
| `PayloadCodec<T>` | Сериализация/десериализация значения типа `T` в/из `byte[]` |
| `Payloads` | Фабрика готовых кодеков (примитивы, строки, UUID, списки, карты и т.д.) |
| `NetworkService` | Отправка/приём payload на логические каналы |
| `NetworkHandler` | Обработчик входящего сообщения (`onMessage`) |
| `TypedNetworkHandler<T>` | Типизированный обработчик с декодированием через `PayloadCodec` |
| `NetworkChannel<T>` | Именованный типизированный канал (id + codec + направление) |
| `NetworkMessage` | Входящее сообщение (channelId, payload, sender, side) |
| `NetworkCapabilities` | Набор объявленных каналов peers/сервера (после handshake) |
| `NetworkSide` | `SERVER` / `CLIENT` |

## `PayloadCodec<T>`

```java
@Stable
public interface PayloadCodec<T> {
    byte @NotNull [] encode(@NotNull T value) throws Exception;
    @NotNull T decode(byte @NotNull [] payload) throws Exception;
}
```

### `throws Exception`

Оба метода объявляют `throws Exception`. Это deliberate решение:

- Кодек может бросить `IOException` при некорректных данных (например, `DataInputStream.readInt()` на обрезанном payload).
- Кодек может бросить `IllegalArgumentException` при неверном значении.
- `throws Exception` даёт гибкость без изменения сигнатуры при добавлении новых checked исключений.

Вызывающая сторона (`NetworkService.register(codec, handler)`, `sendToPlayer(..., codec, value)`) оборачивает `Exception` в `RuntimeException` при необходимости.

### Готовые кодеки в `Payloads`

| Метод | Тип | Формат |
|-------|-----|--------|
| `Payloads.bytes()` | `byte[]` | копия байт |
| `Payloads.utf8String()` | `String` | UTF-8 |
| `Payloads.bool()` | `Boolean` | 1 байт (0/1) |
| `Payloads.int32()` | `Integer` | 4 байта big-endian |
| `Payloads.int64()` | `Long` | 8 байтов big-endian |
| `Payloads.uuid()` | `UUID` | 16 байтов (two longs) |
| `Payloads.identifier()` | `Identifier` | UTF-8 строки |
| `Payloads.optional(codec)` | `Optional<T>` | флаг presenza + payload |
| `Payloads.list(codec)` | `List<T>` | размер + элементы |
| `Payloads.versioned(version, codec)` | `Versioned<T>` | `[int version][inner payload]` |
| `Payloads.map(keyCodec, valueCodec)` | `Map<K,V>` | размер + пары ключ/значение |
| `Payloads.enumByName(type)` | `E extends Enum` | имя константы UTF-8 |

## `NetworkService`

### Типизированные методы (default)

`NetworkService` предоставляет default-методы, которые автоматически кодируют/декодируют через `PayloadCodec`:

- `register(channelId, codec, handler)` — регистрирует типизированный обработчик
- `sendToPlayer(playerHandle, channelId, codec, value)` — кодирует и отправляет игроку
- `broadcast(channelId, codec, value)` — кодирует и рассылает всем
- `sendToServer(channelId, codec, value)` — кодирует и отправляет на сервер (client-side)

Ошибки кодирования оборачиваются в `RuntimeException`:

```java
default <T> void sendToPlayer(Object playerHandle, Identifier channelId,
                              PayloadCodec<T> codec, T value) {
    try {
        sendToPlayer(playerHandle, channelId, codec.encode(value));
    } catch (Exception e) {
        throw new RuntimeException("Failed to encode network payload for channel '" + channelId + "'", e);
    }
}
```

### Handshake и возможности

Канал `pml:handshake` используется для обмена `NetworkCapabilities`. После успешного handshake:

- `peerCapabilities(playerHandle)` — возможности удалённого peers (server-side)
- `serverCapabilities()` — возможности сервера (client-side)
- `canSendToPlayer(playerHandle, channelId)` — проверка, объявил ли peer канал
- `canSendToServer(channelId)` — проверка, объявил ли сервер канал

### Потокобезопасность и жизненный цикл

- Обработчики вызываются адаптером после получения payload. На server-side (Folia) они должны вызываться в безопасном контексте (scheduler игрока/региона).
- `send*` методы могут маршалиться на нужный поток — не рассчитывайте на синхронную доставку.
- При disconnect capabilities считаются устаревшими — адаптер отвечает за очистку.

## Пример использования

```java
// Регистрация типизированного канала
NetworkService net = NetworkService.of(ctx);
net.register("pml:chat", Payloads.utf8String(), (message, value) -> {
    log.info("Chat: " + value);
});

// Отправка
net.sendToPlayer(player, "pml:chat", Payloads.utf8String(), "hello");

// Проверка возможности перед отправкой
if (net.canSendToPlayer(player, "pml:chat")) {
    net.sendToPlayer(player, "pml:chat", Payloads.utf8String(), "hello");
}
```

## Для адаптера

1. Реализуйте `sendToPlayer(Object, Identifier, byte[])` и `broadcast(Identifier, byte[])` для вашей платформы.
2. `sendToServer` обязателен только на client-side.
3. Обеспечьте handshake на канале `pml:handshake` и заполнение `NetworkCapabilities`.
4. При отключении игрока очистите его `peerCapabilities`.
