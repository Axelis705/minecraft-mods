//#if MC < 1.20.5
package com.axeliscore.video.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * (Cliente; para grabar, 1.20.1) Un camarógrafo en tercera persona: sigue a alguien (o a dos) con movimientos suaves, como una cámara de
 * cine. Es una {@link Grabadora.Camara}: se pasa a una {@link Grabadora.Toma} (con {@code .conJugador()} si sale el jugador propio).
 * <p>Planos listos: {@link #detras}, {@link #hombro}, {@link #frente}, {@link #lado}, {@link #orbita}, {@link #arriba}, {@link #grua}
 * (empieza cerca y sube hasta enseñar todo), {@link #acercar}, {@link #dos} (dos personas de frente), {@link #dosDetras} y
 * {@link #tripode} (quieta, solo gira para seguirlo). Todo se puede ajustar:
 * <pre>
 * Camarografo.detras(Protagonista::entidad).distancia(5).altura(3.2F).suave(0.6F)
 * Camarografo.grua(Protagonista::entidad).hasta(16, 12).durante(7)        // de cerca a 16 bloques y 12 de alto en 7 s
 * Camarografo.frente(actor::entidad).encuadre(-0.3F).temblor(0.02F)       // un poco a la izquierda de la imagen, "cámara en mano"
 * </pre>
 * Ángulos: 0 = detrás de la persona, 180 = de frente, 90 = a su derecha, -90 = a su izquierda (con {@link #mundo()} el ángulo es fijo en
 * el mundo y no gira con la persona). Alturas desde los pies. La cámara no atraviesa bloques: si algo tapa, se acerca.
 * <p>Como un camarógrafo de verdad: todo arranca y frena suave (nada a velocidad constante), sigue a la persona con un poquito de retraso
 * ({@link #retraso}), no brinca cuando la persona salta y, en los planos que la siguen, lleva un balanceo de mano casi invisible
 * ({@link #temblor}; los trípodes no).
 */
public final class Camarografo implements Grabadora.Camara {
    private final Supplier<? extends Entity> a, b;
    private float dist = 4F, alt = 2.2F, ang, lado, altMira = 1.4F, adelante, suave = 0.45F, suaveGiro = 0.7F, giro, encuadre, temblor,
            retraso = 0.15F;
    private float distF = Float.NaN, altF = Float.NaN, angF = Float.NaN, altMiraF = Float.NaN, dura = 6F, desde;
    private boolean mundo, chocar = true, rumboFijo;
    private Vec3 fijo, limMin, limMax;
    // lo que lleva (para moverse suave)
    private Vec3 ojo, mira, vOjo = Vec3.ZERO, vMira = Vec3.ZERO, baseAntes, velBase = Vec3.ZERO;
    private float rumbo = Float.NaN, ultimo = -1;
    private double sueloA = Double.NaN, sueloB = Double.NaN;
    private boolean estable = true;
    /** Balanceo de mano de los planos que siguen a alguien (casi invisible). */
    private static final float MANO = 0.016F;

    private Camarografo(Supplier<? extends Entity> a, Supplier<? extends Entity> b) {
        this.a = a;
        this.b = b;
    }

    /** El jugador propio (para pasarlo como persona a seguir). */
    public static Supplier<Entity> jugador() {
        return () -> Minecraft.getInstance().player;
    }

    // ------------------------------------------------------------------ planos listos

    /** Detrás y un poco arriba, viendo hacia donde va. */
    public static Camarografo detras(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).distancia(4.4F).altura(2.6F).mira(1.4F).adelante(1.5F).suave(0.5F).temblor(MANO);
    }

    /** Sobre el hombro derecho, viendo lo que tiene enfrente (para cuando usa o pone algo). */
    public static Camarografo hombro(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).distancia(2.6F).altura(2.05F).lado(0.85F).mira(1.25F).adelante(3F).suave(0.35F).temblor(MANO);
    }

    /** De frente, a la altura de la cara (para saludar a la cámara, reaccionar). */
    public static Camarografo frente(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).angulo(180).distancia(3.6F).altura(1.75F).mira(1.3F).suave(0.55F).temblor(MANO);
    }

    /** De lado (perfil), siguiéndolo: para caminar, correr y saltar. */
    public static Camarografo lado(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).angulo(90).distancia(5F).altura(1.6F).mira(1.05F).suave(0.5F).suaveGiro(2.5F).temblor(MANO);
    }

    /**
     * Da vueltas alrededor ({@code gradosPorSeg} positivo = hacia su derecha): en total {@code gradosPorSeg × durante}, arrancando y
     * frenando suave.
     */
    public static Camarografo orbita(Supplier<? extends Entity> quien, float gradosPorSeg) {
        return new Camarografo(quien, null).mundo().distancia(4.2F).altura(2.2F).mira(1.1F).giro(gradosPorSeg).suave(0.3F).temblor(MANO);
    }

    /** Desde arriba, un poco atrás (se ve el lugar alrededor). */
    public static Camarografo arriba(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).angulo(25).distancia(5.5F).altura(7.5F).mira(0.6F).suave(0.6F).temblor(MANO);
    }

    /** Toma aérea: empieza pegada a la persona y sube despacio alejándose hasta enseñar todo (ajustar con {@link #hasta}). */
    public static Camarografo grua(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).mundo().distancia(2.4F).altura(1.9F).mira(1.3F).hasta(18F, 14F).mirarHasta(0.4F).durante(7F)
                .suave(0.25F).temblor(MANO * 0.6F);
    }

    /** Se acerca despacio desde lejos (de frente por defecto). */
    public static Camarografo acercar(Supplier<? extends Entity> quien) {
        return new Camarografo(quien, null).angulo(170).distancia(8F).altura(2.2F).mira(1.3F).hasta(2.8F, 1.75F).durante(6F).suave(0.3F)
                .temblor(MANO);
    }

    /** Dos personas de frente, las dos en cuadro (la cámara se aleja si se separan). */
    public static Camarografo dos(Supplier<? extends Entity> uno, Supplier<? extends Entity> otro) {
        return new Camarografo(uno, otro).angulo(180).distancia(3.2F).altura(1.8F).mira(1.25F).suave(0.6F).temblor(MANO);
    }

    /** Dos personas por detrás (por ejemplo, viendo algo en el cielo): cámara baja. */
    public static Camarografo dosDetras(Supplier<? extends Entity> uno, Supplier<? extends Entity> otro) {
        return new Camarografo(uno, otro).angulo(0).distancia(3.4F).altura(0.9F).mira(2.2F).adelante(2F).suave(0.6F).temblor(MANO);
    }

    /** Cámara quieta que sigue con la mirada a dos personas (al punto medio). */
    public static Camarografo tripode(Vec3 donde, Supplier<? extends Entity> uno, Supplier<? extends Entity> otro) {
        Camarografo c = new Camarografo(uno, otro).mira(1.2F).suave(0.5F);
        c.fijo = donde;
        return c;
    }

    /** Cámara quieta en un lugar que solo gira (suave) para seguir a alguien. */
    public static Camarografo tripode(Vec3 donde, Supplier<? extends Entity> quien) {
        Camarografo c = new Camarografo(quien, null).mira(1.2F).suave(0.5F);
        c.fijo = donde;
        return c;
    }

    // ------------------------------------------------------------------ ajustes

    /** Qué tan lejos (bloques, en horizontal). */
    public Camarografo distancia(float d) {
        dist = d;
        return this;
    }

    /** A qué altura va la cámara (bloques desde los pies). */
    public Camarografo altura(float h) {
        alt = h;
        return this;
    }

    /** A qué altura del cuerpo mira (0 = pies, 1.6 = ojos). */
    public Camarografo mira(float h) {
        altMira = h;
        return this;
    }

    /** Mira tantos bloques delante de la persona (hacia donde va). */
    public Camarografo adelante(float d) {
        adelante = d;
        return this;
    }

    /** Desde dónde: 0 detrás, 180 de frente, 90 a su derecha, -90 a su izquierda. */
    public Camarografo angulo(float grados) {
        ang = grados;
        return this;
    }

    /** Corre la cámara de lado (positivo = a la derecha de la persona; para el plano sobre el hombro). */
    public Camarografo lado(float d) {
        lado = d;
        return this;
    }

    /** Qué tan suave sigue (segundos que tarda en alcanzar; 0 = pegada). */
    public Camarografo suave(float seg) {
        suave = seg;
        return this;
    }

    /** Qué tan suave gira cuando la persona da vuelta (segundos). */
    public Camarografo suaveGiro(float seg) {
        suaveGiro = seg;
        return this;
    }

    /** Gira alrededor: en total {@code gradosPorSeg × durante} grados, arrancando y frenando suave (nunca a velocidad constante). */
    public Camarografo giro(float gradosPorSeg) {
        giro = gradosPorSeg;
        return this;
    }

    /** El ángulo es fijo en el mundo (0 = la cámara al norte mirando al sur): no gira cuando la persona da vuelta. */
    public Camarografo mundo() {
        mundo = true;
        return this;
    }

    /** El ángulo se toma de hacia dónde veía la persona al empezar la toma y ya no cambia. */
    public Camarografo rumboFijo() {
        rumboFijo = true;
        return this;
    }

    /**
     * Dónde queda la persona en la imagen, de lado: 0 = al centro, -1 = orilla izquierda, 1 = orilla derecha (para la regla de los
     * tercios, ±0.33). Las tomas que se recortan a vertical van al centro (0).
     */
    public Camarografo encuadre(float f) {
        encuadre = f;
        return this;
    }

    /**
     * Balanceo de "cámara en mano" (bloques; 0 = nada). Los planos que siguen a alguien ya traen uno casi invisible (0.016); 0.03-0.05 ya se
     * nota.
     */
    public Camarografo temblor(float f) {
        temblor = f;
        return this;
    }

    /**
     * Cuánto se tarda en reaccionar cuando la persona arranca, frena o cambia de rumbo (segundos; 0.15 por defecto). Como un camarógrafo:
     * la persona se adelanta un poquito y la cámara la alcanza. 0 = la cámara se adelanta a lo que va a hacer.
     */
    public Camarografo retraso(float seg) {
        retraso = Math.max(0F, seg);
        return this;
    }

    /** Que la cámara suba y baje con la persona cuando salta (por defecto no: se queda a la altura del suelo, como un camarógrafo). */
    public Camarografo conSaltos() {
        estable = false;
        return this;
    }

    /**
     * Solo sigue a la persona dentro de esta caja (por ejemplo, un cuarto): si sale, la cámara se queda viendo la orilla (la puerta) en
     * vez de voltear a la pared.
     */
    public Camarografo limites(Vec3 min, Vec3 max) {
        limMin = new Vec3(Math.min(min.x, max.x), Math.min(min.y, max.y), Math.min(min.z, max.z));
        limMax = new Vec3(Math.max(min.x, max.x), Math.max(min.y, max.y), Math.max(min.z, max.z));
        return this;
    }

    /** Que la cámara pueda quedar detrás de bloques (sin acercarse). */
    public Camarografo sinChoques() {
        chocar = false;
        return this;
    }

    /** Durante la toma cambia a esta distancia y altura (con {@link #durante}). */
    public Camarografo hasta(float distancia, float altura) {
        distF = distancia;
        altF = altura;
        return this;
    }

    /** Durante la toma gira hasta este ángulo. */
    public Camarografo girarHasta(float grados) {
        angF = grados;
        return this;
    }

    /** Durante la toma cambia la altura a la que mira. */
    public Camarografo mirarHasta(float h) {
        altMiraF = h;
        return this;
    }

    /** En cuántos segundos llega a lo de {@link #hasta}/{@link #girarHasta}/{@link #mirarHasta} (arranca y frena suave). */
    public Camarografo durante(float seg) {
        dura = Math.max(0.1F, seg);
        return this;
    }

    /** Los cambios empiezan a los tantos segundos de la toma. */
    public Camarografo desde(float seg) {
        desde = seg;
        return this;
    }

    // ------------------------------------------------------------------ cada cuadro

    @Override
    public Grabadora.Vista en(float s) {
        Minecraft mc = Minecraft.getInstance();
        Entity e1 = a == null ? null : a.get();
        Entity e2 = b == null ? null : b.get();
        if (e1 == null && e2 == null || mc.level == null) {
            return ojo == null ? null : new Grabadora.Vista(ojo, mira);
        }
        if (e1 == null) {
            e1 = e2;
            e2 = null;
        }
        float pt = mc.getFrameTime();
        float dt = ultimo < 0 ? -1 : s - ultimo;
        boolean salto = dt < 0 || dt > 0.6F || ojo == null;
        ultimo = s;

        // hacia dónde va (o ven) la persona; con dos, el promedio. La altura, la del suelo que pisa: si salta, la cámara no brinca con ella
        float r = rumbo(e1, pt);
        sueloA = suelo(e1, sueloA, pt, salto);
        Vec3 p1 = alSuelo(e1.getPosition(pt), sueloA);
        Vec3 base = p1;
        if (e2 != null) {
            float r2 = rumbo(e2, pt);
            r = r + Mth.wrapDegrees(r2 - r) / 2F;
            sueloB = suelo(e2, sueloB, pt, salto);
            Vec3 p2 = alSuelo(e2.getPosition(pt), sueloB);
            base = p1.add(p2).scale(0.5);
            // de frente a los dos: la cámara en la línea que corta por la mitad lo que los separa (así quedan del mismo tamaño), del lado
            // hacia el que ven
            Vec3 ab = new Vec3(p2.x - p1.x, 0, p2.z - p1.z);
            if (ab.lengthSqr() > 0.09) {
                Vec3 n = new Vec3(-ab.z, 0, ab.x).normalize();
                if (n.dot(dir(r)) < 0) {
                    n = n.scale(-1);
                }
                r = (float) Math.toDegrees(Math.atan2(-n.x, n.z));
            }
        }
        if (limMin != null) {
            base = new Vec3(Mth.clamp(base.x, limMin.x, limMax.x), Mth.clamp(base.y, limMin.y, limMax.y), Mth.clamp(base.z, limMin.z, limMax.z));
        }
        // qué tan rápido va (para que la cámara no se quede atrás cuando corre: se adelanta lo que tardaría en alcanzarlo)
        if (salto || baseAntes == null) {
            velBase = Vec3.ZERO;
        } else if (dt > 1e-4F) {
            Vec3 v = base.subtract(baseAntes).scale(1.0 / dt);
            velBase = velBase.add(v.subtract(velBase).scale(filtro(dt, 0.25F)));
        }
        baseAntes = base;
        if (Float.isNaN(rumbo) || salto) {
            rumbo = r;
        } else if (!rumboFijo) {
            rumbo += Mth.wrapDegrees(r - rumbo) * filtro(dt, suaveGiro);
        }
        // los cambios de la toma (acercarse, subir, girar alrededor): arrancan y frenan suave
        float k = Grabadora.suave((s - desde) / dura);
        float d = mezcla(dist, distF, k), h = mezcla(alt, altF, k), am = mezcla(altMira, altMiraF, k);
        float an = mezcla(ang, angF, k) + giro * dura * k;
        if (e2 != null) {
            // que quepan los dos en la franja del centro (los videos se recortan a vertical, 9:16): más lejos si están separados
            double sep = Math.hypot(e1.getX() - e2.getX(), e1.getZ() - e2.getZ());
            d = Math.max(d, (float) ((sep * 0.5 + 0.45) / 0.3));
        }
        float rb = mundo ? 0 : rumbo;
        Vec3 frente = dir(rb), derecha = new Vec3(-frente.z, 0, frente.x);
        Vec3 centro = base.add(0, am, 0).add(frente.scale(adelante));
        Vec3 quiereOjo;
        if (fijo != null) {
            quiereOjo = fijo;
        } else {
            Vec3 hacia = dir(rb - an);
            quiereOjo = new Vec3(base.x, base.y + h, base.z).subtract(hacia.scale(d)).add(derecha.scale(lado));
        }
        Vec3 quiereMira = centro;
        if (encuadre != 0) {
            // correr lo que mira hacia el otro lado para que la persona quede donde se pidió (con la vista normal de 70°)
            Vec3 v = quiereMira.subtract(quiereOjo);
            Vec3 der = new Vec3(-v.z, 0, v.x).normalize();
            quiereMira = quiereMira.subtract(der.scale(encuadre * v.horizontalDistance() * 1.24));
        }
        if (chocar && fijo == null) {
            Vec3 desdeCuerpo = base.add(0, Math.min(am, 1.5F), 0);
            var hit = mc.level.clip(new ClipContext(desdeCuerpo, quiereOjo, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 v = quiereOjo.subtract(desdeCuerpo);
                double l = Math.max(0.3, hit.getLocation().distanceTo(desdeCuerpo) - 0.3);
                quiereOjo = desdeCuerpo.add(v.normalize().scale(l));
            }
        }
        // se adelanta casi todo lo que tardaría en alcanzarla, menos un poquito: así va un pelo atrás, como alguien siguiéndola con la cámara
        Vec3 vh = new Vec3(velBase.x, velBase.y * 0.3, velBase.z);
        if (fijo == null) {
            quiereOjo = quiereOjo.add(vh.scale(Math.max(0F, suave - retraso)));
        }
        quiereMira = quiereMira.add(vh.scale(Math.max(0F, suave * 0.6F - retraso * 0.5F)));
        if (salto) {
            ojo = quiereOjo;
            mira = quiereMira;
            vOjo = Vec3.ZERO;
            vMira = Vec3.ZERO;
        } else {
            Vec3[] o = resorte(ojo, quiereOjo, vOjo, suave, dt);
            ojo = o[0];
            vOjo = o[1];
            Vec3[] m = resorte(mira, quiereMira, vMira, suave * 0.6F, dt);
            mira = m[0];
            vMira = m[1];
        }
        Vec3 o = ojo, m = mira;
        if (temblor > 0) {
            // el pulso de quien la carga: lento, de pocos centímetros, y entra poco a poco (el primer cuadro no se mueve de golpe)
            double t = s, w = temblor * Grabadora.suave(s / 0.6F);
            o = o.add(Math.sin(t * 1.3) * 0.6 * w + Math.sin(t * 2.9 + 1) * 0.4 * w, Math.sin(t * 1.7 + 2) * 0.5 * w + Math.sin(t * 3.7) * 0.15 * w,
                    Math.sin(t * 1.05 + 3) * 0.4 * w);
            m = m.add(Math.sin(t * 1.1 + 4) * w + Math.sin(t * 3.1 + 2) * 0.2 * w, Math.sin(t * 2.3 + 3) * 0.7 * w, Math.sin(t * 0.9 + 5) * w);
        }
        return new Grabadora.Vista(o, m);
    }

    /** La altura del suelo que pisa (si está en el aire por un salto, la de antes; si cae, va, monta o vuela, la de verdad). */
    private double suelo(Entity e, double antes, float pt, boolean salto) {
        double y = e.getPosition(pt).y;
        if (!estable || salto || Double.isNaN(antes) || e.onGround() || e.isPassenger() || e.isVehicle() || e.isInWater() || y < antes
                || y > antes + 1.6 || e instanceof net.minecraft.world.entity.player.Player pl && pl.getAbilities().flying) {
            return y;
        }
        return antes;
    }

    /** La posición, con la altura del suelo (un cuarto del salto sí se nota, para que no quede rígido). */
    private static Vec3 alSuelo(Vec3 p, double suelo) {
        return Double.isNaN(suelo) ? p : new Vec3(p.x, suelo + (p.y - suelo) * 0.25, p.z);
    }

    private static float rumbo(Entity e, float pt) {
        if (e instanceof LivingEntity le) {
            return Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot);
        }
        return e.getViewYRot(pt);
    }

    /** Hacia dónde apunta un giro de Minecraft (0 = sur, +z). */
    static Vec3 dir(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    private static float mezcla(float a, float b, float k) {
        return Float.isNaN(b) ? a : a + (b - a) * k;
    }

    /** Qué tanto alcanza en dt con un tiempo de seguimiento t (filtro de primer orden). */
    private static float filtro(float dt, float t) {
        return t <= 0 ? 1 : 1 - (float) Math.exp(-dt / t);
    }

    /** Resorte "críticamente amortiguado": llega sin pasarse ni rebotar (como un camarógrafo con buen pulso). */
    private static Vec3[] resorte(Vec3 x, Vec3 meta, Vec3 v, float t, float dt) {
        if (t <= 0.001F || dt <= 0) {
            return new Vec3[]{dt <= 0 ? x : meta, dt <= 0 ? v : Vec3.ZERO};
        }
        double w = 2.0 / t, q = w * dt;
        double ex = 1.0 / (1 + q + 0.48 * q * q + 0.235 * q * q * q);
        Vec3 cambio = x.subtract(meta);
        Vec3 tmp = v.add(cambio.scale(w)).scale(dt);
        Vec3 nv = v.subtract(tmp.scale(w)).scale(ex);
        Vec3 nx = meta.add(cambio.add(tmp).scale(ex));
        return new Vec3[]{nx, nv};
    }
}
//#endif
