package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandSender;

final class FabricCommandSender implements CommandSender {

    private final CommandSourceStack source;

    FabricCommandSender(CommandSourceStack source) {
        this.source = source;
    }

    FabricCommandSender(Object source) {
        this((CommandSourceStack) source);
    }

    @Override
    public @NotNull String name() {
        try {
            String name = source.getTextName();
            return name == null ? "unknown" : name;
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void sendMessage(@NotNull String message) {
        String msg = message == null ? "" : message;
        try {
            source.sendSystemMessage(Component.literal(msg));
        } catch (Throwable t) {
            System.out.println(msg);
        }
    }

    @Override
    public boolean hasPermission(@Nullable String permission) {
        if (permission == null || permission.trim().isEmpty()) return true;
        // No-reflection sender: detailed permission mapping is delegated to platform command registration.
        return isConsole() || source.getEntity() == null;
    }

    @Override
    public boolean isConsole() {
        try {
            return source.getEntity() == null;
        } catch (Throwable t) {
            return true;
        }
    }

    @Override
    public @Nullable Object nativeHandle() {
        return source;
    }
}
