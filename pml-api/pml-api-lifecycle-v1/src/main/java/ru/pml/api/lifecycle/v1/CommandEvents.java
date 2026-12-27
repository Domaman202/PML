package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

/** События выполнения команд. */
@Stable
public final class CommandEvents {
    private CommandEvents() {}

    /**
     * Команда будет выполнена (можно отменить).
     * {@code commandLine} без ведущего '/'.
     */
    public static final class Dispatch extends CancellableEvent {
        private final PlatformContext context;
        private final Object sender; // native sender
        private final String senderName;
        private String commandLine;

        public Dispatch(@NotNull PlatformContext context, @Nullable Object sender, @NotNull String senderName, @NotNull String commandLine) {
            this.context = context;
            this.sender = sender;
            this.senderName = senderName == null ? "unknown" : senderName;
            this.commandLine = commandLine == null ? "" : commandLine;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable Object sender() { return sender; }
        public @NotNull String senderName() { return senderName; }
        public @NotNull String commandLine() { return commandLine; }
        public void setCommandLine(@NotNull String commandLine) { this.commandLine = commandLine == null ? "" : commandLine; }
    }
}
