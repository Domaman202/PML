package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Capabilities exchanged during PML network handshake.
 */
@Stable
public final class NetworkCapabilities {

    /** Current PML network handshake protocol version. */
    public static final int PROTOCOL_VERSION = 1;

    private static final NetworkCapabilities EMPTY = new NetworkCapabilities(PROTOCOL_VERSION, Collections.<String>emptySet());

    private final int protocolVersion;
    private final Set<String> capabilities;

    private NetworkCapabilities(int protocolVersion, @NotNull Set<String> capabilities) {
        this.protocolVersion = protocolVersion;
        this.capabilities = Collections.unmodifiableSet(new LinkedHashSet<String>(capabilities));
    }

    /**
     * Creates capabilities.
     *
     * @param protocolVersion handshake protocol version
     * @param capabilities capability ids
     * @return capabilities object
     */
    public static @NotNull NetworkCapabilities of(int protocolVersion, @NotNull Collection<String> capabilities) {
        if (capabilities == null) throw new IllegalArgumentException("capabilities must not be null");
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        for (String c : capabilities) {
            if (c == null) continue;
            String v = c.trim();
            if (!v.isEmpty()) set.add(v);
        }
        return new NetworkCapabilities(protocolVersion, set);
    }

    /**
     * Creates capabilities for the current protocol version.
     *
     * @param capabilities capability ids
     * @return capabilities object
     */
    public static @NotNull NetworkCapabilities of(@NotNull String... capabilities) {
        return of(PROTOCOL_VERSION, Arrays.asList(capabilities));
    }

    /** @return empty capabilities */
    public static @NotNull NetworkCapabilities empty() {
        return EMPTY;
    }

    /** @return handshake protocol version */
    public int protocolVersion() {
        return protocolVersion;
    }

    /** @return immutable capability ids */
    public @NotNull Set<String> capabilities() {
        return capabilities;
    }

    /**
     * @param capability capability id
     * @return {@code true} if capability is present
     */
    public boolean has(@NotNull String capability) {
        if (capability == null) return false;
        return capabilities.contains(capability.trim());
    }

    @Override
    public String toString() {
        return "NetworkCapabilities{protocolVersion=" + protocolVersion + ", capabilities=" + capabilities + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NetworkCapabilities)) return false;
        NetworkCapabilities that = (NetworkCapabilities) o;
        return protocolVersion == that.protocolVersion && Objects.equals(capabilities, that.capabilities);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Integer.valueOf(protocolVersion), capabilities);
    }
}
