package com.animalesvivos.plat;

import net.minecraft.world.entity.EntityType;

/**
 * Los tipos de entidad de Minecraft que usan los mods. En 26.3 las constantes se mudaron de EntityType a EntityTypes; aquí quedan con el
 * mismo nombre en todas las versiones.
 */
public final class Tipos {
    private Tipos() {
    }

    public static final EntityType<?> VILLAGER =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.VILLAGER;
            //#else
            EntityType.VILLAGER;
            //#endif

    public static final EntityType<?> WANDERING_TRADER =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.WANDERING_TRADER;
            //#else
            EntityType.WANDERING_TRADER;
            //#endif

    public static final EntityType<?> WOLF =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.WOLF;
            //#else
            EntityType.WOLF;
            //#endif

    public static final EntityType<?> CAT =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.CAT;
            //#else
            EntityType.CAT;
            //#endif

    public static final EntityType<?> PARROT =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.PARROT;
            //#else
            EntityType.PARROT;
            //#endif

    public static final EntityType<?> CHICKEN =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.CHICKEN;
            //#else
            EntityType.CHICKEN;
            //#endif

    public static final EntityType<?> SHEEP =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.SHEEP;
            //#else
            EntityType.SHEEP;
            //#endif

    public static final EntityType<?> COW =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.COW;
            //#else
            EntityType.COW;
            //#endif

    public static final EntityType<?> PIG =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.PIG;
            //#else
            EntityType.PIG;
            //#endif

    public static final EntityType<?> HORSE =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.HORSE;
            //#else
            EntityType.HORSE;
            //#endif

    public static final EntityType<?> IRON_GOLEM =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.IRON_GOLEM;
            //#else
            EntityType.IRON_GOLEM;
            //#endif

    public static final EntityType<?> SNOW_GOLEM =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.SNOW_GOLEM;
            //#else
            EntityType.SNOW_GOLEM;
            //#endif

    public static final EntityType<net.minecraft.world.entity.decoration.ArmorStand> ARMOR_STAND =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.ARMOR_STAND;
            //#else
            EntityType.ARMOR_STAND;
            //#endif

    public static final EntityType<net.minecraft.world.entity.item.ItemEntity> ITEM =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.ITEM;
            //#else
            EntityType.ITEM;
            //#endif

    public static final EntityType<net.minecraft.world.entity.Display.ItemDisplay> ITEM_DISPLAY =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.ITEM_DISPLAY;
            //#else
            EntityType.ITEM_DISPLAY;
            //#endif

    public static final EntityType<net.minecraft.world.entity.Display.BlockDisplay> BLOCK_DISPLAY =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.BLOCK_DISPLAY;
            //#else
            EntityType.BLOCK_DISPLAY;
            //#endif

    public static final EntityType<net.minecraft.world.entity.Display.TextDisplay> TEXT_DISPLAY =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY;
            //#else
            EntityType.TEXT_DISPLAY;
            //#endif

    public static final EntityType<?> PLAYER =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.PLAYER;
            //#else
            EntityType.PLAYER;
            //#endif

    public static final EntityType<?> ZOMBIE =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.ZOMBIE;
            //#else
            EntityType.ZOMBIE;
            //#endif

    public static final EntityType<?> TURTLE =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.TURTLE;
            //#else
            EntityType.TURTLE;
            //#endif

    public static final EntityType<?> FROG =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.FROG;
            //#else
            EntityType.FROG;
            //#endif

    public static final EntityType<?> RABBIT =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.RABBIT;
            //#else
            EntityType.RABBIT;
            //#endif

    public static final EntityType<?> FOX =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.FOX;
            //#else
            EntityType.FOX;
            //#endif

    public static final EntityType<?> AXOLOTL =
            //#if MC >= 26.3
            //$$ net.minecraft.world.entity.EntityTypes.AXOLOTL;
            //#else
            EntityType.AXOLOTL;
            //#endif

    /** Las etiquetas (tags) de una entidad: en 26.3 el método se llama entityTags(). */
    public static java.util.Set<String> etiquetas(net.minecraft.world.entity.Entity e) {
        //#if MC >= 26.3
        //$$ return e.entityTags();
        //#else
        return e.getTags();
        //#endif
    }
}
