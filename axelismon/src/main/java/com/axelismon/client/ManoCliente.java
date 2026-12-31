package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.ManoPayload;
import com.axelismon.serie.ManoIsla;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dibuja la mano de la isla. El modelo y los movimientos salen de mano.json (los genera herramientas/mano.py). */
public final class ManoCliente {
    private ManoCliente() {
    }

    private static final ResourceLocation PIEL = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/entity/mano.png");
    private static final ResourceLocation BRILLO = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/entity/mano_brillo.png");
    private static final int GOLPE = ManoIsla.GOLPE;

    // ------------------------------------------------------------------ el modelo

    private static final class Caja {
        float[] de;
        float[] a;
        Map<String, int[]> uv;
    }

    private static final class Hueso {
        String nombre;
        String padre;
        float[] pivote;
        List<Caja> cajas;
        float[][] pista;
        final transient List<Hueso> hijos = new ArrayList<>();
    }

    private static final class Modelo {
        int textura;
        int fin;
        List<Hueso> huesos;
        float[][] sube;
        float[][] apunta;
        transient Hueso raiz;
    }

    private static Modelo modelo;
    private static boolean falla;

    private static Modelo modelo() {
        if (modelo == null && !falla) {
            try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "mano.json"))) {
                Modelo m = new Gson().fromJson(r, Modelo.class);
                Map<String, Hueso> por = new HashMap<>();
                for (Hueso h : m.huesos) {
                    por.put(h.nombre, h);
                    if (h.padre == null) {
                        m.raiz = h;
                    } else {
                        por.get(h.padre).hijos.add(h);
                    }
                }
                modelo = m;
            } catch (Exception e) {
                falla = true;
                Axelismon.LOG.error("[Axelismon] No se pudo leer mano.json", e);
            }
        }
        return modelo;
    }

    /** El valor de una pista en ese momento; entra y sale suave, menos el golpe, que llega de un jalón. */
    private static float valor(float[][] p, float t, int cual) {
        if (p == null || p.length == 0) {
            return 0;
        }
        if (t <= p[0][0]) {
            return p[0][cual];
        }
        for (int i = 1; i < p.length; i++) {
            if (t <= p[i][0]) {
                float u = (t - p[i - 1][0]) / (p[i][0] - p[i - 1][0]);
                if (p[i][0] != GOLPE) {
                    u = u * u * (3 - 2 * u);
                }
                return Mth.lerp(u, p[i - 1][cual], p[i][cual]);
            }
        }
        return p[p.length - 1][cual];
    }

    // ------------------------------------------------------------------ las escenas

    private static final class Pedazo {
        BlockState estado;
        double x, y, z, ax, ay, az, vx, vy, vz;
        float giro, antes, vel;
        Axis eje;
        int espera;
        int vida;
    }

    private static final class Montoncito {
        double x, z;
        float tam, giro, inclina;
    }

    private static final class Escena {
        ManoPayload p;
        int t;
        BlockState suelo;
        final List<Pedazo> pedazos = new ArrayList<>();
        final List<Montoncito> tierra = new ArrayList<>();
        final RandomSource azar = RandomSource.create();
        List<BlockPos> hueco = List.of();
    }

    private static final List<Escena> ESCENAS = new ArrayList<>();

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(ManoPayload.TYPE, (p, c) -> {
            Escena e = new Escena();
            e.p = p;
            BlockPos b = BlockPos.containing(p.x(), p.y() - 0.5, p.z());
            BlockState s = c.client().level.getBlockState(b);
            e.suelo = s.isAir() || !s.getFluidState().isEmpty() ? Blocks.DIRT.defaultBlockState() : s;
            for (int i = 0; i < 16; i++) {
                Montoncito m = new Montoncito();
                double a = i / 16.0 * Math.PI * 2 + e.azar.nextDouble() * 0.3;
                double r = (1.55 + e.azar.nextDouble() * 0.55) * p.escala();
                m.x = Math.cos(a) * r;
                m.z = Math.sin(a) * r;
                m.tam = (0.45f + e.azar.nextFloat() * 0.5f) * p.escala();
                m.giro = e.azar.nextFloat() * 360;
                m.inclina = 10 + e.azar.nextFloat() * 25;
                e.tierra.add(m);
            }
            ESCENAS.add(e);
        });
        ClientPlayNetworking.registerGlobalReceiver(com.axelismon.CupulasPayload.TYPE, (p, c) -> Muros.cerradas = List.copyOf(p.cerradas()));
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
            c.execute(ESCENAS::clear);
            Muros.cerradas = List.of();
        });
        ClientTickEvents.END_WORLD_TICK.register(w -> {
            Modelo m = modelo();
            if (m == null) {
                ESCENAS.clear();
                return;
            }
            ESCENAS.removeIf(e -> {
                tic(e, w);
                return e.t > m.fin;
            });
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ManoCliente::dibujar);
    }

    /** Los sonidos son propios (CC0, ver CREDITOS_SONIDOS.txt), no los de Minecraft. */
    private static void suena(ClientLevel w, Escena e, String s, float vol, float tono) {
        suena(w, e.p.x(), e.p.y() + 3, e.p.z(), s, vol, tono);
    }

    private static void suena(ClientLevel w, double x, double y, double z, String s, float vol, float tono) {
        w.playLocalSound(x, y, z, SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, s)), SoundSource.BLOCKS, vol, tono, false);
    }

    private static void polvo(ClientLevel w, Escena e, int n, double radio, double fuerza) {
        ParticleOptions o = new BlockParticleOption(ParticleTypes.BLOCK, e.suelo);
        for (int i = 0; i < n; i++) {
            double a = e.azar.nextDouble() * Math.PI * 2;
            double r = radio * (0.5 + 0.5 * e.azar.nextDouble()) * e.p.escala();
            w.addParticle(o, true, e.p.x() + Math.cos(a) * r, e.p.y() + 0.1, e.p.z() + Math.sin(a) * r, Math.cos(a) * fuerza, fuerza * (0.6 + e.azar.nextDouble()),
                    Math.sin(a) * fuerza);
        }
    }

    private static void tic(Escena e, ClientLevel w) {
        int t = ++e.t;
        ManoPayload p = e.p;
        if (t < 28 && t % 2 == 0) {
            polvo(w, e, 3 + t / 2, 1.4, 0.12);
        }
        if (t == 3 || t == 10 || t == 16 || t == 21 || t == 25) {
            suena(w, e, "mano_tierra", 1f, 0.8f + t * 0.012f);
        }
        if (t == 28) {
            polvo(w, e, 140, 1.8, 0.5);
            for (int i = 0; i < 14; i++) {
                w.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, p.x() + (e.azar.nextDouble() - 0.5) * 4, p.y() + 0.3, p.z() + (e.azar.nextDouble() - 0.5) * 4,
                        (e.azar.nextDouble() - 0.5) * 0.1, 0.03, (e.azar.nextDouble() - 0.5) * 0.1);
            }
            suena(w, e, "mano_sale", 2f, 1f);
        }
        // no... no... no
        if (t == 71 || t == 86 || t == 101) {
            suena(w, e, "mano_no", 2f, t == 71 ? 1f : t == 86 ? 0.94f : 0.86f);
        }
        if (t == 116) {
            suena(w, e, "mano_piedra", 1.2f, 0.8f);
        }
        if (t == 132) {
            suena(w, e, "mano_tensa", 1.5f, 1f);
        }
        if (t == 144) {
            suena(w, e, "mano_tensa", 1.5f, 1.25f);
        }
        if (t == GOLPE - 8) {
            capturar(e, w);
        }
        if (t == GOLPE) {
            golpe(e, w);
        }
        if (t > GOLPE) {
            for (Pedazo q : e.pedazos) {
                vuela(q, w);
            }
        }
        if (t == GOLPE + 28) {
            suena(w, e, "mano_bien", 1.5f, 1f);
            for (int i = 0; i < 24; i++) {
                w.addParticle(ParticleTypes.HAPPY_VILLAGER, true, p.x() + (e.azar.nextDouble() - 0.5) * 6 * p.escala(), p.y() + e.azar.nextDouble() * 8 * p.escala(),
                        p.z() + (e.azar.nextDouble() - 0.5) * 6 * p.escala(), 0, 0, 0);
            }
        }
        if (t > GOLPE + 61 && t < GOLPE + 76) {
            polvo(w, e, 10, 1.6, 0.2);
            if (t % 4 == 0) {
                suena(w, e, "mano_tierra", 1f, 0.8f);
            }
        }
    }

    /** Se guarda cómo es el marco antes de que el servidor lo quite. */
    private static void capturar(Escena e, ClientLevel w) {
        double lejos = Double.MAX_VALUE;
        List<BlockPos> hueco = new ArrayList<>();
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (BlockPos b : e.p.bloques()) {
            lejos = Math.min(lejos, avance(e, b));
            x0 = Math.min(x0, b.getX());
            y0 = Math.min(y0, b.getY());
            z0 = Math.min(z0, b.getZ());
            x1 = Math.max(x1, b.getX());
            y1 = Math.max(y1, b.getY());
            z1 = Math.max(z1, b.getZ());
        }
        for (BlockPos b : e.p.bloques()) {
            BlockState s = w.getBlockState(b);
            if (s.isAir()) {
                continue;
            }
            Pedazo q = new Pedazo();
            q.estado = s;
            q.x = q.ax = b.getX() + 0.5;
            q.y = q.ay = b.getY() + 0.5;
            q.z = q.az = b.getZ() + 0.5;
            double f = 0.75 + e.azar.nextDouble() * 0.75;
            double lado = (e.azar.nextDouble() - 0.5) * 0.55;
            q.vx = e.p.dx() * f + e.p.dz() * lado;
            q.vz = e.p.dz() * f - e.p.dx() * lado;
            q.vy = 0.22 + e.azar.nextDouble() * 0.6;
            q.vel = 10 + e.azar.nextFloat() * 24;
            q.eje = switch (e.azar.nextInt(4)) {
                case 0 -> Axis.XP;
                case 1 -> Axis.ZP;
                case 2 -> Axis.XN;
                default -> Axis.ZN;
            };
            q.espera = (int) ((avance(e, b) - lejos) * 0.6);
            q.vida = 60 + e.azar.nextInt(24);
            e.pedazos.add(q);
        }
        if (x1 >= x0 && (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) < 2000) {
            for (BlockPos b : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
                BlockState s = w.getBlockState(b);
                if (s.is(Blocks.NETHER_PORTAL) || s.is(Blocks.END_PORTAL)) {
                    hueco.add(b.immutable());
                }
            }
        }
        e.hueco = hueco;
    }

    private static double avance(Escena e, BlockPos b) {
        return (b.getX() + 0.5 - e.p.x()) * e.p.dx() + (b.getZ() + 0.5 - e.p.z()) * e.p.dz();
    }

    private static void golpe(Escena e, ClientLevel w) {
        ManoPayload p = e.p;
        suena(w, e, "mano_golpe", 3f, 1f);
        ParticleOptions vidrio = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
        ParticleOptions roca = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        for (BlockPos b : e.hueco) {
            for (int i = 0; i < 16; i++) {
                double f = 0.3 + e.azar.nextDouble() * 0.9;
                w.addParticle(i % 3 == 0 ? ParticleTypes.REVERSE_PORTAL : i % 3 == 1 ? vidrio : ParticleTypes.WITCH, true, b.getX() + e.azar.nextDouble(),
                        b.getY() + e.azar.nextDouble(), b.getZ() + e.azar.nextDouble(), p.dx() * f + (e.azar.nextDouble() - 0.5) * 0.4, e.azar.nextDouble() * 0.5,
                        p.dz() * f + (e.azar.nextDouble() - 0.5) * 0.4);
            }
        }
        Pedazo primero = null;
        for (Pedazo q : e.pedazos) {
            if (primero == null || q.espera < primero.espera || q.espera == primero.espera && q.y > primero.y) {
                primero = q;
            }
            for (int i = 0; i < 5; i++) {
                w.addParticle(roca, true, q.x + e.azar.nextDouble() - 0.5, q.y + e.azar.nextDouble() - 0.5, q.z + e.azar.nextDouble() - 0.5, p.dx() * 0.5, 0.2, p.dz() * 0.5);
            }
        }
        if (primero != null) {
            w.addParticle(ParticleTypes.EXPLOSION, true, primero.x, primero.y - 1, primero.z, 0, 0, 0);
            w.addParticle(ParticleTypes.FLASH, true, primero.x, primero.y - 1, primero.z, 0, 0, 0);
            for (int i = 0; i < 30; i++) {
                w.addParticle(ParticleTypes.CRIT, true, primero.x, primero.y - 1, primero.z, (e.azar.nextDouble() - 0.5) * 2.4, (e.azar.nextDouble() - 0.5) * 2.4,
                        (e.azar.nextDouble() - 0.5) * 2.4);
            }
        }
    }

    private static void vuela(Pedazo q, ClientLevel w) {
        q.ax = q.x;
        q.ay = q.y;
        q.az = q.z;
        q.antes = q.giro;
        if (q.espera > 0) {
            q.espera--;
            return;
        }
        q.vida--;
        q.vy -= 0.045;
        double ny = q.y + q.vy;
        BlockPos abajo = BlockPos.containing(q.x + q.vx, ny - 0.5, q.z + q.vz);
        if (q.vy < 0 && w.getBlockState(abajo).isCollisionShapeFullBlock(w, abajo)) {
            ny = abajo.getY() + 1.5;
            q.vy = q.vy < -0.18 ? -q.vy * 0.42 : 0;
            q.vx *= 0.68;
            q.vz *= 0.68;
            q.vel *= q.vy == 0 ? 0 : 0.6f;
            if (q.vy > 0.12) {
                suena(w, q.x, q.y, q.z, "mano_piedra", 0.5f, 0.9f + w.random.nextFloat() * 0.3f);
            }
        }
        q.x += q.vx;
        q.y = ny;
        q.z += q.vz;
        q.giro += q.vel;
        if (q.vida == 1) {
            w.addParticle(ParticleTypes.POOF, true, q.x, q.y, q.z, 0, 0.04, 0);
        }
    }

    /** Cuánto tiembla la cámara, en grados. */
    public static float temblor(Entity e, float pt) {
        float f = 0;
        for (Escena x : ESCENAS) {
            float t = x.t + pt;
            float v = t < 26 ? t / 26 * 0.25f : t < 44 ? 0.9f * (44 - t) / 18 : t >= GOLPE && t < GOLPE + 14 ? 1.7f * (GOLPE + 14 - t) / 14
                    : t > GOLPE + 62 && t < GOLPE + 76 ? 0.25f : 0;
            double d = Math.sqrt(e.distanceToSqr(x.p.x(), x.p.y(), x.p.z()));
            f = Math.max(f, v * (float) Mth.clamp(1.4 - d / 30, 0, 1));
        }
        return f;
    }

    // ------------------------------------------------------------------ el dibujo

    private static void dibujar(WorldRenderContext c) {
        if (ESCENAS.isEmpty() || c.matrixStack() == null || c.consumers() == null || modelo() == null) {
            return;
        }
        Modelo m = modelo();
        PoseStack ps = c.matrixStack();
        MultiBufferSource buf = c.consumers();
        float pt = c.tickCounter().getGameTimeDeltaPartialTick(false);
        Vec3 cam = c.camera().getPosition();
        Minecraft mc = Minecraft.getInstance();
        for (Escena e : ESCENAS) {
            ManoPayload p = e.p;
            float t = e.t + pt;
            int luz = LevelRenderer.getLightColor(c.world(), BlockPos.containing(p.x(), p.y() + 4, p.z()));
            luz = LightTexture.pack(Math.max(LightTexture.block(luz), 7), LightTexture.sky(luz));
            // la mano
            ps.pushPose();
            ps.translate(p.x() - cam.x, p.y() - cam.y, p.z() - cam.z);
            float lx = p.dz() != 0 ? p.lado() : 0;
            float lz = p.dx() != 0 ? p.lado() : 0;
            // +X hacia el portal, +Y arriba, +Z hacia quien mira
            ps.mulPose(new Matrix4f(p.dx(), 0, p.dz(), 0, 0, 1, 0, 0, lx, 0, lz, 0, 0, 0, 0, 1));
            ps.translate(0, -p.baja() * valor(m.apunta, t, 1), 0);
            ps.scale(p.escala(), p.escala(), p.escala());
            ps.translate(0, valor(m.sube, t, 1), 0);
            hueso(m.raiz, m, t, ps, buf.getBuffer(RenderType.entityCutoutNoCull(PIEL)), luz, false);
            hueso(m.raiz, m, t, ps, buf.getBuffer(RenderType.eyes(BRILLO)), LightTexture.FULL_BRIGHT, true);
            ps.popPose();
            dice(e, t, ps, buf, c.camera(), cam);
            // la tierra levantada alrededor
            float sale = Mth.clamp((t - 24) / 6, 0, 1) * Mth.clamp((m.fin - t) / 10, 0, 1);
            if (sale > 0) {
                int abajo = LevelRenderer.getLightColor(c.world(), BlockPos.containing(p.x(), p.y() + 1, p.z()));
                for (Montoncito q : e.tierra) {
                    ps.pushPose();
                    ps.translate(p.x() + q.x - cam.x, p.y() - cam.y - q.tam * 0.45 * (2 - sale), p.z() + q.z - cam.z);
                    ps.mulPose(Axis.YP.rotationDegrees(q.giro));
                    ps.mulPose(Axis.XP.rotationDegrees(q.inclina));
                    ps.scale(q.tam, q.tam, q.tam);
                    ps.translate(-0.5, 0, -0.5);
                    mc.getBlockRenderer().renderSingleBlock(e.suelo, ps, buf, abajo, OverlayTexture.NO_OVERLAY);
                    ps.popPose();
                }
            }
            // el marco volando
            if (e.t >= GOLPE) {
                for (Pedazo q : e.pedazos) {
                    if (q.vida <= 0) {
                        continue;
                    }
                    double x = Mth.lerp(pt, q.ax, q.x);
                    double y = Mth.lerp(pt, q.ay, q.y);
                    double z = Mth.lerp(pt, q.az, q.z);
                    float s = Math.min(1, (q.vida - pt) / 12f) * 0.999f;
                    if (s <= 0) {
                        continue;
                    }
                    ps.pushPose();
                    ps.translate(x - cam.x, y - cam.y, z - cam.z);
                    ps.mulPose(q.eje.rotationDegrees(Mth.lerp(pt, q.antes, q.giro)));
                    ps.scale(s, s, s);
                    ps.translate(-0.5, -0.5, -0.5);
                    mc.getBlockRenderer().renderSingleBlock(q.estado, ps, buf, LevelRenderer.getLightColor(c.world(), BlockPos.containing(x, y + 0.5, z)),
                            OverlayTexture.NO_OVERLAY);
                    ps.popPose();
                }
            }
        }
    }

    /** "NO" brota tres veces junto al dedo, de un lado y del otro. */
    private static void dice(Escena e, float t, PoseStack ps, MultiBufferSource buf, net.minecraft.client.Camera camara, Vec3 cam) {
        float[] ini = {71, 86, 101};
        var letra = Pincel.letra();
        var no = Pincel.negra("No");
        for (int i = 0; i < 3; i++) {
            float q = (t - ini[i]) / 22;
            if (q <= 0 || q >= 1) {
                continue;
            }
            float crece = q < 0.22f ? q / 0.22f : 1;
            crece = crece < 1 ? crece * (1.7f - 0.7f * crece) : 1 + 0.18f * (float) Math.exp(-(q - 0.22f) * 16);
            float a = q > 0.7f ? (1 - q) / 0.3f : 1;
            float lado = i % 2 == 0 ? -1 : 1;
            float esc = 0.16f * e.p.escala() * crece;
            ps.pushPose();
            ps.translate(e.p.x() - cam.x, e.p.y() + (9.4f + 1.4f * q) * e.p.escala() - cam.y, e.p.z() - cam.z);
            ps.mulPose(camara.rotation());
            ps.translate(lado * 3.7f * e.p.escala(), 0, 0);
            ps.mulPose(Axis.ZP.rotationDegrees(lado * -9));
            ps.scale(esc, -esc, esc);
            int al = Math.max(8, (int) (255 * a)) << 24;
            float w = letra.width(no);
            for (int k = 0; k < 8; k++) {
                float ox = new float[]{-1, 0, 1, -1, 1, -1, 0, 1}[k];
                float oy = new float[]{-1, -1, -1, 0, 0, 1, 1, 1}[k];
                ps.pushPose();
                ps.translate(0, 0, -0.04f);
                letra.drawInBatch(no, -w / 2 + ox, oy, al | 0x2A0A10, false, ps.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                ps.popPose();
            }
            letra.drawInBatch(no, -w / 2, 0, al | 0xFF6B52, false, ps.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
    }

    private static void hueso(Hueso h, Modelo m, float t, PoseStack ps, VertexConsumer v, int luz, boolean brillo) {
        ps.pushPose();
        ps.translate(h.pivote[0], h.pivote[1], h.pivote[2]);
        ps.mulPose(Axis.YP.rotationDegrees(valor(h.pista, t, 2)));
        ps.mulPose(Axis.XP.rotationDegrees(valor(h.pista, t, 1)));
        ps.mulPose(Axis.ZP.rotationDegrees(valor(h.pista, t, 3)));
        // solo brillan las runas del dorso y la joya de la pulsera
        if (!brillo || h.nombre.equals("brazo") || h.nombre.equals("palma")) {
            for (Caja c : h.cajas) {
                caja(c, m.textura, ps.last(), v, luz);
            }
        }
        for (Hueso x : h.hijos) {
            hueso(x, m, t, ps, v, luz, brillo);
        }
        ps.popPose();
    }

    private static void caja(Caja c, float tex, PoseStack.Pose p, VertexConsumer v, int luz) {
        float x0 = c.de[0], y0 = c.de[1], z0 = c.de[2], x1 = c.a[0], y1 = c.a[1], z1 = c.a[2];
        cara(c.uv.get("S"), tex, p, v, luz, 0, 0, 1, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1);
        cara(c.uv.get("N"), tex, p, v, luz, 0, 0, -1, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0);
        cara(c.uv.get("E"), tex, p, v, luz, 1, 0, 0, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1);
        cara(c.uv.get("O"), tex, p, v, luz, -1, 0, 0, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0);
        cara(c.uv.get("A"), tex, p, v, luz, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
        cara(c.uv.get("B"), tex, p, v, luz, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
    }

    private static void cara(int[] uv, float tex, PoseStack.Pose p, VertexConsumer v, int luz, float nx, float ny, float nz, float... q) {
        float u0 = uv[0] / tex, v0 = uv[1] / tex, u1 = (uv[0] + uv[2]) / tex, v1 = (uv[1] + uv[3]) / tex;
        for (int i = 0; i < 4; i++) {
            v.addVertex(p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(255, 255, 255, 255).setUv(i == 0 || i == 3 ? u0 : u1, i < 2 ? v0 : v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz).setNormal(p, nx, ny, nz);
        }
    }
}
