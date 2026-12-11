package com.axeliscore.arma.client;

import com.axeliscore.ui.Ui;
import com.axeliscore.arma.ArmaDef;
import com.axeliscore.arma.ArmaItem;
import com.axeliscore.arma.Armas;
import com.axeliscore.fx.client.Brillos;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * (Cliente) Las armas en tu mano: disparar con clic izquierdo (mantener en las automáticas), apuntar con clic derecho, recargar con R. El
 * disparo se ve y se oye al instante (fogonazo, raya de la bala, casquillo, retroceso de la cámara y del arma); el servidor lo comprueba.
 * También dibuja la mira, las balas que quedan y la mira telescópica.
 */
public final class ArmasCliente {
    private ArmasCliente() {
    }

    private static final Map<String, Armas.EstadoMsg> ESTADOS = new HashMap<>();
    /** Lo que el cliente cree que hay (baja al disparar, el servidor lo corrige). */
    private static final Map<String, Integer> BALAS = new HashMap<>();
    private static int seq, tick;
    private static int ultimoDisparo = -100;
    private static boolean antesAbajo;
    private static String armaAntes = "";
    /** Recarga vista en este cliente: cuándo empezó (tick) y cuánto dura. */
    private static int recargaInicio = -1, recargaDur;
    /** 0..1: qué tanto se está apuntando (sube y baja suave). */
    static float apunta, apuntaO;
    /** El culatazo (sube de golpe al disparar y baja solo) y el giro que falta de la cámara. */
    static float kick, kickO;
    private static float subePendiente, ladoPendiente, bajaPendiente;
    /** Para la mira: qué tan abierta (sube al disparar y al moverse). */
    private static float abierta, abiertaO;
    /** La marca de impacto en la cruz (ticks que le quedan) y si fue en la cabeza. */
    private static int marca;
    private static boolean marcaCabeza;
    /** Para mover el arma al caminar y al girar (se lleva aquí: los campos del jugador cambian de versión a versión). */
    static float paso, pasoO, bob, bobO, swayX, swayXO, swayY, swayYO;
    private static float yawAntes, pitchAntes;
    /** Para el tambor del revólver: cuántos disparos van (gira uno por disparo). */
    static int disparos;
    static float fogonazo;
    private static boolean pedirRecarga;
    /** Para las pruebas automáticas: apuntar como si se tuviera apretado el clic derecho, y disparar una vez. */
    public static boolean pruebaApuntar;
    private static boolean pruebaClic;

    public static void pruebaDisparar() {
        pruebaClic = true;
    }

    // ------------------------------------------------------------------ arranque

