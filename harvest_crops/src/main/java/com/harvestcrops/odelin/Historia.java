package com.harvestcrops.odelin;

import com.axeliscore.data.PlayerStore;
import com.axeliscore.data.WorldStore;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.Dialogs;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.economia.Dinero;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.net.MsgGrito;
import com.harvestcrops.oleada.Oleadas;
import com.harvestcrops.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.UUID;

/**
 * La historia con Odelín (como un modo campaña): cuándo llega, qué dice y qué regala en cada paso. Cada jugador lleva su paso:
 * <ol start="0">
 *     <li>nada todavía: cuenta lo que siembra; a los 5 cultivos (o si ya tiene granja) llega Odelín corriendo;</li>
 *     <li>ya le dio la campana: falta ponerla;</li>
 *     <li>puso la campana: la primera oleada llega pronto;</li>
 *     <li>ganó la primera: le da monedas y le pide que compre un arma;</li>
 *     <li>compró: le regala un espantapájaros para que lo ponga;</li>
 *     <li>puso una defensa: ya sabe todo (lo que sigue: el Rey Cuervo);</li>
 *     <li>derrotó al Rey Cuervo;</li>
 *     <li>terminó una temporada.</li>
 * </ol>
 */
public final class Historia {
    private static final String M = HarvestCrops.MODID;
    public static final ResourceLocation PIEL = Ids.rl(M, "textures/entity/odelin.png");
    public static final int NADA = 0, LLEGO = 1, CAMPANA = 2, PRIMERA = 3, ARMA = 4, DEFENSA = 5, JEFE = 6, TEMPORADA = 7;
    /** Cultivos que hay que sembrar para que llegue. */
    public static final int SIEMBRA = 5;
    private static final int CONSEJOS = 12, CHISTES = 8, ESPERA_PRIMERA = 2 * 60 * 20;

    private static int reloj;

    private Historia() {
    }

    // ------------------------------------------------------------------ datos

    public static int paso(ServerPlayer p) {
        return Nbt.i(Dinero.datos(p), "historia");
    }

    private static void paso(ServerPlayer p, int n) {
        Dinero.datos(p).putInt("historia", n);
        PlayerStore.save(p, M);
        HarvestCrops.LOGGER.info("HARVEST_HISTORIA {} paso {}", p.getGameProfile().getName(), n);
    }

    private static CompoundTag mundo(MinecraftServer s) {
        return Nbt.c(WorldStore.get(s, M).global(), "odelin");
    }

    private static void guardarMundo(MinecraftServer s, CompoundTag d) {
        WorldStore w = WorldStore.get(s, M);
        w.global().put("odelin", d);
        w.dirty();
    }

    /** ¿Es el Odelín de este mundo? (solo hay uno) */
    static boolean esElOdelin(ServerLevel l, Odelin o) {
        CompoundTag d = mundo(l.getServer());
        if (!Nbt.hasUuid(d, "uuid")) {
            Nbt.putUuid(d, "uuid", o.getUUID());
            guardarMundo(l.getServer(), d);
            return true;
        }
        return Nbt.uuid(d, "uuid").equals(o.getUUID());
    }

