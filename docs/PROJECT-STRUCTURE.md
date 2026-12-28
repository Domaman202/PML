# PML (Pihta Mod Loader) — структура проекта (зафиксировано)

> Статус: черновик v0.1 (согласовано в чате)  
> Дата: 2026-12-27  
> Назначение: зафиксировать структуру нового проекта PML. Папка `PML-OLD-BROCKEN/` используется как ресурсная база/референс.

## 1. Цель

**PML (Pihta Mod Loader)** — новый модульный проект универсального загрузчика модов для всех платформ (разных версий и загрузчиков модов/плагинов), в том числе экосистем:
- Forge
- NeoForge
- Fabric
- Bukkit
- Paper
- Folia

Проект разрабатывается с нуля (старый `PML-OLD-BROCKEN` не модифицируется как основная кодовая база, но может использоваться как источник идей/кода).

## 2. Принципы структуры

- Проект **модульный** (Gradle multi-project).
- API-контракты отделены от реализаций.
- Универсальная (платформонезависимая) логика отделена от платформенных адаптеров.
- Платформозависимые части изолируются в adapter-модулях.
- Ограничения платформ допускается обходить через `reflection` / `unsafe` / `agent` (точечно, в соответствующих модулях).

## 3. Роли модулей

### 3.1. Loader
- `pml-loader` (блок) — загрузчик модулей, classloader, трансформеры, lifecycle/bootstrap, обвязка.
  - `pml-loader-api` — контракты/SPI загрузчика.
  - `pml-loader-core` — реализация ядра загрузчика (discovery, metadata, dependency graph, lifecycle, service registry, classloading).
  - `pml-loader-transform` — pipeline трансформеров байткода (общая часть).
  - `pml-loader-agent` — javaagent (Instrumentation/attach/Unsafe-обвязка), опциональный модуль.

### 3.2. API
- `pml-api-*` — модули API-контрактов (интерфейсы, DTO, события, ошибки, аннотации).
- `pml-api-*` не содержит платформенных реализаций.

### 3.3. Core
- `pml-core-*` — универсальные реализации `pml-api-*` (для случаев, когда логика не зависит от платформы).
- `pml-core-*` могут зависеть от `pml-loader-*` (см. правила зависимостей).
- Платформозависимые части, которые нельзя реализовать универсально, выносятся в adapter-модули (SPI/мосты/расширения).

### 3.4. Loader adapters
- `pml-loader-adapter-*` — реализация/точка входа `pml-loader` под конкретную платформу и версию.
- Отвечает за bootstrap загрузчика в нативном entrypoint платформы и wiring сервисов/адаптеров.

### 3.5. API/Core adapters
- `pml-adapter-api-*` — платформозависимые модули, реализующие `pml-api-*` (прямая реализация API допускается).
- `pml-adapter-core-*` — платформозависимые модули, реализующие/расширяющие `pml-core-*` (SPI/части, зависящие от платформы).
- Гранулярность адаптеров: **по фиче** (один адаптер = одна фича + одна платформа + одна версия/таргет).

## 4. Структура репозитория (план)

```text
PML/
  build-logic/                              # convention plugins (java toolchains, shading, publishing, проверки границ)
  docs/
    PROJECT-STRUCTURE.md                    # этот документ
  gradle/
  gradlew
  settings.gradle
  build.gradle

  pml-loader/                               # ядро загрузчика (платформонезависимое по роли)
    pml-loader-api/                         # контракты/SPI загрузчика
    pml-loader-core/                        # discovery, metadata, dependency graph, lifecycle, service registry, classloading
    pml-loader-transform/                   # pipeline трансформеров байткода (общая часть)
    pml-loader-agent/                       # javaagent (Unsafe/Instrumentation/attach), опционально

  pml-api/                                  # API-контракты
    pml-api-base/
    pml-api-lifecycle-v1/
    pml-api-event-v1/
    pml-api-command-v1/
    pml-api-config-v1/
    pml-api-registry-v1/
    pml-api-network-v1/
    ...                                     # по фиче = отдельный модуль

  pml-core/                                 # универсальные реализации API
    pml-core-runtime/                       # общая runtime-обвязка
    pml-core-common/
    pml-core-lifecycle-v1/
    pml-core-command-v1/
    pml-core-config-v1/
    ...

  pml-adapters/
    loader/                                 # точки входа под платформу/версию
      pml-loader-adapter-fabric-<ver>/
      pml-loader-adapter-neoforge-<ver>/
      pml-loader-adapter-forge-<ver>/
      pml-loader-adapter-paper-<ver>/
      pml-loader-adapter-folia-<ver>/
      pml-loader-adapter-bukkit-<ver>/

    api/                                    # платформозависимые реализации API (по фиче)
      pml-adapter-api-<feature>-<platform>-<ver>/
      ...                                   # пример: pml-adapter-api-command-paper-1.21.1

    core/                                   # платформозависимые реализации/расширения Core (по фиче)
      pml-adapter-core-<feature>-<platform>-<ver>/
      ...                                   # пример: pml-adapter-core-network-neoforge-1.21.1

  examples/
    example-mod/                            # может зависеть от pml-loader-* / pml-api-* / pml-core-*

  pml-bom/                                  # (опц.) BOM версий артефактов
```

