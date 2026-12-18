package com.spiritlings.espiritu;

import com.axeliscore.combat.Combate;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Efectos;
import com.axeliscore.fx.Fx;
import com.axeliscore.luz.Luces;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.spiritlings.Spiritlings;
import com.spiritlings.registry.ModRegistry;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * Los espiritines de cada jugador (servidor). Se guardan con el jugador ({@code PlayerStore} del Core) y el cliente recibe la copia
 * para su ventana y su HUD:
 * <ul>
 *     <li>{@code activo}: el elemento del que lo acompaña ("" = ninguno) y {@code fuera}: si está afuera o guardado.</li>
 *     <li>Por elemento: {@code fuego.tiene}, {@code fuego.lazo} (puntos de lazo), {@code fuego.evo} (ya evolucionó) y
 *     {@code fuego.nombre} (si el jugador le puso uno) y {@code fuego.objeto} (lo que lleva en la manita).</li>
 *     <li>{@code cd} y {@code cdMax}: hasta cuándo espera el truco.</li>
 *     <li>{@code farol}, {@code farol.x/y/z} y {@code farol.mundo}: dónde está su farol (el hogar donde descansan los demás).</li>
 * </ul>
 * El nivel sale del lazo ({@link #nivel(int)}): de 1 a 20; en el 10 evoluciona ({@code fuego.evo}) y en el 20 llega a su forma
 * final ({@code fuego.mayor}).
 */
public final class Espiritus {
    public static final String M = Spiritlings.MODID;
    public static final String PANTALLA = M + ":espiritu", TRUCO = M + ":truco", LLAMAR = M + ":llamar", ELEGIR = M + ":elegir", NOMBRE = M + ":nombre";
    public static final int NIVEL_EVO = 10, NIVEL_MAX = 20;
    private static final Map<UUID, Espiritin> FUERA = new HashMap<>();
    private static final Map<UUID, Integer> MUERTES = new HashMap<>();
    private static final Map<UUID, Vec3> ALTURA = new HashMap<>();
    private static final java.util.Set<UUID> CAYENDO = new java.util.HashSet<>();
    private static final Map<UUID, Long> SOPLO = new HashMap<>();
    /** Cuándo se bajó cada jugador de su espiritín (para que la caída de recién bajado tampoco cuente). */
    static final Map<UUID, Long> BAJADO = new HashMap<>();
    private static int reloj;
    /** Opciones (config/spiritlings.json): cuánto tarda en volver el truco, cuánto lazo da una golosina y si hay ayudas de siempre. */
    private static int esperaTruco = 30, esperaTrucoEvo = 20, esperaTrucoMayor = 15, lazoGolosina = 25, segundosEtapa = 40;
    private static boolean ayudas = true, vueltas = true;

    /** ¿De vez en cuando se da una vuelta por delante de su dueño? (opción) */
    public static boolean vueltas() {
        return vueltas;
    }

    /** Cuántos ticks tarda en crecer cada etapa de lo plantado en una maceta, después de regarlo (opción). */
    public static int ticksPorEtapa() {
        return Math.max(20, segundosEtapa * 20);
    }

    /** Lee las opciones (al arrancar el mod). */
    public static void opciones() {
        com.axeliscore.data.Config c = com.axeliscore.data.Config.of(M);
        esperaTruco = c.num("espera_truco", 30, 1, 600, "Segundos que tarda en volver el truco de un espiritín (cría)");
        esperaTrucoEvo = c.num("espera_truco_evolucionado", 20, 1, 600, "Segundos que tarda en volver el truco de un espiritín evolucionado");
        esperaTrucoMayor = c.num("espera_truco_forma_final", 15, 1, 600, "Segundos que tarda en volver el truco de un espiritín en su forma final");
        lazoGolosina = c.num("lazo_por_golosina", 25, 1, 500, "Puntos de lazo que da una golosina de espíritu");
        segundosEtapa = c.num("segundos_por_etapa_en_maceta", 40, 1, 3600, "Segundos que tarda en crecer cada etapa del espiritín en la maceta, después de regarlo");
        ayudas = c.bool("ayudas", true, "Si los espiritines dan su ayuda de siempre (luz, respirar bajo el agua, picar rápido...)");
        vueltas = c.bool("vueltas_por_delante", true, "Si de vez en cuando el espiritín se da una vuelta por delante de ti para que lo veas");
        c.save();
    }
    /** (Pruebas) Cuántos han nacido, evolucionado y hecho su truco. */
    public static int nacidos, evolucionados, trucos, jardinCrecio, frenadas, salvadas, desmayos;

    private Espiritus() {
    }

    // ------------------------------------------------------------------ lectura

    public static CompoundTag datos(ServerPlayer p) {
        return PlayerStore.of(p, M);
    }

    /** Lazo que hace falta en total para llegar a ese nivel (el 1 es gratis; cada nivel pide 10 más que el anterior). */
    public static int total(int nivel) {
        int s = 0;
        for (int k = 1; k < nivel; k++) {
            s += 20 + 10 * k;
        }
        return s;
    }

    public static int nivel(int lazo) {
        int n = 1;
        while (n < NIVEL_MAX && lazo >= total(n + 1)) {
            n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ cada espiritín es uno (puedes tener dos de fuego)
    /**
     * Cuántos espiritines puede tener un jugador. Cada uno tiene su id: el primero de cada elemento se llama como el elemento
     * ("fuego") y los demás llevan un número ("fuego2", "fuego3"); así los datos de antes siguen sirviendo. Todo lo suyo se guarda
     * con su id adelante ("fuego2.lazo", "fuego2.nombre"...). La lista de los que tiene va en "lista" (separados por comas).
     */
    public static final int MAX = 8;

    /** El elemento de un id ("fuego2" → fuego). */
    public static Elemento elementoDe(String id) {
        return id == null ? null : Elemento.de(id.replaceAll("[0-9]+$", ""));
    }

    /** El número de un id ("fuego2" → 2, "fuego" → 1). */
    public static int numero(String id) {
        String n = id == null ? "" : id.replaceAll("^[a-z_]+", "");
        return n.isEmpty() ? 1 : Integer.parseInt(n);
    }

    /** Los espiritines que tiene ese jugador, en el orden en que nacieron. */
    public static java.util.List<String> lista(ServerPlayer p) {
        return lista(datos(p));
    }

    public static java.util.List<String> lista(CompoundTag t) {
        java.util.List<String> l = new java.util.ArrayList<>();
        String s = Nbt.s(t, "lista");
        if (s.isEmpty()) {
            // datos de antes (uno por elemento): se arma la lista con los que tenía
            for (Elemento e : Elemento.values()) {
                if (Nbt.b(t, e.id + ".tiene")) {
                    l.add(e.id);
                }
            }
            return l;
        }
        for (String x : s.split(",")) {
            if (!x.isEmpty() && elementoDe(x) != null) {
                l.add(x);
            }
        }
        return l;
    }

    private static void guardarLista(ServerPlayer p, java.util.List<String> l) {
        datos(p).putString("lista", String.join(",", l));
    }

    /** El id para un espiritín nuevo de ese elemento ("fuego", o "fuego2" si ya hay uno...). */
    public static String nuevoId(ServerPlayer p, Elemento e) {
        java.util.List<String> l = lista(p);
        if (!l.contains(e.id)) {
            return e.id;
        }
        for (int n = 2;; n++) {
            if (!l.contains(e.id + n)) {
                return e.id + n;
            }
        }
    }

    /** El id del que te acompaña ahora (null si ninguno). */
    public static String activoId(ServerPlayer p) {
        String id = Nbt.s(datos(p), "activo");
        return id.isEmpty() || elementoDe(id) == null ? null : id;
    }

    /** El elemento del que te acompaña ahora. */
    public static Elemento activo(ServerPlayer p) {
        return elementoDe(activoId(p));
    }

    /** ¿Tiene ese espiritín (por id)? */
    public static boolean tiene(ServerPlayer p, String id) {
        return id != null && lista(p).contains(id);
    }

    /** ¿Tiene alguno de ese elemento? */
    public static boolean tiene(ServerPlayer p, Elemento e) {
        for (String id : lista(p)) {
            if (elementoDe(id) == e) {
                return true;
            }
        }
        return false;
    }

    public static boolean evolucionado(ServerPlayer p, String id) {
        return Nbt.b(datos(p), id + ".evo");
    }

    /** La forma de ese espiritín: 0 cría, 1 evolucionado (nivel 10), 2 forma final (nivel 20). */
    public static int forma(ServerPlayer p, String id) {
        CompoundTag t = datos(p);
        return Nbt.b(t, id + ".mayor") ? 2 : Nbt.b(t, id + ".evo") ? 1 : 0;
    }

    /** La luz que da según su forma (los que no alumbran, como la sombra, nunca). */
    private static int luz(Elemento e, int forma) {
        return e.luz == 0 ? 0 : Math.min(15, e.luz + forma * 2 + (forma > 0 ? 1 : 0));
    }

    public static int nivel(ServerPlayer p, String id) {
        return nivel(Nbt.i(datos(p), id + ".lazo"));
    }

    /** El espiritín que este jugador tiene afuera ahora (null si está guardado o no tiene). */
    public static Espiritin afuera(ServerPlayer p) {
        Espiritin e = FUERA.get(p.getUUID());
        return e != null && !e.isRemoved() ? e : null;
    }

    /** ¿Esa criatura es la que el jugador tiene afuera? (las demás se van solas) */
    public static boolean es(ServerPlayer p, Espiritin e) {
        return FUERA.get(p.getUUID()) == e;
    }

    public static Component nombre(ServerPlayer p, String id) {
        return nombre(datos(p), id);
    }

    /** Su nombre: el que le pusiste, o el de fábrica (con su número si hay otro igual: «Chispita 2»). */
    public static Component nombre(CompoundTag t, String id) {
        String n = Nbt.s(t, id + ".nombre");
        Elemento e = elementoDe(id);
        if (!n.isEmpty() || e == null) {
            return Component.literal(n.isEmpty() ? id : n);
        }
        int k = numero(id);
        return k > 1 ? Component.translatable(e.nombre()).append(" " + k) : Component.translatable(e.nombre());
    }

    /** Lo que ese espiritín lleva en la manita (vacío si nada). Se guarda con el jugador, entero (con su nombre y encantamientos). */
    public static ItemStack objeto(ServerPlayer p, String id) {
        net.minecraft.nbt.Tag t = datos(p).get(id + ".objeto");
        return t == null ? ItemStack.EMPTY : com.axeliscore.plat.Ser.item(t);
    }

    /** Le pone (o le quita, con vacío) lo que lleva en la manita. */
    public static void objeto(ServerPlayer p, Espiritin ent, ItemStack nuevo) {
        String k = ent.ident() + ".objeto";
        if (nuevo.isEmpty()) {
            datos(p).remove(k);
        } else {
            datos(p).put(k, com.axeliscore.plat.Ser.item(nuevo));
        }
        ent.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, nuevo.copy());
        PlayerStore.save(p, M);
    }

    /** Las monturas que lleva ese espiritín: [la tuya, la de un amigo] (vacías si no). Se guardan con el jugador, por elemento. */
    public static ItemStack[] monturas(ServerPlayer p, String id) {
        ItemStack[] m = new ItemStack[2];
        for (int i = 0; i < 2; i++) {
            net.minecraft.nbt.Tag t = datos(p).get(id + ".montura" + (i + 1));
            m[i] = t == null ? ItemStack.EMPTY : com.axeliscore.plat.Ser.item(t);
        }
        return m;
    }

    /**
     * La hora del día (0..23999: 0 amanece, 6000 mediodía, 18000 medianoche). En 26.x el día lo lleva el reloj de la dimensión (el
     * tiempo de juego sigue corriendo aunque pongas /time set), así que se lee de ahí.
     */
    public static long hora(net.minecraft.world.level.Level l) {
        //#if MC >= 26.1
        //$$ return Math.floorMod(l.getDefaultClockTime(), 24000L);
        //#else
        return Math.floorMod(l.getDayTime(), 24000L);
        //#endif
    }

    /** Cuáles monturas lleva, como lo ve el juego: 1 = la tuya, 2 = la de un amigo (se pueden sumar). */
    public static int bitsMonturas(ServerPlayer p, String id) {
        ItemStack[] m = monturas(p, id);
        return (m[0].isEmpty() ? 0 : 1) | (m[1].isEmpty() ? 0 : 2);
    }

    /** Le pone (o le quita, con vacío) sus monturas: se guardan y se ven en él al momento. */
    public static void monturas(ServerPlayer p, Espiritin ent, ItemStack tuya, ItemStack amigo) {
        ItemStack[] nuevas = {tuya, amigo};
        int antes = ent.monturas();
        for (int i = 0; i < 2; i++) {
            String k = ent.ident() + ".montura" + (i + 1);
            if (nuevas[i].isEmpty()) {
                datos(p).remove(k);
            } else {
                datos(p).put(k, com.axeliscore.plat.Ser.item(nuevas[i]));
            }
        }
        PlayerStore.save(p, M);
        int ahora = (tuya.isEmpty() ? 0 : 1) | (amigo.isEmpty() ? 0 : 2);
        ent.monturas(ahora);
        if ((ahora & ~antes) != 0) {
            // se la acaban de poner: suena a cuero y se pone contento
            Combate.sonido(ent.level(), ent.position(), "minecraft:entity.horse.saddle", 1F, 1F);
            ent.playAction("happy");
            Espiritus.voz(ent, 1.05F);
            logro(p, "montura");
        }
    }

    // ------------------------------------------------------------------ nacer, llamar, guardar, elegir

    /**
     * El elemento que le toca a una semilla nueva de ese jugador: al azar (puede repetir uno que ya tenga; el secreto sale cinco veces
     * menos, y los que todavía no tiene, un poco más). null si ya tiene el máximo ({@link #MAX}).
     */
    public static Elemento azar(ServerPlayer p, net.minecraft.util.RandomSource r) {
        if (lista(p).size() >= MAX) {
            return null;
        }
        java.util.List<Elemento> bolsa = new java.util.ArrayList<>();
        for (Elemento e : Elemento.values()) {
            for (int k = e.secreto() ? 1 : tiene(p, e) ? 4 : 6; k > 0; k--) {
                bolsa.add(e);
            }
        }
        return bolsa.get(r.nextInt(bolsa.size()));
    }

    public static boolean nacer(ServerPlayer p, Elemento e, Vec3 donde) {
        return nacer(p, e, donde, null);
    }

    /**
     * Nace un espiritín. Si viene de una maceta, nace en dos tiempos (ver {@link Espiritin#nacimiento}): la maceta se carga de luz
     * un momento y luego se abre de golpe; el anuncio ({@link #anunciarNacimiento}) sale en ese instante.
     */
    public static boolean nacer(ServerPlayer p, Elemento e, Vec3 donde, net.minecraft.core.BlockPos maceta) {
        java.util.List<String> l = lista(p);
        if (l.size() >= MAX) {
            return false;
        }
        // si ya tenías a otro afuera, se va a descansar (solo sale uno a la vez): se avisa en el chat dónde encontrarlo
        Espiritin antes = FUERA.get(p.getUUID());
        if (antes != null && !antes.isRemoved()) {
            Plat.msg(p, Component.translatable("spiritlings.nacer.guardado", nombre(p, antes.ident()), Component.translatable(e.nombre()))
                    .withStyle(net.minecraft.ChatFormatting.GOLD), false);
        }
        String id = nuevoId(p, e);
        CompoundTag t = datos(p);
        // (por si quedó algo de uno viejo con ese id)
        for (String k : new java.util.ArrayList<>(t.getAllKeys())) {
            if (k.startsWith(id + ".")) {
                t.remove(k);
            }
        }
        l.add(id);
        guardarLista(p, l);
        t.putBoolean(id + ".tiene", true);
        t.putInt(id + ".lazo", 0);
        t.putString(id + ".actitud", "defensivo");
        t.putString("activo", id);
        t.putBoolean("fuera", true);
        PlayerStore.save(p, M);
        quitar(p, false);
        Espiritin ent = poner(p, id, donde);
        if (ent != null && maceta != null) {
            ent.nacimiento(maceta);
        } else {
            if (ent != null) {
                ent.playAction("happy");
                ent.quedarse(30);
                ent.alFrente(110);
            }
            anunciarNacimiento(p, e, donde);
        }
        logro(p, "amigo");
        if (e.secreto()) {
            logro(p, "secreto");
        }
        boolean todos = true;
        for (Elemento x : Elemento.values()) {
            todos &= x.secreto() || tiene(p, x);
        }
        if (todos) {
            logro(p, "cinco");
        }
        nacidos++;
        Spiritlings.LOGGER.info("SP_NACE {} {} {}", p.getGameProfile().getName(), e.id, id);
        return true;
    }

    /** El momento en que nace: estallido de luz, sonido, su nombre en grande y (la primera vez) unos consejos. */
    public static void anunciarNacimiento(ServerPlayer p, Elemento e, Vec3 donde) {
        ServerLevel l = (ServerLevel) p.level();
        Efectos.lanzar(l, M + ":nacer_" + e.id, donde, new Vec3(0, 1, 0), 1.25F);
        Combate.sonido(l, donde, M + ":nacer", 1.4F, 1F);
        Combate.sonido(l, donde, "minecraft:block.amethyst_block.break", 1F, 0.8F);
        Combate.sonido(l, donde, "minecraft:item.totem.use", 0.45F, 1.5F);
        Luces.punto(l, donde, 15, 40);
        Fx.flash(p, 0x55000000 | (e.color & 0xFFFFFF), 8);
        Fx.rayosCerca(l, donde, 16, 0xFF000000 | e.color, 30);
        Fx.titleAxelis(p, Component.translatable(e.nombre()), Component.translatable("spiritlings.nacio", Component.translatable(e.clave())), e.color);
        Fx.toastAxelis(p, new ItemStack(ModRegistry.SEMILLA.get()), Component.translatable("spiritlings.aviso.nuevo", Component.translatable(e.nombre())),
                Component.translatable("spiritlings.aviso.teclas"), e.color);
        CompoundTag t = datos(p);
        if (!Nbt.b(t, "consejos")) {
            // la primera vez, cuatro consejos en el chat (lo que no se adivina solo)
            t.putBoolean("consejos", true);
            PlayerStore.save(p, M);
            for (int k = 1; k <= 4; k++) {
                Plat.msg(p, Component.translatable("spiritlings.consejo." + k).withStyle(net.minecraft.ChatFormatting.GRAY), false);
            }
        }
    }

    private static Espiritin poner(ServerPlayer p, String id, Vec3 donde) {
        ServerLevel l = (ServerLevel) p.level();
        Espiritin ent = crear(p, id, l);
        if (ent == null) {
            return null;
        }
        ent.setPos(donde.x, donde.y, donde.z);
        ent.salud(desmayado(p, id) ? 1F : Nbt.f(datos(p), id + ".vida"));
        FUERA.put(p.getUUID(), ent);
        l.addFreshEntity(ent);
        Luces.entidad(ent, luz(elementoDe(id), forma(p, id)));
        return ent;
    }

    /** Arma la criatura de ese espiritín (sin ponerla en el mundo): su forma, nombre, lo que lleva y sus monturas. */
    static Espiritin crear(ServerPlayer p, String id, ServerLevel l) {
        Espiritin ent = Plat.create(ModRegistry.ESPIRITIN.get(), l);
        if (ent == null) {
            return null;
        }
        Elemento e = elementoDe(id);
        ent.ident(id);
        ent.setVariant(e.variante(forma(p, id)));
        ent.dueno(p.getUUID());
        ent.setCustomName(nombre(p, id));
        ent.setLeftHanded(false);
        ent.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, objeto(p, id));
        ent.monturas(bitsMonturas(p, id));
        ent.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0F);
        CompoundTag t = datos(p);
        Vec3 ancla = Nbt.has(t, id + ".ancla.x") ? new Vec3(Nbt.d(t, id + ".ancla.x"), Nbt.d(t, id + ".ancla.y"), Nbt.d(t, id + ".ancla.z")) : null;
        ent.ordenes(Nbt.i(t, id + ".orden"), actitud(t, id), ancla);
        return ent;
    }

    /** Su actitud guardada (de fábrica, defensivo). */
    public static int actitud(CompoundTag t, String id) {
        String a = Nbt.s(t, id + ".actitud");
        return a.equals("pacifico") ? Espiritin.PACIFICO : a.equals("agresivo") ? Espiritin.AGRESIVO : Espiritin.DEFENSIVO;
    }

    /** Guarda las órdenes que tiene ahora ese espiritín (para que las recuerde la próxima vez que salga). */
    public static void ordenGuardada(ServerPlayer p, Espiritin ent) {
        CompoundTag t = datos(p);
        String id = ent.ident();
        t.putInt(id + ".orden", ent.orden());
        t.putString(id + ".actitud", ent.actitud() == Espiritin.PACIFICO ? "pacifico" : ent.actitud() == Espiritin.AGRESIVO ? "agresivo" : "defensivo");
        if (ent.orden() != Espiritin.SIGUE) {
            t.putDouble(id + ".ancla.x", ent.getX());
            t.putDouble(id + ".ancla.y", ent.getY());
            t.putDouble(id + ".ancla.z", ent.getZ());
        }
        PlayerStore.save(p, M);
    }

    private static void quitar(ServerPlayer p, boolean conHumo) {
        Espiritin ent = FUERA.remove(p.getUUID());
        if (ent != null && !ent.isRemoved()) {
            ent.vaciarMaceta();
            if (!ent.desmayado()) {
                guardarVida(p, ent);
            }
            if (conHumo) {
                Efectos.lanzar((ServerLevel) ent.level(), M + ":guardar", ent.position().add(0, 0.3, 0));
            }
            Luces.quitar(ent);
            ent.discard();
        }
    }

    private static Vec3 juntoA(ServerPlayer p) {
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        return p.position().add(-Mth.cos(yaw) * 0.8, p.getBbHeight() * 0.72, -Mth.sin(yaw) * 0.8);
    }

    /** Llamarlo o guardarlo (tecla o botón de la ventana). */
    public static void alternar(ServerPlayer p) {
        String e = activoId(p);
        if (e == null) {
            Plat.msg(p, Component.translatable("spiritlings.sin_espiritu"), true);
            return;
        }
        if (desmayado(p, e)) {
            // desmayado no se le puede llamar (y la orden no se guarda: así, ya recuperado, sale al primer llamado)
            Plat.msg(p, Component.translatable("spiritlings.desmayado.espera", nombre(p, e), desmayoFalta(p, e)), true);
            return;
        }
        CompoundTag t = datos(p);
        boolean fuera = !Nbt.b(t, "fuera");
        t.putBoolean("fuera", fuera);
        PlayerStore.save(p, M);
        if (fuera) {
            llegar(p, e);
        } else {
            Combate.sonido(p.level(), p.position(), M + ":guardar", 0.9F, 1F);
            quitar(p, true);
        }
    }

    private static void llegar(ServerPlayer p, String id) {
        quitar(p, false);
        Vec3 donde = juntoA(p);
        Espiritin ent = poner(p, id, donde);
        if (ent != null) {
            ent.playAction("nacer");
            ent.alFrente(60);
            Efectos.lanzar((ServerLevel) p.level(), M + ":llamar_" + elementoDe(id).id, donde);
            Combate.sonido(p.level(), donde, M + ":llamar", 0.9F, 1F);
            voz(ent, 1F);
        }
    }

    /** Cambiar de compañero (desde la ventana): solo entre los que ya tiene. */
    public static void elegir(ServerPlayer p, Elemento e) {
        elegir(p, e == null ? null : e.id);
    }

    public static void elegir(ServerPlayer p, String e) {
        if (e == null || !tiene(p, e) || e.equals(activoId(p))) {
            return;
        }
        Espiritin viejo = afuera(p);
        if (viejo != null && viejo.evolucionando()) {
            return;
        }
        CompoundTag t = datos(p);
        t.putString("activo", e);
        t.putBoolean("fuera", true);
        PlayerStore.save(p, M);
        if (viejo != null) {
            Efectos.lanzar((ServerLevel) viejo.level(), M + ":guardar", viejo.position().add(0, 0.3, 0));
        }
        llegar(p, e);
    }

    /** Ponerle nombre (hasta 16 letras; vacío = el de fábrica). */
    public static void nombrar(ServerPlayer p, String e, String nombre) {
        if (e == null || !tiene(p, e)) {
            return;
        }
        String n = nombre == null ? "" : nombre.strip();
        if (n.length() > 16) {
            n = n.substring(0, 16);
        }
        datos(p).putString(e + ".nombre", n);
        PlayerStore.save(p, M);
        Espiritin ent = afuera(p);
        if (ent != null && ent.ident().equals(e)) {
            ent.setCustomName(nombre(p, e));
        }
    }

    /**
     * Le da un logro (una sola vez; se apunta con el jugador para no repetir). Se otorga con el comando del juego, que es igual en
     * todas las versiones.
     */
    public static void logro(ServerPlayer p, String id) {
        CompoundTag t = datos(p);
        if (Nbt.b(t, "logro." + id)) {
            return;
        }
        t.putBoolean("logro." + id, true);
        PlayerStore.save(p, M);
        MinecraftServer s = ((ServerLevel) p.level()).getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                "advancement grant " + p.getScoreboardName() + " only " + M + ":spiritlings/" + id);
    }

    // ------------------------------------------------------------------ lazo, niveles y evolución

    /** Suma lazo al compañero de ahora. Avisa al subir de nivel y, al llegar al 10, evoluciona. */
    public static void lazo(ServerPlayer p, int cuanto) {
        String e = activoId(p);
        if (e != null) {
            lazo(p, e, cuanto);
        }
    }

    /** Suma lazo a ese espiritín (el que acompaña o uno que descansa en el farol). */
    public static void lazo(ServerPlayer p, String id, int cuanto) {
        if (id == null || cuanto <= 0 || !tiene(p, id)) {
            return;
        }
        Elemento e = elementoDe(id);
        CompoundTag t = datos(p);
        int antes = Nbt.i(t, id + ".lazo"), despues = Math.min(total(NIVEL_MAX), antes + cuanto);
        if (despues == antes) {
            return;
        }
        t.putInt(id + ".lazo", despues);
        int n0 = nivel(antes), n1 = nivel(despues);
        Espiritin ent = id.equals(activoId(p)) ? afuera(p) : descansando(p, id);
        boolean reposo = ent != null && ent.descansando();
        if (n1 > n0) {
            Vec3 donde = ent != null ? ent.position() : p.position().add(0, 1, 0);
            Combate.sonido(p.level(), donde, M + ":nivel", 1F, 1F);
            Efectos.lanzar((ServerLevel) p.level(), M + ":nivel", donde);
            Fx.toastAxelis(p, new ItemStack(ModRegistry.GOLOSINA.get()), Component.translatable("spiritlings.aviso.nivel", nombre(p, id), n1),
                    Component.translatable(n1 == NIVEL_MAX ? "spiritlings.aviso.nivel_max" : "spiritlings.aviso.nivel_sub"), e.color);
            if (ent != null && !ent.evolucionando() && !reposo) {
                ent.alHombro();
                ent.alFrente(50);
                ent.playAction("happy");
            }
            Habilidades.aprendio(p, id, n0, n1);
            int meta = n1 >= NIVEL_MAX ? 2 : n1 >= NIVEL_EVO ? 1 : 0, tenia = forma(p, id);
            if (meta > tenia) {
                t.putBoolean(id + ".evo", true);
                if (meta == 2) {
                    t.putBoolean(id + ".mayor", true);
                }
                if (ent != null && !reposo) {
                    ent.evolucionar();
                } else {
                    // guardado o descansando en el farol: evoluciona sin la escena
                    if (ent != null) {
                        ent.setVariant(e.variante(meta));
                        Efectos.lanzar((ServerLevel) ent.level(), M + ":evolucion_" + e.id, ent.position().add(0, 0.4, 0), new Vec3(0, 1, 0), meta == 2 ? 1.5F : 1F);
                        Combate.sonido(ent.level(), ent.position(), M + ":evolucion", 1.2F, 1F);
                    }
                    Fx.toastAxelis(p, new ItemStack(ModRegistry.SEMILLA.get()), Component.translatable("spiritlings.evoluciono", nombre(p, id)),
                            Component.translatable(meta == 2 ? "spiritlings.forma_final.sub" : "spiritlings.evoluciono.sub"), e.color);
                    logro(p, "evolucion");
                    if (meta == 2) {
                        logro(p, "maximo");
                    }
                    evolucionados += meta - tenia;
                }
            }
        }
        PlayerStore.save(p, M);
    }

    /** (La criatura avisa) Terminó de evolucionar: el estallido, el sonido y el título. La forma final es más grande todavía. */
    static void evoluciono(ServerPlayer p, Espiritin ent) {
        Elemento e = ent.elemento();
        boolean fin = ent.mayor();
        ServerLevel l = (ServerLevel) ent.level();
        Vec3 donde = ent.position().add(0, 0.4, 0);
        Efectos.lanzar(l, M + ":evolucion_" + e.id, donde, new Vec3(0, 1, 0), fin ? 1.7F : 1F);
        Combate.sonido(l, donde, M + ":evolucion", 1.4F, fin ? 0.8F : 1F);
        Combate.sonido(l, donde, "minecraft:ui.toast.challenge_complete", 0.7F, fin ? 1F : 1.2F);
        Luces.punto(l, donde, 15, fin ? 60 : 40);
        Luces.entidad(ent, luz(e, ent.forma()));
        Fx.flash(p, fin ? 0x77FFFFFF : 0x55FFFFFF, fin ? 16 : 12);
        Fx.rayosCerca(l, donde, 24, 0xFF000000 | e.color, fin ? 60 : 40);
        if (fin) {
            // ya es grande: se puede montar
            Plat.msg(p, Component.translatable("spiritlings.montar.ayuda").withStyle(net.minecraft.ChatFormatting.GOLD), false);
            Combate.sonido(l, donde, "minecraft:entity.lightning_bolt.thunder", 0.5F, 1.6F);
            Efectos.lanzar(l, M + ":forma_final", donde);
        }
        Fx.titleAxelis(p, nombre(p, ent.ident()), Component.translatable(fin ? "spiritlings.forma_final.sub" : "spiritlings.evoluciono.sub"), e.color);
        logro(p, fin ? "maximo" : "evolucion");
        evolucionados++;
        Spiritlings.LOGGER.info("SP_EVOLUCIONA {} {} forma {}", p.getGameProfile().getName(), e.id, ent.forma());
    }

    /** Darle una golosina: mucho lazo de un bocado. */
    public static void golosina(ServerPlayer p, Espiritin ent, ItemStack st) {
        if (nivel(p, ent.ident()) >= NIVEL_MAX) {
            Plat.msg(p, Component.translatable("spiritlings.lleno", nombre(p, ent.ident())), true);
            return;
        }
        if (!p.isCreative()) {
            st.shrink(1);
        }
        ent.playAction("happy");
        Combate.sonido(ent.level(), ent.position(), "minecraft:entity.generic.eat", 0.8F, 1.5F);
        Combate.particulas(ent.level(), "heart", ent.position().add(0, 0.7, 0), 5, 0.3, 0.25, 0.3, 0.02);
        voz(ent, 1.2F);
        logro(p, "golosina");
        lazo(p, lazoGolosina);
    }

    /** Su vocecita: más aguda de cría, y cada elemento con su tono. */
    public static void voz(Espiritin ent, float tono) {
        float base = (ent.mayor() ? 0.8F : ent.evolucionado() ? 0.95F : 1.25F) + ent.elemento().ordinal() * 0.05F;
        Combate.sonido(ent.level(), ent.position(), M + ":voz", 0.7F, base * tono);
    }

    // ------------------------------------------------------------------ las camas: cada uno descansa en la suya

    /** Los que están descansando en su cama ahora (por jugador y por id). */
    private static final Map<UUID, Map<String, Espiritin>> REPOSO = new HashMap<>();

    private static String mundo(net.minecraft.world.level.Level l) {
        return String.valueOf(l.dimension());
    }

    /** La cama de ese espiritín (null si no tiene). */
    public static BlockPos cama(ServerPlayer p, String id) {
        CompoundTag t = datos(p);
        return Nbt.has(t, id + ".cama.x") ? new BlockPos(Nbt.i(t, id + ".cama.x"), Nbt.i(t, id + ".cama.y"), Nbt.i(t, id + ".cama.z")) : null;
    }

    private static boolean camaAqui(ServerPlayer p, String id) {
        return mundo(p.level()).equals(Nbt.s(datos(p), id + ".cama.mundo"));
    }

    private static void quitarCama(ServerPlayer p, String id) {
        CompoundTag t = datos(p);
        for (String k : new String[]{".cama.x", ".cama.y", ".cama.z", ".cama.mundo"}) {
            t.remove(id + k);
        }
    }

    /**
     * Le dieron clic a una cama de espíritu: ahora es la cama del que te acompaña (si era de otro de los tuyos, ese se queda sin
     * cama). La cama toma su color.
     */
    public static void asignarCama(ServerPlayer p, BlockPos pos) {
        String id = activoId(p);
        Espiritin ent = afuera(p);
        if (id == null || ent == null) {
            Plat.msg(p, Component.translatable("spiritlings.cama.sin"), true);
            return;
        }
        for (String otro : lista(p)) {
            if (!otro.equals(id) && pos.equals(cama(p, otro)) && camaAqui(p, otro)) {
                quitarCama(p, otro);
            }
        }
        BlockPos vieja = cama(p, id);
        ServerLevel l = (ServerLevel) p.level();
        if (vieja != null && camaAqui(p, id) && !vieja.equals(pos) && l.isLoaded(vieja)
                && l.getBlockState(vieja).getBlock() instanceof com.spiritlings.bloque.CamaBlock) {
            // su cama de antes queda libre (sin color)
            l.setBlock(vieja, l.getBlockState(vieja).setValue(com.spiritlings.bloque.CamaBlock.ELEMENTO, 0).setValue(com.spiritlings.bloque.CamaBlock.TALLA, 0), 3);
        }
        CompoundTag t = datos(p);
        t.putInt(id + ".cama.x", pos.getX());
        t.putInt(id + ".cama.y", pos.getY());
        t.putInt(id + ".cama.z", pos.getZ());
        t.putString(id + ".cama.mundo", mundo(l));
        PlayerStore.save(p, M);
        Elemento e = elementoDe(id);
        l.setBlock(pos, l.getBlockState(pos).setValue(com.spiritlings.bloque.CamaBlock.ELEMENTO, e.ordinal() + 1)
                .setValue(com.spiritlings.bloque.CamaBlock.TALLA, Mth.clamp(forma(p, id), 0, 2)), 3);
        Vec3 c = Vec3.atCenterOf(pos);
        Efectos.lanzar(l, M + ":llamar_" + e.id, c);
        Combate.sonido(l, c, "minecraft:block.wool.place", 1F, 0.8F);
        Combate.sonido(l, c, M + ":voz", 0.7F, 1.2F);
        ent.playAction("happy");
        Plat.msg(p, Component.translatable("spiritlings.cama.asignada", nombre(p, id)), true);
        logro(p, "hogar");
    }

    /**
     * La cama crece con su espiritín: si su tamaño no va con su forma (evolucionó), se agranda con un destello y un sonido de tela.
     */
    static void camaASuTalla(ServerLevel l, BlockPos pos, int forma) {
        net.minecraft.world.level.block.state.BlockState st = l.getBlockState(pos);
        int t = Mth.clamp(forma, 0, 2);
        if (!(st.getBlock() instanceof com.spiritlings.bloque.CamaBlock) || st.getValue(com.spiritlings.bloque.CamaBlock.TALLA) == t) {
            return;
        }
        l.setBlock(pos, st.setValue(com.spiritlings.bloque.CamaBlock.TALLA, t), 3);
        Vec3 c = Vec3.atBottomCenterOf(pos).add(0, 0.3, 0);
        int el = st.getValue(com.spiritlings.bloque.CamaBlock.ELEMENTO);
        if (el > 0) {
            Efectos.lanzar(l, M + ":llamar_" + Elemento.values()[el - 1].id, c);
        }
        Combate.sonido(l, c, "minecraft:block.wool.place", 1F, 0.6F);
        Combate.sonido(l, c, "minecraft:block.amethyst_block.chime", 1F, 1.2F);
    }

    /** El que descansa en su cama con ese id (null si no está). */
    public static Espiritin descansando(ServerPlayer p, String id) {
        Map<String, Espiritin> m = REPOSO.get(p.getUUID());
        Espiritin ent = m == null || id == null ? null : m.get(id);
        return ent != null && !ent.isRemoved() ? ent : null;
    }

    /** El primero de ese elemento que descansa (pruebas). */
    public static Espiritin descansando(ServerPlayer p, Elemento e) {
        return descansando(p, e.id);
    }

    /** ¿Esa criatura es una de las que descansan en su cama? (las demás se van solas) */
    public static boolean descansa(Espiritin ent) {
        Map<String, Espiritin> m = ent.dueno() == null ? null : REPOSO.get(ent.dueno());
        return m != null && m.get(ent.ident()) == ent;
    }

    /** Cuántos descansan ahora en sus camas. */
    public static int enElFarol(ServerPlayer p) {
        Map<String, Espiritin> m = REPOSO.get(p.getUUID());
        return m == null ? 0 : m.size();
    }

    private static void quitarJardin(UUID u) {
        Map<String, Espiritin> m = REPOSO.remove(u);
        if (m != null) {
            for (Espiritin ent : m.values()) {
                if (!ent.isRemoved()) {
                    ent.discard();
                }
            }
        }
    }

    /** Cada segundo: los que no lo acompañan y tienen cama descansan en ella (si el jugador anda a menos de 48 bloques). */
    private static void jardin(ServerPlayer p, CompoundTag t, String activo, boolean fuera) {
        ServerLevel l = (ServerLevel) p.level();
        Map<String, Espiritin> m = REPOSO.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        java.util.List<String> todos = lista(p);
        for (String id : todos) {
            Espiritin ent = m.get(id);
            BlockPos pos = cama(p, id);
            boolean conCama = pos != null && camaAqui(p, id);
            if (conCama && l.isLoaded(pos) && !(l.getBlockState(pos).getBlock() instanceof com.spiritlings.bloque.CamaBlock)) {
                // rompieron su cama: se queda sin ella
                quitarCama(p, id);
                PlayerStore.save(p, M);
                conCama = false;
            }
            boolean debe = conCama && !(id.equals(activo) && fuera) && l.isLoaded(pos) && p.distanceToSqr(Vec3.atCenterOf(pos)) < 48 * 48;
            if (conCama && l.isLoaded(pos)) {
                camaASuTalla(l, pos, forma(p, id));
            }
            if (!debe) {
                if (ent != null) {
                    m.remove(id);
                    if (!ent.isRemoved()) {
                        if (!ent.desmayado()) {
                            guardarVida(p, ent);
                        }
                        Efectos.lanzar(l, M + ":guardar", ent.position().add(0, 0.3, 0));
                        ent.discard();
                    }
                }
                continue;
            }
            if (ent == null || ent.isRemoved() || ent.level() != l) {
                ent = crear(p, id, l);
                if (ent == null) {
                    continue;
                }
                Vec3 c = Vec3.atBottomCenterOf(pos);
                ent.setPos(c.x, c.y + 0.6, c.z);
                ent.salud(Nbt.f(t, id + ".vida"));
                m.put(id, ent);
                ent.descansar(pos, 0, 1);
                l.addFreshEntity(ent);
                Efectos.lanzar(l, M + ":llamar_" + elementoDe(id).id, c.add(0, 0.6, 0));
            } else {
                ent.descansar(pos, 0, 1);
            }
        }
        for (String id : new java.util.ArrayList<>(m.keySet())) {
            if (!todos.contains(id)) {
                Espiritin ent = m.remove(id);
                if (ent != null && !ent.isRemoved()) {
                    ent.discard();
                }
            }
        }
        if (ayudas && reloj % 80 == 0) {
            // cada uno que descansa en su cama te da su bendición mientras andes cerca de ella (a 10 bloques)
            for (Espiritin ent : m.values()) {
                if (ent.desmayado() || p.distanceToSqr(ent) > 12 * 12) {
                    continue;
                }
                switch (ent.elemento()) {
                    case FUEGO -> Plat.efecto(p, "minecraft:fire_resistance", 160, 0);
                    case AGUA -> Plat.efecto(p, "minecraft:regeneration", 160, 0);
                    case TIERRA -> Plat.efecto(p, "minecraft:haste", 160, 0);
                    case AIRE -> Plat.efecto(p, "minecraft:speed", 160, 0);
                    case LUZ -> Plat.efecto(p, "minecraft:night_vision", 320, 0);
                    case SOMBRA -> Plat.efecto(p, "minecraft:resistance", 160, 0);
                    default -> {
                    }
                }
            }
        }
        if (reloj % 200 == 0) {
            // los de tierra hacen crecer los cultivos de alrededor de su cama
            for (Espiritin ent : m.values()) {
                if (ent.elemento() != Elemento.TIERRA || ent.hogar() == null) {
                    continue;
                }
                BlockPos pos = ent.hogar();
                java.util.List<BlockPos> verdes = new java.util.ArrayList<>();
                for (BlockPos c : BlockPos.betweenClosed(pos.offset(-6, -1, -6), pos.offset(6, 1, 6))) {
                    if (l.getBlockState(c).getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && !crop.isMaxAge(l.getBlockState(c))) {
                        verdes.add(c.immutable());
                    }
                }
                if (!verdes.isEmpty()) {
                    BlockPos c = verdes.get(p.getRandom().nextInt(verdes.size()));
                    net.minecraft.world.level.block.state.BlockState st = l.getBlockState(c);
                    net.minecraft.world.level.block.CropBlock crop = (net.minecraft.world.level.block.CropBlock) st.getBlock();
                    l.setBlock(c, crop.getStateForAge(Math.min(crop.getMaxAge(), crop.getAge(st) + 1)), 2);
                    Combate.particulas(l, "minecraft:happy_villager", Vec3.atCenterOf(c), 3, 0.25, 0.25, 0.25, 0);
                    jardinCrecio++;
                }
            }
        }
        if (reloj % 1200 == 0) {
            // mientras descansan en su cama, su lazo sigue creciendo
            for (String id : new java.util.ArrayList<>(m.keySet())) {
                lazo(p, id, 1);
            }
        }
    }

    // ------------------------------------------------------------------ vida y desmayos

    /** La vida máxima de ese espiritín: crece con su forma y su nivel. */
    public static float vidaMax(int forma, int nivel) {
        return 16F + nivel * 1.5F + forma * 14F;
    }

    /** Su vida máxima con su elemento (tierra aguanta más, aire menos...). */
    public static float vidaMax(Elemento e, int forma, int nivel) {
        return Math.round(vidaMax(forma, nivel) * e.vida * 2F) / 2F;
    }

    /** Sus números (para su ventana): vida, ataque, defensa y velocidad, que crecen con su nivel y su forma. */
    public static int[] estadisticas(Elemento e, int forma, int nivel) {
        float base = 1F + nivel * 0.06F + forma * 0.25F;
        return new int[]{Math.round(vidaMax(e, forma, nivel)), Math.round(30 * base * e.ataque), Math.round(30 * base * e.defensa),
                Math.round(30 * base * e.velocidad)};
    }

    /** ¿Está desmayado ahora (y todavía no se recupera)? */
    public static boolean desmayado(ServerPlayer p, String id) {
        return id != null && Nbt.l(datos(p), id + ".desmayo") > p.level().getGameTime();
    }

    /** Segundos que le faltan para recuperarse (0 si está bien). */
    public static int desmayoFalta(ServerPlayer p, String id) {
        long falta = Nbt.l(datos(p), id + ".desmayo") - p.level().getGameTime();
        return falta <= 0 ? 0 : (int) ((falta + 19) / 20);
    }

    /** (La criatura avisa) Guarda su vida (al guardarlo o al irse) para que vuelva igual. */
    public static void guardarVida(ServerPlayer p, Espiritin ent) {
        datos(p).putFloat(ent.ident() + ".vida", ent.getHealth());
    }

    /**
     * (La criatura avisa) Se desmayó en una pelea: se va a su cama a dormir (sin cama, solo se guarda) y no se le puede llamar hasta
     * que se recupere (1 minuto en su cama, 3 sin cama). Nunca muere.
     */
    static void desmayo(ServerPlayer p, Espiritin ent) {
        String id = ent.ident();
        CompoundTag t = datos(p);
        boolean conCama = cama(p, id) != null && camaAqui(p, id);
        t.putLong(id + ".desmayo", p.level().getGameTime() + (conCama ? 1200 : 3600));
        t.putFloat(id + ".vida", 0F);
        if (id.equals(activoId(p))) {
            t.putBoolean("fuera", false);
        }
        PlayerStore.save(p, M);
        Plat.msg(p, Component.translatable(conCama ? "spiritlings.desmayo.cama" : "spiritlings.desmayo", nombre(p, id))
                .withStyle(net.minecraft.ChatFormatting.RED), true);
        Spiritlings.LOGGER.info("SP_DESMAYO {} {}", p.getGameProfile().getName(), id);
        desmayos++;
    }

    // ------------------------------------------------------------------ el truco

    /** El jugador pidió el truco (tecla). */
    public static void truco(ServerPlayer p) {
        Elemento e = activo(p);
        Espiritin ent = afuera(p);
        if (e == null || ent == null || ent.evolucionando() || ent.desmayado()) {
            Plat.msg(p, Component.translatable(e == null ? "spiritlings.sin_espiritu" : "spiritlings.guardado"), true);
            return;
        }
        if (p.getVehicle() == ent) {
            // montado: la V ya no es el truco, es atacar hacia donde miras
            Habilidades.montado(ent, p);
            return;
        }
        CompoundTag t = datos(p);
        long ahora = p.level().getGameTime(), hasta = Nbt.l(t, "cd");
        int max = Math.max(1, Nbt.i(t, "cdMax"));
        if (hasta > ahora && hasta - ahora <= max) {
            Plat.msg(p, Component.translatable("spiritlings.truco.espera", (hasta - ahora + 19) / 20), true);
            return;
        }
        int forma = ent.forma();
        int espera = (forma == 2 ? esperaTrucoMayor : forma == 1 ? esperaTrucoEvo : esperaTruco) * 20;
        t.putLong("cd", ahora + espera);
        t.putInt("cdMax", espera);
        ent.alHombro();
        ent.alFrente(45);
        ent.playAction("truco");
        voz(ent, 0.9F);
        Trucos.hacer(p, ent, e, forma);
        trucos++;
        lazo(p, 3);
        PlayerStore.save(p, M);
    }

    // ------------------------------------------------------------------ cada tick

    public static void tick(MinecraftServer s) {
        reloj++;
        Habilidades.tick();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag t = datos(p);
            String id = activoId(p);
            Elemento e = elementoDe(id);
            Espiritin ent = FUERA.get(p.getUUID());
            boolean debe = e != null && Nbt.b(t, "fuera") && p.isAlive() && !p.isSpectator() && !desmayado(p, id);
            if (reloj % 20 == 0) {
                jardin(p, t, id, Nbt.b(t, "fuera"));
            }
            if (reloj % 10 == 0) {
                caidaSinDano(p, ayudas && debe && e == Elemento.AIRE);
            }
            if (!debe) {
                // (si se está desmayando, se deja que termine de caer: él solo se va)
                if (ent != null && (ent.isRemoved() || !ent.desmayado())) {
                    quitar(p, false);
                }
                continue;
            }
            if (ent == null || ent.isRemoved() || ent.level() != p.level()) {
                // no está (acaba de entrar, revivió o cambió de dimensión): aparece junto a él
                if (reloj % 10 == 0) {
                    quitar(p, false);
                    Vec3 donde = juntoA(p);
                    ent = poner(p, id, donde);
                    Efectos.lanzar((ServerLevel) p.level(), M + ":llamar_" + e.id, donde);
                }
                continue;
            }
            if (ayudas) {
                pasivo(p, e, ent.evolucionado(), ent.mayor());
            }
            if (reloj % 20 == 5) {
                // su vida (para la barrita de la pantalla): solo si cambió
                int ahora = Math.round(ent.getHealth()), max = Math.round(ent.getMaxHealth());
                if (Nbt.i(t, "hud.vida") != ahora || Nbt.i(t, "hud.max") != max) {
                    t.putInt("hud.vida", ahora);
                    t.putInt("hud.max", max);
                    PlayerStore.save(p, M);
                }
            }
            if (reloj % 20 == 0) {
                // matar criaturas juntos da lazo
                int muertes = p.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS));
                Integer antes = MUERTES.put(p.getUUID(), muertes);
                if (antes != null && muertes > antes) {
                    lazo(p, Math.min(10, (muertes - antes) * 2));
                }
            }
            if (reloj % 600 == 0) {
                // y también el tiempo juntos
                lazo(p, 1);
            }
        }
        if (reloj % 100 == 0) {
            // los de jugadores que ya salieron se van
            for (Iterator<Map.Entry<UUID, Espiritin>> it = FUERA.entrySet().iterator(); it.hasNext();) {
                Map.Entry<UUID, Espiritin> en = it.next();
                if (s.getPlayerList().getPlayer(en.getKey()) == null) {
                    if (!en.getValue().isRemoved()) {
                        en.getValue().discard();
                    }
                    it.remove();
                    MUERTES.remove(en.getKey());
                    ALTURA.remove(en.getKey());
                    CAYENDO.remove(en.getKey());
                    SOPLO.remove(en.getKey());
                }
            }
            for (UUID u : new java.util.ArrayList<>(REPOSO.keySet())) {
                if (s.getPlayerList().getPlayer(u) == null) {
                    quitarJardin(u);
                }
            }
        }
    }

    /**
     * (1.21 en adelante) Con Soplo a tu lado, el daño de caída vale cero. Se hace con un atributo del jugador (un cambio que no se
     * guarda: se va solo al salir), así no depende de eventos ni de tirones de la conexión. En 1.20.1 lo hace {@link #sinCaida}.
     */
    private static void caidaSinDano(ServerPlayer p, boolean si) {
        //#if MC >= 1.21
        //$$ var a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER);
        //$$ if (a == null) {
        //$$     return;
        //$$ }
        //$$ var id = com.axeliscore.plat.Ids.parse(M + ":soplo");
        //$$ if (si) {
        //$$     a.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, -1.0,
        //$$             net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        //$$ } else {
        //$$     a.removeModifier(id);
        //$$ }
        //#endif
    }

    /** ¿Ese golpe no cuenta? Con Soplo acompañándote, los golpes de caída no te hacen nada. */
    public static boolean sinCaida(net.minecraft.world.entity.LivingEntity quien, net.minecraft.world.damagesource.DamageSource golpe) {
        if ((golpe.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || golpe.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL))
                && (quien.getVehicle() instanceof Espiritin || quien.level().getGameTime() - BAJADO.getOrDefault(quien.getUUID(), -1000L) < 40)) {
            // montado en su espiritín (o recién bajado de él), caer o chocar no le hace daño
            return true;
        }
        if (quien instanceof ServerPlayer p && golpe.is(net.minecraft.tags.DamageTypeTags.IS_FALL)
                && ayudas && activo(p) == Elemento.AIRE && afuera(p) != null) {
            salvadas++;
            return true;
        }
        return false;
    }

    /** La ayuda de siempre mientras está afuera. */
    private static void pasivo(ServerPlayer p, Elemento e, boolean evo, boolean mayor) {
        boolean lento = reloj % 40 == 0;
        switch (e) {
            case FUEGO -> {
                // evolucionado: el fuego y la lava no te queman
                if (lento && evo) {
                    Plat.efecto(p, "minecraft:fire_resistance", 100, 0);
                }
                // forma final: su fuego te da fuerza
                if (lento && mayor) {
                    Plat.efecto(p, "minecraft:strength", 100, 0);
                }
            }
            case AGUA -> {
                if (lento && p.isInWater()) {
                    Plat.efecto(p, "minecraft:water_breathing", 100, 0);
                    if (evo) {
                        Plat.efecto(p, "minecraft:dolphins_grace", 100, 0);
                    }
                    // forma final: en el agua te curas
                    if (mayor) {
                        Plat.efecto(p, "minecraft:regeneration", 100, 0);
                    }
                }
            }
            case TIERRA -> {
                if (lento) {
                    Plat.efecto(p, "minecraft:haste", 100, evo ? 1 : 0);
                    // forma final: además aguantas más
                    if (mayor) {
                        Plat.efecto(p, "minecraft:resistance", 100, 0);
                    }
                }
            }
            case AIRE -> {
                // si vas cayendo rápido te atrapa con un soplo y bajas flotando (agachado caes normal); de daño de caída, nada (sinCaida)
                // (solo en caídas de verdad, de unos 4 bloques o más: un escalón o un brinco no lo despiertan)
                // (en el servidor la velocidad de un jugador no dice nada: se mide cuánto se movió desde el tick anterior)
                Vec3 antes = ALTURA.put(p.getUUID(), p.position());
                if (antes != null && p.getY() - antes.y < -0.72 && p.getY() - antes.y > -12 && !p.onGround() && !p.isFallFlying()
                        && !p.getAbilities().flying && !p.isShiftKeyDown() && !p.isInWater() && !p.isPassenger()
                        && reloj - SOPLO.getOrDefault(p.getUUID(), -100L) >= 55) {
                    // (mientras dura el soplo anterior ya baja flotando: un «bajón» ahí es solo un tirón de la conexión)
                    SOPLO.put(p.getUUID(), (long) reloj);
                    Plat.efecto(p, "minecraft:slow_falling", 60, 0);
                    // el soplo: lo frena de golpe (conserva hacia dónde iba) y de ahí baja despacio
                    p.setDeltaMovement(p.getX() - antes.x, -0.12, p.getZ() - antes.z);
                    if (p.connection != null) {
                        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
                    }
                    Efectos.lanzar((ServerLevel) p.level(), M + ":llamar_aire", p.position(), new Vec3(0, 1, 0), 1.5F);
                    Combate.sonido(p.level(), p.position(), "minecraft:entity.phantom.flap", 0.7F, 1.5F);
                    CAYENDO.add(p.getUUID());
                    frenadas++;
                }
                if (CAYENDO.contains(p.getUUID())) {
                    // desde que lo atrapó y hasta que toque el suelo, la caída no cuenta
                    if (p.onGround() || p.isInWater()) {
                        CAYENDO.remove(p.getUUID());
                    }
                    p.resetFallDistance();
                }
                if (lento && evo) {
                    Plat.efecto(p, "minecraft:jump_boost", 100, mayor ? 1 : 0);
                }
                // forma final: además corres más
                if (lento && mayor) {
                    Plat.efecto(p, "minecraft:speed", 100, 0);
                }
            }
            case LUZ -> {
                if (lento) {
                    BlockPos pos = p.blockPosition();
                    long hora = hora(p.level());
                    boolean oscuro = p.level().getBrightness(LightLayer.SKY, pos) < 6 || hora > 12800 && hora < 23200;
                    if (oscuro) {
                        Plat.efecto(p, "minecraft:night_vision", 320, 0);
                    }
                    if (mayor && p.getHealth() < p.getMaxHealth() * 0.5F) {
                        // forma final: si estás malherido, su luz te cura
                        Plat.efecto(p, "minecraft:regeneration", 100, 0);
                    }
                    if (evo) {
                        // evolucionado: delata a los monstruos de alrededor
                        for (net.minecraft.world.entity.LivingEntity m : p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                                p.getBoundingBox().inflate(10), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                            Plat.efecto(m, "minecraft:glowing", 60, 0);
                        }
                    }
                }
            }
            case SOMBRA -> {
                // agachado nadie te ve; evolucionado, además de noche corres más
                if (p.isShiftKeyDown() && reloj % 10 == 0) {
                    Plat.efecto(p, "minecraft:invisibility", 30, 0);
                }
                if (lento && evo) {
                    long hora = hora(p.level());
                    if (hora > 12800 && hora < 23200) {
                        Plat.efecto(p, "minecraft:speed", 100, 0);
                        // forma final: de noche también pegas más fuerte
                        if (mayor) {
                            Plat.efecto(p, "minecraft:strength", 100, 0);
                        }
                    }
                }
            }
            default -> {
            }
        }
    }

    public static void alEntrar(ServerPlayer p) {
        MUERTES.remove(p.getUUID());
        PlayerStore.sync(p, M);
    }
}
