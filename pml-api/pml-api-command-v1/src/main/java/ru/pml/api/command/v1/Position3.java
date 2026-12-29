package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

/** Позиция x/y/z (поддерживает относительные ~ координаты). */
public final class Position3 {
    private final double x; private final double y; private final double z;
    private final boolean rx; private final boolean ry; private final boolean rz;
    public Position3(double x, double y, double z, boolean rx, boolean ry, boolean rz) {
        this.x = x; this.y = y; this.z = z; this.rx = rx; this.ry = ry; this.rz = rz;
    }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public boolean relativeX() { return rx; }
    public boolean relativeY() { return ry; }
    public boolean relativeZ() { return rz; }
    public boolean isRelative() { return rx || ry || rz; }
    /** Разрешает относительные координаты относительно базы. */
    public @NotNull Position3 resolve(double baseX, double baseY, double baseZ) {
        return new Position3(rx ? baseX + x : x, ry ? baseY + y : y, rz ? baseZ + z : z, false, false, false);
    }
    @Override public String toString() { return (rx?"~":"") + x + " " + (ry?"~":"") + y + " " + (rz?"~":"") + z; }
}