## 5. Нейминг модулей

### 5.1. Базовые модули
- `pml-loader-api`
- `pml-loader-core`
- `pml-loader-transform`
- `pml-loader-agent`
- `pml-api-<feature>[-vN]`
- `pml-core-<feature>[-vN]`

### 5.2. Адаптеры
- Loader adapter: `pml-loader-adapter-<platform>-<ver>`
- API adapter (по фиче): `pml-adapter-api-<feature>-<platform>-<ver>`
- Core adapter (по фиче): `pml-adapter-core-<feature>-<platform>-<ver>`

Где:
- `<platform>`: `fabric`, `forge`, `neoforge`, `bukkit`, `paper`, `folia`
- `<ver>`: версия/таргет в имени модуля (например `1.20.1`, `1.21.1`)

### 5.3. Принятые решения по именам
- Контракты загрузчика называются `pml-loader-api` (`ru.pml.loader.api`).
- Отдельный модуль `pml-api-loader` **не используется** (чтобы не дублировать роль).

## 6. Пакеты (Java)

### 6.1. Базовое правило
- Корень всех пакетов: `ru.pml.*`
- Пакет отражает роль модуля.
- Версионируемые API-фичи используют суффикс `.v1`, `.v2` и т.д.
- Сегменты пакета не могут начинаться с цифры.
- Версия MC в пакетах нормализуется в формат `mc_1_20_1`.

### 6.2. Схема пакетов по типам модулей

#### API (контракты)
- `pml-api-base` -> `ru.pml.api.base`
- `pml-api-lifecycle-v1` -> `ru.pml.api.lifecycle.v1`
- `pml-api-command-v1` -> `ru.pml.api.command.v1`
- `pml-api-<feature>-vN` -> `ru.pml.api.<feature>.vN`

#### Core (универсальные реализации)
- `pml-core-runtime` -> `ru.pml.core.runtime`
- `pml-core-common` -> `ru.pml.core.common`
- `pml-core-lifecycle-v1` -> `ru.pml.core.lifecycle.v1`
- `pml-core-<feature>-vN` -> `ru.pml.core.<feature>.vN`

#### Loader
- `pml-loader-api` -> `ru.pml.loader.api`
- `pml-loader-core` -> `ru.pml.loader.core`
- `pml-loader-transform` -> `ru.pml.loader.transform`
- `pml-loader-agent` -> `ru.pml.loader.agent`

#### Loader adapters
- `pml-loader-adapter-<platform>-<ver>` -> `ru.pml.adapter.loader.<platform>.mc_<ver_underscored>`

Примеры:
- `pml-loader-adapter-fabric-1.20.1` -> `ru.pml.adapter.loader.fabric.mc_1_20_1`
- `pml-loader-adapter-paper-1.21.1` -> `ru.pml.adapter.loader.paper.mc_1_21_1`

#### API adapters
- `pml-adapter-api-<feature>-<platform>-<ver>` -> `ru.pml.adapter.api.<feature>.<platform>.mc_<ver_underscored>`

Примеры:
- `pml-adapter-api-command-fabric-1.20.1` -> `ru.pml.adapter.api.command.fabric.mc_1_20_1`
- `pml-adapter-api-lifecycle-paper-1.21.1` -> `ru.pml.adapter.api.lifecycle.paper.mc_1_21_1`

#### Core adapters
- `pml-adapter-core-<feature>-<platform>-<ver>` -> `ru.pml.adapter.core.<feature>.<platform>.mc_<ver_underscored>`

Примеры:
- `pml-adapter-core-network-neoforge-1.21.1` -> `ru.pml.adapter.core.network.neoforge.mc_1_21_1`
- `pml-adapter-core-registry-forge-1.20.1` -> `ru.pml.adapter.core.registry.forge.mc_1_20_1`

#### Пример мода
- `example-mod` -> `ru.pml.example.mod` (или `ru.pml.examples.<name>`)

### 6.3. Правила именования внутри пакетов
- `ru.pml.api.*` — только контракты (без `impl`-реализаций).
- `ru.pml.core.*` — реализации/общая логика.
- `ru.pml.adapter.*` — платформенные биндинги/бриджи/entrypoint-адаптеры.
- В пакетах не использовать дефисы и "сырые" версии вида `1.20.1` (только `mc_1_20_1`).

## 7. Правила зависимостей (зафиксировано)

### 7.1. Матрица зависимостей

