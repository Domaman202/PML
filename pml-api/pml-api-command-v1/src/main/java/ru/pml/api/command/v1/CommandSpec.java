package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.permission.v1.PermissionDefault;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Immutable command specification (name, aliases, metadata, args, subcommands, executor).
 */
public final class CommandSpec {

    private final String name;
    private final List<String> aliases;
    private final String description;
    private final String permission;
    private final PermissionDefault permissionDefault;
    private final CommandHandler handler;
    private final List<CommandArg> args;
    private final Map<String, CommandSpec> children;
    private final List<CommandSpec> childList;
    private final boolean hidden;
    private final boolean async;
    private final boolean playerOnly;
    private final boolean consoleOnly;

    private CommandSpec(Builder b) {
        this.name = b.name;
        this.aliases = Collections.unmodifiableList(new ArrayList<String>(b.aliases));
        this.description = b.description;
        this.permission = b.permission;
        this.permissionDefault = b.permissionDefault;
        this.handler = b.handler;
        this.args = Collections.unmodifiableList(new ArrayList<CommandArg>(b.args));
        Map<String, CommandSpec> map = new LinkedHashMap<String, CommandSpec>();
        List<CommandSpec> list = new ArrayList<CommandSpec>();
        for (CommandSpec child : b.children) {
            if (child == null || child.name() == null) continue;
            list.add(child);
            map.put(normalize(child.name()), child);
            for (String a : child.aliases()) {
                if (a != null && !a.trim().isEmpty()) map.put(normalize(a), child);
            }
        }
        this.children = Collections.unmodifiableMap(map);
        this.childList = Collections.unmodifiableList(list);
        this.hidden = b.hidden;
        this.async = b.async;
        this.playerOnly = b.playerOnly;
        this.consoleOnly = b.consoleOnly;
    }

    public static @NotNull Builder builder(@NotNull String name) {
        return new Builder(name);
    }

    /** Convenience literal subcommand builder. */
    public static @NotNull Builder literal(@NotNull String name) {
        return builder(name);
    }

    public @NotNull String name() { return name; }
    public @NotNull List<String> aliases() { return aliases; }
    public @NotNull String description() { return description; }
    public @Nullable String permission() { return permission; }
    public @NotNull PermissionDefault permissionDefault() { return permissionDefault == null ? PermissionDefault.TRUE : permissionDefault; }
    public @Nullable CommandHandler handler() { return handler; }
    public @NotNull List<CommandArg> args() { return args; }
    public @NotNull List<CommandSpec> children() { return childList; }
    public boolean hidden() { return hidden; }
    /** @return {@code true}, если обработчик нужно выполнять асинхронно. */
    public boolean async() { return async; }

    /** @return {@code true}, если команду может выполнять только игрок. */
    public boolean playerOnly() { return playerOnly; }

    /** @return {@code true}, если команду может выполнять только консоль. */
    public boolean consoleOnly() { return consoleOnly; }

    public @Nullable CommandSpec child(@NotNull String token) {
        if (token == null) return null;
        return children.get(normalize(token));
    }

    public boolean matches(@NotNull String token) {
        if (token == null) return false;
        String n = normalize(token);
        if (normalize(name).equals(n)) return true;
        for (String a : aliases) {
            if (normalize(a).equals(n)) return true;
        }
        return false;
    }

    public @NotNull String usage(@NotNull String labelPath) {
        StringBuilder sb = new StringBuilder();
        sb.append("/").append(labelPath == null ? name : labelPath);
        if (!childList.isEmpty()) {
            sb.append(" <subcommand>");
        }
        for (CommandArg arg : args) {
            sb.append(' ').append(arg.usageToken());
        }
        return sb.toString();
    }

    static @NotNull String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    public static final class Builder {
        private final String name;
        private final List<String> aliases = new ArrayList<String>();
        private String description = "";
        private String permission;
        private PermissionDefault permissionDefault = PermissionDefault.TRUE;
        private CommandHandler handler;
        private final List<CommandArg> args = new ArrayList<CommandArg>();
        private final List<CommandSpec> children = new ArrayList<CommandSpec>();
        private boolean hidden;
        private boolean async;
        private boolean playerOnly;
        private boolean consoleOnly;

        private Builder(String name) {
            if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("name must not be empty");
            this.name = name.trim();
        }

        public @NotNull Builder aliases(String... aliases) {
            if (aliases != null) this.aliases.addAll(Arrays.asList(aliases));
            return this;
        }

        public @NotNull Builder description(@NotNull String description) {
            this.description = description == null ? "" : description;
            return this;
        }

        public @NotNull Builder permission(@Nullable String permission) {
            this.permission = (permission == null || permission.trim().isEmpty()) ? null : permission.trim();
            return this;
        }

        /** Устанавливает permission-ноду и её default-значение. */
        public @NotNull Builder permission(@Nullable String permission, @NotNull PermissionDefault defaultValue) {
            this.permission = (permission == null || permission.trim().isEmpty()) ? null : permission.trim();
            if (defaultValue != null) this.permissionDefault = defaultValue;
            return this;
        }

        public @NotNull Builder permissionDefault(@NotNull PermissionDefault permissionDefault) {
            if (permissionDefault != null) this.permissionDefault = permissionDefault;
            return this;
        }

        public @NotNull Builder handler(@Nullable CommandHandler handler) {
            this.handler = handler;
            return this;
        }

        /** Alias for handler(). */
        public @NotNull Builder executes(@Nullable CommandHandler handler) {
            return handler(handler);
        }

        /** Выполнять обработчик асинхронно (off-thread). */
        public @NotNull Builder executesAsync(@Nullable CommandHandler handler) {
            this.handler = handler;
            this.async = true;
            return this;
        }

        /** Помечает команду как асинхронную. */
        public @NotNull Builder async(boolean async) {
            this.async = async;
            return this;
        }

        /** Команду может выполнять только игрок. */
        public @NotNull Builder playerOnly() {
            this.playerOnly = true;
            return this;
        }

        /** Устанавливает требование "только игрок". */
        public @NotNull Builder playerOnly(boolean playerOnly) {
            this.playerOnly = playerOnly;
            if (playerOnly) this.consoleOnly = false;
            return this;
        }

        /** Команду может выполнять только консоль. */
        public @NotNull Builder consoleOnly() {
            this.consoleOnly = true;
            this.playerOnly = false;
            return this;
        }

        public @NotNull Builder consoleOnly(boolean consoleOnly) {
            this.consoleOnly = consoleOnly;
            if (consoleOnly) this.playerOnly = false;
            return this;
        }

        public @NotNull Builder arg(@NotNull CommandArg arg) {
            if (arg != null) this.args.add(arg);
            return this;
        }

        public @NotNull Builder args(CommandArg... args) {
            if (args != null) {
                for (CommandArg a : args) arg(a);
            }
            return this;
        }

        public @NotNull Builder then(@NotNull CommandSpec child) {
            if (child != null) this.children.add(child);
            return this;
        }

        public @NotNull Builder then(@NotNull Builder childBuilder) {
            if (childBuilder != null) this.children.add(childBuilder.build());
            return this;
        }

        public @NotNull Builder hidden(boolean hidden) {
            this.hidden = hidden;
            return this;
        }

        public @NotNull CommandSpec build() {
            return new CommandSpec(this);
        }
    }
}
