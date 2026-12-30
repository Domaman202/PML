package ru.pml.api.server.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Objects;

/**
 * Портируемая позиция игрока/сущности в мире.
 */
@Stable
public final class Position {

    private final Identifier world;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    public Position(@NotNull Identifier world, double x, double y, double z, float yaw, float pitch) {
        this.world = Objects.requireNonNull(world, "world");
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static @NotNull Position of(@NotNull Identifier world, double x, double y, double z) {
        return new Position(world, x, y, z, 0f, 0f);
    }

    public static @NotNull Position of(@NotNull Identifier world, double x, double y, double z, float yaw, float pitch) {
        return new Position(world, x, y, z, yaw, pitch);
    }

    public @NotNull Identifier world() { return world; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }

    @Override
    public String toString() {
        return "Position{" + world + ", " + x + ", " + y + ", " + z + ", yaw=" + yaw + ", pitch=" + pitch + '}';
    }
}
