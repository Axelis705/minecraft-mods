package com.navidad.registry;

import com.navidad.Navidad;
import com.navidad.bloque.CajaRegalo;
import com.navidad.bloque.CajaRegaloBE;
import com.navidad.bloque.CajaRegaloItem;
import com.navidad.bloque.Buzon;
import com.navidad.bloque.Calendario;
import com.navidad.entidad.HombreJengibre;
import com.navidad.entidad.Krampus;
import com.navidad.entidad.MunecoMalvado;
import com.navidad.entidad.Pinata;
import com.navidad.entidad.Reno;
import com.navidad.entidad.TrineoMadera;
import com.navidad.entidad.TrineoSanta;
import com.navidad.mundo.CasitaDuende;
import com.navidad.mundo.PinoAdornado;
import com.navidad.objeto.Bengala;
import com.navidad.objeto.Rosca;
import com.navidad.objeto.CampanaKrampus;
import net.minecraftforge.common.ForgeSpawnEggItem;
import com.navidad.objeto.Bebida;
import com.navidad.objeto.PinataItem;
import com.navidad.objeto.RegaloMisterioso;
import com.navidad.objeto.TrineoMaderaItem;
import com.navidad.objeto.Uvas;
import com.navidad.objeto.Ropa;
import com.navidad.objeto.Venda;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Registros del mod de Navidad (los bloques de decoración van aparte, en {@code bloque/deco/Deco}, desde {@code deco.json}). */
public final class ModRegistry {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Navidad.MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Navidad.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Navidad.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Navidad.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Navidad.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Navidad.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, Navidad.MODID);
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES,
            Navidad.MODID);

    /** El pino adornado que sale solo en los biomas nevados (data/navidad/forge/biome_modifier/pino_adornado.json). */
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> PINO_ADORNADO = FEATURES.register("pino_adornado",
            () -> new PinoAdornado(NoneFeatureConfiguration.CODEC));
    /** La casita de duende (muy rara) de los biomas nevados (data/navidad/forge/biome_modifier/casita_duende.json). */
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> CASITA_DUENDE = FEATURES.register("casita_duende",
            () -> new CasitaDuende(NoneFeatureConfiguration.CODEC));
    /** El puesto de árboles de Navidad con Don Abeto (data/navidad/forge/biome_modifier/puesto_pinos.json). */
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> PUESTO_PINOS = FEATURES.register("puesto_pinos",
            () -> new com.navidad.mundo.PuestoPinos(NoneFeatureConfiguration.CODEC));
    /** La guarida del Krampus (data/navidad/forge/biome_modifier/guarida_krampus.json). */
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> GUARIDA = FEATURES.register("guarida_krampus",
            () -> new com.navidad.mundo.Guarida(NoneFeatureConfiguration.CODEC));

    /** En qué orden salen en la pestaña creativa. */
    private static final List<RegistryObject<? extends Item>> ORDEN = new ArrayList<>();

    private ModRegistry() {
    }

    private static <T extends Item> RegistryObject<T> item(String id, Supplier<T> s) {
        RegistryObject<T> r = ITEMS.register(id, s);
        ORDEN.add(r);
        return r;
    }

    private static Item.Properties props() {
        return new Item.Properties();
    }

    private static FoodProperties.Builder comida(int n, float sat) {
        return new FoodProperties.Builder().nutrition(n).saturationMod(sat);
    }

    // ------------------------------------------------------------------ sonidos

    private static RegistryObject<SoundEvent> sonido(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Navidad.MODID, id)));
    }

    public static final RegistryObject<SoundEvent> CANCION_PINATA = sonido("cancion_pinata");
    public static final RegistryObject<SoundEvent> CAJA_CAMPANAS = sonido("caja_campanas");
    public static final RegistryObject<SoundEvent> CAJA_NAVIDAD = sonido("caja_navidad");
    public static final RegistryObject<SoundEvent> CAJA_NOCHE_PAZ = sonido("caja_noche_paz");
    public static final RegistryObject<SoundEvent> CAJA_ADORNEN = sonido("caja_adornen");
    public static final RegistryObject<SoundEvent> CASCABELES = sonido("cascabeles");
    public static final RegistryObject<SoundEvent> PINGUINO_HOLA = sonido("pinguino_hola");
    public static final RegistryObject<SoundEvent> PINGUINO_LASTIMA = sonido("pinguino_lastima");
    public static final RegistryObject<SoundEvent> PINGUINO_FELIZ = sonido("pinguino_feliz");
    public static final RegistryObject<SoundEvent> BUHO_ULULA = sonido("buho_ulula");
    public static final RegistryObject<SoundEvent> BUHO_DOLOR = sonido("buho_dolor");
    public static final RegistryObject<SoundEvent> FOCA_HOLA = sonido("foca_hola");
    public static final RegistryObject<SoundEvent> FOCA_FELIZ = sonido("foca_feliz");
    public static final RegistryObject<SoundEvent> FOCA_DOLOR = sonido("foca_dolor");
    public static final RegistryObject<SoundEvent> JINGLE_BELLS = sonido("villancico_campanas");
    public static final RegistryObject<SoundEvent> WE_WISH = sonido("villancico_navidad");
    public static final RegistryObject<SoundEvent> NOCHE_PAZ = sonido("villancico_noche_paz");
    public static final RegistryObject<SoundEvent> ADORNEN = sonido("villancico_adornen");
    public static final RegistryObject<SoundEvent> RISA_SANTA = sonido("risa_santa");
    public static final RegistryObject<SoundEvent> KRAMPUS_RUGE = sonido("krampus_ruge");
    public static final RegistryObject<SoundEvent> KRAMPUS_MUSICA = sonido("krampus_musica");
    public static final RegistryObject<SoundEvent> CALENDARIO_ABRE = sonido("calendario_abre");
    public static final RegistryObject<SoundEvent> REGALO_ABRE = sonido("regalo_abre");
    public static final RegistryObject<SoundEvent> TRINEO_DESLIZA = sonido("trineo_desliza");
    public static final RegistryObject<SoundEvent> CASCABEL = sonido("cascabel");
    public static final RegistryObject<SoundEvent> PATIN = sonido("patin");
    public static final RegistryObject<SoundEvent> CAMPANADA = sonido("campanada");
    public static final RegistryObject<SoundEvent> CARTA_VUELA = sonido("carta_vuela");
    public static final RegistryObject<SoundEvent> LANZANIEVES_DISPARA = sonido("lanzanieves_dispara");
    public static final RegistryObject<SoundEvent> LANZANIEVES_GIRA = sonido("lanzanieves_gira");
    public static final RegistryObject<SoundEvent> LANZANIEVES_CARGA = sonido("lanzanieves_carga");
    public static final RegistryObject<SoundEvent> LANZANIEVES_BOLA = sonido("lanzanieves_bola");
    public static final RegistryObject<SoundEvent> LANZANIEVES_IMPACTO = sonido("lanzanieves_impacto");
    public static final RegistryObject<SoundEvent> LANZANIEVES_ASPIRA = sonido("lanzanieves_aspira");
    public static final RegistryObject<SoundEvent> LANZANIEVES_VACIO = sonido("lanzanieves_vacio");
    public static final RegistryObject<SoundEvent> CASCANUECES_CLAC = sonido("cascanueces_clac");
    // el Krampus renovado (herramientas/sonidos_krampus.py)
    public static final RegistryObject<SoundEvent> KRAMPUS_CADENAS = sonido("krampus_cadenas");
    public static final RegistryObject<SoundEvent> KRAMPUS_CASCABELES = sonido("krampus_cascabeles");
    public static final RegistryObject<SoundEvent> KRAMPUS_LATIGO = sonido("krampus_latigo");
    public static final RegistryObject<SoundEvent> KRAMPUS_SACO = sonido("krampus_saco");
    public static final RegistryObject<SoundEvent> KRAMPUS_PEZUNA = sonido("krampus_pezuna");
    public static final RegistryObject<SoundEvent> KRAMPUS_SOPLIDO = sonido("krampus_soplido");
    public static final RegistryObject<SoundEvent> KRAMPUS_APAGON = sonido("krampus_apagon");
    public static final RegistryObject<SoundEvent> KRAMPUS_APAGON_MUSICA = sonido("krampus_apagon_musica");
    public static final RegistryObject<SoundEvent> KRAMPUS_RISA = sonido("krampus_risa");
    public static final RegistryObject<SoundEvent> KRAMPUSILLO_RISA = sonido("krampusillo_risa");
    public static final RegistryObject<SoundEvent> KRAMPUSILLO_DOLOR = sonido("krampusillo_dolor");
    public static final RegistryObject<SoundEvent> CAMPANITA = sonido("campanita");
    public static final RegistryObject<SoundEvent> GANCHO = sonido("gancho");
    public static final RegistryObject<SoundEvent> NOCHE_KRAMPUS = sonido("noche_krampus");

    // ------------------------------------------------------------------ comida

    public static final RegistryObject<Item> GALLETA_JENGIBRE = item("galleta_jengibre", () -> new Item(props().food(comida(3, 0.4F).fast().build())));
    public static final RegistryObject<Item> BASTON_CARAMELO = item("baston_caramelo", () -> new Item(props().food(comida(2, 0.2F).fast()
            .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0), 1F).build())));
    public static final RegistryObject<Item> DULCE = item("dulce", () -> new Item(props().food(comida(1, 0.1F).fast().alwaysEat().build())));
    public static final RegistryObject<Item> TEJOCOTE = item("tejocote", () -> new Item(props().food(comida(2, 0.3F).build())));
    public static final RegistryObject<Item> MANDARINA = item("mandarina", () -> new Item(props().food(comida(3, 0.4F)
            .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 60, 0), 0.3F).build())));
    public static final RegistryObject<Item> CANA = item("cana", () -> new Item(props().food(comida(2, 0.2F).fast().build())));
    public static final RegistryObject<Item> TAMAL = item("tamal", () -> new Item(props().food(comida(6, 0.8F).build())));
    public static final RegistryObject<Item> BUNUELO = item("bunuelo", () -> new Item(props().food(comida(4, 0.5F)
            .effect(() -> new MobEffectInstance(MobEffects.DIG_SPEED, 400, 0), 1F).build())));
    public static final RegistryObject<Item> PAVO_NAVIDENO = item("pavo_navideno", () -> new Item(props().stacksTo(16).food(comida(12, 1.0F).meat()
            .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 200, 0), 1F)
            .effect(() -> new MobEffectInstance(MobEffects.ABSORPTION, 1200, 1), 1F).build())));
    public static final RegistryObject<Item> CHOCOLATE_CALIENTE = item("chocolate_caliente", () -> new Bebida(props().stacksTo(16)
            .food(comida(5, 0.6F).alwaysEat().effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 100, 0), 1F).build())));
    public static final RegistryObject<Item> PONCHE = item("ponche", () -> new Bebida(props().stacksTo(16)
            .food(comida(4, 0.5F).alwaysEat().effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 160, 0), 1F).build())));
    public static final RegistryObject<Item> ROSCA = item("rosca_reyes", () -> new Rosca(props().stacksTo(16).food(comida(8, 0.8F)
            .effect(() -> new MobEffectInstance(MobEffects.LUCK, 2400, 0), 1F).build())));
    public static final RegistryObject<Item> UVAS = item("uvas", () -> new Uvas(props().food(comida(1, 0.1F).fast().alwaysEat().build())));
    public static final RegistryObject<Item> CHAMPURRADO = item("champurrado", () -> new Bebida(props().stacksTo(16)
            .food(comida(6, 0.7F).alwaysEat().effect(() -> new MobEffectInstance(MobEffects.ABSORPTION, 600, 0), 1F).build())));

    // ------------------------------------------------------------------ regalos y posadas

    /** Ya no se da en ningún lado (los regalos son cajas que se ponen y se abren); sigue registrado para los mundos que lo tenían:
     *  en el inventario se convierte solo en una caja de regalo envuelta. No sale en la pestaña creativa. */
    public static final RegistryObject<Item> REGALO_MISTERIOSO = ITEMS.register("regalo_misterioso", () -> new RegaloMisterioso(props().stacksTo(16)
            .rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> PINATA = item("pinata", () -> new PinataItem(props().stacksTo(4)));
    public static final RegistryObject<Item> PALO_PINATA = item("palo_pinata", () -> new Item(props().stacksTo(1)));
    public static final RegistryObject<Item> VENDA = item("venda", () -> new Venda(props().stacksTo(1)));
    public static final RegistryObject<Item> BENGALA = item("bengala", () -> new Bengala(props().stacksTo(16)));
    /** En el cortapiedras se vuelve cualquier bloque de decoración. */
    public static final RegistryObject<Item> CAJA_ADORNOS = item("caja_adornos", () -> new Item(props()));

    public static final RegistryObject<Block> CAJA_REGALO = BLOCKS.register("caja_regalo", () -> new CajaRegalo(BlockBehaviour.Properties.of()
            .strength(0.4F).sound(SoundType.WOOL).noOcclusion()));
    public static final RegistryObject<Item> CAJA_REGALO_ITEM = item("caja_regalo", () -> new CajaRegaloItem(CAJA_REGALO.get(), props().stacksTo(1)));
    public static final RegistryObject<Block> CALENDARIO = BLOCKS.register("calendario_adviento", () -> new Calendario(BlockBehaviour.Properties.of()
            .strength(1.0F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> 6)));
    public static final RegistryObject<Item> CALENDARIO_ITEM = item("calendario_adviento", () -> new BlockItem(CALENDARIO.get(), props()));

    public static final RegistryObject<Block> BUZON = BLOCKS.register("buzon_santa", () -> new Buzon(BlockBehaviour.Properties.of()
            .strength(1.5F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> BUZON_ITEM = item("buzon_santa", () -> new BlockItem(BUZON.get(), props()));
    public static final RegistryObject<Block> LETRERO_PINOS = BLOCKS.register("letrero_pinos", () -> new com.navidad.bloque.LetreroPinos(
            BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Item> LETRERO_PINOS_ITEM = item("letrero_pinos", () -> new BlockItem(LETRERO_PINOS.get(), props()));
    public static final RegistryObject<BlockEntityType<com.navidad.bloque.LetreroPinosBE>> LETRERO_PINOS_BE = BES.register("letrero_pinos",
            () -> BlockEntityType.Builder.of(com.navidad.bloque.LetreroPinosBE::new, LETRERO_PINOS.get()).build(null));

    public static final RegistryObject<BlockEntityType<CajaRegaloBE>> CAJA_REGALO_BE = BES.register("caja_regalo",
            () -> BlockEntityType.Builder.of(CajaRegaloBE::new, CAJA_REGALO.get()).build(null));

    public static final RegistryObject<EntityType<Pinata>> PINATA_ENT = ENTITIES.register("pinata", () -> EntityType.Builder.<Pinata>of(Pinata::new,
            MobCategory.MISC).sized(1.2F, 1.7F).clientTrackingRange(10).build("navidad:pinata"));

    // ------------------------------------------------------------------ tu árbol para decorar, sus adornos y el libro

    public static final RegistryObject<Block> PINO_NAVIDAD = BLOCKS.register("pino_navidad", () -> new com.navidad.arbol.PinoNavidad(
            BlockBehaviour.Properties.of().strength(0.6F).sound(SoundType.AZALEA_LEAVES).noOcclusion().pushReaction(
                    net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> PINO_NAVIDAD_ITEM = item("pino_navidad", () -> new com.navidad.arbol.PinoItem(PINO_NAVIDAD.get(),
            props().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<com.navidad.arbol.PinoBE>> PINO_NAVIDAD_BE = BES.register("pino_navidad",
            () -> BlockEntityType.Builder.of(com.navidad.arbol.PinoBE::new, PINO_NAVIDAD.get()).build(null));
    // ------------------------------------------------------------------ la caja de música navideña (toca los villancicos de caja)
    public static final RegistryObject<Block> CAJA_MUSICA = BLOCKS.register("caja_musica", () -> new com.navidad.musica.CajaMusica(
            BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Item> CAJA_MUSICA_ITEM = item("caja_musica", () -> new com.navidad.musica.CajaMusicaItem(CAJA_MUSICA.get(),
            props().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<BlockEntityType<com.navidad.musica.CajaMusicaBE>> CAJA_MUSICA_BE = BES.register("caja_musica",
            () -> BlockEntityType.Builder.of(com.navidad.musica.CajaMusicaBE::new, CAJA_MUSICA.get()).build(null));
    public static final RegistryObject<Item> LIBRO = item("libro_navidad", () -> new com.navidad.libro.LibroItem(props().stacksTo(1)
            .rarity(Rarity.UNCOMMON)));
    /** Los adornos para colgar (uno por cada uno de {@link com.navidad.arbol.Adornos#TODOS}). */
    public static final java.util.Map<String, RegistryObject<Item>> ADORNOS = new java.util.LinkedHashMap<>();

    static {
        for (com.navidad.arbol.Adornos.Def d : com.navidad.arbol.Adornos.TODOS.values()) {
            int pila = d.tipo() == com.navidad.arbol.Adornos.Tipo.PUNTA ? 1 : 16;
            Rarity rz = switch (d.rareza()) {
                case EPICO -> Rarity.EPIC;
                case RARO -> Rarity.RARE;
                case BONITO -> Rarity.UNCOMMON;
                default -> Rarity.COMMON;
            };
            ADORNOS.put(d.id(), item(d.id(), () -> new com.navidad.arbol.AdornoItem(props().stacksTo(pila).rarity(rz), d.id())));
        }
    }

    // ------------------------------------------------------------------ el lanzanieves y su tanque

    public static final RegistryObject<Item> LANZANIEVES = item("lanzanieves", () -> new com.navidad.nieve.Lanzanieves(props().stacksTo(1)
            .rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> TANQUE_NIEVE = item("tanque_nieve", () -> new com.navidad.nieve.TanqueNieve(props().stacksTo(1)));
    public static final RegistryObject<EntityType<com.navidad.nieve.BolaGigante>> BOLA_GIGANTE = ENTITIES.register("bola_gigante",
            () -> EntityType.Builder.<com.navidad.nieve.BolaGigante>of(com.navidad.nieve.BolaGigante::new, MobCategory.MISC).sized(0.7F, 0.7F)
                    .clientTrackingRange(8).updateInterval(5).build("navidad:bola_gigante"));
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<com.navidad.nieve.TanqueMenu>> TANQUE_MENU = MENUS.register(
            "tanque", () -> net.minecraftforge.common.extensions.IForgeMenuType.create((id, inv, buf) -> new com.navidad.nieve.TanqueMenu(id, inv,
                    buf.readByte())));

    // ------------------------------------------------------------------ el cascanueces guardián

    public static final RegistryObject<EntityType<com.navidad.entidad.Cascanueces>> CASCANUECES = ENTITIES.register("cascanueces",
            () -> EntityType.Builder.<com.navidad.entidad.Cascanueces>of(com.navidad.entidad.Cascanueces::new, MobCategory.MISC).sized(0.55F, 1.95F)
                    .clientTrackingRange(10).build("navidad:cascanueces"));
    public static final RegistryObject<Item> CASCANUECES_ITEM = item("cascanueces_guardian", () -> new com.navidad.objeto.CascanuecesItem(props()
            .stacksTo(4).rarity(Rarity.UNCOMMON)));

    // ------------------------------------------------------------------ ropa (se pone encima con el vestuario del Core)

    public static final RegistryObject<Item> GORRO_SANTA = item("gorro_santa", () -> new Ropa(props().stacksTo(1), "gorro_santa"));
    public static final RegistryObject<Item> GORRO_DUENDE = item("gorro_duende", () -> new Ropa(props().stacksTo(1), "gorro_duende"));
    public static final RegistryObject<Item> CUERNOS_RENO = item("cuernos_reno", () -> new Ropa(props().stacksTo(1), "cuernos_reno"));
    public static final RegistryObject<Item> SUETER_RENO = item("sueter_reno", () -> new Ropa(props().stacksTo(1), "sueter_reno"));
    public static final RegistryObject<Item> SUETER_PINOS = item("sueter_pinos", () -> new Ropa(props().stacksTo(1), "sueter_pinos"));
    public static final RegistryObject<Item> SUETER_COPOS = item("sueter_copos", () -> new Ropa(props().stacksTo(1), "sueter_copos"));
    public static final RegistryObject<Item> TRAJE_SANTA = item("traje_santa", () -> new Ropa(props().stacksTo(1).rarity(Rarity.RARE), "traje_santa"));
    public static final RegistryObject<Item> PATINES = item("patines", () -> new Ropa(props().stacksTo(1), "patines"));
    public static final RegistryObject<Item> BUFANDA = item("bufanda", () -> new Ropa(props().stacksTo(1), "bufanda"));
    public static final RegistryObject<Item> OREJERAS = item("orejeras", () -> new Ropa(props().stacksTo(1), "orejeras"));

    // ------------------------------------------------------------------ discos (villancicos de dominio público en caja de música)

    public static final RegistryObject<Item> DISCO_CAMPANAS = item("disco_campanas", () -> new RecordItem(1, JINGLE_BELLS, props().stacksTo(1)
            .rarity(Rarity.RARE), Musica.LARGO_CAMPANAS));
    public static final RegistryObject<Item> DISCO_NAVIDAD = item("disco_navidad", () -> new RecordItem(2, WE_WISH, props().stacksTo(1)
            .rarity(Rarity.RARE), Musica.LARGO_NAVIDAD));
    public static final RegistryObject<Item> DISCO_NOCHE_PAZ = item("disco_noche_paz", () -> new RecordItem(3, NOCHE_PAZ, props().stacksTo(1)
            .rarity(Rarity.RARE), Musica.LARGO_NOCHE_PAZ));
    public static final RegistryObject<Item> DISCO_ADORNEN = item("disco_adornen", () -> new RecordItem(4, ADORNEN, props().stacksTo(1)
            .rarity(Rarity.RARE), Musica.LARGO_ADORNEN));

    // ------------------------------------------------------------------ criaturas

    public static final RegistryObject<EntityType<MunecoMalvado>> MUNECO_MALVADO = ENTITIES.register("muneco_malvado",
            () -> EntityType.Builder.<MunecoMalvado>of(MunecoMalvado::new, MobCategory.MONSTER).sized(0.8F, 1.8F).clientTrackingRange(10)
                    .build("navidad:muneco_malvado"));
    public static final RegistryObject<EntityType<Reno>> RENO = ENTITIES.register("reno",
            () -> EntityType.Builder.<Reno>of(Reno::new, MobCategory.CREATURE).sized(1.0F, 1.6F).clientTrackingRange(10).build("navidad:reno"));
    public static final RegistryObject<EntityType<HombreJengibre>> HOMBRE_JENGIBRE = ENTITIES.register("hombre_jengibre",
            () -> EntityType.Builder.<HombreJengibre>of(HombreJengibre::new, MobCategory.CREATURE).sized(0.4F, 1.0F).clientTrackingRange(10)
                    .build("navidad:hombre_jengibre"));
    public static final RegistryObject<EntityType<Krampus>> KRAMPUS = ENTITIES.register("krampus",
            () -> EntityType.Builder.<Krampus>of(Krampus::new, MobCategory.MONSTER).sized(2.1F, 4.0F).fireImmune().clientTrackingRange(12)
                    .build("navidad:krampus"));
    /** Los diablitos del Krampus. */
    public static final RegistryObject<EntityType<com.navidad.entidad.Krampusillo>> KRAMPUSILLO = ENTITIES.register("krampusillo",
            () -> EntityType.Builder.<com.navidad.entidad.Krampusillo>of(com.navidad.entidad.Krampusillo::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.1F).clientTrackingRange(10).build("navidad:krampusillo"));
    /** La cadena con gancho (del Krampus y la de su botín). */
    public static final RegistryObject<EntityType<com.navidad.entidad.GanchoCadena>> GANCHO_CADENA = ENTITIES.register("gancho_cadena",
            () -> EntityType.Builder.<com.navidad.entidad.GanchoCadena>of(com.navidad.entidad.GanchoCadena::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).build("navidad:gancho_cadena"));
    /** Las huellas de pezuña de la Noche del Krampus. */
    public static final RegistryObject<EntityType<com.navidad.entidad.HuellaKrampus>> HUELLA_KRAMPUS = ENTITIES.register("huella_krampus",
            () -> EntityType.Builder.<com.navidad.entidad.HuellaKrampus>of(com.navidad.entidad.HuellaKrampus::new, MobCategory.MISC)
                    .sized(0.5F, 0.05F).clientTrackingRange(6).updateInterval(100).noSave().build("navidad:huella_krampus"));

    /** La mascota: el pingüino. */
    public static final RegistryObject<EntityType<com.navidad.entidad.Pinguino>> PINGUINO = ENTITIES.register("pinguino",
            () -> EntityType.Builder.<com.navidad.entidad.Pinguino>of(com.navidad.entidad.Pinguino::new, MobCategory.CREATURE).sized(0.55F, 0.95F)
                    .clientTrackingRange(10).build("navidad:pinguino"));
    /** El búho nival: duerme de día y de noche vuela; el tuyo es tu vigía. */
    public static final RegistryObject<EntityType<com.navidad.entidad.Buho>> BUHO = ENTITIES.register("buho",
            () -> EntityType.Builder.<com.navidad.entidad.Buho>of(com.navidad.entidad.Buho::new, MobCategory.CREATURE).sized(0.55F, 0.85F)
                    .clientTrackingRange(10).build("navidad:buho"));
    /** La foca bebé de las playas nevadas: aplaude si le das pescado. */
    public static final RegistryObject<EntityType<com.navidad.entidad.Foca>> FOCA = ENTITIES.register("foca",
            () -> EntityType.Builder.<com.navidad.entidad.Foca>of(com.navidad.entidad.Foca::new, MobCategory.CREATURE).sized(0.7F, 0.6F)
                    .clientTrackingRange(10).build("navidad:foca"));
    /** La otra mascota: el renito de nariz roja. */
    public static final RegistryObject<EntityType<com.navidad.entidad.Renito>> RENITO = ENTITIES.register("renito",
            () -> EntityType.Builder.<com.navidad.entidad.Renito>of(com.navidad.entidad.Renito::new, MobCategory.CREATURE).sized(0.6F, 0.9F)
                    .clientTrackingRange(10).build("navidad:renito"));
    /** El duende que se roba regalos de tu árbol. */
    public static final RegistryObject<EntityType<com.navidad.entidad.DuendeLadron>> DUENDE_LADRON = ENTITIES.register("duende_ladron",
            () -> EntityType.Builder.<com.navidad.entidad.DuendeLadron>of(com.navidad.entidad.DuendeLadron::new, MobCategory.MISC)
                    .sized(0.45F, 1.15F).clientTrackingRange(10).build("navidad:duende_ladron"));
    public static final RegistryObject<EntityType<TrineoSanta>> TRINEO = ENTITIES.register("trineo_santa",
            () -> EntityType.Builder.<TrineoSanta>of(TrineoSanta::new, MobCategory.MISC).sized(3F, 2F).clientTrackingRange(20).updateInterval(2)
                    .build("navidad:trineo_santa"));
    /** Los regalos que suelta Santa, con paracaídas. */
    public static final RegistryObject<EntityType<com.navidad.entidad.RegaloCayendo>> REGALO_CAYENDO = ENTITIES.register("regalo_cayendo",
            () -> EntityType.Builder.<com.navidad.entidad.RegaloCayendo>of(com.navidad.entidad.RegaloCayendo::new, MobCategory.MISC)
                    .sized(0.7F, 0.7F).clientTrackingRange(10).updateInterval(2).build("navidad:regalo_cayendo"));

    // ------------------------------------------------------------------ invierno: trineo de madera

    public static final RegistryObject<EntityType<TrineoMadera>> TRINEO_MADERA = ENTITIES.register("trineo_madera",
            () -> EntityType.Builder.<TrineoMadera>of(TrineoMadera::new, MobCategory.MISC).sized(1.1F, 0.45F).clientTrackingRange(10)
                    .build("navidad:trineo_madera"));
    public static final RegistryObject<Item> TRINEO_MADERA_ITEM = item("trineo_madera", () -> new TrineoMaderaItem(props().stacksTo(1)));

    public static final RegistryObject<Item> CAMPANA_KRAMPUS = item("campana_krampus", () -> new CampanaKrampus(props().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> CUERNO_KRAMPUS = item("cuerno_krampus", () -> new Item(props().stacksTo(16).rarity(Rarity.EPIC)));
    // el botín del Krampus y lo de su guarida
    public static final RegistryObject<Item> CADENA_KRAMPUS = item("cadena_krampus", () -> new com.navidad.objeto.CadenaKrampus(props()
            .rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> VARA_ABEDUL = item("vara_abedul", () -> new com.navidad.objeto.VaraAbedul(props().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> MASCARA_KRAMPUS = item("mascara_krampus", () -> new com.navidad.objeto.MascaraKrampus(props()
            .stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SACO_KRAMPUS = item("saco_krampus", () -> new com.navidad.objeto.SacoKrampusItem(props()
            .stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> CAMPANITA_SANTA = item("campanita_santa", () -> new com.navidad.objeto.CampanitaSanta(props()
            .stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Block> FAROL_NOCHEBUENA = BLOCKS.register("farol_nochebuena", () -> new com.navidad.bloque.FarolNochebuena(
            BlockBehaviour.Properties.of().strength(1.5F).sound(net.minecraft.world.level.block.SoundType.LANTERN).noOcclusion()));
    public static final RegistryObject<Item> FAROL_NOCHEBUENA_ITEM = item("farol_nochebuena", () -> new BlockItem(ModRegistry.FAROL_NOCHEBUENA.get(),
            props()));
    public static final RegistryObject<Block> ALTAR_KRAMPUS = BLOCKS.register("altar_krampus", () -> new com.navidad.bloque.AltarKrampus(
            BlockBehaviour.Properties.of().strength(6F, 1200F).sound(net.minecraft.world.level.block.SoundType.POLISHED_DEEPSLATE).noOcclusion()
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> ALTAR_KRAMPUS_ITEM = item("altar_krampus", () -> new BlockItem(ModRegistry.ALTAR_KRAMPUS.get(),
            props().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> HUEVO_MUNECO = item("huevo_muneco_malvado", () -> new ForgeSpawnEggItem(MUNECO_MALVADO, 0xF0F4FA, 0xC81E2A, props()));
    public static final RegistryObject<Item> HUEVO_RENO = item("huevo_reno", () -> new ForgeSpawnEggItem(RENO, 0x8C603A, 0xE4D6BA, props()));
    public static final RegistryObject<Item> HUEVO_JENGIBRE = item("huevo_hombre_jengibre", () -> new ForgeSpawnEggItem(HOMBRE_JENGIBRE, 0xB8743A, 0xF6F6F2, props()));
    public static final RegistryObject<Item> HUEVO_KRAMPUS = item("huevo_krampus", () -> new ForgeSpawnEggItem(KRAMPUS, 0x34261F, 0xFFBE28, props()));
    public static final RegistryObject<Item> HUEVO_KRAMPUSILLO = item("huevo_krampusillo", () -> new ForgeSpawnEggItem(ModRegistry.KRAMPUSILLO,
            0x58301F, 0xFFDE28, props()));
    public static final RegistryObject<Item> HUEVO_RENITO = item("huevo_renito", () -> new ForgeSpawnEggItem(RENITO, 0xA6744A, 0xEC2830, props()));
    public static final RegistryObject<Item> HUEVO_PINGUINO = item("huevo_pinguino", () -> new ForgeSpawnEggItem(PINGUINO, 0x1A1C26, 0xF69424, props()));
    public static final RegistryObject<Item> HUEVO_BUHO = item("huevo_buho", () -> new ForgeSpawnEggItem(BUHO, 0xF2F4F8, 0xFCD628, props()));
    public static final RegistryObject<Item> HUEVO_FOCA = item("huevo_foca", () -> new ForgeSpawnEggItem(FOCA, 0xF8F8F2, 0x1C1C24, props()));

    // ------------------------------------------------------------------ la pestaña

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("cosas", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.navidad.cosas"))
            .icon(() -> new ItemStack(CAJA_REGALO_ITEM.get()))
            .displayItems((p, out) -> ORDEN.forEach(r -> out.accept(r.get()))).build());

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        BES.register(bus);
        TABS.register(bus);
        FEATURES.register(bus);
        MENUS.register(bus);
    }
}
