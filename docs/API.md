# PML API (финальный срез)

Короткая справка по текущему API для модов (без платформенного кода).

## Команды (`pml-api-command-v1`)

```java
commands.register(CommandSpec.builder("hello")
    .description("Example")
    .permission("example.hello")
    .arg(CommandArg.word("name").optional().suggests(c -> List.of("world")))
    .executes(c -> c.reply("Hello, " + c.getString("name", c.sender().name())))
    .build());

// Подкоманда в существующий root
commands.registerSubcommand("pml", helloSpec);
```

Типы аргументов: `word/string/integer/longArg/bool/greedyString` (+ `optional()`, `description()`, `suggests()`).
Парсинг выполняется диспетчером; при ошибке пользователь получает понятное сообщение и usage.

## Permissions (`pml-api-permission-v1`)

```java
PermissionService perms = ctx.service(PermissionService.class);
perms.register("example.hello", PermissionDefault.TRUE, "Use /hello");
boolean ok = perms.check(subject, "example.hello", PermissionDefault.TRUE);
PermissionDecision d = perms.resolve(subject, "example.hello", PermissionDefault.TRUE);
// d.allowed(), d.source(), d.defaultValue(), d.node()
```

Permission-ноды из `CommandSpec.permission()` регистрируются автоматически при регистрации команды через PML `CommandService`.

## Config (`pml-api-config-v1`)

```java
ConfigFactory.Config cfg = ConfigFactory.of(ctx).config("example");
cfg.set("enabled", "true");
cfg.save();
cfg.reload();
cfg.onReload(() -> { /* hook */ });

Set<String> names = ConfigFactory.of(ctx).names();
Set<String> keys = cfg.keys();
String path = cfg.path();
```

Встроенные команды: `/pml config list`, `/pml config view <name>`, `/pml config reload <name>`.

## Lifecycle / EventBus (`pml-api-lifecycle-v1`)

```java
EventBus bus = ctx.service(EventBus.class);
Subscription sub = bus.subscribe(MyEvent.class, e -> { /* ... */ });
sub.unsubscribe();

// owner-based cleanup (для reload/shutdown)
bus.subscribe("mymod", MyEvent.class, e -> { /* ... */ });
bus.unsubscribeAll("mymod");
```

## Встроенные команды PML

- `/pml status`
- `/pml mods [modId]`
- `/pml permissions [filter]`
- `/pml commands`
- `/pml config list|view|reload <name>`
- `/pml reload [modId|all]`
