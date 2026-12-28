package ru.pml.api.network.v1;

import ru.pml.api.base.Stable;

/** Направление канала PML. */
@Stable
public enum NetworkDirection {
    CLIENT_TO_SERVER,
    SERVER_TO_CLIENT,
    BIDIRECTIONAL;

    public boolean canSendToServer() {
        return this == CLIENT_TO_SERVER || this == BIDIRECTIONAL;
    }

    public boolean canSendToClient() {
        return this == SERVER_TO_CLIENT || this == BIDIRECTIONAL;
    }
}
