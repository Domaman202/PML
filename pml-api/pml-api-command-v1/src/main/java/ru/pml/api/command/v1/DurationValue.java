package ru.pml.api.command.v1;

/** Длительность, распарсенная из строки (20t/5s/2m/1h/1d). */
public final class DurationValue {
    private final long ticks;
    private final String raw;
    public DurationValue(long ticks, String raw) { this.ticks = ticks; this.raw = raw == null ? "" : raw; }
    public long ticks() { return ticks; }
    public long seconds() { return ticks / 20L; }
    public long millis() { return ticks * 50L; }
    public String raw() { return raw; }
    @Override public String toString() { return raw.isEmpty() ? (ticks + "t") : raw; }
}