    /** (Core) Al arrancar el cliente. */
    public static void init() {
        com.axeliscore.fx.client.Hud.add(ArmasCliente::hud);
        // un proyectil mío le pegó a alguien (lo avisa el servidor): la misma marca en la mira que con las balas
        com.axeliscore.data.client.ClientData.listen("axelis_core:arma_marca", tag -> marcar(1, com.axeliscore.plat.Nbt.b(tag, "cabeza")));
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> tick());
        //$$ net.minecraftforge.client.event.ComputeFovModifierEvent.BUS.addListener(ArmasCliente::fov);
        //$$ net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered.Attack.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered.Attack>) e -> {
        //$$             if (enMano() == null) {
        //$$                 return false;
        //$$             }
        //$$             e.setSwingHand(false);
        //$$             return true;
        //$$         });
        //$$ net.minecraftforge.client.event.RenderHandEvent.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.client.event.RenderHandEvent>) ArmaRenderer::mano);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                tick();
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ArmasCliente::fov);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ArmasCliente::clic);
        //#if MC < 1.20.5
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ArmasCliente::mira);
        //#endif
        //#endif
    }

    /** La parte del cuadro entre dos ticks (para que todo se mueva suave). */
    static float pt() {
        //#if MC >= 1.21.2
        //$$ return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        //#elif MC >= 1.21
        //$$ return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        //#else
        return Minecraft.getInstance().getFrameTime();
        //#endif
    }

    /** (Core) La tecla de recargar (la pide el Core en su constructor). */
    public static void teclaRecargar() {
        pedirRecarga = true;
    }

    /** El arma en la mano del jugador propio (null si no trae). */
    /** Cuántas veces he acertado desde que abrí el juego (para las pruebas). */
    public static int aciertos;

    /** Le pegué a alguien (con balas, o con un proyectil que avisa el servidor): la marca en la mira, el "¡tac!" y, con el estilo, un golpecito de cámara. */
    static void marcar(int pego, boolean cabeza) {
        ArmaDef d = enMano();
        LocalPlayer p = Minecraft.getInstance().player;
        if (d == null || p == null) {
            return;
        }
        marca = 6;
        marcaCabeza = cabeza;
        aciertos++;
        if (com.axeliscore.AxelisCore.esAxelis(d.id.getNamespace())) {
            com.axeliscore.fx.client.FxClient.fx(com.axeliscore.fx.Fx.SHAKE, 0, cabeza ? 0.22F : 0.12F, 4);
        }
        sonido(p.getEyePosition(), d.sonidoImpacto, 0.55F + Math.min(0.35F, pego * 0.05F), cabeza ? 1.3F : 0.95F + p.getRandom().nextFloat() * 0.1F);
    }

    public static ArmaDef enMano() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return null;
        }
        ItemStack st = p.getMainHandItem();
        return st.getItem() instanceof ArmaItem ai ? ai.def() : null;
    }

    //#if MC < 26.1
    /** No pegar ni romper bloques con el arma (el clic izquierdo es disparar). */
    private static void clic(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered e) {
        if (e.isAttack() && enMano() != null) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    //#if MC < 1.20.5
    /** Sin la cruz de Minecraft (se dibuja la del arma). */
    private static void mira(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre e) {
        if (e.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id()) && enMano() != null) {
            e.setCanceled(true);
        }
    }
    //#endif
    //#endif

    private static void fov(net.minecraftforge.client.event.ComputeFovModifierEvent e) {
        ArmaDef d = enMano();
        if (d == null) {
            return;
        }
        float a = apuntaO + (apunta - apuntaO) * pt();
        e.setNewFovModifier(e.getNewFovModifier() * Mth.lerp(a, 1F, d.zoom));
    }

    // ------------------------------------------------------------------ lo que manda el servidor

    public static void recibirEstado(Armas.EstadoMsg m) {
        ESTADOS.put(m.arma(), m);
        BALAS.put(m.arma(), m.balas());
        if (m.recargaFalta() > 0) {
            recargaDur = m.recargaDur();
            recargaInicio = tick - (m.recargaDur() - m.recargaFalta());
        } else {
            recargaInicio = -1;
        }
    }

    /** Otro jugador disparó: su fogonazo, las rayas, los impactos y el casquillo. */
    public static void recibirEfecto(Armas.Efecto m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        ArmaDef d = Armas.def(Ids.parse(m.arma()));
        if (d == null) {
            return;
        }
        Entity quien = mc.level.getEntity(m.quien());
        Vec3 ojo = new Vec3(m.x(), m.y(), m.z());
        Vec3 dir = new Vec3(m.fin()[0] - m.x(), m.fin()[1] - m.y(), m.fin()[2] - m.z()).normalize();
        Vec3 boca = ojo.add(dir.scale(0.9)).add(0, -0.25, 0);
        if (quien != null) {
            Vec3 der = new Vec3(-Math.cos(Math.toRadians(quien.getYRot())), 0, -Math.sin(Math.toRadians(quien.getYRot())));
            boca = boca.add(der.scale(0.28));
        }
        fogonazoEn(d, boca, dir);
        for (int i = 0; i < m.tipo().length; i++) {
            Vec3 f = new Vec3(m.fin()[i * 3], m.fin()[i * 3 + 1], m.fin()[i * 3 + 2]);
            if (d.proyectil == null) {
                rastro(d, boca, f);
                impacto(f, m.tipo()[i], dir);
            }
        }
    }

    // ------------------------------------------------------------------ cada tick

    private static void tick() {
        tick++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        apuntaO = apunta;
        kickO = kick;
        abiertaO = abierta;
        if (marca > 0) {
            marca--;
        }
        kick *= 0.55F;
        fogonazo = Math.max(0, fogonazo - 1);
        pasoO = paso;
        bobO = bob;
        swayXO = swayX;
        swayYO = swayY;
        if (p != null) {
            double h = p.onGround() ? p.getDeltaMovement().horizontalDistance() : 0;
            paso += (float) h * 1.6F;
            bob += ((float) Math.min(0.1, h) - bob) * 0.4F;
            float dy = Mth.wrapDegrees(p.getYRot() - yawAntes), dx = p.getXRot() - pitchAntes;
            swayY += (-dy * 1.2F - swayY) * 0.3F;
            swayX += (-dx * 1.2F - swayX) * 0.3F;
            yawAntes = p.getYRot();
            pitchAntes = p.getXRot();
        }
        ArmaDef d = enMano();
        if (p == null || d == null) {
            apunta = Math.max(0, apunta - 0.25F);
            antesAbajo = false;
            armaAntes = "";
            pedirRecarga = false;
            return;
        }
        String id = d.id.toString();
        if (!id.equals(armaAntes)) {
            // cambió de arma: se le pregunta al servidor cómo va (y no se dispara solo)
            armaAntes = id;
            recargaInicio = -1;
            antesAbajo = true;
        }
        boolean libre = com.axeliscore.plat.client.Screens.current() == null && !p.isSpectator();
        boolean recargando = recargando();
        float meta = libre && (mc.options.keyUse.isDown() || pruebaApuntar) && !recargando && !p.isSprinting() ? 1F : 0F;
        apunta += (meta - apunta) * 0.35F;
        // retroceso de la cámara: sube rápido y regresa poco a poco
        if (subePendiente > 0.01F || Math.abs(ladoPendiente) > 0.01F) {
            float s = subePendiente * 0.6F, l = ladoPendiente * 0.6F;
            p.setXRot(p.getXRot() - s);
            p.setYRot(p.getYRot() + l);
            subePendiente -= s;
            ladoPendiente -= l;
            bajaPendiente += s * 0.55F;
        } else if (bajaPendiente > 0.01F) {
            float b = bajaPendiente * 0.18F;
            p.setXRot(p.getXRot() + b);
            bajaPendiente -= b;
        }
        double mov = p.getDeltaMovement().horizontalDistance();
        abierta += ((float) Math.min(1, mov * 4) * 0.6F - abierta) * 0.2F;
        boolean abajo = libre && (mc.options.keyAttack.isDown() || pruebaClic);
        pruebaClic = false;
        if (pedirRecarga && libre) {
            pedirRecarga = false;
            Armas.NET.toServer(new Armas.Recargar(0));
        }
        pedirRecarga = false;
        if (abajo && (!antesAbajo || d.automatica)) {
            disparar(p, d);
        }
        antesAbajo = abajo;
    }

    static boolean recargando() {
        return recargaInicio >= 0 && tick - recargaInicio < recargaDur;
    }

    /** 0..1 cuánto va la recarga (-1 si no recarga). */
    static float recarga(float pt) {
        if (!recargando()) {
            return -1;
        }
        return Mth.clamp((tick - recargaInicio + pt) / Math.max(1, recargaDur), 0, 1);
    }

    private static int cadencia(ArmaDef d) {
        Armas.EstadoMsg e = ESTADOS.get(d.id.toString());
        return e != null ? e.cadencia() : d.cadencia;
    }

    static int balas(ArmaDef d) {
        Integer b = BALAS.get(d.id.toString());
        return b != null ? b : d.cargador;
    }

    private static int cargador(ArmaDef d) {
        Armas.EstadoMsg e = ESTADOS.get(d.id.toString());
        return e != null ? e.cargador() : d.cargador;
    }

    private static void disparar(LocalPlayer p, ArmaDef d) {
        if (tick - ultimoDisparo < cadencia(d)) {
            return;
        }
        if (recargando() && !(d.tipoRecarga == ArmaDef.Recarga.UNO_A_UNO && balas(d) > 0)) {
            return;
        }
        if (balas(d) <= 0) {
            sonido(p.position(), d.sonidoVacio, 0.6F, 1.2F);
            ultimoDisparo = tick;
            Armas.NET.toServer(new Armas.Recargar(0));
            return;
        }
        recargaInicio = -1;
        ultimoDisparo = tick;
        seq++;
        boolean apuntando = apunta > 0.5F;
        Armas.NET.toServer(new Armas.Disparo(seq, p.getYRot(), p.getXRot(), apuntando));
        BALAS.put(d.id.toString(), balas(d) - 1);
        disparos++;
        // lo que se ve y se oye
        sonido(p.getEyePosition(), d.sonidoDisparo, d.proyectil == null ? 1.6F : 1F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        kick = 1F;
        fogonazo = 2;
        float k = apuntando ? 0.6F : 1F;
        subePendiente += d.retroceso * k;
        ladoPendiente += (p.getRandom().nextFloat() - 0.5F) * 2F * d.retrocesoLado * k;
        abierta = Math.min(1.6F, abierta + 0.45F);
        Vec3 ojo = p.getEyePosition();
        Vec3 dir = Vec3.directionFromRotation(p.getXRot(), p.getYRot());
        Vec3 boca = boca(p, dir, apuntando);
        fogonazoEn(d, boca, dir);
        if (d.casquillos) {
            Vec3 der = dir.cross(new Vec3(0, 1, 0)).normalize();
            Brillos.add(Brillos.CHISPA, boca.x - dir.x * 0.5 + der.x * 0.1, boca.y + 0.05, boca.z - dir.z * 0.5 + der.z * 0.1,
                    der.x * 0.12 + (p.getRandom().nextFloat() - 0.5F) * 0.03, 0.14, der.z * 0.12, 0xE8C060, 0x8A6A30, 0.05F, 0.05F, 30, 0.035F,
                    0.94F, 0.9F);
        }
        if (d.proyectil != null) {
            return;
        }
        // las mismas balas que calcula el servidor (misma semilla): se ve la raya y el impacto al instante
        Random rnd = new Random(seq * 341873128712L + p.getId() * 132897987541L);
        int perd = Math.max(1, ESTADOS.containsKey(d.id.toString()) ? ESTADOS.get(d.id.toString()).perdigones() : d.perdigones);
        float disp = apuntando ? d.dispersionApuntando : d.dispersion;
        int pego = 0;
        boolean cabeza = false;
        for (int i = 0; i < perd; i++) {
            Vec3 r = desviar(dir, disp, rnd);
            Object[] h = rayo(p, d, ojo, r, d.alcance);
            Vec3 f = (Vec3) h[0];
            rastro(d, boca, f);
            impacto(f, (int) h[1], r);
            if ((int) h[1] >= 2) {
                pego++;
                cabeza |= (int) h[1] == 3;
            }
        }
        // le pegaste: la marca en la cruz y el "¡tac!" (uno solo aunque peguen varios perdigones)
        if (pego > 0) {
            marcar(pego, cabeza);
        }
    }

    /** Dónde está la boca del cañón (aprox.): enfrente, un poco abajo y a la derecha (en medio al apuntar). */
    static Vec3 boca(LocalPlayer p, Vec3 dir, boolean apuntando) {
        Vec3 der = dir.cross(new Vec3(0, 1, 0));
        der = der.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : der.normalize();
        Vec3 arriba = der.cross(dir).normalize();
        return p.getEyePosition().add(dir.scale(1.0)).add(der.scale(apuntando ? 0.02 : 0.22)).add(arriba.scale(apuntando ? -0.08 : -0.17));
    }

    private static Object[] rayo(LocalPlayer p, ArmaDef d, Vec3 desde, Vec3 dir, float alcance) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 hasta = desde.add(dir.scale(alcance));
        BlockHitResult bh = mc.level.clip(new ClipContext(desde, hasta, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 fin = bh.getType() == HitResult.Type.MISS ? hasta : bh.getLocation();
        int tipo = bh.getType() == HitResult.Type.MISS ? 0 : 1;
        double mejor = Double.MAX_VALUE;
        for (Entity e : mc.level.getEntities(p, new AABB(desde, fin).inflate(1), x -> x instanceof LivingEntity && x.isAlive() && x.isPickable())) {
            if (!d.puedeDanar(e)) {
                continue;
            }
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.12).clip(desde, fin);
            if (hit.isPresent() && desde.distanceToSqr(hit.get()) < mejor) {
                mejor = desde.distanceToSqr(hit.get());
                tipo = hit.get().y >= e.getEyeY() - e.getBbHeight() * 0.12 && e.getBbHeight() > 0.5 ? 3 : 2;
                if (d.atraviesa <= 1) {
                    fin = hit.get();
                }
            }
        }
        return new Object[] {fin, tipo};
    }

    private static Vec3 desviar(Vec3 dir, float grados, Random r) {
        if (grados <= 0) {
            return dir;
        }
        double a = Math.toRadians(grados) * r.nextGaussian() * 0.5;
        double b = Math.toRadians(grados) * r.nextGaussian() * 0.5;
        Vec3 arriba = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 lado = dir.cross(arriba).normalize();
        Vec3 up = lado.cross(dir).normalize();
        return dir.add(lado.scale(Math.tan(a))).add(up.scale(Math.tan(b))).normalize();
    }

    // ------------------------------------------------------------------ efectos

    static void fogonazoEn(ArmaDef d, Vec3 boca, Vec3 dir) {
        if (d.colorFogonazo != 0) {
            Brillos.add(Brillos.LUZ, boca.x, boca.y, boca.z, 0, 0, 0, d.colorFogonazo, 0xFF6020, 0.9F, 0.4F, 3, 0, 0, 1.4F);
            Brillos.add(Brillos.DESTELLO, boca.x, boca.y, boca.z, 0, 0, 0, 0xFFF4D0, d.colorFogonazo, 0.55F, 0.3F, 2, 0, 0, 1.6F);
            for (int i = 0; i < 3; i++) {
                Brillos.add(Brillos.CHISPA, boca.x, boca.y, boca.z, dir.x * 0.4 + (Math.random() - 0.5) * 0.15, dir.y * 0.4 + (Math.random() - 0.5) * 0.15,
                        dir.z * 0.4 + (Math.random() - 0.5) * 0.15, 0xFFE0A0, 0xFF7020, 0.06F, 0.03F, 4 + (int) (Math.random() * 3), 0.02F, 0.8F, 1.2F);
            }
        }
        if (d.humo) {
            for (int i = 0; i < 2; i++) {
                Brillos.add(Brillos.HUMO, boca.x + dir.x * 0.2, boca.y + dir.y * 0.2, boca.z + dir.z * 0.2, dir.x * 0.03, 0.02, dir.z * 0.03,
                        0xD0D0D0, 0x909090, 0.2F, 0.7F, 22 + i * 6, -0.002F, 0.92F, 0.35F);
            }
        }
    }

    static void rastro(ArmaDef d, Vec3 boca, Vec3 fin) {
        if (d.colorRastro == 0) {
            return;
        }
        Vec3 v = fin.subtract(boca);
        double l = v.length();
        if (l < 1.5) {
            return;
        }
        Brillos.add(Brillos.TRAZO, boca.x, boca.y, boca.z, v.x, v.y, v.z, d.colorRastro, d.colorRastro, 0.035F, (float) Math.min(6, l * 0.4), 3, 0, 0,
                1.3F);
    }

    /** El golpe de la bala: polvo y chispas en un bloque, un destello en una criatura (más grande en la cabeza). */
    static void impacto(Vec3 f, int tipo, Vec3 dir) {
        Minecraft mc = Minecraft.getInstance();
        if (tipo == 1) {
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(f.add(dir.scale(0.05)));
            var st = mc.level.getBlockState(bp);
            if (!st.isAir()) {
                for (int i = 0; i < 5; i++) {
                    mc.level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, st),
                            f.x, f.y, f.z, -dir.x * 0.1 + (Math.random() - 0.5) * 0.1, 0.1, -dir.z * 0.1 + (Math.random() - 0.5) * 0.1);
                }
            }
            Brillos.add(Brillos.DESTELLO, f.x - dir.x * 0.05, f.y - dir.y * 0.05, f.z - dir.z * 0.05, 0, 0, 0, 0xFFE8B0, 0xFF9040, 0.25F, 0.1F, 3, 0, 0,
                    1.2F);
            Brillos.add(Brillos.HUMO, f.x, f.y, f.z, 0, 0.01, 0, 0xB8B0A0, 0x908878, 0.15F, 0.45F, 18, -0.001F, 0.9F, 0.4F);
        } else if (tipo == 2 || tipo == 3) {
            boolean cab = tipo == 3;
            Brillos.add(Brillos.DESTELLO, f.x, f.y, f.z, 0, 0, 0, cab ? 0xFFF060 : 0xFFFFFF, cab ? 0xFF8020 : 0xFFB070, cab ? 0.6F : 0.32F, 0.1F, 4, 0,
                    0, 1.5F);
            if (cab) {
                sonido(f, "minecraft:entity.arrow.hit_player", 0.5F, 1.6F);
            }
        }
    }

    static void sonido(Vec3 p, String id, float vol, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (id == null || id.isEmpty() || mc.level == null) {
            return;
        }
        try {
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvent.createVariableRangeEvent(Ids.parse(id)), SoundSource.PLAYERS, vol, pitch, false);
        } catch (RuntimeException ignored) {
            // nombre mal escrito
        }
    }

    // ------------------------------------------------------------------ en la pantalla

    private static void hud(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        ArmaDef d = enMano();
        if (d == null || com.axeliscore.fx.client.Hud.oculto() || mc.player == null || mc.player.isSpectator()) {
            return;
        }
        float pt = pt();
        float ap = apuntaO + (apunta - apuntaO) * pt;
        int cx = w / 2, cy = h / 2;
        if (com.axeliscore.AxelisCore.esAxelis(d.id.getNamespace())) {
            // las armas de los mods con el estilo Axelis: mira, marca al pegar, balas y recarga con sus pinceles
            if (d.miraTelescopica && ap > 0.85F) {
                miraTelescopica(g, w, h);
            } else {
                miraAxelis(g, w, h, Mth.lerp(ap, d.dispersion, d.dispersionApuntando), abiertaO + (abierta - abiertaO) * pt, ap,
                        marca > 0 ? (marca - pt) / 6F : 0F, marcaCabeza);
            }
            municionAxelis(g, w, h, new ItemStack(mc.player.getMainHandItem().getItem()).getHoverName().getString(), balas(d), cargador(d),
                    recarga(pt));
            return;
        }
        if (d.miraTelescopica && ap > 0.85F) {
            miraTelescopica(g, w, h);
        } else if (ap < 0.9F || !d.miraTelescopica) {
            // la cruz: cuatro rayitas que se abren con la dispersión, el movimiento y el disparo
            float ab = abiertaO + (abierta - abiertaO) * pt;
            float disp = Mth.lerp(ap, d.dispersion, d.dispersionApuntando);
            int gap = (int) (3 + disp * 2.2F + ab * 7);
            int a = (int) (255 * (1 - ap * 0.6F));
            int col = (a << 24) | 0xFFFFFF, sombra = (a / 2 << 24);
            int largo = 5;
            barra(g, cx - gap - largo, cy, cx - gap, cy + 1, col, sombra);
            barra(g, cx + gap + 1, cy, cx + gap + 1 + largo, cy + 1, col, sombra);
            barra(g, cx, cy - gap - largo, cx + 1, cy - gap, col, sombra);
            barra(g, cx, cy + gap + 1, cx + 1, cy + gap + 1 + largo, col, sombra);
            g.fill(cx, cy, cx + 1, cy + 1, col);
        }
        // la marca al pegar: cuatro rayitas en diagonal (amarillas en la cabeza) que se apagan solas
        if (marca > 0) {
            float m = (marca - pt) / 6F;
            int a = (int) (255 * Mth.clamp(m * 1.4F, 0, 1));
            int col = (a << 24) | (marcaCabeza ? 0xFFD838 : 0xFFFFFF), sombra = (a / 2 << 24);
            int r0 = 4 + (int) ((1 - m) * 3);
            for (int k = 0; k < 4; k++) {
                int sx = (k & 1) == 0 ? -1 : 1, sy = k < 2 ? -1 : 1;
                for (int s = 0; s < 4; s++) {
                    int px = cx + sx * (r0 + s), py = cy + sy * (r0 + s);
                    g.fill(px + 1, py + 1, px + 2, py + 2, sombra);
                    g.fill(px, py, px + 1, py + 1, col);
                }
            }
        }
        // las balas: abajo a la derecha
        int bal = balas(d), cap = cargador(d);
        String nombre = new ItemStack(mc.player.getMainHandItem().getItem()).getHoverName().getString();
        int x1 = w - 8, y1 = h - 26;
        String num = bal + "";
        String tot = "/" + cap;
        g.push();
        g.translate(x1 - mc.font.width(tot) - mc.font.width(num) * 2 - 2, y1 - 9, 0);
        g.scale(2, 2, 1);
        g.drawString(mc.font, num, 0, 0, bal == 0 ? 0xFFFF5050 : bal <= Math.max(1, cap / 4) ? 0xFFFFC040 : 0xFFFFFFFF, true);
        g.pop();
        g.drawString(mc.font, tot, x1 - mc.font.width(tot), y1, 0xFFB8B8B8, true);
        g.drawString(mc.font, nombre, x1 - mc.font.width(nombre), y1 - 22, 0xFFE8E0C8, true);
        // un puntito por bala (hasta 30)
        int n = Math.min(cap, 30);
        for (int i = 0; i < n; i++) {
            int bx = x1 - (i + 1) * 4, by = y1 + 12;
            g.fill(bx, by, bx + 3, by + 6, i < bal ? 0xFFE8C060 : 0x60FFFFFF);
        }
        float r = recarga(pt);
        if (r >= 0) {
            String t = net.minecraft.network.chat.Component.translatable("axelis_core.arma.recargando").getString();
            int bw = 60;
            g.fill(cx - bw / 2 - 1, cy + 18, cx + bw / 2 + 1, cy + 22, 0xA0000000);
            g.fill(cx - bw / 2, cy + 19, cx - bw / 2 + (int) (bw * r), cy + 21, 0xFFE8C060);
            g.drawCenteredString(mc.font, t, cx, cy + 25, 0xFFFFFFFF);
        } else if (bal == 0) {
            g.drawCenteredString(mc.font, net.minecraft.network.chat.Component.translatable("axelis_core.arma.vacia").getString(), cx, cy + 20,
                    0xFFFF6060);
        }
    }

    /**
     * La mira del estilo Axelis: cuatro rayitas con contorno que se abren con la dispersión y un diamante hueco al centro; al pegar,
     * cuatro rayitas en diagonal (doradas y con un diamante lleno si fue en la cabeza).
     */
    public static void miraAxelis(G g, int w, int h, float dispersion, float abierta, float apuntando, float marca, boolean cabeza) {
        int cx = w / 2, cy = h / 2;
        float a = 1 - apuntando * 0.6F;
        int gap = (int) (4 + dispersion * 2.2F + abierta * 7);
        int col = Ui.alpha(com.axeliscore.ui.Axelis.BLANCO, a), sombra = Ui.alpha(com.axeliscore.ui.Axelis.NEGRO, 0.6F * a);
        int largo = 4;
        barra(g, cx - gap - largo, cy, cx - gap, cy + 1, col, sombra);
        barra(g, cx + gap + 1, cy, cx + gap + 1 + largo, cy + 1, col, sombra);
        barra(g, cx, cy - gap - largo, cx + 1, cy - gap, col, sombra);
        barra(g, cx, cy + gap + 1, cx + 1, cy + gap + 1 + largo, col, sombra);
        com.axeliscore.ui.Axelis.diamanteHueco(g, cx, cy, 1, com.axeliscore.ui.Axelis.BLANCO, a);
        if (marca > 0) {
            float m = Mth.clamp(marca, 0, 1);
            float am = Mth.clamp(m * 1.4F, 0, 1);
            int cm = Ui.alpha(cabeza ? com.axeliscore.ui.Axelis.ORO : com.axeliscore.ui.Axelis.BLANCO, am);
            int sm = Ui.alpha(com.axeliscore.ui.Axelis.NEGRO, 0.6F * am);
            int r0 = 4 + (int) ((1 - m) * 3);
            for (int k = 0; k < 4; k++) {
                int sx = (k & 1) == 0 ? -1 : 1, sy = k < 2 ? -1 : 1;
                for (int s = 0; s < 4; s++) {
                    int px = cx + sx * (r0 + s), py = cy + sy * (r0 + s);
                    g.fill(px + 1, py + 1, px + 2, py + 2, sm);
                    g.fill(px, py, px + 1, py + 1, cm);
                }
            }
            if (cabeza) {
                com.axeliscore.ui.Axelis.diamante(g, cx, cy, 2, com.axeliscore.ui.Axelis.ORO, am);
            }
        }
    }

    /**
     * Las balas del estilo Axelis (abajo a la derecha): ficha de cristal con el nombre del arma en etiqueta, las balas en letra Negra
     * (doradas si quedan pocas, rojas si no hay) y un diamante por bala (una línea por tramos si el cargador es grande). Debajo de la
     * mira, la recarga: una línea con un diamante que la recorre. {@code recarga}: 0..1, o negativo si no está recargando.
     */
    public static void municionAxelis(G g, int w, int h, String nombre, int bal, int cap, float recarga) {
        // el panel se ensancha para que quepa el nombre entero (hasta un tope); "pocas balas" solo cuenta en cargadores de 4 o más
        int gw = Math.max(118, Math.min(176, com.axeliscore.ui.Axelis.anchoEtiqueta(nombre, 2) + 18)), gh = 30, gx = w - gw - 12, gy = h - gh - 14;
        com.axeliscore.ui.Axelis.panel(g, gx, gy, gw, gh, 0, 1F, 0.67F);
        com.axeliscore.ui.Axelis.etiqueta(g, nombre, gx + 8, gy + 6, com.axeliscore.ui.Axelis.GRIS);
        int cn = bal == 0 ? com.axeliscore.ui.Axelis.ROJO_CLARO : cap >= 4 && bal <= cap / 4 ? com.axeliscore.ui.Axelis.ORO
                : com.axeliscore.ui.Axelis.BLANCO;
        int fin = com.axeliscore.ui.Axelis.negra(g, String.valueOf(bal), gx + 8, gy + 16, cn);
        com.axeliscore.ui.Axelis.texto(g, "/" + cap, fin + 3, gy + 19, com.axeliscore.ui.Axelis.TENUE);
        int x1 = gx + gw - 9, sitio = x1 - (fin + 3 + com.axeliscore.ui.Axelis.ancho("/" + cap) + 8);
        if (cap <= 12 && cap * 9 <= sitio) {
            for (int i = 0; i < cap; i++) {
                int dx = x1 - 3 - i * 9;
                if (i < bal) {
                    com.axeliscore.ui.Axelis.diamante(g, dx, gy + 21, 3, com.axeliscore.ui.Axelis.ORO, 1F);
                } else {
                    com.axeliscore.ui.Axelis.diamanteHueco(g, dx, gy + 21, 3, com.axeliscore.ui.Axelis.TENUE, 1F);
                }
            }
        } else {
            // cargador grande: una línea por tramos (cada tramo, una bala) hasta donde quepa
            int n = Math.min(cap, Math.max(1, sitio / 3));
            float porTramo = cap / (float) n;
            for (int i = 0; i < n; i++) {
                int bx = x1 - (i + 1) * 3;
                g.fill(bx, gy + 18, bx + 2, gy + 24, i * porTramo < bal ? com.axeliscore.ui.Axelis.ORO : Ui.alpha(com.axeliscore.ui.Axelis.BLANCO, 0.22F));
            }
        }
        int cx = w / 2, cy = h / 2;
        if (recarga >= 0) {
            int bw = 56, x0 = cx - bw / 2, px = x0 + Math.round(bw * Math.min(1F, recarga));
            g.fill(x0 - 1, cy + 19, x0 + bw + 1, cy + 22, Ui.alpha(com.axeliscore.ui.Axelis.NEGRO, 0.6F));
            g.fill(x0, cy + 20, x0 + bw, cy + 21, Ui.alpha(com.axeliscore.ui.Axelis.BLANCO, 0.3F));
            g.fill(x0, cy + 20, px, cy + 21, com.axeliscore.ui.Axelis.ORO);
            com.axeliscore.ui.Axelis.diamante(g, px, cy + 20, 2, com.axeliscore.ui.Axelis.ORO, 1F);
            com.axeliscore.ui.Axelis.etiquetaContorno(g, net.minecraft.network.chat.Component.translatable("axelis_core.arma.recargando")
                    .getString(), cx - com.axeliscore.ui.Axelis.anchoEtiqueta(net.minecraft.network.chat.Component
                    .translatable("axelis_core.arma.recargando").getString(), 1) / 2, cy + 27, com.axeliscore.ui.Axelis.BLANCO, 1, 1F);
        } else if (bal == 0) {
            String t = net.minecraft.network.chat.Component.translatable("axelis_core.arma.vacia").getString();
            float late = 0.6F + 0.4F * (float) Math.abs(Math.sin(com.axeliscore.plat.Reloj.ms() / 260.0));
            com.axeliscore.ui.Axelis.etiquetaContorno(g, t, cx - com.axeliscore.ui.Axelis.anchoEtiqueta(t, 1) / 2, cy + 20,
                    com.axeliscore.ui.Axelis.ROJO_CLARO, 1, late);
        }
    }

    private static void barra(G g, int x0, int y0, int x1, int y1, int col, int sombra) {
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, sombra);
        g.fill(x0, y0, x1, y1, col);
    }

    /** La mira telescópica: todo negro menos un círculo con la cruz. */
    private static void miraTelescopica(G g, int w, int h) {
        int cx = w / 2, cy = h / 2;
        int r = (int) (Math.min(w, h) * 0.42F);
        for (int y = 0; y < h; y++) {
            int dy = y - cy;
            if (Math.abs(dy) >= r) {
                g.fill(0, y, w, y + 1, 0xFF000000);
                continue;
            }
            int dx = (int) Math.sqrt((double) r * r - (double) dy * dy);
            g.fill(0, y, cx - dx, y + 1, 0xFF000000);
            g.fill(cx + dx, y, w, y + 1, 0xFF000000);
        }
        g.fill(cx - r, cy, cx + r, cy + 1, 0xE0101010);
        g.fill(cx, cy - r, cx + 1, cy + r, 0xE0101010);
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFE02020);
        for (int i = 1; i <= 4; i++) {
            int k = i * r / 5;
            g.fill(cx - 3, cy + k, cx + 4, cy + k + 1, 0xE0101010);
        }
    }
}
