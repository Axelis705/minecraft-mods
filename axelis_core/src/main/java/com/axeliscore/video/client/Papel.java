//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.anim.client.PosesJugadorCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * (Cliente; para grabar, 1.20.1) Lo que hace alguien en una toma, paso por paso, como un guion: caminar, correr, saltar, mirar, gestos,
 * comer, golpear... Lo usan el jugador propio ({@link Protagonista}) y los {@link Actor}es. Los pasos se hacen en orden: los que tardan
 * (caminar, correr, saltar, esperar, comer) esperan a terminar; los demás (mirar, gesto, golpear, sostener, agacharse) son al instante,
 * así se puede saludar mientras camina:
 * <pre>
 * actor.caminar(lugar).gesto(Gestos.SALUDAR).esperar(1.5F).saltar(2).mirarCamara();
 * </pre>
 * También se pueden dar órdenes en un momento exacto de la toma con {@code Toma.en(seg, () -> actor.saltar())}.
 * <p><b>Como un jugador de verdad</b> (si no se pide {@link #exacto()}):
 * <ul>
 *     <li>Camina por un camino que busca el buscador de rutas de Minecraft ({@link Camino}): rodea muebles y paredes, sube escalones y
 *     abre las puertas de madera. Acelera y frena poco a poco y da las vueltas en curva (no se desliza ni gira en seco).</li>
 *     <li>Siempre deja 1 bloque de distancia con los demás personajes (no se encima ni se pega por detrás).</li>
 *     <li>Voltea la cabeza en 0.3 a 0.5 s (nunca de golpe), con un pulso muy leve, y de vez en cuando mira a un lado.</li>
 *     <li>Cada orden nueva empieza con un tiempo de reacción y nunca al mismo tiempo que la de otro personaje (0.2 a 0.6 s de diferencia);
 *     al llegar a un lugar hace una pausa pequeñita antes de lo siguiente.</li>
 * </ul>
 */
public abstract class Papel<T extends Papel<T>> {
    /** Velocidad al caminar y al correr, en bloques por segundo (como un jugador de verdad). */
    public static final float CAMINAR = 4.317F, CORRER = 5.612F;

    /** Un paso del guion: {@code tick} da true cuando ya terminó. */
    protected interface Paso {
        boolean tick(Papel<?> p);
    }

    /** Un paso que mueve de lugar (caminar, correr): si sigue otro igual, no frena ni hace pausa entre los dos. */
    protected interface Mover extends Paso {
    }

    /** Los personajes con guion que hay (para que no se enciman y no hagan las cosas al mismo tiempo). */
    static final List<Papel<?>> ACTIVOS = new CopyOnWriteArrayList<>();
    /** Cuándo empezó (en ms del reloj del Core) la última orden de cualquiera. */
    private static long ultimoArranque = Long.MIN_VALUE / 4;

    private final Deque<Paso> pasos = new ArrayDeque<>();
    // lo que quiere hacer ahora
    Vec3 destino;
    float velocidad = CAMINAR;
    int saltosPendientes;
    boolean saltarAhora, agachado;
    Vec3 mirarPunto;
    Supplier<? extends Entity> mirarEntidad;
    boolean mirarCamara;
    /** Qué tanto tardan sus vueltas (1 = normal, 0.3 a 0.5 s). */
    float factorGiro = 1F;
    /** Como un jugador de verdad (reacción, pausas, miradas al azar); false = hace todo justo cuando se pide. */
    boolean natural = true;
    final Random rnd;
    private final double semilla;
    // el camino
    List<Vec3> camino;
    int idxCamino, quieto, intentosCamino;
    double velActual, rumboMov = Double.NaN;
    boolean siguienteMueve;
    private Vec3 ultimaPos;
    private BlockPos ultimaPuerta;
    private int puertaTick = -100;
    // la mirada
    int tick, esperaHasta;
    private boolean estabaOcupado;
    private float ultY = Float.NaN, ultP, desdeY, desdeP, reposoY = Float.NaN, mirOffY, mirOffP;
    private int giroInicio = -1000, giroDura, miradaHasta, proxMirada = 60;

    protected Papel(String nombre) {
        this.rnd = new Random(nombre.hashCode() * 31L + 7L);
        this.semilla = rnd.nextDouble() * 100;
        this.proxMirada = 40 + rnd.nextInt(60);
        ACTIVOS.add(this);
    }

    /** La entidad (el jugador o el actor). */
    public abstract Entity entidad();

    /**
     * Lo pone en un lugar de golpe (sin caminar), viendo hacia {@code mirando} (giro de Minecraft: 0 = sur, 180 = norte). Deja de ir a
     * donde iba, pero lo demás de su guion sigue.
     */
    public abstract T ponerEn(Vec3 donde, float mirando);

    @SuppressWarnings("unchecked")
    protected final T yo() {
        return (T) this;
    }

    /** ¿Está en el piso? */
    protected boolean enSuelo() {
        Entity e = entidad();
        return e != null && e.onGround();
    }

    // ------------------------------------------------------------------ pasos que tardan

    /** Camina hasta ese lugar (sin contar la altura). */
    public T caminar(Vec3 a) {
        return ir(a, CAMINAR);
    }

    /** Corre hasta ese lugar. */
    public T correr(Vec3 a) {
        return ir(a, CORRER);
    }

    /** Va a ese lugar a tantos bloques por segundo. */
    public T ir(Vec3 a, float bloquesPorSeg) {
        int[] t = {0};
        pasos.add((Mover) p -> {
            if (t[0]++ == 0) {
                p.empezarCamino(a, bloquesPorSeg);
            }
            // llegó (lo marca quien lo mueve) o se rindió (atorado)
            if (p.destino == null || t[0] > 20 * 60) {
                p.destino = null;
                p.camino = null;
                return true;
            }
            return false;
        });
        return yo();
    }

    /** Empieza a ir a un lugar: busca el camino (si no hay, en línea recta). */
    void empezarCamino(Vec3 a, float bloquesPorSeg) {
        destino = a;
        velocidad = bloquesPorSeg;
        quieto = 0;
        intentosCamino = 0;
        buscarCamino();
        // ¿después de este paso sigue otro de moverse? (entonces no frena al llegar)
        siguienteMueve = pasos.size() > 1 && pasos.stream().skip(1).findFirst().orElse(null) instanceof Mover;
    }

    private void buscarCamino() {
        camino = Camino.buscar(entidad(), destino);
        idxCamino = 0;
        Entity e = entidad();
        if (camino != null && e != null) {
            // el primero suele ser donde ya está
            while (idxCamino < camino.size() - 1 && horizontal(e.position(), camino.get(idxCamino)) < 0.7) {
                idxCamino++;
            }
        }
    }

    /** Salta una vez (espera a caer). */
    public T saltar() {
        return saltar(1);
    }

    /** Salta {@code veces} seguidas (de emoción). Si va caminando, salta hacia adelante. */
    public T saltar(int veces) {
        int[] t = {0};
        pasos.add(p -> {
            if (t[0]++ == 0) {
                p.saltosPendientes = veces;
            }
            return p.saltosPendientes <= 0 && p.enSuelo() && t[0] > 3;
        });
        return yo();
    }

    /** Camina hasta un lugar saltando ahí mismo al llegar (por ejemplo, para atrapar algo en el aire): corre y salta en el camino. */
    public T correrYSaltar(Vec3 a, float saltarALos) {
        int[] t = {0};
        pasos.add((Mover) p -> {
            if (t[0] == 0) {
                p.empezarCamino(a, CORRER);
            }
            if (t[0] == Math.round(saltarALos * 20)) {
                p.saltosPendientes = 1;
            }
            t[0]++;
            return p.destino == null && p.saltosPendientes <= 0 && p.enSuelo() && t[0] > 3 || t[0] > 200;
        });
        return yo();
    }

    /** Espera (sin hacer nada nuevo) tantos segundos. */
    public T esperar(float seg) {
        int n = Math.max(1, Math.round(seg * 20));
        int[] t = {0};
        pasos.add(p -> ++t[0] >= n);
        return yo();
    }

    /** Espera hasta que algo pase (como mucho {@code maxSeg}). */
    public T esperarA(BooleanSupplier cond, float maxSeg) {
        int n = Math.max(1, Math.round(maxSeg * 20));
        int[] t = {0};
        pasos.add(p -> cond.getAsBoolean() || ++t[0] >= n);
        return yo();
    }

    /**
     * Come algo (gesto de comer con migajas y su sonido) durante {@code seg} segundos y al final eructa. Lo que come se le pone en la
     * mano mientras come y luego se le quita.
     */
    public T comer(ItemStack comida, float seg) {
        int n = Math.max(10, Math.round(seg * 20));
        int[] t = {0};
        ItemStack[] antes = {ItemStack.EMPTY};
        pasos.add(p -> {
            Entity e = p.entidad();
            if (!(e instanceof LivingEntity le)) {
                return true;
            }
            if (t[0] == 0) {
                antes[0] = le.getItemBySlot(EquipmentSlot.MAINHAND).copy();
                le.setItemSlot(EquipmentSlot.MAINHAND, comida.copy());
                PosesJugadorCliente.tocar(e.getId(), Gestos.ARCHIVO, Gestos.COMER, 1F);
            }
            t[0]++;
            var l = Minecraft.getInstance().level;
            if (l != null && t[0] % 4 == 0 && t[0] < n - 4) {
                Vec3 boca = e.getEyePosition().add(e.getLookAngle().scale(0.32)).add(0, -0.18, 0);
                for (int i = 0; i < 5; i++) {
                    Vec3 v = new Vec3((l.random.nextDouble() - 0.5) * 0.08, l.random.nextDouble() * 0.1 + 0.05, (l.random.nextDouble() - 0.5) * 0.08);
                    l.addParticle(new ItemParticleOption(ParticleTypes.ITEM, comida), boca.x, boca.y, boca.z, v.x, v.y, v.z);
                }
                l.playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS,
                        0.5F + 0.5F * l.random.nextInt(2), (l.random.nextFloat() - l.random.nextFloat()) * 0.2F + 1F, false);
            }
            if (t[0] >= n) {
                PosesJugadorCliente.parar(e.getId());
                le.setItemSlot(EquipmentSlot.MAINHAND, antes[0]);
                if (l != null) {
                    l.playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5F,
                            l.random.nextFloat() * 0.1F + 0.9F, false);
                }
                return true;
            }
            return false;
        });
        return yo();
    }

    // ------------------------------------------------------------------ pasos al instante

    /** Hace algo propio en este punto del guion. */
    public T hacer(Runnable r) {
        pasos.add(p -> {
            r.run();
            return true;
        });
        return yo();
    }

    /** Voltea a ver un lugar (y se queda viéndolo). */
    public T mirar(Vec3 punto) {
        return hacer(() -> {
            mirarPunto = punto;
            mirarEntidad = null;
            mirarCamara = false;
        });
    }

    /** Voltea a ver a alguien (y lo sigue con la mirada). */
    public T mirar(Supplier<? extends Entity> quien) {
        return hacer(() -> {
            mirarPunto = null;
            mirarEntidad = quien;
            mirarCamara = false;
        });
    }

    /** Voltea a ver la cámara de la toma. */
    public T mirarCamara() {
        return hacer(() -> {
            mirarPunto = null;
            mirarEntidad = null;
            mirarCamara = true;
        });
    }

    /** Deja de ver algo en especial (ve hacia donde camina). */
    public T mirarAdelante() {
        return hacer(() -> {
            mirarPunto = null;
            mirarEntidad = null;
            mirarCamara = false;
        });
    }

    /** Qué tan rápido voltea (grados por segundo; normal 280 = vueltas de 0.3 a 0.5 s; 120 = más calmado). */
    public T volteo(float gradosPorSeg) {
        return hacer(() -> factorGiro = Mth.clamp(280F / Math.max(30F, gradosPorSeg), 0.7F, 2.5F));
    }

    /** Hace todo justo cuando se pide (sin tiempo de reacción, pausas ni miradas al azar): para cosas que dependen del segundo exacto. */
    public T exacto() {
        natural = false;
        return yo();
    }

    /** Vuelve a moverse como un jugador de verdad (lo normal). */
    public T natural() {
        natural = true;
        return yo();
    }

    /** Un gesto de {@link Gestos} (saludar, aplaudir, festejar...). */
    public T gesto(String nombre) {
        return gesto(Gestos.ARCHIVO, nombre, 1F);
    }

    /** Un gesto de otro archivo de animaciones (de un mod), a esa velocidad. */
    public T gesto(ResourceLocation archivo, String nombre, float vel) {
        return hacer(() -> {
            Entity e = entidad();
            if (e != null) {
                PosesJugadorCliente.tocar(e.getId(), archivo, nombre, vel);
            }
        });
    }

    /** Termina el gesto que esté haciendo (suave). */
    public T pararGesto() {
        return hacer(() -> {
            Entity e = entidad();
            if (e != null) {
                PosesJugadorCliente.parar(e.getId());
            }
        });
    }

    /**
     * Abre ({@code true}) o cierra una puerta con la mano, en este punto del guion (con su sonido). Las puertas de madera que hay en su
     * camino las abre solo; esto es para abrirla despacito antes de entrar o cerrarla al salir.
     */
    public T puerta(BlockPos puerta, boolean abrir) {
        return hacer(() -> ponerPuerta(puerta, abrir));
    }

    /** Mueve el brazo como para golpear o tomar algo. */
    public T golpear() {
        return hacer(() -> {
            if (entidad() instanceof LivingEntity le) {
                le.swing(InteractionHand.MAIN_HAND);
            }
        });
    }

    /** Se agacha (true) o se levanta (false). */
    public T agacharse(boolean si) {
        return hacer(() -> agachado = si);
    }

    /** Le pone algo en la mano (vacío = nada). */
    public T sostener(ItemStack cosa) {
        return hacer(() -> {
            if (entidad() instanceof LivingEntity le) {
                le.setItemSlot(EquipmentSlot.MAINHAND, cosa.copy());
            }
        });
    }

    // ------------------------------------------------------------------ estado

    /** ¿Todavía tiene pasos por hacer? */
    public boolean ocupado() {
        return !pasos.isEmpty() || destino != null || saltosPendientes > 0;
    }

    /** Olvida todo lo que tenía pendiente y se queda quieto. */
    public T cortar() {
        pasos.clear();
        destino = null;
        camino = null;
        saltosPendientes = 0;
        saltarAhora = false;
        return yo();
    }

    /** (Al ponerlo de golpe en otro lugar) Olvida el camino y hacia dónde volteaba. */
    protected void reiniciarMovimiento() {
        destino = null;
        camino = null;
        saltosPendientes = 0;
        velActual = 0;
        rumboMov = Double.NaN;
        ultY = Float.NaN;
        reposoY = Float.NaN;
        giroInicio = -1000;
        miradaHasta = 0;
    }

    /** (Cada tick, quien lo mueve) Avanza el guion. */
    protected void tickGuion() {
        tick++;
        // una orden nueva (estaba sin nada que hacer) empieza con un tiempo de reacción, y nunca junto con la de otro
        if (natural && !pasos.isEmpty() && !estabaOcupado) {
            esperaHasta = tick + reaccion();
        }
        if (tick >= esperaHasta) {
            // varios pasos instantáneos en el mismo tick; uno que tarda detiene la fila
            for (int i = 0; i < 64 && !pasos.isEmpty(); i++) {
                Paso p = pasos.peek();
                boolean listo;
                try {
                    listo = p.tick(this);
                } catch (RuntimeException ex) {
                    com.axeliscore.AxelisCore.LOGGER.warn("AXCORE_GRABAR paso del guion: {}", ex.toString());
                    listo = true;
                }
                if (!listo) {
                    break;
                }
                pasos.poll();
                // al llegar a un lugar, una pausa pequeñita antes de hacer lo que sigue
                if (natural && p instanceof Mover && !pasos.isEmpty() && !(pasos.peek() instanceof Mover)) {
                    esperaHasta = tick + 3 + rnd.nextInt(5);
                    break;
                }
            }
        }
        estabaOcupado = !pasos.isEmpty() || destino != null || saltosPendientes > 0;
        Entity e = entidad();
        if (e != null && destino != null) {
            Vec3 pos = e.position();
            double umbral = siguienteMueve ? 0.45 : Math.max(0.1, velActual * 0.7);
            if (horizontal(pos, destino) < umbral) {
                destino = null;
                camino = null;
            } else {
                // ¿atorado? (no avanza): buscar el camino otra vez; a la tercera se rinde
                if (ultimaPos != null && horizontal(pos, ultimaPos) < 0.015 && tick >= esperaHasta) {
                    if (++quieto > 25) {
                        quieto = 0;
                        if (++intentosCamino >= 3) {
                            destino = null;
                            camino = null;
                        } else {
                            buscarCamino();
                        }
                    }
                } else {
                    quieto = 0;
                }
                // escalón de un bloque entero en el camino (terreno): saltar como jugador (las escaleras y losas se suben caminando)
                if (camino != null && idxCamino < camino.size() && enSuelo()) {
                    Vec3 sig = camino.get(idxCamino);
                    if (sig.y > e.getY() + 0.7 && horizontal(pos, sig) < 1.4 && Camino.hayQueSaltar(e.level(), sig)) {
                        saltarAhora = true;
                    }
                }
            }
            ultimaPos = pos;
        }
        if (saltosPendientes > 0 && enSuelo() && !saltarAhora) {
            saltarAhora = true;
            saltosPendientes--;
        }
    }

    /** Ticks de reacción para una orden nueva: 0.15 a 0.35 s, y al menos 0.2 s después de la última orden de otro personaje. */
    private int reaccion() {
        long ahora = com.axeliscore.plat.Reloj.ms();
        int base = 3 + rnd.nextInt(5);
        long falta = ultimoArranque + 200 + rnd.nextInt(260) - ahora;
        int t = Math.max(base, (int) Math.ceil(falta / 50.0));
        t = Math.min(t, 14);
        ultimoArranque = ahora + t * 50L;
        return t;
    }

    static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** El punto del camino al que va ahora. */
    private Vec3 puntoDelCamino(Vec3 pos) {
        if (camino == null || camino.isEmpty()) {
            return destino;
        }
        while (idxCamino < camino.size() - 1 && horizontal(pos, camino.get(idxCamino)) < 0.65) {
            idxCamino++;
        }
        return camino.get(Math.min(idxCamino, camino.size() - 1));
    }

    /** Lo que le falta por caminar (por el camino). */
    private double falta(Vec3 pos) {
        if (camino == null || camino.isEmpty()) {
            return horizontal(pos, destino);
        }
        int i = Math.min(idxCamino, camino.size() - 1);
        double d = horizontal(pos, camino.get(i));
        for (int k = i; k < camino.size() - 1; k++) {
            d += horizontal(camino.get(k), camino.get(k + 1));
        }
        return d;
    }

    /** Hacia dónde quiere moverse en este tick (bloques por tick, horizontal) o cero. */
    protected Vec3 quiereIr() {
        Entity e = entidad();
        if (e == null) {
            return Vec3.ZERO;
        }
        Vec3 pos = e.position();
        Vec3 deseo = Vec3.ZERO;
        double vmax = velocidad / 20.0;
        if (destino != null && tick >= esperaHasta) {
            Vec3 obj = puntoDelCamino(pos);
            double resta = falta(pos);
            // acelera y frena poco a poco (al final del último tramo frena en ~1.5 bloques)
            double quiereVel = siguienteMueve ? vmax : vmax * Mth.clamp(resta / 1.5, 0.2, 1.0);
            velActual = velActual < quiereVel ? Math.min(quiereVel, velActual + vmax * 0.085) : Math.max(quiereVel, velActual - vmax * 0.14);
            // da las vueltas en curva (giro limitado), salvo muy cerca del punto
            double quiere = Math.toDegrees(Math.atan2(obj.z - pos.z, obj.x - pos.x));
            if (Double.isNaN(rumboMov) || velActual < 1e-3) {
                rumboMov = quiere;
            }
            double dif = Mth.wrapDegrees(quiere - rumboMov);
            double maxGiro = horizontal(pos, obj) < 0.9 ? 45 : 14;
            rumboMov += Mth.clamp(dif, -maxGiro, maxGiro);
            if (Math.abs(dif) > 100) {
                velActual *= 0.8;
            }
            double v = Math.min(velActual, resta);
            double r = Math.toRadians(rumboMov);
            deseo = new Vec3(Math.cos(r) * v, 0, Math.sin(r) * v);
            abrirPuertas(pos);
        } else if (destino == null) {
            velActual = 0;
            rumboMov = Double.NaN;
        }
        // siempre 1 bloque de distancia con los demás: se hace a un lado y no se pega por detrás
        for (Papel<?> o : ACTIVOS) {
            Entity oe = o == this ? null : o.entidad();
            if (oe == null || oe == e || oe.level() != e.level()) {
                continue;
            }
            double dx = pos.x - oe.getX(), dz = pos.z - oe.getZ(), d = Math.hypot(dx, dz);
            if (d < 1e-3 || d > 1.7) {
                continue;
            }
            if (d < 1.15) {
                double k = (1.15 - d) * 0.12;
                deseo = deseo.add(dx / d * k, 0, dz / d * k);
            }
            double l = deseo.horizontalDistance();
            if (destino != null && l > 1e-4) {
                double adelante = (-dx * deseo.x - dz * deseo.z) / (d * l);
                if (adelante > 0.7) {
                    deseo = deseo.scale(Mth.clamp((d - 1.0) / 0.7, 0.0, 1.0));
                }
            }
        }
        return deseo;
    }

    /** Si en lo que sigue del camino hay una puerta de madera cerrada, la abre (con la mano) un poco antes de llegar. */
    private void abrirPuertas(Vec3 pos) {
        var l = Minecraft.getInstance().level;
        if (l == null || camino == null) {
            return;
        }
        for (int k = idxCamino; k < Math.min(camino.size(), idxCamino + 3); k++) {
            Vec3 q = camino.get(k);
            if (horizontal(pos, q) > 2.2) {
                break;
            }
            BlockPos puerta = Camino.puertaCerrada(l, q);
            if (puerta != null && !(puerta.equals(ultimaPuerta) && tick - puertaTick < 30)) {
                ultimaPuerta = puerta;
                puertaTick = tick;
                ponerPuerta(puerta, true);
            }
        }
    }

    /** Abre o cierra una puerta (lo hace el servidor de este mundo, con su sonido) moviendo el brazo. */
    protected void ponerPuerta(BlockPos p, boolean abrir) {
        Minecraft mc = Minecraft.getInstance();
        var s = mc.getSingleplayerServer();
        if (s != null && mc.level != null) {
            var dim = mc.level.dimension();
            s.execute(() -> {
                var sl = s.getLevel(dim);
                if (sl == null) {
                    return;
                }
                var st = sl.getBlockState(p);
                if (st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d && st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN) != abrir) {
                    d.setOpen(null, sl, st, p, abrir);
                }
            });
        }
        if (entidad() instanceof LivingEntity le) {
            le.swing(InteractionHand.MAIN_HAND);
        }
    }

    /** Toma (y borra) las ganas de saltar en este tick. */
    protected boolean tomarSalto() {
        boolean s = saltarAhora;
        saltarAhora = false;
        return s;
    }

    /** A dónde quiere ver ahora (null = a donde camina, o se queda como está). */
    protected Vec3 quiereMirar() {
        if (mirarCamara) {
            return Grabadora.grabando() ? Grabadora.ojo() : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        }
        if (mirarEntidad != null) {
            Entity o = mirarEntidad.get();
            return o == null ? null : o.getEyePosition();
        }
        return mirarPunto;
    }

    /** Giro y cabeceo para ver un punto desde los ojos. */
    protected static float[] angulos(Entity e, Vec3 punto) {
        Vec3 d = punto.subtract(e.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z)));
        return new float[]{yaw, Mth.clamp(pitch, -80F, 80F)};
    }

    /**
     * (Cada tick, quien lo mueve) Hacia dónde ve: vueltas de 0.3 a 0.5 s con arranque y frenado suaves (nunca de golpe), la cabeza sin
     * ángulos raros (ni muy arriba ni muy abajo), un pulso muy leve y, de vez en cuando, una mirada a un lado.
     *
     * @param ir lo que se mueve en este tick (para ver hacia donde camina si no ve nada en especial)
     * @return giro y cabeceo nuevos
     */
    protected float[] mirada(Entity e, float yaw, float pitch, Vec3 ir) {
        Vec3 m = quiereMirar();
        boolean mueve = ir.horizontalDistanceSqr() > 2.5e-4;
        float ty, tp;
        if (m != null) {
            float[] a = angulos(e, m);
            ty = a[0];
            tp = a[1];
            reposoY = ty;
        } else if (mueve) {
            ty = (float) Math.toDegrees(Math.atan2(-ir.x, ir.z));
            tp = 2F;
            reposoY = ty;
        } else {
            ty = Float.isNaN(reposoY) ? yaw : reposoY;
            tp = 0F;
        }
        // como un jugador: la cabeza ni muy arriba ni muy abajo (y sin ver al suelo de más: la cara a la cámara o a lo importante)
        tp = Mth.clamp(tp, m != null ? -60F : -12F, m != null ? 38F : 12F);
        if (natural) {
            boolean gesto = PosesJugadorCliente.animando(e);
            if (tick < miradaHasta) {
                ty += mirOffY;
                tp += mirOffP;
            } else if (tick >= proxMirada && !gesto) {
                // una mirada a un lado (más corta y chica si está viendo algo)
                float amp = m != null ? 9F + rnd.nextFloat() * 9F : 16F + rnd.nextFloat() * 22F;
                mirOffY = (rnd.nextBoolean() ? 1 : -1) * amp;
                mirOffP = -5F + rnd.nextFloat() * 7F;
                miradaHasta = tick + 10 + rnd.nextInt(12);
                proxMirada = miradaHasta + (m != null ? 80 + rnd.nextInt(80) : 45 + rnd.nextInt(75));
                ty += mirOffY;
                tp += mirOffP;
            }
            // el pulso de la mano en el mouse (casi nada)
            double t = tick / 20.0 + semilla;
            ty += (float) (0.7 * Math.sin(t * 0.9) + 0.35 * Math.sin(t * 2.3 + 1.1));
            tp += (float) (0.45 * Math.sin(t * 0.7 + 2.0) + 0.25 * Math.sin(t * 1.9 + 0.4));
        }
        // si lo que quiere ver cambió de golpe: una vuelta de 0.3 a 0.5 s (arranca y frena suave)
        if (Float.isNaN(ultY) || Math.abs(Mth.wrapDegrees(ty - ultY)) > 12F || Math.abs(tp - ultP) > 10F) {
            float ang = Math.max(Math.abs(Mth.wrapDegrees(ty - yaw)), Math.abs(tp - pitch));
            desdeY = yaw;
            desdeP = pitch;
            giroInicio = tick;
            giroDura = ang < 3F ? 0 : Math.round(20F * factorGiro * (0.3F + 0.2F * Math.min(1F, ang / 120F)));
        }
        ultY = ty;
        ultP = tp;
        if (tick - giroInicio < giroDura) {
            float k = (tick - giroInicio + 1) / (float) giroDura;
            k = k * k * k * (k * (k * 6 - 15) + 10);
            return new float[]{desdeY + Mth.wrapDegrees(ty - desdeY) * k, desdeP + (tp - desdeP) * k};
        }
        // ya volteó: sigue suave a lo que ve (si se mueve)
        return new float[]{yaw + Mth.wrapDegrees(ty - yaw) * 0.3F, pitch + (tp - pitch) * 0.3F};
    }
}
//#endif
