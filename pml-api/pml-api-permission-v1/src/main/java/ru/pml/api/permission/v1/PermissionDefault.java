package ru.pml.api.permission.v1;

/**
 * Default permission decision when no explicit provider/rule exists.
 */
public enum PermissionDefault {
    FALSE,
    TRUE,
    OP,
    NOT_OP
}
