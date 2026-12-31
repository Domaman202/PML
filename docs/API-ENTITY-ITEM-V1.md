# API: Entity/Player v1 и Item/Stack v1

## Item/Stack v1

### Модули
- `pml-api:pml-api-item-v1` (`ru.pml.api.item.v1`)
- `pml-core:pml-core-item-v1` (`ru.pml.core.item.v1`)

### Контракт (API)
- `ItemService` — сервис для работы с предметами/стаками:
  - `create(Identifier, count)` — создание переносимого стака
  - `isEmpty(nativeStack)` / `isEmpty(ItemStack)` / `isAir(Identifier)` — проверки пустоты/air
  - `maxStackSize(Identifier)` — max stack size (best-effort)
  - `toPortable(nativeStack)` / `toNative(ItemStack)` — конвертация native <-> portable
  - `canMerge(a,b)` — проверка совместимости стаков
  - `isSameItem(nativeStack, itemId)` — сравнение native стака с item id
  - `displayName(ItemStack)` — отображаемое имя
  - `copyNative(nativeStack)` — копия native стака
- `EquipmentSlot` — переносимые слоты экипировки (`MAIN_HAND`, `OFF_HAND`, `HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS`).

Портируемая модель стака: `ru.pml.api.inventory.v1.ItemStack`.

### CORE
- `AbstractItemService` — базовая логика (`isAir`, `isEmpty`, `canMerge`, `displayName`).
- `ItemStacks` — утилиты для portable stack.

### Адаптеры
- Fabric: `FabricItemService` (использует `FabricInventoryService.toMc/fromMc`, registry/компоненты MC).
- Folia: `FoliaItemService` (использует `FoliaInventoryService.toBukkit/fromBukkit`, Bukkit Material/ItemMeta).

## Entity/Player v1

### Модули
- `pml-api:pml-api-entity-v1` (`ru.pml.api.entity.v1`)
- `pml-core:pml-core-entity-v1` (`ru.pml.core.entity.v1`)

### Контракт (API)
- `Entity` — базовая сущность:
  - идентичность/тип: `uniqueId()`, `name()`, `displayName()`, `typeId()`
  - положение: `position()`, `worldId()`, `teleport(Position)`
  - состояние/lifecycle: `isValid()`, `remove()`, `handle()`
- `LivingEntity extends Entity` — живая сущность:
  - `health()`, `maxHealth()`, `health(value)`, `damage(amount)`, `heal(amount)`, `isDead()`
- `Player extends LivingEntity, PlayerAudience` — игрок (совместим с server API):
  - режим/статы: `gameMode()`, `foodLevel()`, `saturation()`, `experienceLevel()` (+ setters)
  - предметы/экипировка: `giveItem(ItemStack)`, `getEquipment(EquipmentSlot)`, `setEquipment(...)`
  - `syncInventory()`, а также унаследованные методы `PlayerAudience` (messages/title/actionbar/kick/sound/op и т.д.)
- `EntityService` — доступ к сущностям/игрокам:
  - `onlinePlayers()`, `player(UUID)`, `player(name)`, `entity(UUID)`, `onlineCount()`
- `GameMode` — `SURVIVAL/CREATIVE/ADVENTURE/SPECTATOR`.

### CORE
- `AbstractEntityService` — базовый поиск игрока по UUID/имени и fallback `entity(UUID)` для игроков.

### Адаптеры
- Fabric: `FabricPlayer` + `FabricEntityService`
  - обёртка над `ServerPlayer`
  - поддержаны сообщения/title/actionbar/sound/teleport, health/food/xp/gamemode, give item, экипировка, operator/inventory sync
  - `FabricServerService` возвращает тех же `FabricPlayer` (как `PlayerAudience`)
- Folia: `FoliaPlayer` + `FoliaEntityService`
  - обёртка над Bukkit `Player`
  - поддержаны сообщения/title/actionbar/sound/teleport (teleportAsync best-effort), health/food/xp/gamemode, give item, экипировка, operator
  - `FoliaServerService` возвращает тех же `FoliaPlayer` (как `PlayerAudience`)

## Регистрация в адаптерах
Оба loader-адаптера регистрируют сервисы в `PlatformContext`:
- `ItemService` (`FabricItemService` / `FoliaItemService`)
- `EntityService` (`FabricEntityService` / `FoliaEntityService`)

Также добавлены зависимости на новые `pml-api/pml-core` модули в build.gradle адаптеров и в `settings.gradle`.