| Модуль | Может зависеть от |
|---|---|
| `pml-api-*` | `pml-api-*`, `pml-loader-api`, JDK |
| `pml-core-*` | `pml-api-*`, `pml-core-*`, `pml-loader-*`, JDK |
| `pml-loader-*` | `pml-api-*`, `pml-core-*`, `pml-loader-*`, JDK (+ внешние libs по роли) |
| `pml-adapter-api-*` | `pml-api-*`, `pml-core-*`, `pml-loader-*`, платформенный SDK |
| `pml-adapter-core-*` | `pml-api-*`, `pml-core-*`, `pml-loader-*`, платформенный SDK |
| `pml-loader-adapter-*` | `pml-api-*`, `pml-core-*`, `pml-loader-*`, `pml-adapter-*`, платформенный SDK |
| `example-mod` | `pml-loader-*`, `pml-api-*`, `pml-core-*` |

> Примечание: `pml-loader-api` — это модуль API-контрактов (SPI загрузчика), поэтому он допустим как зависимость для `pml-api-*` (например, для `EventBus.of(PlatformContext)`).

### 7.2. Дополнительные ограничения
- `pml-api-*` должны оставаться платформонезависимыми (без MC/платформенных импортов).
- `pml-core-*` должны оставаться платформонезависимыми (без MC/платформенных импортов).
- Платформенные SDK допустимы только в адаптерах (и в связанных с ними платформа-специфичных модулях, если такие появятся).

### 7.3. Важное замечание про циклы
Правила допускают потенциальные циклы между `pml-core-*` и `pml-loader-*` (а также внутри `pml-loader-*`).

Практическое правило для реализации:
- предпочитать ацикличное направление `pml-loader-api` <- `pml-core-*` <- `pml-loader-core`;
- `pml-core-*` при необходимости зависеть от `pml-loader-api` (SPI/контракты), но избегать зависимости от `pml-loader-core`.

## 8. Архитектурные заметки

- Адаптеры делаются **по фиче** (а не один монолит на платформу), как зафиксировано в обсуждении.
- Для обхода ограничений платформ разрешены `reflection` / `unsafe` / `agent`; их следует изолировать в профильных модулях (`pml-loader-transform`, `pml-loader-agent`, платформенные адаптеры).
- Общий код между версиями/платформами выносить в `pml-core-*` или общие вспомогательные модули, не дублировать копипастой.
- Рекомендуется с самого начала добавить автоматическую проверку границ зависимостей/импортов (Gradle task / ArchUnit / аналог).

## 9. Открытые решения (следующие шаги)

- Зафиксировать формат таргета `<ver>` в именах модулей (оставить `1.20.1` как в именах директорий/артефактов или унифицировать иначе).
- Определить минимальный MVP-набор модулей (`pml-api-*`/`pml-core-*`) для первой реализации.
- Определить формат метаданных мода (`pml.mod.json`) и контракт entrypoint.
- Подготовить Gradle-скелет (`settings.gradle`, `build-logic`, convention plugins, пустые модули).

## 10. Базовая сборка (зафиксировано)

- **Базовый язык/байткод:** Java 8 (`sourceCompatibility`/`targetCompatibility` = 8, `--release 8`).
- Это зафиксировано в convention plugin (`build-logic`, `ru.pml.java-conventions`).
- Причина: совместимость с ранними целевыми эпохами/платформами (в т.ч. legacy-линии), при этом сборка может выполняться на более новом JDK.
- Для текущего окружения: Gradle 9.6.0 не запускается на JDK 27 (`Unsupported class file major version 71`), поэтому сборку запускать на JDK 25:
  - `JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew build`

## 11. Аннотации и Javadoc (зафиксировано)

### 11.1. Единая библиотека nullability
- В проекте используется **одна** библиотека nullability-аннотаций: `org.jetbrains:annotations`.
- Используемые аннотации: `@NotNull`, `@Nullable`.
- Другие nullability-библиотеки (`javax.annotation`, JSpecify и т.п.) не используются.
- Зависимость подключается централизованно через `build-logic` (convention plugin).

### 11.2. Аннотации проекта
- `@Stable` / `@Experimental` (`ru.pml.api.base`) — статус стабильности API.
- `@GameThread` / `@AnyThread` / `@WorkerThread` (`ru.pml.api.base`) — потоковый контракт.

### 11.3. Правила применения
- `@Nullable` ставится везде, где `null` допустим по контракту (параметры, возвращаемые значения, поля).
- `@NotNull` ставится на публичных API/SPI контрактах там, где `null` запрещён.
- Если метод принимает/возвращает коллекцию/объект-обёртку, nullability должен быть однозначен (для элементов коллекций — документируется в Javadoc).
- Потоковые аннотации обязательны для API/SPI методов, где поток выполнения является частью контракта.

### 11.4. Javadoc (обязательно)
- **Обязательно** для всех публичных типов и публичных методов/конструкторов/полей в `pml-api-*` и `pml-loader-api`.
- **Обязательно** для публичных SPI/контрактов и публичных точек расширения в `pml-core-*` и `pml-loader-*`.
- Для внутренних реализаций — обязательно, если поведение неочевидно; рекомендуется по умолчанию.
- В Javadoc фиксировать: назначение, nullability-контракт, потоковый контракт (если есть), исключения, побочные эффекты/состояние.
