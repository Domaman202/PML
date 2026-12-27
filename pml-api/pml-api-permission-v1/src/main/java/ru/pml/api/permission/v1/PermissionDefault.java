package ru.pml.api.permission.v1;

/**
 * Значение права по умолчанию, когда нет явного провайдера/правила.
 */
public enum PermissionDefault {
    FALSE,
    TRUE,
    OP,
    NOT_OP
}
