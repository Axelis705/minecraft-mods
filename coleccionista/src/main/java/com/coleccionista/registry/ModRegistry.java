package com.coleccionista.registry;

import com.coleccionista.Coleccionista;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Registros del mod. Para crear cosas usa las ayudas del Core, que ya ponen el id como pide cada versión:
 * <pre>
 *     public static final RegistryObject&lt;Item&gt; ANZUELO = ITEMS.register("anzuelo", () -> new Item(Reg.item(MODID, "anzuelo")));
 * </pre>
 */
public final class ModRegistry {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Coleccionista.MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Coleccionista.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Coleccionista.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Coleccionista.MODID);

    /** El zumbido de las lámparas fluorescentes viejas. */
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> ZUMBIDO = SOUNDS.register("zumbido",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "zumbido")));
    /** El chispazo de una lámpara que falla (se apaga un instante y vuelve). */
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> CHISPA = SOUNDS.register("chispa",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "chispa")));

    // ---------------------------------------------------------------- bloques del mapa
    public static final net.minecraftforge.registries.RegistryObject<Block> PANTALLA = BLOCKS.register("pantalla",
            () -> new com.coleccionista.bloque.PantallaBlock(com.axeliscore.plat.Reg.block(Coleccionista.MODID, "pantalla")
                    .strength(-1F, 3600000F).noOcclusion().lightLevel(s -> 3).sound(net.minecraft.world.level.block.SoundType.GLASS)));
    public static final net.minecraftforge.registries.RegistryObject<Block> CANDADO = BLOCKS.register("candado",
            () -> new com.coleccionista.bloque.CandadoBlock(com.axeliscore.plat.Reg.block(Coleccionista.MODID, "candado")
                    .strength(-1F, 3600000F).noOcclusion().sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final net.minecraftforge.registries.RegistryObject<Block> FOCO = BLOCKS.register("foco",
            () -> new com.coleccionista.bloque.FocoBlock(com.axeliscore.plat.Reg.block(Coleccionista.MODID, "foco")
                    .strength(-1F, 3600000F).noOcclusion().sound(net.minecraft.world.level.block.SoundType.LANTERN)
                    .lightLevel(s -> com.coleccionista.bloque.FocoBlock.prendido(s) ? 15 : 0)));
    public static final net.minecraftforge.registries.RegistryObject<Item> PANTALLA_ITEM = ITEMS.register("pantalla",
            () -> new net.minecraft.world.item.BlockItem(PANTALLA.get(), com.axeliscore.plat.Reg.blockItem(Coleccionista.MODID, "pantalla")));
    public static final net.minecraftforge.registries.RegistryObject<Item> CANDADO_ITEM = ITEMS.register("candado",
            () -> new net.minecraft.world.item.BlockItem(CANDADO.get(), com.axeliscore.plat.Reg.blockItem(Coleccionista.MODID, "candado")));
    public static final net.minecraftforge.registries.RegistryObject<Item> FOCO_ITEM = ITEMS.register("foco",
            () -> new net.minecraft.world.item.BlockItem(FOCO.get(), com.axeliscore.plat.Reg.blockItem(Coleccionista.MODID, "foco")));
    /** El teclado de la bóveda (El traidor). */
    public static final net.minecraftforge.registries.RegistryObject<Block> TECLADO = BLOCKS.register("teclado",
            () -> new com.coleccionista.bloque.TecladoBlock(com.axeliscore.plat.Reg.block(Coleccionista.MODID, "teclado")
                    .strength(-1F, 3600000F).noOcclusion().sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final net.minecraftforge.registries.RegistryObject<Item> TECLADO_ITEM = ITEMS.register("teclado",
            () -> new net.minecraft.world.item.BlockItem(TECLADO.get(), com.axeliscore.plat.Reg.blockItem(Coleccionista.MODID, "teclado")));
    /** Una copa de la final (Las copas). */
    public static final net.minecraftforge.registries.RegistryObject<Block> COPA = BLOCKS.register("copa",
            () -> new com.coleccionista.bloque.CopaBlock(com.axeliscore.plat.Reg.block(Coleccionista.MODID, "copa")
                    .strength(-1F, 3600000F).noOcclusion().sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final net.minecraftforge.registries.RegistryObject<Item> COPA_ITEM = ITEMS.register("copa",
            () -> new net.minecraft.world.item.BlockItem(COPA.get(), com.axeliscore.plat.Reg.blockItem(Coleccionista.MODID, "copa")));
    /** La llave del grillete de una pieza (Encadenados). */
    public static final net.minecraftforge.registries.RegistryObject<Item> LLAVE = ITEMS.register("llave_grillete",
            () -> new com.coleccionista.prueba.LlaveGrillete(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "llave_grillete").stacksTo(1)));
    /**
     * (9-dic, Axelis: "no hagas que sea un farol, ponle una linterna") La linterna del cuarto de las muñecas: la lleva el de las esposas;
     * alumbra hacia donde ve (luces invisibles del servidor) y se ve su haz de luz ({@code client.LinternaCliente}).
     */
    public static final net.minecraftforge.registries.RegistryObject<Item> LINTERNA = ITEMS.register("linterna",
            () -> new com.axeliscore.item.CoreItem(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "linterna").stacksTo(1))
                    .modelo3d(com.axeliscore.plat.Ids.rl(Coleccionista.MODID, "geo/linterna.geo.json"),
                            com.axeliscore.plat.Ids.rl(Coleccionista.MODID, "textures/item/linterna.png")));
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Coleccionista.MODID);
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<
            com.coleccionista.bloque.PantallaBE>> PANTALLA_BE = BLOCK_ENTITIES.register("pantalla",
            () -> com.axeliscore.plat.Reg.blockEntity(com.coleccionista.bloque.PantallaBE::new, PANTALLA.get()));
    /** El cuerpo de una pieza eliminada. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.Cadaver>> CADAVER =
            ENTITIES.register("cadaver", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "cadaver",
                    EntityType.Builder.<com.coleccionista.evento.Cadaver>of(com.coleccionista.evento.Cadaver::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(1.6F, 0.4F).clientTrackingRange(10)));
    /** La silla que se mueve sola (la salida de los circuitos de los sentidos). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.Silla>> SILLA =
            ENTITIES.register("silla", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "silla",
                    EntityType.Builder.<com.coleccionista.evento.Silla>of(com.coleccionista.evento.Silla::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.8F, 0.9F).clientTrackingRange(10).updateInterval(1)));
    /** La escopeta que sale del piso en la caja de música (capítulo 3). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.Escopeta>> ESCOPETA =
            ENTITIES.register("escopeta", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "escopeta",
                    EntityType.Builder.<com.coleccionista.evento.Escopeta>of(com.coleccionista.evento.Escopeta::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.6F, 0.6F).clientTrackingRange(10).updateInterval(1)));
    /** La caja sorpresa gigante con Resortes adentro (capítulo 4). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.CajaSorpresa>> CAJA_SORPRESA =
            ENTITIES.register("caja_sorpresa", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "caja_sorpresa",
                    EntityType.Builder.<com.coleccionista.evento.CajaSorpresa>of(com.coleccionista.evento.CajaSorpresa::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(3.5F, 3.6F).clientTrackingRange(10).updateInterval(1)));
    /** Las manos gigantes de porcelana del salón de té (capítulo 5): juegan piedra, papel o tijera. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.ManoGigante>> MANO_GIGANTE =
            ENTITIES.register("mano_gigante", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "mano_gigante",
                    EntityType.Builder.<com.coleccionista.evento.ManoGigante>of(com.coleccionista.evento.ManoGigante::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.8F, 0.8F).clientTrackingRange(10).updateInterval(2)));
    /** La bailarina de la caja de música gigante (capítulo 6, el piano). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.Bailarina>> BAILARINA =
            ENTITIES.register("bailarina", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "bailarina",
                    EntityType.Builder.<com.coleccionista.evento.Bailarina>of(com.coleccionista.evento.Bailarina::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(2.4F, 5F).clientTrackingRange(10).updateInterval(2)));
    /** La máquina de latón de la final (veintiuno): el cepo donde cada finalista mete la mano. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.evento.Maquina>> MAQUINA =
            ENTITIES.register("maquina", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "maquina",
                    EntityType.Builder.<com.coleccionista.evento.Maquina>of(com.coleccionista.evento.Maquina::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.8F, 0.6F).clientTrackingRange(10).updateInterval(2)));
    // ---------------------------------------------------------------- el hotel (capítulo 1, antes de los equipos)
    /** Una puerta de servicio del hotel (la hoja que se abre rechinando). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.hotel.PuertaHotel>> PUERTA_HOTEL =
            ENTITIES.register("puerta_hotel", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "puerta_hotel",
                    EntityType.Builder.<com.coleccionista.hotel.PuertaHotel>of(com.coleccionista.hotel.PuertaHotel::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(10)));
    /** La escopeta del tripié detrás de una puerta con trampa. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.hotel.TrampaEscopeta>> TRAMPA_ESCOPETA =
            ENTITIES.register("trampa_escopeta", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "trampa_escopeta",
                    EntityType.Builder.<com.coleccionista.hotel.TrampaEscopeta>of(com.coleccionista.hotel.TrampaEscopeta::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.6F, 1.6F).clientTrackingRange(8).updateInterval(10)));
    /** El Botones de porcelana que empuja su carrito por los pasillos. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.hotel.Botones>> BOTONES =
            ENTITIES.register("botones", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "botones",
                    EntityType.Builder.<com.coleccionista.hotel.Botones>of(com.coleccionista.hotel.Botones::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.9F, 2.9F).clientTrackingRange(10).updateInterval(2)));
    /** El carrito de maletas que el Botones suelta para perseguir. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.hotel.Carrito>> CARRITO =
            ENTITIES.register("carrito", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "carrito",
                    EntityType.Builder.<com.coleccionista.hotel.Carrito>of(com.coleccionista.hotel.Carrito::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.9F, 1.2F).clientTrackingRange(8).updateInterval(10)));
    /** La rata de cuerda (de hojalata). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.hotel.Rata>> RATA =
            ENTITIES.register("rata", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "rata",
                    EntityType.Builder.<com.coleccionista.hotel.Rata>of(com.coleccionista.hotel.Rata::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.5F, 0.4F).clientTrackingRange(8).updateInterval(2)));
    /** Un monitor de la sala de espera (clic: ver por los ojos de alguien). */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.hotel.Monitor>> MONITOR =
            ENTITIES.register("monitor", () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "monitor",
                    EntityType.Builder.<com.coleccionista.hotel.Monitor>of(com.coleccionista.hotel.Monitor::new,
                            net.minecraft.world.entity.MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(8).updateInterval(10)));
    /** El tubo suelto del hotel: solo sirve contra las ratas (de un golpe). */
    public static final net.minecraftforge.registries.RegistryObject<Item> TUBO = ITEMS.register("tubo_suelto",
            () -> new Item(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "tubo_suelto").stacksTo(1)));
    /**
     * La comida del hotel (29-nov-2026, pedido de Axelis: el hambre se gasta en 35 minutos): se encuentra en los cajones, burós y cajas de
     * los cuartos, y se borra del inventario al salir del hotel. Las mentas dan un poquito de velocidad (unos segundos).
     */
    public static final net.minecraftforge.registries.RegistryObject<Item> HOTEL_GALLETAS = ITEMS.register("hotel_galletas",
            () -> new Item(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "hotel_galletas").stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationMod(0.3F).fast().build())));
    public static final net.minecraftforge.registries.RegistryObject<Item> HOTEL_CHOCOLATE = ITEMS.register("hotel_chocolate",
            () -> new Item(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "hotel_chocolate").stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationMod(0.3F).fast().build())));
    public static final net.minecraftforge.registries.RegistryObject<Item> HOTEL_SANDWICH = ITEMS.register("hotel_sandwich",
            () -> new Item(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "hotel_sandwich").stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationMod(0.6F).build())));
    public static final net.minecraftforge.registries.RegistryObject<Item> HOTEL_MENTAS = ITEMS.register("hotel_mentas",
            () -> new com.coleccionista.hotel.Mentas(com.axeliscore.plat.Reg.item(Coleccionista.MODID, "hotel_mentas").stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(1).saturationMod(0.1F).fast().alwaysEat()
                            .effect(() -> new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,
                                    com.coleccionista.hotel.Mentas.TICKS, 0, false, true, true), 1F).build())));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_TIMBRE = SOUNDS.register("hotel_timbre",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_timbre")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_CARRITO = SOUNDS.register("hotel_carrito",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_carrito")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_CUERDA = SOUNDS.register("hotel_cuerda",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_cuerda")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_CHILLIDO = SOUNDS.register("hotel_chillido",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_chillido")));
    /** La puerta de servicio al abrirse (29-nov-2026: antes rechinaba; ahora la manija, el pestillo y la hoja pesada, suave). */
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_PUERTA = SOUNDS.register("hotel_puerta",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_puerta")));
    /** Las puertas de los cuartos (los usa su tipo de bloque desde que se crea, por eso son objetos fijos y no se crean al registrar). */
    public static final SoundEvent CUARTO_ABRE = SoundEvent.createVariableRangeEvent(
            new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_cuarto_abre"));
    public static final SoundEvent CUARTO_CIERRA = SoundEvent.createVariableRangeEvent(
            new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_cuarto_cierra"));
    /** Los sustos del hotel (30-nov-2026): pasos en el piso de arriba, alguien que toca una puerta y un portazo lejos. */
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_PASOS = SOUNDS.register("hotel_pasos",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_pasos")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_TOC = SOUNDS.register("hotel_toc",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_toc")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_PORTAZO = SOUNDS.register("hotel_portazo",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_portazo")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_CUARTO_ABRE = SOUNDS.register("hotel_cuarto_abre",
            () -> CUARTO_ABRE);
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_CUARTO_CIERRA = SOUNDS.register("hotel_cuarto_cierra",
            () -> CUARTO_CIERRA);
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_TOBOGAN = SOUNDS.register("hotel_tobogan",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_tobogan")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_DISPARO = SOUNDS.register("hotel_disparo",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_disparo")));
    public static final net.minecraftforge.registries.RegistryObject<SoundEvent> HOTEL_RELOJ = SOUNDS.register("hotel_reloj",
            () -> SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(Coleccionista.MODID, "hotel_reloj")));
    /** Jugador de prueba (bot) para correr el evento sin amigos. */
    public static final net.minecraftforge.registries.RegistryObject<EntityType<com.coleccionista.bot.PiezaBot>> BOT = ENTITIES.register("bot",
            () -> com.axeliscore.plat.Reg.entity(Coleccionista.MODID, "bot", EntityType.Builder.<com.coleccionista.bot.PiezaBot>of(
                    com.coleccionista.bot.PiezaBot::new, net.minecraft.world.entity.MobCategory.MISC).sized(0.6F, 1.8F)
                    .clientTrackingRange(10)));

    private ModRegistry() {
    }

    //#if MC >= 26.1
    //$$ public static void register(BusGroup bus) {
    //#else
    public static void register(IEventBus bus) {
    //#endif
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
