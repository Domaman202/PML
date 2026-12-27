package ru.pml.adapter.loader.fabric.mc_26_1_2;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandSender;

import java.lang.reflect.Method;

final class FabricCommandSender implements CommandSender {

    private final Object source;

    FabricCommandSender(Object source) {
        this.source = source;
    }

    @Override
    public @NotNull String name() {
        // Mojang: getTextName(), Yarn: getName()
        Object v = invokeNoArg(source, "getTextName");
        if (v == null) v = invokeNoArg(source, "getName");
        if (v != null) return String.valueOf(v);
        return "unknown";
    }

    @Override
    public void sendMessage(@NotNull String message) {
        String msg = message == null ? "" : message;
        try {
            // Mojang mappings (CommandSourceStack.sendSystemMessage(Component))
            Class<?> componentClass = Class.forName("net.minecraft.network.chat.Component");
            Method literal = componentClass.getMethod("literal", String.class);
            Object component = literal.invoke(null, msg);
            Method send = source.getClass().getMethod("sendSystemMessage", componentClass);
            send.invoke(source, component);
            return;
        } catch (Throwable ignored) {
            // try Yarn-ish fallbacks
        }
        try {
            // Yarn: sendFeedback(Supplier<Text>, boolean)
            Class<?> textClass = Class.forName("net.minecraft.text.Text");
            Method literal = textClass.getMethod("literal", String.class);
            Object text = literal.invoke(null, msg);
            java.util.function.Supplier<Object> sup = () -> text;
            Method send = source.getClass().getMethod("sendFeedback", java.util.function.Supplier.class, boolean.class);
            send.invoke(source, sup, false);
            return;
        } catch (Throwable ignored) {
        }
        try {
            // Last resort: sendSuccess / sendFailure / toString logging
            Method m = source.getClass().getMethod("sendSuccess", java.util.function.Supplier.class, boolean.class);
            Class<?> textClass = Class.forName("net.minecraft.network.chat.Component");
            Method literal = textClass.getMethod("literal", String.class);
            Object component = literal.invoke(null, msg);
            java.util.function.Supplier<Object> sup = () -> component;
            m.invoke(source, sup, false);
            return;
        } catch (Throwable ignored) {
        }
        // Fallback: stdout
        System.out.println(msg);
    }

    @Override
    public boolean hasPermission(@Nullable String permission) {
        if (permission == null || permission.trim().isEmpty()) return true;
        // Try string-permission methods (some platforms/mods add them)
        try {
            Method m = source.getClass().getMethod("hasPermission", String.class);
            Object r = m.invoke(source, permission);
            if (r instanceof Boolean) return (Boolean) r;
        } catch (Throwable ignored) {
        }
        // Mojang: hasPermission(int)
        try {
            Method m = source.getClass().getMethod("hasPermission", int.class);
            int level = "pml.command.reload".equals(permission) ? 2 : 2;
            Object r = m.invoke(source, level);
            if (r instanceof Boolean) return (Boolean) r;
        } catch (Throwable ignored) {
        }
        // Yarn: hasPermissionLevel(int)
        try {
            Method m = source.getClass().getMethod("hasPermissionLevel", int.class);
            Object r = m.invoke(source, 2);
            if (r instanceof Boolean) return (Boolean) r;
        } catch (Throwable ignored) {
        }
        // Console/source without player usually can execute.
        return isConsole();
    }

    @Override
    public boolean isConsole() {
        // Mojang CommandSourceStack: getEntity() == null usually means console/command block/server
        try {
            Object entity = invokeNoArg(source, "getEntity");
            return entity == null;
        } catch (Throwable ignored) {
        }
        return true;
    }

    @Override
    public @Nullable Object nativeHandle() {
        return source;
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) return null;
        try {
            Method m = target.getClass().getMethod(name);
            return m.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
