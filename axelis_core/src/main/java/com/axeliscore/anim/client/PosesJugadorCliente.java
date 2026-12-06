package com.axeliscore.anim.client;

import com.axeliscore.anim.Clip;
import com.axeliscore.anim.Expr;
import com.axeliscore.anim.mc.PosesJugador;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * (Cliente) Las {@link PosesJugador}: aplica la animación al modelo del jugador (con una pose de brazos propia que Minecraft llama al
 * acomodar los brazos), entra y sale suave, deja dibujar cosas pegadas al cuerpo ({@link #extra}) y esconder lo que lleva en la mano
 * mientras "vuela" ({@link #ocultarMano}). También sirve sin servidor: {@link #tocar(int, ResourceLocation, String, float)}.
 */
public final class PosesJugadorCliente {
    /** Cosas que se dibujan pegadas al cuerpo de un jugador, en el espacio de su modelo (1 = un bloque; y hacia abajo). */
    @FunctionalInterface
    public interface Extra {
        /**
         * @param partes cabeza, cuerpo, brazo derecho, brazo izquierdo, pierna derecha, pierna izquierda (ya acomodadas en este cuadro;
         *               {@code partes[2].translateAndRotate(ps)} lleva al hombro derecho)
         */
        void dibujar(Entity jugador, ModelPart[] partes, PoseStack ps, Draw d, int luz);
    }

    private static final class Activa {
        final ResourceLocation archivo;
        final String anim;
        final long inicio;
        final float vel;
        long fin = -1;

        Activa(ResourceLocation archivo, String anim, float vel) {
            this.archivo = archivo;
            this.anim = anim;
            this.vel = vel;
            this.inicio = com.axeliscore.plat.Reloj.ms();
        }
    }

    private static final Map<Integer, Activa> ACTIVAS = new ConcurrentHashMap<>();
    private static final Map<Integer, long[]> SIN_MANO = new ConcurrentHashMap<>();
    private static final List<Extra> EXTRAS = new CopyOnWriteArrayList<>();
    private static final float ENTRAR = 0.18F, SALIR = 0.25F;
    private static HumanoidModel.ArmPose pose;

    private PosesJugadorCliente() {
    }

    public static void init() {
        pose();
        AndarCliente.init();
        ClientData.listen(PosesJugador.KEY, t -> {
            int e = com.axeliscore.plat.Nbt.i(t, "e");
            String a = com.axeliscore.plat.Nbt.s(t, "anim");
            if (a.isEmpty()) {
                parar(e);
            } else {
                ResourceLocation r = ResourceLocation.tryParse(com.axeliscore.plat.Nbt.s(t, "archivo"));
                if (r != null) {
                    tocar(e, r, a, com.axeliscore.plat.Nbt.f(t, "vel") <= 0 ? 1 : com.axeliscore.plat.Nbt.f(t, "vel"));
                }
            }
        });
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.RenderAvatarEvent.Pre.BUS.addListener(PosesJugadorCliente::antes);
        //#else
        // al final de todos (y sin escuchar los cancelados): si otro mod cancela el dibujo del jugador (un disfraz, un fantasma, una
        // escena), Minecraft ya no manda el "después" y lo que se empujó al dibujo nunca se sacaría (todo lo demás saldría movido)
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false,
                net.minecraftforge.client.event.RenderPlayerEvent.Pre.class, PosesJugadorCliente::antes);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(PosesJugadorCliente::despues);
        //#endif
    }

    /** La pose de brazos propia (se crea una sola vez al iniciar). */
    public static HumanoidModel.ArmPose pose() {
        if (pose == null) {
            //#if MC >= 26.1
            //$$ pose = HumanoidModel.ArmPose.create("AXELIS_CORE_POSE", true, false, (m, s, brazo) ->
            //$$         aplicar(m, s instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState a ? a.id : -1, brazo));
            //#else
            pose = HumanoidModel.ArmPose.create("AXELIS_CORE_POSE", true, (m, ent, brazo) -> aplicar(m, ent.getId(), brazo));
            //#endif
        }
        return pose;
    }

    /** Toca una animación en una entidad (por su número) sin pasar por el servidor. */
    public static void tocar(int entidad, ResourceLocation archivo, String anim, float vel) {
        ACTIVAS.put(entidad, new Activa(archivo, anim, vel));
    }

    /** Deja de animar (sale suave). */
    public static void parar(int entidad) {
        Activa a = ACTIVAS.get(entidad);
        if (a != null && a.fin < 0) {
            a.fin = com.axeliscore.plat.Reloj.ms();
        }
    }

    /** ¿Se está animando? */
    public static boolean animando(Entity e) {
        return e != null && ACTIVAS.containsKey(e.getId());
    }

    /** Segundos desde que empezó la animación de esa entidad (-1 si no hay). */
    public static float tiempo(int entidad) {
        Activa a = ACTIVAS.get(entidad);
        return a == null ? -1 : (com.axeliscore.plat.Reloj.ms() - a.inicio) / 1000F * a.vel;
    }

    /** Dibujar cosas pegadas al cuerpo de los jugadores (botellas que vuelan, chispas en la mano...). */
    public static void extra(Extra e) {
        EXTRAS.add(e);
    }

    /** No dibuja lo que esa entidad tiene en la mano (derecha o izquierda) hasta ese momento (ms del reloj del sistema). */
    public static void ocultarMano(int entidad, boolean derecha, long hastaMs) {
        long[] v = SIN_MANO.computeIfAbsent(entidad, k -> new long[2]);
        v[derecha ? 0 : 1] = hastaMs;
    }

    /** ¿Está escondida esa mano ahora? */
    public static boolean manoOculta(int entidad, boolean derecha) {
        long[] v = SIN_MANO.get(entidad);
        return v != null && com.axeliscore.plat.Reloj.ms() < v[derecha ? 0 : 1];
    }

    /** Para objetos con su propia extensión de cliente: la pose que deben pedir mientras se anima (o null). */
    public static HumanoidModel.ArmPose pose(Entity e) {
        return animando(e) ? pose() : null;
    }

    // ------------------------------------------------------------------------------------------------ aplicar al modelo

    private static Clip clip(Activa a) {
        Clip.Library lib = GeoAssets.clips(a.archivo);
        return lib == null ? null : lib.get(a.anim);
    }

    /** Peso de la animación ahora (entra y sale suave); -1 = ya terminó (se quita). */
    private static float peso(Activa a, Clip c, long ahora) {
        float t = (ahora - a.inicio) / 1000F * a.vel;
        float w = Math.min(1, t / ENTRAR);
        if (a.fin < 0 && c != null && c.loop == Clip.Loop.ONCE && t > c.length) {
            a.fin = a.inicio + (long) (c.length / a.vel * 1000);
        }
        if (a.fin >= 0) {
            float s = (ahora - a.fin) / 1000F / SALIR;
            if (s >= 1) {
                return -1;
            }
            w = Math.min(w, 1 - s);
        }
        return Math.max(0, w);
    }

    static void aplicar(HumanoidModel<?> m, int id, HumanoidArm brazo) {
        // debajo del gesto, el caminar (si está prendido): las partes que el gesto no mueve siguen caminando
        AndarCliente.aplicar(m, id, brazo);
        Activa a = ACTIVAS.get(id);
        if (a == null) {
            return;
        }
        Clip c = clip(a);
        long ahora = com.axeliscore.plat.Reloj.ms();
        float w = peso(a, c, ahora);
        if (w < 0) {
            ACTIVAS.remove(id, a);
            return;
        }
        if (c == null || w <= 0) {
            return;
        }
        float t = (ahora - a.inicio) / 1000F * a.vel;
        if (c.loop == Clip.Loop.LOOP && c.length > 0) {
            t = t % c.length;
        } else {
            t = Math.min(t, c.length);
        }
        boolean derecho = brazo == HumanoidArm.RIGHT;
        float[] v = new float[3];
        final float deg = (float) (Math.PI / 180);
        for (Clip.Track tr : c.tracks) {
            String b = tr.bone.toLowerCase(java.util.Locale.ROOT);
            ModelPart p;
            boolean cabeza = false;
            switch (b) {
                case "right_arm", "rightarm", "brazo_der" -> p = derecho ? m.rightArm : null;
                case "left_arm", "leftarm", "brazo_izq" -> p = derecho ? null : m.leftArm;
                case "head", "cabeza" -> {
                    p = derecho ? m.head : null;
                    cabeza = true;
                }
                case "body", "cuerpo" -> p = derecho ? m.body : null;
                case "right_leg", "rightleg", "pierna_der" -> p = derecho ? m.rightLeg : null;
                case "left_leg", "leftleg", "pierna_izq" -> p = derecho ? m.leftLeg : null;
                default -> p = null;
            }
            if (p == null) {
                continue;
            }
            if (tr.rot != null) {
                tr.rot.sample(t, Expr.EMPTY, v);
                float rx = v[0] * deg, ry = v[1] * deg, rz = v[2] * deg;
                if (cabeza) {
                    p.xRot += rx * w;
                    p.yRot += ry * w;
                    p.zRot += rz * w;
                    // lo que ya veía + el gesto: sin quedar viendo al suelo o al cielo de más
                    p.xRot = net.minecraft.util.Mth.clamp(p.xRot, -50F * deg, 58F * deg);
                } else {
                    p.xRot += (rx - p.xRot) * w;
                    p.yRot += (ry - p.yRot) * w;
                    p.zRot += (rz - p.zRot) * w;
                }
            }
            if (tr.pos != null) {
                tr.pos.sample(t, Expr.EMPTY, v);
                p.x += v[0] * w;
                p.y -= v[1] * w;
                p.z += v[2] * w;
            }
        }
        //#if MC < 1.21.2
        if (derecho) {
            // la cabeza lleva su capa (en 1.20.1 se copia al final de setupAnim; aquí por si acaso; desde 1.21.2 es hija de la cabeza)
            m.hat.copyFrom(m.head);
        }
        //#endif
    }

    /**
     * Vuelta de todo el cuerpo: el hueso "root" (o "jugador") de la animación, solo su giro en Y, en grados (0 si no tiene). Se aplica
     * girando todo el dibujo del jugador alrededor de sus pies (1.20.1 y 1.21.1).
     */
    public static float giroCuerpo(int id) {
        Activa a = ACTIVAS.get(id);
        if (a == null) {
            return 0;
        }
        Clip c = clip(a);
        if (c == null) {
            return 0;
        }
        float w = peso(a, c, com.axeliscore.plat.Reloj.ms());
        if (w <= 0) {
            return 0;
        }
        float t = (com.axeliscore.plat.Reloj.ms() - a.inicio) / 1000F * a.vel;
        t = c.loop == Clip.Loop.LOOP && c.length > 0 ? t % c.length : Math.min(t, c.length);
        float[] v = new float[3];
        for (Clip.Track tr : c.tracks) {
            String b = tr.bone.toLowerCase(java.util.Locale.ROOT);
            if ((b.equals("root") || b.equals("jugador")) && tr.rot != null) {
                tr.rot.sample(t, Expr.EMPTY, v);
                return v[1] * w;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------------------------------------ antes y después de dibujar

    //#if MC >= 26.1
    //$$ private static void antes(net.minecraftforge.client.event.RenderAvatarEvent.Pre e) {
    //$$     net.minecraft.client.renderer.entity.state.AvatarRenderState s = e.getState();
    //$$     if (ACTIVAS.containsKey(s.id)) {
    //$$         s.rightArmPose = pose();
    //$$         s.leftArmPose = pose();
    //$$     }
    //$$     if (manoOculta(s.id, true)) {
    //$$         ocultar(s, s.mainArm == HumanoidArm.RIGHT);
    //$$     }
    //$$     if (manoOculta(s.id, false)) {
    //$$         ocultar(s, s.mainArm != HumanoidArm.RIGHT);
    //$$     }
    //$$ }
    //$$
    //$$ /** Esconde lo que dibuja una mano (true = la del lado derecho del modelo). */
    //$$ private static void ocultar(net.minecraft.client.renderer.entity.state.AvatarRenderState s, boolean ladoDerecho) {
    //$$     if (ladoDerecho) {
    //$$         s.rightHandItemState.clear();
    //$$         s.rightHandItemStack = net.minecraft.world.item.ItemStack.EMPTY;
    //$$     } else {
    //$$         s.leftHandItemState.clear();
    //$$         s.leftHandItemStack = net.minecraft.world.item.ItemStack.EMPTY;
    //$$     }
    //$$ }
    //#else
    private static net.minecraft.world.item.ItemStack guardadoPrincipal, guardadoOtra;
    private static net.minecraft.world.entity.player.Player guardadoDe;

    private static net.minecraft.world.entity.player.Player girado;

    private static void antes(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
        net.minecraft.world.entity.player.Player p = e.getEntity();
        HumanoidModel<?> m = e.getRenderer().getModel();
        // Minecraft nunca regresa a cero el ladeo de la cabeza (z) y el modelo es el mismo para todos los jugadores: sin esto el ladeo de
        // un gesto se iba sumando cuadro tras cuadro y se pasaba a los demás
        m.head.zRot = 0F;
        AndarCliente.antes(e, ACTIVAS.containsKey(p.getId()));
        if (ACTIVAS.containsKey(p.getId())) {
            m.rightArmPose = pose();
            m.leftArmPose = pose();
            float g = giroCuerpo(p.getId());
            if (g != 0 && girado == null) {
                e.getPoseStack().pushPose();
                e.getPoseStack().mulPose(com.mojang.math.Axis.YP.rotationDegrees(g));
                girado = p;
            }
        }
        boolean principal = manoOculta(p.getId(), true), otra = manoOculta(p.getId(), false);
        if (principal || otra) {
            // solo para dibujar: se quita de la mano un momento y se regresa en "despues"
            guardadoDe = p;
            net.minecraft.world.entity.player.Inventory inv = p.getInventory();
            if (principal) {
                guardadoPrincipal = inv.getSelected();
                inv.items.set(inv.selected, net.minecraft.world.item.ItemStack.EMPTY);
            }
            if (otra) {
                guardadoOtra = inv.offhand.get(0);
                inv.offhand.set(0, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
    }

    private static void despues(net.minecraftforge.client.event.RenderPlayerEvent.Post e) {
        AndarCliente.despues(e);
        if (girado != null && girado == e.getEntity()) {
            e.getPoseStack().popPose();
            girado = null;
        }
        if (guardadoDe != null && guardadoDe == e.getEntity()) {
            net.minecraft.world.entity.player.Inventory inv = guardadoDe.getInventory();
            if (guardadoPrincipal != null) {
                inv.items.set(inv.selected, guardadoPrincipal);
            }
            if (guardadoOtra != null) {
                inv.offhand.set(0, guardadoOtra);
            }
        }
        guardadoDe = null;
        guardadoPrincipal = null;
        guardadoOtra = null;
    }
    //#endif

    /** (Lo llama la capa del jugador) Dibuja los extras de los mods. */
    public static void dibujarExtras(Entity e, ModelPart[] partes, PoseStack ps, Draw d, int luz) {
        for (Extra x : EXTRAS) {
            try {
                ps.pushPose();
                x.dibujar(e, partes, ps, d, luz);
            } catch (RuntimeException ex) {
                com.axeliscore.AxelisCore.LOGGER.error("Axelis Core: falló un dibujo extra del jugador", ex);
                EXTRAS.remove(x);
            } finally {
                ps.popPose();
            }
        }
    }

    /** ¿Hay algo que dibujar en los jugadores? (para no gastar si no). */
    public static boolean hayExtras() {
        return !EXTRAS.isEmpty();
    }

    static Minecraft mc() {
        return Minecraft.getInstance();
    }
}
