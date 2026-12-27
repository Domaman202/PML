package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class FoliaCommandSender implements ru.pml.api.command.v1.CommandSender {

    private final CommandSender handle;

    FoliaCommandSender(@NotNull CommandSender handle) {
        this.handle = handle;
    }

    @Override
    public @NotNull String name() {
        try {
            String n = handle.getName();
            return n == null ? "unknown" : n;
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void sendMessage(@NotNull String message) {
        try {
            handle.sendMessage(message == null ? "" : message);
        } catch (Throwable ignored) {
            // no-op
        }
    }

    @Override
    public boolean hasPermission(@Nullable String permission) {
        if (permission == null || permission.trim().isEmpty()) return true;
        try {
            return handle.hasPermission(permission);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean isConsole() {
        return handle instanceof ConsoleCommandSender;
    }

    @Override
    public @Nullable Object nativeHandle() {
        return handle;
    }
}
