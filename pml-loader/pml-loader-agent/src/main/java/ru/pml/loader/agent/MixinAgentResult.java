package ru.pml.loader.agent;

import org.jetbrains.annotations.NotNull;

/** Результат бутстрепа Mixin внутри агента. */
public final class MixinAgentResult {

    private final boolean ok;
    private final @NotNull String detail;

    /**
     * @param ok успешность
     * @param detail деталь (может быть {@code null})
     */
    public MixinAgentResult(boolean ok, String detail) {
        this.ok = ok;
        this.detail = detail == null ? "" : detail;
    }

    /** @return успешность */
    public boolean ok() {
        return ok;
    }

    /** @return деталь (не {@code null}) */
    public @NotNull String detail() {
        return detail;
    }

    @Override
    public @NotNull String toString() {
        return ok ? "OK" : "FAILED: " + detail;
    }
}
