package com.axeliscocktails.client;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.flair.Flair;
import com.axeliscocktails.flair.Truco;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscore.anim.Clip;
import com.axeliscore.anim.Expr;
import com.axeliscore.anim.client.GeoAssets;
import com.axeliscore.anim.client.PosesJugadorCliente;
import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.fx.client.EfectosCliente;
import com.axeliscore.juego.client.Minijuego;
import com.axeliscore.juego.client.Secuencia;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * (Cliente) El show de flair: con una botella o la coctelera en la mano, la tecla V empieza una rutina de trucos al azar. La cámara de
 * cine da vueltas alrededor, los brazos hacen cada truco (animaciones de Blockbench) y la botella vuela de verdad entre las manos con sus
 * vueltas; abajo, el minijuego de teclas (Secuencia de Axelis Core): si no se atrapa a tiempo, se cae y se rompe un trago. Los demás
 * jugadores cerca ven lo mismo (brazos, botella, caídas y sonidos).
 */
public final class FlairCliente {
    public static final ResourceLocation ANIM = Ids.rl(Cocktails.MODID, "animations/jugador.animation.json");
    private static final float CUENTA = 1.6F;

    private static final class Show {
        final List<Truco> rutina;
        final long inicio;
        final float dura;
        final Set<Integer> fallos = new HashSet<>();
        final boolean propio;
        int trucoActual = -1;
        int pasoSonado = -1;
        boolean terminado;

        Show(List<Truco> rutina, long inicio, boolean propio) {
            this.rutina = rutina;
            this.inicio = inicio;
            this.dura = Truco.duracion(rutina);
            this.propio = propio;
        }

        float t() {
            return (System.currentTimeMillis() - inicio) / 1000F;
        }
    }

    private static final Map<Integer, Show> SHOWS = new ConcurrentHashMap<>();
    /** Para las pruebas con fotos: el minijuego se juega solo. */
    public static boolean demo;

    private FlairCliente() {
    }

    public static void init() {
        ClientData.listen(Flair.KEY_SHOW, FlairCliente::recibir);
        PosesJugadorCliente.extra(FlairCliente::dibujar);
        com.axeliscore.fx.client.Hud.add((g, w, h) -> cuadro());
    }

    /** ¿Ese jugador está haciendo un show? */
    public static boolean enShow(Entity e) {
        return e != null && SHOWS.containsKey(e.getId());
    }

    // ------------------------------------------------------------------ empezar (el propio jugador)

