package ru.pml.api.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;

/** Общие идентификаторы реестров (переносимые имена). */
public final class RegistryIds {
    private RegistryIds() {}

    public static final @NotNull Identifier ITEMS = Identifier.mc("item");
    public static final @NotNull Identifier BLOCKS = Identifier.mc("block");
    public static final @NotNull Identifier BLOCK_ENTITY_TYPES = Identifier.mc("block_entity_type");
    public static final @NotNull Identifier ENTITY_TYPES = Identifier.mc("entity_type");
    public static final @NotNull Identifier MENUS = Identifier.mc("menu");
    public static final @NotNull Identifier RECIPE_TYPES = Identifier.mc("recipe_type");
    public static final @NotNull Identifier RECIPE_SERIALIZERS = Identifier.mc("recipe_serializer");
    public static final @NotNull Identifier CREATIVE_TABS = Identifier.mc("creative_mode_tab");
    public static final @NotNull Identifier SOUNDS = Identifier.mc("sound_event");
}
