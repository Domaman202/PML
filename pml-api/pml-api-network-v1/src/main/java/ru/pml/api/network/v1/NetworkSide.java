package ru.pml.api.network.v1;

import ru.pml.api.base.Stable;

/**
 * Side of a network message / channel direction endpoint.
 */
@Stable
public enum NetworkSide {
    CLIENT,
    SERVER
}