    public static void empezar() {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || Minijuego.abierto() || com.axeliscore.plat.client.Screens.current() != null || SHOWS.containsKey(p.getId())) {
            return;
        }
        if (!Flair.sirve(p.getMainHandItem())) {
            com.axeliscore.plat.Plat.msg(p, Component.translatable("axelis_cocktails.flair.necesita"), true);
            return;
        }
        int n = 4 + (int) (Math.random() * 2);
        List<Truco> rutina = Truco.azar(new java.util.Random(), n);
        long inicio = System.currentTimeMillis() + (long) (CUENTA * 1000);
        Show s = new Show(rutina, inicio, true);
        SHOWS.put(p.getId(), s);
        // el minijuego: todas las teclas de la rutina
        Secuencia sec = new Secuencia().ventanas(0.09F, 0.2F).aviso(1.2F).demo(demo);
        float base = 0;
        java.util.List<Truco.Paso> todos = new java.util.ArrayList<>();
        for (Truco t : rutina) {
            for (Truco.Paso ps : t.pasos) {
                sec.paso(ps.tecla(), base + ps.momento(), Component.translatable("axelis_cocktails.flair.paso." + ps.etiqueta()).getString());
                todos.add(ps);
            }
            base += t.dura;
        }
        CompoundTag d = new CompoundTag();
        d.putString("rutina", Truco.texto(rutina));
        d.putFloat("cuenta", CUENTA);
        ClientData.send(Cocktails.MODID + ":flair_inicio", d);
        // la cámara da vueltas empezando de frente
        CamaraCine.orbitar(p, 3.4F, 1.45F, 22F, -p.getYRot(), CUENTA + s.dura + 0.8F);
        Minijuego.abrir(sec.cuenta(CUENTA).<Secuencia>compacto().<Secuencia>tema(MinijuegosCliente.TEMA).<Secuencia>icono(p.getMainHandItem())
                .<Secuencia>nombre(Component.translatable("axelis_cocktails.juego.flair"))
                .<Secuencia>ayuda(Component.translatable("axelis_cocktails.juego.flair.ayuda"))
                .<Secuencia>alEvento(e -> {
                    if (e.indice() < 0 || e.indice() >= todos.size()) {
                        return;
                    }
                    Truco.Paso ps = todos.get(e.indice());
                    boolean ok = !e.tipo().equals("fallo");
                    if (!ok && ps.atrapa()) {
                        s.fallos.add(e.indice());
                    }
                    if (ok && e.tipo().equals("perfecto")) {
                        destello(p);
                    }
                    CompoundTag pd = new CompoundTag();
                    pd.putInt("i", e.indice());
                    pd.putBoolean("ok", ok);
                    pd.putBoolean("atrapa", ps.atrapa());
                    ClientData.send(Cocktails.MODID + ":flair_paso", pd);
                })
                .alTerminar(r -> {
                    CompoundTag f = new CompoundTag();
                    f.putBoolean("cancelado", r.cancelado());
                    f.putFloat("puntaje", r.puntaje());
                    f.putInt("estrellas", r.estrellas());
                    f.putInt("racha", r.perfectos() + r.buenos());
                    ClientData.send(Cocktails.MODID + ":flair_fin", f);
                    s.terminado = true;
                    CamaraCine.soltar();
                }));
    }

    // ------------------------------------------------------------------ lo que llega de los demás

    private static void recibir(CompoundTag t) {
        int e = Nbt.i(t, "e");
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && e == mc.player.getId()) {
            return;
        }
        switch (Nbt.s(t, "tipo")) {
            case "inicio" -> {
                List<Truco> r = Truco.rutina(Nbt.s(t, "rutina"));
                if (!r.isEmpty()) {
                    SHOWS.put(e, new Show(r, System.currentTimeMillis() + (long) (Nbt.f(t, "cuenta") * 1000), false));
                }
            }
            case "paso" -> {
                Show s = SHOWS.get(e);
                if (s != null && !Nbt.b(t, "ok")) {
                    s.fallos.add(Nbt.i(t, "i"));
                }
            }
            default -> {
                Show s = SHOWS.get(e);
                if (s != null) {
                    s.terminado = true;
                }
            }
        }
    }

    // ------------------------------------------------------------------ cada cuadro

    private static void cuadro() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            SHOWS.clear();
            return;
        }
        for (var en : SHOWS.entrySet()) {
            int id = en.getKey();
            Show s = en.getValue();
            Entity e = mc.level.getEntity(id);
            float t = s.t();
            if (e == null || t > s.dura + 0.6F || (s.terminado && t < 0)) {
                SHOWS.remove(id);
                PosesJugadorCliente.parar(id);
                continue;
            }
            if (t < 0) {
                continue;
            }
            // la mano real no se dibuja: la botella la dibuja el show
            PosesJugadorCliente.ocultarMano(id, true, System.currentTimeMillis() + 200);
            int[] tr = truco(s, t);
            if (tr[0] != s.trucoActual && tr[0] < s.rutina.size()) {
                s.trucoActual = tr[0];
                PosesJugadorCliente.tocar(id, ANIM, s.rutina.get(tr[0]).anim, 1F);
            }
            if (tr[0] >= s.rutina.size()) {
                PosesJugadorCliente.parar(id);
            }
            // sonidos de cada paso (los del propio los hace el minijuego; aquí el lanzar y atrapar para todos)
            int paso = pasoEn(s, t);
            if (paso > s.pasoSonado) {
                s.pasoSonado = paso;
                Truco.Paso ps = pasoN(s, paso);
                if (ps != null) {
                    boolean fallo = s.fallos.contains(paso);
                    float tono = 0.9F + (float) Math.random() * 0.2F;
                    if (ps.atrapa()) {
                        if (!fallo) {
                            mc.level.playLocalSound(e.getX(), e.getY() + 1.2, e.getZ(), ModSounds.ATRAPAR.get(), SoundSource.PLAYERS, 0.9F, tono, false);
                        }
                    } else {
                        mc.level.playLocalSound(e.getX(), e.getY() + 1.4, e.getZ(), ModSounds.LANZAR.get(), SoundSource.PLAYERS, 0.8F, tono, false);
                    }
                    if (ps.etiqueta().equals("servir") && e instanceof LivingEntity le) {
                        chorro(le);
                    }
                }
            }
        }
    }

    /** {índice del truco, tiempo dentro del truco (en milésimas)} en el segundo t de la rutina. */
    private static int[] truco(Show s, float t) {
        float base = 0;
        for (int i = 0; i < s.rutina.size(); i++) {
            Truco tr = s.rutina.get(i);
            if (t < base + tr.dura) {
                return new int[] {i, Math.round((t - base) * 1000)};
            }
            base += tr.dura;
        }
        return new int[] {s.rutina.size(), 0};
    }

    /** El último paso (número global) cuyo momento ya pasó. */
    private static int pasoEn(Show s, float t) {
        float base = 0;
        int n = 0, ultimo = -1;
        for (Truco tr : s.rutina) {
            for (Truco.Paso ps : tr.pasos) {
                if (base + ps.momento() <= t) {
                    ultimo = n;
                }
                n++;
            }
            base += tr.dura;
        }
        return ultimo;
    }

    private static Truco.Paso pasoN(Show s, int k) {
        int n = 0;
        for (Truco tr : s.rutina) {
            for (Truco.Paso ps : tr.pasos) {
                if (n == k) {
                    return ps;
                }
                n++;
            }
        }
        return null;
    }

    /** Número global del primer paso del truco i. */
    private static int primerPaso(Show s, int i) {
        int n = 0;
        for (int k = 0; k < i; k++) {
            n += s.rutina.get(k).pasos.length;
        }
        return n;
    }

    // ------------------------------------------------------------------ la botella

    /** Punto de la mano (en píxeles del modelo, y hacia abajo) según la animación del truco en ese momento. */
    static Vector3f mano(Truco tr, float t, boolean derecha) {
        Clip c = GeoAssets.clips(ANIM).get(tr.anim);
        float[] rot = new float[3], pos = new float[3];
        if (c != null) {
            for (Clip.Track k : c.tracks) {
                String b = k.bone.toLowerCase(java.util.Locale.ROOT);
                if (b.equals(derecha ? "right_arm" : "left_arm")) {
                    if (k.rot != null) {
                        k.rot.sample(Math.min(t, c.length), Expr.EMPTY, rot);
                    }
                    if (k.pos != null) {
                        k.pos.sample(Math.min(t, c.length), Expr.EMPTY, pos);
                    }
                }
            }
        }
        final float deg = (float) (Math.PI / 180);
        Vector3f p = new Vector3f(derecha ? -1 : 1, 10, 0);
        new Quaternionf().rotationZYX(rot[2] * deg, rot[1] * deg, rot[0] * deg).transform(p);
        p.add(derecha ? -5 : 5, 2, 0);
        p.add(pos[0], -pos[1], pos[2]);
        return p;
    }

    /** Dibuja la botella del show pegada al cuerpo del jugador (lo llama la capa de extras del Core). */
    private static void dibujar(Entity e, ModelPart[] partes, PoseStack ps, Draw d, int luz) {
        Show s = SHOWS.get(e.getId());
        if (s == null || !(e instanceof LivingEntity le)) {
            return;
        }
        float t = s.t();
        if (t < 0 || t > s.dura) {
            return;
        }
        ItemStack st = le.getMainHandItem();
        if (st.isEmpty()) {
            return;
        }
        int[] tr = truco(s, t);
        if (tr[0] >= s.rutina.size()) {
            return;
        }
        Truco truco = s.rutina.get(tr[0]);
        float lt = tr[1] / 1000F;
        Truco.Fase f = truco.fase(lt);
        // si se le cayó en este truco, la botella no aparece hasta el siguiente
        int p0 = primerPaso(s, tr[0]);
        for (int i = 0; i < truco.pasos.length; i++) {
            if (s.fallos.contains(p0 + i) && lt >= truco.pasos[i].momento() - 0.3F) {
                return;
            }
        }
        var level = e.level();
        int seed = e.getId();
        switch (f.tipo()) {
            case Truco.Fase.MANO -> {
                ps.pushPose();
                partes[f.derecha() ? 2 : 3].translateAndRotate(ps);
                ps.mulPose(Axis.XP.rotationDegrees(-90F));
                ps.mulPose(Axis.YP.rotationDegrees(180F));
                ps.translate((f.derecha() ? 1 : -1) / 16F, 0.125F, -0.625F);
                d.item(st, f.derecha() ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, ps, luz, level, seed);
                ps.popPose();
            }
            case Truco.Fase.DORSO -> {
                Vector3f m = mano(truco, lt, true);
                float bal = (float) Math.sin(lt * 20) * 6;
                ps.pushPose();
                ps.translate(m.x / 16F, (m.y - 3.5F) / 16F, m.z / 16F);
                ps.mulPose(Axis.ZP.rotationDegrees(180 + bal));
                ps.scale(0.55F, 0.55F, 0.55F);
                ps.translate(0, 0.5F, 0);
                d.item(st, ItemDisplayContext.FIXED, ps, luz, level, seed);
                ps.popPose();
            }
            default -> {
                Vector3f a = mano(truco, f.desde(), f.derecha()), b = mano(truco, f.hasta(), f.llegaDerecha());
                float k = (lt - f.desde()) / Math.max(0.01F, f.hasta() - f.desde());
                float x = a.x + (b.x - a.x) * k, y = a.y + (b.y - a.y) * k, z = a.z + (b.z - a.z) * k;
                // arriba es -y en el modelo
                y -= f.alto() * 16F * 4F * k * (1 - k);
                float giro = f.vueltas() * 360F * k;
                ps.pushPose();
                // si el cuerpo da una vuelta (hueso "root"), la botella en el aire no gira con él
                //#if MC >= 26.1
                //$$ float vuelta = 0;
                //#else
                float vuelta = com.axeliscore.anim.client.PosesJugadorCliente.giroCuerpo(e.getId());
                //#endif
                if (vuelta != 0) {
                    ps.mulPose(Axis.YP.rotationDegrees(vuelta));
                }
                ps.translate(x / 16F, y / 16F, z / 16F);
                ps.mulPose(Axis.ZP.rotationDegrees(180F));
                ps.mulPose(Axis.XP.rotationDegrees(giro));
                ps.scale(0.55F, 0.55F, 0.55F);
                d.item(st, ItemDisplayContext.FIXED, ps, luz, level, seed);
                ps.popPose();
            }
        }
    }

    // ------------------------------------------------------------------ chispas y chorro

    /** Del espacio del modelo de un jugador al mundo (como lo acomoda Minecraft al dibujarlo). */
    static Vec3 mundo(LivingEntity e, Vector3f m) {
        double yaw = Math.toRadians(180 - e.yBodyRot);
        double x = -m.x / 16.0, y = 1.501 - m.y / 16.0, z = m.z / 16.0;
        double rx = x * Math.cos(yaw) + z * Math.sin(yaw), rz = -x * Math.sin(yaw) + z * Math.cos(yaw);
        return e.position().add(rx, y, rz);
    }

    private static void destello(Player p) {
        Show s = SHOWS.get(p.getId());
        if (s == null) {
            return;
        }
        int[] tr = truco(s, s.t());
        if (tr[0] >= s.rutina.size()) {
            return;
        }
        Vec3 w = mundo(p, mano(s.rutina.get(tr[0]), tr[1] / 1000F, true));
        EfectosCliente.lanzar(Cocktails.MODID + ":destello", w, new Vec3(0, 1, 0), 1F);
    }

    private static void chorro(LivingEntity e) {
        Show s = SHOWS.get(e.getId());
        if (s == null) {
            return;
        }
        int[] tr = truco(s, s.t());
        if (tr[0] >= s.rutina.size()) {
            return;
        }
        Vec3 w = mundo(e, mano(s.rutina.get(tr[0]), tr[1] / 1000F, true));
        EfectosCliente.lanzar(Cocktails.MODID + ":chorro", w, new Vec3(0, -1, 0), 1F);
    }
}
