package com.coleccionista.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import com.coleccionista.Coleccionista;
import com.coleccionista.prueba.Cuerda;
import com.coleccionista.prueba.TresSentidos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.LogicalSide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * (Cliente) Encadenados de tres: la cadena de cada trío (pasa por los postes donde se enredó), el freno de la cadena para el propio jugador,
 * la venda (la misma de A ciegas) y el HUD con el papel de cada uno.
 */
public final class SentidosCliente {
    private static final String MOD = Coleccionista.MODID;
    private static CompoundTag estado = new CompoundTag();
    /** Los tríos tal como llegan: miembros en orden y las cuerdas (con sus dobleces) entre cada par. */
    private static final List<Trio> trios = new ArrayList<>();
    private static final Map<UUID, Entity> ents = new HashMap<>();

    record Trio(int k, List<UUID> ids, List<String> roles, List<Cuerda> cuerdas, boolean salio) {
    }

    private SentidosCliente() {
    }

    public static void init() {
        ClientData.listen(TresSentidos.KEY, t -> {
            tres = t;
            recibir(activo());
        });
        ClientData.listen(com.coleccionista.prueba.Sentidos.KEY, t -> {
            sen = t;
            recibir(activo());
        });
        ClientData.listen(com.coleccionista.prueba.Sentidos.KEY + "_susto", t -> {
            int n = Nbt.i(t, "n");
            var lvl = Minecraft.getInstance().level;
            // solo si es de ahorita (al volver a entrar no se repite el susto)
            if (n != sustoN && lvl != null && Math.abs(lvl.getGameTime() - t.getLong("en")) < 80) {
                sustoDesde = System.currentTimeMillis();
                sustoCara = Nbt.b(t, "cara");
            }
            sustoN = n;
        });
        MinecraftForge.EVENT_BUS.addListener(SentidosCliente::tickJugador);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                buscarEntidades();
            }
        });
        MinecraftForge.EVENT_BUS.addListener(SentidosCliente::dibujar);
        com.axeliscore.fx.client.Hud.add(SentidosCliente::hud);
    }

    /** Lo último de cada prueba (Encadenados de tres y Los sentidos del capítulo 1): se dibuja la que esté en marcha. */
    private static CompoundTag tres = new CompoundTag(), sen = new CompoundTag();

    private static CompoundTag activo() {
        String f = Nbt.s(sen, "fase");
        return !f.isEmpty() && !"NADA".equals(f) ? sen : tres;
    }

    /** En qué cuarto del circuito va mi equipo (capítulo 1), o vacío. */
    public static String miEtapa() {
        return miDato("etapa");
    }

    /** Un dato del equipo en el que voy (capítulo 1), o vacío. */
    public static String miDato(String clave) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return "";
        }
        for (Tag x : estado.getList("trios", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            for (Tag y : c.getList("miembros", Tag.TAG_COMPOUND)) {
                if (((CompoundTag) y).getUUID("id").equals(mc.player.getUUID())) {
                    return Nbt.s(c, clave);
                }
            }
        }
        return "";
    }

    private static void recibir(CompoundTag t) {
        estado = t;
        trios.clear();
        for (Tag x : t.getList("trios", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            List<UUID> ids = new ArrayList<>();
            List<String> roles = new ArrayList<>();
            for (Tag y : c.getList("miembros", Tag.TAG_COMPOUND)) {
                CompoundTag m = (CompoundTag) y;
                ids.add(m.getUUID("id"));
                roles.add(Nbt.s(m, "rol"));
            }
            List<Cuerda> cs = new ArrayList<>();
            for (Tag y : c.getList("cuerdas", Tag.TAG_COMPOUND)) {
                Cuerda cu = new Cuerda();
                for (Tag z : ((CompoundTag) y).getList("p", Tag.TAG_COMPOUND)) {
                    CompoundTag q = (CompoundTag) z;
                    cu.pivotes.add(new Cuerda.Pivote(q.getDouble("x"), q.getDouble("z"), q.getInt("g"), q.getFloat("a")));
                }
                cs.add(cu);
            }
            trios.add(new Trio(Nbt.i(c, "k"), ids, roles, cs, c.getBoolean("salio")));
        }
    }

    public static String fase() {
        String f = Nbt.s(estado, "fase");
        return f.isEmpty() ? "NADA" : f;
    }

    public static boolean activa() {
        return !"NADA".equals(fase());
    }

    private static double largo() {
        return estado.contains("largo") ? estado.getDouble("largo") : TresSentidos.largo;
    }

    /** Para la prueba automática: el nombre de alguien de mi equipo que no soy yo (null si no hay). */
    public static String companero() {
        Minecraft mc = Minecraft.getInstance();
        Trio t = miTrio();
        if (t == null || mc.player == null) {
            return null;
        }
        for (UUID id : t.ids()) {
            CompoundTag p = id.equals(mc.player.getUUID()) ? null : EventoCliente.pieza(id);
            if (p != null) {
                return Nbt.s(p, "nombre");
            }
        }
        return null;
    }

    private static Trio miTrio() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return null;
        }
        for (Trio t : trios) {
            if (t.ids().contains(mc.player.getUUID())) {
                return t;
            }
        }
        return null;
    }

    /** El papel de cualquier jugador (para dibujarle la venda, la cinta o las esposas), o vacío. */
    public static String rolDe(UUID id) {
        String pr = rolPrueba(id);
        if (!pr.isEmpty()) {
            return pr;
        }
        String f = fase();
        if (!"ELEGIR".equals(f) && !"JUEGO".equals(f)) {
            return "";
        }
        for (Trio t : trios) {
            int i = t.ids().indexOf(id);
            if (i >= 0) {
                return t.salio() ? "" : t.roles().get(i);
            }
        }
        return "";
    }

    /** El papel puesto para probar ({@code /evento probar ...}), o vacío. */
    public static String rolPrueba(UUID id) {
        net.minecraft.nbt.CompoundTag t = com.axeliscore.data.client.ClientData.get(com.coleccionista.prueba.RolesPrueba.KEY);
        return t == null || id == null ? "" : t.getString(id.toString());
    }

    public static String miRol() {
        Minecraft mc = Minecraft.getInstance();
        String pr = mc.player == null ? "" : rolPrueba(mc.player.getUUID());
        if (!pr.isEmpty()) {
            return pr;
        }
        Trio t = miTrio();
        return t == null || mc.player == null ? "NADA" : t.roles().get(t.ids().indexOf(mc.player.getUUID()));
    }

    /** ¿Traigo la venda puesta? (la dibuja la misma venda de A ciegas) */
    public static boolean vendado() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && "VENDA".equals(rolPrueba(mc.player.getUUID()))) {
            return true;
        }
        return "JUEGO".equals(fase()) && "VENDA".equals(miRol()) && EventoCliente.vivo(EventoCliente.yo());
    }

    private static void buscarEntidades() {
        ents.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !"JUEGO".equals(fase())) {
            return;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            for (Trio t : trios) {
                if (t.ids().contains(e.getUUID())) {
                    ents.put(e.getUUID(), e);
                }
            }
        }
    }

    // ------------------------------------------------------------------ el freno de la cadena

    private static void tickJugador(TickEvent.PlayerTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.side != LogicalSide.CLIENT || e.player != mc.player || !"JUEGO".equals(fase()) || mc.player.isSpectator()) {
            return;
        }
        LocalPlayer me = mc.player;
        Trio t = miTrio();
        if (t == null || t.salio()) {
            return;
        }
        int i = t.ids().indexOf(me.getUUID());
        double max = largo();
        for (int j : new int[] {i - 1, i}) {
            if (j < 0 || j >= t.cuerdas().size()) {
                continue;
            }
            Cuerda c = t.cuerdas().get(j);
            Entity a = j == i ? me : ents.get(t.ids().get(j)), b = j == i ? ents.get(t.ids().get(j + 1)) : me;
            if (a == null || b == null) {
                continue;
            }
            double[] an = j == i ? c.anclaDeA(a.getX(), a.getZ(), b.getX(), b.getZ(), max) : c.anclaDeB(a.getX(), a.getZ(), b.getX(), b.getZ(), max);
            Entity otro = j == i ? b : a;
            boolean directo = c.pivotes.isEmpty();
            Vec3 ancla = new Vec3(an[0], directo ? otro.getY() : me.getY(), an[1]);
            // (9-dic) más lejos que esto no se llega caminando: es un salto (el servidor movió al equipo y aquí el compañero todavía se ve
            // donde estaba, o hay lag). Ni se frena ni se jala: antes eso aventaba al jugador hacia donde ya no estaba su compañero (fuera
            // de la placa, lejos de la casilla a la que lo regresaron). Si de verdad alguien se escapa, el servidor lo junta.
            if (Math.hypot(ancla.x - me.getX(), ancla.z - me.getZ()) >= an[2] + 1.8) {
                continue;
            }
            if (e.phase == TickEvent.Phase.START) {
                me.setDeltaMovement(EncadenadosCliente.restringir(me.position(), me.getDeltaMovement(), ancla, an[2]));
            } else {
                EncadenadosCliente.regresar(me, ancla, an[2] + 0.5, directo && otro instanceof net.minecraft.world.entity.player.Player ? 0.5 : 1.0);
            }
        }
    }

    // ------------------------------------------------------------------ la cadena en el mundo

    private static void dibujar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !"JUEGO".equals(fase())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        RenderType rt = CadenaRender.tipo();
        VertexConsumer vc = buf.getBuffer(rt);
        for (Trio t : trios) {
            for (int j = 0; j < t.cuerdas().size(); j++) {
                Entity a = ents.get(t.ids().get(j)), b = ents.get(t.ids().get(j + 1));
                if (a == null || b == null || a.distanceToSqr(cam) > 80 * 80) {
                    continue;
                }
                Vec3 pa = a.getPosition(pt).add(0, a.getBbHeight() * 0.48, 0), pb = b.getPosition(pt).add(0, b.getBbHeight() * 0.48, 0);
                double piso = Math.min(a.getPosition(pt).y, b.getPosition(pt).y) + 0.06;
                List<Vec3> linea = enredada(t.cuerdas().get(j), pa, pb, largo(), piso);
                CadenaRender.eslabones(vc, ps, linea, -1, 1.0, t.k() * 7L + j);
            }
        }
        buf.endBatch(rt);
        ps.popPose();
    }

    /**
     * (9-dic) La línea de la cadena entre dos personas, enredada en sus postes: los tramos libres cuelgan (con lo que sobra de cadena,
     * repartido según su largo) y en cada poste la cadena le da la vuelta pegada a él (las vueltas de más, un poquito más arriba).
     */
    static List<Vec3> enredada(Cuerda c, Vec3 pa, Vec3 pb, double largo, double piso) {
        List<Vec3> out = new ArrayList<>();
        if (c.pivotes.isEmpty()) {
            out.addAll(CadenaRender.curva(pa, pb, largo, piso));
            return out;
        }
        int n = c.pivotes.size();
        // los arcos en cada poste (en x/z; la altura se reparte después)
        List<List<double[]>> arcos = new ArrayList<>();
        double r = Cuerda.RADIO;
        for (int k = 0; k < n; k++) {
            Cuerda.Pivote p = c.pivotes.get(k);
            double[] prev = k == 0 ? new double[] {pa.x, pa.z} : new double[] {c.pivotes.get(k - 1).x(), c.pivotes.get(k - 1).z()};
            double[] next = k == n - 1 ? new double[] {pb.x, pb.z} : new double[] {c.pivotes.get(k + 1).x(), c.pivotes.get(k + 1).z()};
            double ix = p.x() - prev[0], iz = p.z() - prev[1], ox = next[0] - p.x(), oz = next[1] - p.z();
            double li = Math.max(1e-6, Math.hypot(ix, iz)), lo = Math.max(1e-6, Math.hypot(ox, oz));
            ix /= li;
            iz /= li;
            ox /= lo;
            oz /= lo;
            int g = p.giro();
            // la cadena pasa por fuera de la vuelta: si gira a la izquierda, el poste le queda a la izquierda y la cadena toca su lado
            // derecho (el punto del poste donde toca al llegar y al salir)
            double tinA = Math.atan2(-g * ix, g * iz), toutA = Math.atan2(-g * ox, g * oz);
            double barrido = (toutA - tinA) * g;
            while (barrido < 0) {
                barrido += Math.PI * 2;
            }
            while (barrido >= Math.PI * 2) {
                barrido -= Math.PI * 2;
            }
            int extra = (int) Math.max(0, Math.round((p.ang() - barrido) / (Math.PI * 2)));
            double total = barrido + extra * Math.PI * 2;
            int m = Math.max(1, (int) Math.ceil(total / 0.2));
            List<double[]> arco = new ArrayList<>();
            for (int i = 0; i <= m; i++) {
                double ang = tinA + g * total * i / m;
                arco.add(new double[] {p.x() + Math.cos(ang) * r, p.z() + Math.sin(ang) * r, i / (double) m * extra});
            }
            arcos.add(arco);
        }
        // lo que mide la línea tensa (tramos libres + arcos) y lo que sobra
        List<double[]> extremos = new ArrayList<>();
        extremos.add(new double[] {pa.x, pa.z});
        double libres = 0, arcosLargo = 0;
        double[] desde = {pa.x, pa.z};
        double[] largosLibres = new double[n + 1];
        for (int k = 0; k < n; k++) {
            List<double[]> arco = arcos.get(k);
            double[] ini = arco.get(0), fin = arco.get(arco.size() - 1);
            largosLibres[k] = Math.hypot(ini[0] - desde[0], ini[1] - desde[1]);
            libres += largosLibres[k];
            for (int i = 1; i < arco.size(); i++) {
                arcosLargo += Math.hypot(arco.get(i)[0] - arco.get(i - 1)[0], arco.get(i)[1] - arco.get(i - 1)[1]);
            }
            desde = fin;
        }
        largosLibres[n] = Math.hypot(pb.x - desde[0], pb.z - desde[1]);
        libres += largosLibres[n];
        double sobra = Math.max(0, largo - libres - arcosLargo);
        double totalTenso = Math.max(1e-6, libres + arcosLargo);
        // la altura: de la cintura de uno a la del otro, según lo que se avanza
        double recorrido = 0;
        Vec3 ant = pa;
        for (int k = 0; k <= n; k++) {
            List<double[]> arco = k < n ? arcos.get(k) : null;
            double[] llega = k < n ? arco.get(0) : new double[] {pb.x, pb.z};
            recorrido += largosLibres[k];
            double y = pa.y + (pb.y - pa.y) * (recorrido / totalTenso);
            Vec3 hasta = k < n ? new Vec3(llega[0], y, llega[1]) : pb;
            double l = largosLibres[k] + sobra * largosLibres[k] / Math.max(1e-6, libres);
            List<Vec3> tramo = CadenaRender.curva(ant, hasta, l, piso);
            if (!out.isEmpty() && !tramo.isEmpty()) {
                tramo.remove(0);
            }
            out.addAll(tramo);
            if (k < n) {
                double y0 = y;
                for (int i = 1; i < arco.size(); i++) {
                    recorrido += Math.hypot(arco.get(i)[0] - arco.get(i - 1)[0], arco.get(i)[1] - arco.get(i - 1)[1]);
                    double yy = pa.y + (pb.y - pa.y) * (recorrido / totalTenso) + arco.get(i)[2] * 0.07;
                    out.add(new Vec3(arco.get(i)[0], Math.max(yy, piso), arco.get(i)[1]));
                }
                double[] fin = arco.get(arco.size() - 1);
                ant = new Vec3(fin[0], out.get(out.size() - 1).y, fin[1]);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ HUD

    /** El susto del cuarto a oscuras: la cara de la muñeca de golpe (al que chocó) o las orillas rojas (a los demás del equipo). */
    private static final ResourceLocation SUSTO = com.axeliscore.plat.Ids.rl(MOD, "textures/gui/susto_muneca.png");
    private static int sustoN = -1;
    private static long sustoDesde;
    private static boolean sustoCara;

    private static void susto(G g, int w, int h) {
        float ts = (System.currentTimeMillis() - sustoDesde) / 1000F;
        if (sustoDesde <= 0 || ts > 1.4F) {
            return;
        }
        if (sustoCara && ts < 1.1F) {
            if (ts < 0.6F) {
                float esc = 1.3F - 0.3F * Math.min(1F, ts / 0.1F);
                int iw = (int) (w * esc), ih = (int) (iw * 400F / 512F);
                if (ih < h * esc) {
                    ih = (int) (h * esc);
                    iw = (int) (ih * 512F / 400F);
                }
                float sx = (float) Math.sin(ts * 80) * 5;
                g.fill(0, 0, w, h, 0xFF000000);
                g.blit(SUSTO, (int) (w / 2 - iw / 2 + sx), h / 2 - ih / 2, iw, ih, 0, 0, 512, 400, 512, 400);
            }
            float a = ts < 0.6F ? 0.15F : 0.6F * (1F - (ts - 0.6F) / 0.5F);
            g.fill(0, 0, w, h, Ui.alpha(0xFF000000, Math.max(0F, a)));
        } else if (!sustoCara) {
            float a = ts < 0.08F ? ts / 0.08F : 1F - (ts - 0.08F) / 1.32F;
            int capas = 12, grueso = Math.max(2, Math.min(w, h) / 40);
            for (int i = 0; i < capas; i++) {
                float k = 1F - i / (float) capas;
                int c = Ui.alpha(0xFF9A000C, Math.max(0F, Math.min(1F, a)) * 0.5F * k * k);
                int o = i * grueso;
                g.fill(o, o, w - o, o + grueso, c);
                g.fill(o, h - o - grueso, w - o, h - o, c);
                g.fill(o, o + grueso, o + grueso, h - o - grueso, c);
                g.fill(w - o - grueso, o + grueso, w - o, h - o - grueso, c);
            }
        }
    }

    private static void hud(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        susto(g, w, h);
        // mientras está la presentación (título y tarjeta de reglas) no se encima nada
        if (!activa() || mc.player == null || !EventoHud.visible() || Presentacion.activa() || Presentacion.reglasVisibles()) {
            return;
        }
        Trio t = miTrio();
        if (t == null) {
            return;
        }
        String rol = miRol();
        String linea;
        if ("ELEGIR".equals(fase())) {
            linea = "NADA".equals(rol) ? Component.translatable(MOD + ".tres.hud.elige").getString()
                    : Component.translatable(MOD + ".tres.hud.elegiste", Component.translatable(MOD + ".tres.rol." + rol.toLowerCase())).getString();
        } else if ("JUEGO".equals(fase())) {
            linea = t.salio() ? Component.translatable(MOD + ".tres.hud.salieron").getString()
                    : Component.translatable(MOD + ".tres.hud.rol." + rol.toLowerCase()).getString();
        } else if ("LISTA".equals(fase()) || "HABLANDO".equals(fase())) {
            linea = Component.translatable(MOD + ".tres.hud.trio", t.k()).getString();
        } else {
            return;
        }
        EventoHud.lado(g, linea, 0xFFD8D0C8, true);
        // el equipo: quién trae qué
        for (int i = 0; i < t.ids().size(); i++) {
            CompoundTag p = EventoCliente.pieza(t.ids().get(i));
            String nom = p == null ? "?" : Nbt.s(p, "nombre");
            String r = t.roles().get(i);
            String s = nom + " · " + ("NADA".equals(r) ? "…" : Component.translatable(MOD + ".tres.rol." + r.toLowerCase()).getString());
            EventoHud.lado(g, s, 0xFFA89E94, false);
        }
        // capítulo 1: qué hay que hacer en el cuarto donde va el equipo
        // (9-dic) la línea de la parte a la que ya llegaron (o "sigan por el pasillo"); antes salía la de la siguiente sin haber llegado
        String hd = miDato("hud");
        if (hd.isEmpty()) {
            hd = miEtapa().toLowerCase(java.util.Locale.ROOT);
        }
        if ("JUEGO".equals(fase()) && !hd.isEmpty() && !t.salio()) {
            EventoHud.lado(g, Component.translatable(MOD + ".sen.etapa." + hd).getString(), 0xFFE0B050, true);
        }
    }
}