    /** El Odelín del mundo, si está cargado cerca de algo. */
    public static Odelin buscar(MinecraftServer s) {
        CompoundTag d = mundo(s);
        if (!Nbt.hasUuid(d, "uuid")) {
            return null;
        }
        UUID id = Nbt.uuid(d, "uuid");
        for (ServerLevel l : s.getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e instanceof Odelin o && o.isAlive()) {
                return o;
            }
        }
        return null;
    }

    private static Component nombre() {
        return Component.translatable(M + ".odelin.nombre");
    }

    private static Component t(String clave, Object... args) {
        return Component.translatable(M + "." + clave, args);
    }

    private static SoundEvent sonido(String id) {
        return SoundEvent.createVariableRangeEvent(Ids.parse(id));
    }

    /** El "jmm" de aldeano con el que habla Odelín. */
    static void voz(Entity o, boolean contento) {
        o.level().playSound(null, o.getX(), o.getY(), o.getZ(), sonido(contento ? "minecraft:entity.villager.yes" : "minecraft:entity.villager.ambient"),
                SoundSource.NEUTRAL, 1.2F, 0.95F + o.level().getRandom().nextFloat() * 0.15F);
    }

    // ------------------------------------------------------------------ gritos (el globo con su cara, abajo)

    /** Le grita algo a un jugador (sale su cara y el texto abajo de la pantalla, y se oye su voz). */
    static void gritarA(ServerPlayer p, Entity o, String clave, boolean contento) {
        HarvestCrops.NET.toPlayer(p, new MsgGrito(M + "." + clave, ""));
        if (o != null) {
            voz(o, contento);
        }
    }

    /** Le grita a los de una granja (y a los que estén cerca). */
    static void gritar(ServerLevel l, Granja g, Entity o, String clave, boolean contento) {
        java.util.Set<ServerPlayer> a = new java.util.HashSet<>(Granjas.miembros(l.getServer(), g));
        a.addAll(Granjas.enZona(l, g, 32));
        for (ServerPlayer p : a) {
            HarvestCrops.NET.toPlayer(p, new MsgGrito(M + "." + clave, ""));
        }
        if (o != null) {
            voz(o, contento);
        }
    }

    // ------------------------------------------------------------------ cuándo llega

    /** Alguien sembró algo (lo llama el evento de poner bloques). */
    public static void sembro(ServerPlayer p, ServerLevel l, BlockPos pos, BlockState st) {
        if (!Granjas.esCultivo(st) || paso(p) != NADA || Nbt.b(Dinero.datos(p), "odelin_viene")) {
            return;
        }
        CompoundTag d = Dinero.datos(p);
        int n = Nbt.i(d, "sembrados") + 1;
        d.putInt("sembrados", n);
        if (n >= SIEMBRA) {
            llamar(p);
        }
        PlayerStore.save(p, M);
    }

    /** Cada tanto: si ya tiene granja pero no conoce a Odelín, también llega. */
    public static void tick(MinecraftServer s) {
        if (++reloj % 100 != 0) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (paso(p) == NADA && !Nbt.b(Dinero.datos(p), "odelin_viene") && Granjas.valido(p) && granjaDe(p) != null) {
                llamar(p);
            }
        }
    }

    /** La granja de la que es este jugador (o null). */
    static Granja granjaDe(ServerPlayer p) {
        for (Granja g : Granjas.todas(Plat.server(p))) {
            if (g.miembros.contains(p.getUUID())) {
                return g;
            }
        }
        return null;
    }

    /** Odelín viene corriendo (se oye un aldeano y aparece a unos bloques). */
    public static Odelin llamar(ServerPlayer p) {
        ServerLevel l = (ServerLevel) p.level();
        Dinero.datos(p).putBoolean("odelin_viene", true);
        PlayerStore.save(p, M);
        Odelin o = buscar(l.getServer());
        if (o == null || o.level() != l || o.distanceToSqr(p) > 80 * 80) {
            if (o != null) {
                o.discard();
            }
            o = Plat.create(ModRegistry.ODELIN.get(), l);
            if (o == null) {
                return null;
            }
            BlockPos donde = lejos(l, p);
            o.moveTo(donde.getX() + 0.5, donde.getY(), donde.getZ() + 0.5, 0, 0);
            l.addFreshEntity(o);
            CompoundTag d = mundo(l.getServer());
            Nbt.putUuid(d, "uuid", o.getUUID());
            guardarMundo(l.getServer(), d);
        }
        o.llegar(p);
        voz(o, false);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), sonido("minecraft:entity.villager.ambient"), SoundSource.NEUTRAL, 0.9F, 1.1F);
        HarvestCrops.LOGGER.info("HARVEST_HISTORIA odelin llega con {}", p.getGameProfile().getName());
        return o;
    }

    /** Un lugar en tierra firme a 14-18 bloques, para que se le vea llegar corriendo. */
    private static BlockPos lejos(ServerLevel l, ServerPlayer p) {
        for (int intento = 0; intento < 16; intento++) {
            double a = l.getRandom().nextDouble() * Math.PI * 2, d = 14 + l.getRandom().nextDouble() * 4;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pie = new BlockPos(x, y, z);
            if (Math.abs(y - p.getBlockY()) <= 4 && l.getBlockState(pie.below()).getFluidState().isEmpty() && l.getBlockState(pie).isAir()
                    && l.getBlockState(pie.above()).isAir()) {
                return pie;
            }
        }
        return p.blockPosition().offset(3, 0, 3);
    }

    // ------------------------------------------------------------------ lo que dice

    /** Llegó: se presenta, cuenta lo de los cuervos y regala la campana y la resortera. */
    static void saludo(ServerPlayer p, Odelin o) {
        Granja g = granjaDe(p);
        if (g != null) {
            // ya tenía granja (la puso antes de conocerlo)
            o.granja(g);
            Dialogs.show(p, nombre(), PIEL, t("odelin.ya_tiene"), List.of(t("odelin.r.gracias")), c -> {
            });
            paso(p, Math.max(paso(p), g.temporadas > 0 || g.oleada > 1 ? DEFENSA : CAMPANA));
            return;
        }
        Dialogs.show(p, nombre(), PIEL, t("odelin.hola"), List.of(t("odelin.r.cuervos"), t("odelin.r.quien")), c -> {
            Component antes = c == 1 ? t("odelin.soy") : t("odelin.si_cuervos");
            Dialogs.show(p, nombre(), PIEL, antes, List.of(t("odelin.r.y_ahora")), c2 -> {
                regalarCampana(p, o);
                Dialogs.show(p, nombre(), PIEL, t("odelin.campana"), List.of(t("odelin.r.va"), t("odelin.r.miedo")), c3 -> {
                    if (c3 == 1) {
                        gritarA(p, o, "odelin.grito.yo_tambien", false);
                    } else {
                        gritarA(p, o, "odelin.grito.pon_campana", true);
                    }
                });
            });
        });
    }

    private static void regalarCampana(ServerPlayer p, Odelin o) {
        if (paso(p) >= LLEGO) {
            return;
        }
        Plat.give(p, new ItemStack(ModRegistry.CAMPANA_ITEM.get()));
        if (!Nbt.b(Dinero.datos(p), "tiene_tirachinas_dada")) {
            Dinero.datos(p).putBoolean("tiene_tirachinas_dada", true);
            Plat.give(p, new ItemStack(ModRegistry.get(com.harvestcrops.arma.ArmasGranja.TIRACHINAS.id.getPath())));
        }
        o.playAction("point", 40);
        paso(p, LLEGO);
    }

    /** Le hablan (clic derecho): qué hacer ahora, un chiste o nada. */
    static void hablar(ServerPlayer p, Odelin o) {
        int paso = paso(p);
        if (paso == NADA) {
            o.llegar(p);
            return;
        }
        if (paso == LLEGO && !tieneCampana(p) && granjaDe(p) == null) {
            // la perdió: otra
            Plat.give(p, new ItemStack(ModRegistry.CAMPANA_ITEM.get()));
        }
        Component que = t("odelin.ahora." + Math.min(paso, TEMPORADA));
        Dialogs.show(p, nombre(), PIEL, que, List.of(t("odelin.r.consejo"), t("odelin.r.chiste"), t("odelin.r.nada")), c -> {
            if (c == 0) {
                Dialogs.show(p, nombre(), PIEL, t("odelin.consejo." + (1 + p.getRandom().nextInt(CONSEJOS))), List.of(t("odelin.r.gracias")), x -> {
                });
            } else if (c == 1) {
                o.playAction("laugh", 50);
                voz(o, true);
                Dialogs.show(p, nombre(), PIEL, t("odelin.chiste." + (1 + p.getRandom().nextInt(CHISTES))), List.of(t("odelin.r.jaja")), x -> {
                });
            }
        });
    }

    private static boolean tieneCampana(ServerPlayer p) {
        for (ItemStack st : Plat.mainAndOffhand(p.getInventory())) {
            if (st.getItem() == ModRegistry.CAMPANA_ITEM.get()) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ lo que pasa en la granja (lo avisan Granjas, la tienda...)

    /** Pusieron una campana (granja nueva). */
    public static void granjaNueva(ServerLevel l, Granja g, ServerPlayer p) {
        if (p == null) {
            return;
        }
        Odelin o = buscar(l.getServer());
        if (o != null) {
            o.granja(g);
        }
        if (paso(p) <= LLEGO) {
            paso(p, CAMPANA);
            // la primera vez no hay que esperar tanto: ¡que empiece la acción!
            g.primeraVez = true;
            gritarA(p, o, "odelin.grito.campana_puesta", true);
        }
    }

    /** La calma acaba de empezar (la temporada o tras una oleada): la primera vez es corta. */
    public static int calmaPrimera(Granja g, int normal) {
        if (g.primeraVez && !HarvestCrops.PRUEBA) {
            g.primeraVez = false;
            return Math.min(normal, ESPERA_PRIMERA);
        }
        return normal;
    }

    /** Empieza una oleada. */
    public static void oleadaEmpieza(ServerLevel l, Granja g) {
        Odelin o = suyo(l, g);
        if (o == null) {
            return;
        }
        o.playAction("hurt", 20);
        gritar(l, g, o, Oleadas.esJefe(g.oleada) ? "odelin.grito.jefe" : "odelin.grito.atacan." + (1 + l.getRandom().nextInt(4)), false);
    }

    /** Un consejo durante la oleada (desde su escondite). */
    static void consejo(ServerLevel l, Granja g, Odelin o) {
        boolean poco = g.cultivosInicio > 0 && g.cultivos.size() < g.cultivosInicio / 2;
        String clave = poco ? "odelin.grito.quedan_pocos" : "odelin.grito.consejo." + (1 + l.getRandom().nextInt(8));
        gritar(l, g, o, clave, false);
    }

    /** Terminó una oleada (ganada o perdida). */
    public static void oleadaTermina(ServerLevel l, Granja g, boolean gano, boolean temporadaCompleta, int cual) {
        Odelin o = suyo(l, g);
        if (o != null) {
            if (gano) {
                o.fiesta(temporadaCompleta || Oleadas.esJefe(cual));
            } else {
                o.playAction("sad", 80);
            }
        }
        if (!gano) {
            gritar(l, g, o, "odelin.grito.perdimos", false);
            return;
        }
        boolean jefe = Oleadas.esJefe(cual);
        for (ServerPlayer p : Granjas.miembros(l.getServer(), g)) {
            int paso = paso(p);
            if (temporadaCompleta && paso < TEMPORADA) {
                paso(p, TEMPORADA);
                Dinero.sumar(p, 300, "odelin");
                Dialogs.show(p, nombre(), PIEL, t("odelin.temporada"), List.of(t("odelin.r.gracias")), c -> {
                });
            } else if (jefe && paso < JEFE) {
                paso(p, JEFE);
                Dinero.sumar(p, 200, "odelin");
                Dialogs.show(p, nombre(), PIEL, t("odelin.rey_derrotado"), List.of(t("odelin.r.jaja")), c -> {
                });
            } else if (paso == CAMPANA) {
                paso(p, PRIMERA);
                Dinero.sumar(p, 60, "odelin");
                Dialogs.show(p, nombre(), PIEL, t("odelin.primera"), List.of(t("odelin.r.va")), c -> {
                });
            } else {
                gritarA(p, null, "odelin.grito.ganamos." + (1 + l.getRandom().nextInt(4)), true);
            }
        }
        if (o != null) {
            voz(o, true);
        }
    }

    /** Empieza la calma antes de una oleada de jefe: Odelín avisa (con miedo). */
    public static void antesDelJefe(ServerLevel l, Granja g) {
        Odelin o = suyo(l, g);
        gritar(l, g, o, g.oleada >= 10 ? "odelin.grito.antes_final" : "odelin.grito.antes_rey", false);
        if (o != null) {
            o.playAction("shake_head", 60);
        }
        for (ServerPlayer p : Granjas.enZona(l, g, 16)) {
            Plat.give(p, new ItemStack(Items.BREAD, 3));
        }
    }

    /** Compró un arma en la campana. */
    public static void compro(ServerPlayer p) {
        if (paso(p) != PRIMERA) {
            return;
        }
        paso(p, ARMA);
        Odelin o = buscar(Plat.server(p));
        Plat.give(p, new ItemStack(ModRegistry.get(com.harvestcrops.defensa.Defensa.ESPANTAPAJAROS.id)));
        gritarA(p, o != null && o.distanceToSqr(p) < 64 * 64 ? o : null, "odelin.grito.compro", true);
    }

    /** Puso una defensa en su granja. */
    public static void pusoDefensa(ServerPlayer p) {
        if (paso(p) != ARMA) {
            return;
        }
        paso(p, DEFENSA);
        Odelin o = buscar(Plat.server(p));
        gritarA(p, o != null && o.distanceToSqr(p) < 64 * 64 ? o : null, "odelin.grito.defensa", true);
    }

    /** El Odelín de esta granja (si está cargado). */
    private static Odelin suyo(ServerLevel l, Granja g) {
        Odelin o = buscar(l.getServer());
        return o != null && o.level() == l && g.id.equals(o.miGranja() == null ? null : o.miGranja().id) ? o : null;
    }
}
