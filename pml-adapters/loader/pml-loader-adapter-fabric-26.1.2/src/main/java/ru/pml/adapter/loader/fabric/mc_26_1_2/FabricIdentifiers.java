package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifiers;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

final class FabricIdentifiers {
    static {
        try {
            Identifiers.initToNative(Identifier.class, lookupConverter());
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private FabricIdentifiers() {}

    static @NotNull Identifier toMinecraft(@NotNull ru.pml.api.base.Identifier id) {
        return Identifiers.toNative(id);
    }

    static @NotNull ru.pml.api.base.Identifier fromMinecraft(@NotNull Identifier id) {
        return Identifiers.fromNative(id);
    }

    private static MethodHandle lookupConverter() throws Exception {
        return MethodHandles.lookup().findStatic(
                FabricIdentifiers.class,
                "toNativeId",
                MethodType.methodType(Identifier.class, ru.pml.api.base.Identifier.class)
        );
    }

    private static Identifier toNativeId(ru.pml.api.base.Identifier id) {
        Object o = id;
        if (o instanceof Identifier) return (Identifier) o;
        return Identifier.parse(id.toString());
    }
}
