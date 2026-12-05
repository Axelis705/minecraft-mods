package com.axeliscore.anim.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;

/**
 * (Cliente) Caminar y correr más naturales para los jugadores (y los actores de las tomas): zancada y braceo según la velocidad, el torso
 * gira un poco con cada paso, el cuerpo sube y baja, se inclina hacia adelante al correr y hacia adentro al dar vuelta corriendo, piernas y
 * brazos en el aire al saltar y un pequeño "aplastón" al caer. Todo entra y sale suave (nada de golpe).
 * <p>Está apagado: lo prende el mod que lo quiera ({@link #activar}) o {@code -Daxcore.andar=si}. No toca los brazos que sostienen algo
 * especial (arco, ballesta, escudo, catalejo...), ni nada montado, nadando, planeando o durmiendo; con un gesto de
 * {@link com.axeliscore.anim.mc.PosesJugador} las piernas siguen caminando debajo. La ropa del Vestuario lo sigue sola (se dibuja con
 * las mismas partes del cuerpo) y las prendas con faldón se mueven con {@link com.axeliscore.vestir.client.TelaCliente}. En 26.x todavía no hace nada.
 */
public final class AndarCliente {
    private AndarCliente() {
    }

    private static volatile boolean activo = "si".equalsIgnoreCase(System.getProperty("axcore.andar", ""));

    /** Prende (o apaga) el caminar natural de todos los jugadores que se ven en este cliente. */
    public static void activar(boolean si) {
        activo = si;
    }

    /** ¿Está prendido? */
    public static boolean activo() {
        return activo;
    }

    //#if MC >= 26.1
    //$$ static void init() {
    //$$ }
    //$$
    //$$ static void aplicar(HumanoidModel<?> m, int id, HumanoidArm brazo) {
    //$$ }
    //#else
    /** Lo que se recuerda de cada jugador entre cuadros (para que todo entre y salga suave). */
    private static final class Estado {
        long ultimo = -1;
        float corre, aire, aterriza, giro, inclina, ladeo, bajaMax;
        boolean enSuelo = true;
        // este cuadro
        float fase, s;
        boolean cuerpoPendiente, quieto = true, especial;
        /** La pose que Minecraft le había puesto a cada brazo (EMPTY o ITEM; null = sostiene algo especial y no se toca). */
        HumanoidModel.ArmPose poseDer, poseIzq;
    }

    private static final java.util.Map<Integer, Estado> ESTADOS = new java.util.concurrent.ConcurrentHashMap<>();
    private static HumanoidModel.ArmPose pose;
    /** El jugador que se está dibujando inclinado (y cómo estaba el dibujo antes de inclinarlo, para su nombre). */
    private static net.minecraft.world.entity.player.Player inclinado;
    /** El jugador que se está dibujando ahora (entre antes y después); fuera de eso no se toca el modelo (la mano en primera persona). */
    private static int dibujando = Integer.MIN_VALUE;
    private static final org.joml.Matrix4f SIN_INCLINAR = new org.joml.Matrix4f();
    private static final org.joml.Matrix3f SIN_INCLINAR_N = new org.joml.Matrix3f();

    /** (Al iniciar el cliente) Crea la pose de brazos y escucha cuando se dibuja el nombre de un jugador. */
    static void init() {
        pose();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(AndarCliente::nombre);
    }

    /** La pose de brazos del caminar. No es "de dos manos": así Minecraft deja para el final la de un arco o ballesta. */
    static HumanoidModel.ArmPose pose() {
        if (pose == null) {
            pose = HumanoidModel.ArmPose.create("AXELIS_CORE_ANDAR", false, (m, ent, brazo) -> aplicar(m, ent.getId(), brazo));
        }
        return pose;
    }

    private static float suave(float actual, float meta, float dt, float tau) {
        return actual + (meta - actual) * (1F - (float) Math.exp(-dt / Math.max(1e-3F, tau)));
    }

    private static float mezcla(float t, float a, float b) {
        return a + (b - a) * t;
    }

    /** ¿Se puede animar ahora? (de pie o agachado, sin montar, nadar, planear ni dormir) */
    private static boolean sePuede(net.minecraft.world.entity.player.Player p) {
        net.minecraft.world.entity.Pose po = p.getPose();
        return (po == net.minecraft.world.entity.Pose.STANDING || po == net.minecraft.world.entity.Pose.CROUCHING) && !p.isPassenger()
                && !p.isFallFlying() && !p.isSleeping() && !p.isAutoSpinAttack() && !p.isVisuallySwimming() && p.getSwimAmount(1F) <= 0F
                && !p.isSpectator() && p.isAlive();
    }

    private static boolean libre(HumanoidModel.ArmPose a) {
        return a == HumanoidModel.ArmPose.EMPTY || a == HumanoidModel.ArmPose.ITEM;
    }

    private static float amplitudPierna(Estado st) {
        // sin rodillas, abrir mucho las piernas se ve como "split" y los pies se despegan del piso: menos que Minecraft (1.4)
        return mezcla(st.corre, 0.85F, 1.1F) * st.s;
    }

    /**
     * (Antes de dibujar a un jugador; lo llama {@link PosesJugadorCliente}) Se pone al día con cómo se mueve, pone la pose propia en los
     * brazos que no sostienen nada especial (si no hay un gesto, que pone la suya) y acomoda todo el cuerpo (rebote, inclinación).
     */
    static void antes(net.minecraftforge.client.event.RenderPlayerEvent.Pre e, boolean conGesto) {
        if (!activo) {
            return;
        }
        net.minecraft.world.entity.player.Player p = e.getEntity();
        HumanoidModel<?> m = e.getRenderer().getModel();
        dibujando = p.getId();
        Estado st = ESTADOS.computeIfAbsent(p.getId(), k -> new Estado());
        if (ESTADOS.size() > 256) {
            ESTADOS.keySet().removeIf(id -> p.level().getEntity(id) == null);
        }
        long ahora = com.axeliscore.plat.Reloj.ms();
        float dt = st.ultimo < 0 ? 0F : Math.min(0.1F, Math.max(0F, (ahora - st.ultimo) / 1000F));
        st.ultimo = ahora;
        float pt = e.getPartialTick();
        // lo mismo que usa Minecraft para mover piernas y brazos
        st.s = Math.min(1F, p.walkAnimation.speed(pt));
        st.fase = p.walkAnimation.position(pt) * 0.6662F;
        boolean puede = sePuede(p);
        // cómo se mueve (con lo que se movió en el último tick: sirve también para los otros jugadores)
        float vy = (float) (p.getY() - p.yo);
        boolean suelo = p.onGround() || p.isInWater() || p.getAbilities().flying || p.onClimbable();
        st.corre = suave(st.corre, p.isSprinting() && st.s > 0.3F ? 1F : 0F, dt, 0.22F);
        st.aire = suave(st.aire, !suelo && puede ? 1F : 0F, dt, suelo ? 0.07F : 0.1F);
        if (!suelo) {
            st.bajaMax = Math.min(st.bajaMax, vy);
        } else if (!st.enSuelo) {
            // acaba de caer: el aplastón depende de qué tan rápido venía
            st.aterriza = Math.max(st.aterriza, net.minecraft.util.Mth.clamp(-st.bajaMax / 0.55F, 0.3F, 1F));
            st.bajaMax = 0;
        }
        st.enSuelo = suelo;
        st.aterriza = Math.max(0F, st.aterriza - dt / 0.28F);
        float dGiro = net.minecraft.util.Mth.wrapDegrees(p.yBodyRot - p.yBodyRotO);
        st.giro = suave(st.giro, net.minecraft.util.Mth.clamp(dGiro, -25F, 25F), dt, 0.15F);
        st.quieto = !puede;
        if (!puede) {
            st.inclina = 0;
            st.ladeo = 0;
            return;
        }
        // los brazos: solo los que van vacíos o con algo normal en la mano
        st.poseDer = libre(m.rightArmPose) ? m.rightArmPose : null;
        st.poseIzq = libre(m.leftArmPose) ? m.leftArmPose : null;
        st.especial = st.poseDer == null || st.poseIzq == null;
        if (!conGesto) {
            if (st.poseDer != null) {
                m.rightArmPose = pose();
            }
            if (st.poseIzq != null) {
                m.leftArmPose = pose();
            }
        }
        st.cuerpoPendiente = true;
        // todo el cuerpo: se inclina hacia adelante (más corriendo), se ladea sobre el pie que pisa y hacia adentro al dar vuelta, y baja
        // un poco cuando las piernas están abiertas (para que los pies no floten)
        boolean agachado = p.isCrouching();
        float k = agachado ? 0.3F : 1F;
        float metaInclina = (mezcla(st.corre, 2.5F, 9F) * st.s + 6F * st.aterriza) * k * (1F - st.aire * 0.6F);
        float paso = (float) Math.sin(st.fase);
        float metaLadeo = (-1.1F * paso * st.s * (1F - 0.5F * st.corre)
                + net.minecraft.util.Mth.clamp(st.giro * 0.9F * st.s * (0.3F + 0.7F * st.corre), -7F, 7F)) * k * (1F - st.aire);
        st.inclina = suave(st.inclina, metaInclina, dt, 0.12F);
        st.ladeo = suave(st.ladeo, metaLadeo, dt, 0.06F);
        float pierna = amplitudPierna(st) * (float) Math.cos(st.fase);
        float baja = (-0.75F * (1F - (float) Math.cos(pierna)) * mezcla(st.corre, 0.3F, 0.2F) * (1F - st.aire) - 0.07F * st.aterriza) * k;
        if (Math.abs(st.inclina) < 0.01F && Math.abs(st.ladeo) < 0.01F && Math.abs(baja) < 1e-4F) {
            return;
        }
        com.mojang.blaze3d.vertex.PoseStack ps = e.getPoseStack();
        ps.pushPose();
        SIN_INCLINAR.set(ps.last().pose());
        SIN_INCLINAR_N.set(ps.last().normal());
        ps.translate(0, baja, 0);
        float yaw = (float) Math.toRadians(net.minecraft.util.Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
        float fx = (float) -Math.sin(yaw), fz = (float) Math.cos(yaw);
        // inclinarse: girar alrededor del eje de los hombros (de lado a lado), la cabeza hacia donde ve el cuerpo
        ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(st.inclina), fz, 0F, -fx));
        // ladearse: girar alrededor de hacia donde ve (positivo = hacia su derecha)
        ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(st.ladeo), fx, 0F, fz));
        inclinado = p;
    }

    /** (Después de dibujar a un jugador) Deshace lo que movió {@link #antes}. */
    static void despues(net.minecraftforge.client.event.RenderPlayerEvent.Post e) {
        dibujando = Integer.MIN_VALUE;
        if (inclinado != null && inclinado == e.getEntity()) {
            e.getPoseStack().popPose();
            inclinado = null;
        }
    }

    /** El nombre sobre la cabeza no se inclina ni rebota con el cuerpo (se dibuja con lo de antes de inclinarlo). */
    private static void nombre(net.minecraftforge.client.event.RenderNameTagEvent e) {
        if (inclinado != null && inclinado == e.getEntity()) {
            e.getPoseStack().last().pose().set(SIN_INCLINAR);
            e.getPoseStack().last().normal().set(SIN_INCLINAR_N);
        }
    }

    /**
     * (Dentro de la animación de Minecraft, al acomodar cada brazo) Pone la zancada, el braceo y el giro del torso. Piernas, torso y
     * cabeza se ponen una sola vez por cuadro (en el primer brazo que llegue); cada brazo libre se pone de nuevo en su turno (por si
     * Minecraft solo acomoda uno, como al comer).
     */
    static void aplicar(HumanoidModel<?> m, int id, HumanoidArm brazo) {
        Estado st = ESTADOS.get(id);
        if (!activo || st == null || st.quieto || id != dibujando) {
            return;
        }
        boolean gesto = m.rightArmPose == PosesJugadorCliente.pose() || m.leftArmPose == PosesJugadorCliente.pose();
        float c = (float) Math.cos(st.fase), s = st.s, aire = st.aire;
        // con algo especial en una mano (arco, escudo...) el torso no gira, para no mover esa pose
        float giroTorso = st.especial && !gesto ? 0F : -c * mezcla(st.corre, 0.07F, 0.13F) * s * (1F - aire);
        if (st.cuerpoPendiente) {
            st.cuerpoPendiente = false;
            // piernas: zancada (más larga corriendo), en el aire una adelante y otra atrás, y al caer las dos un poco adelante (rodillas)
            float L = amplitudPierna(st), at = st.aterriza;
            m.rightLeg.xRot = mezcla(aire, c * L, -0.45F) - 0.25F * at;
            m.leftLeg.xRot = mezcla(aire, -c * L, 0.3F) - 0.25F * at;
            // el torso gira con el paso (el hombro del brazo que va adelante también)
            m.body.yRot = giroTorso;
            // la cabeza sigue viendo al frente aunque el cuerpo vaya inclinado, y cabecea un poquito con cada paso
            m.head.xRot -= (float) Math.toRadians(st.inclina) * 0.75F;
            m.head.xRot += 0.025F * (float) Math.cos(2 * st.fase) * s * (1F - aire);
            if (st.poseDer != null || gesto) {
                brazo(m, st, HumanoidArm.RIGHT, giroTorso);
            }
            if (st.poseIzq != null || gesto) {
                brazo(m, st, HumanoidArm.LEFT, giroTorso);
            }
            return;
        }
        if ((brazo == HumanoidArm.RIGHT ? st.poseDer : st.poseIzq) != null || gesto) {
            brazo(m, st, brazo, giroTorso);
        }
    }

    private static void brazo(HumanoidModel<?> m, Estado st, HumanoidArm brazo, float giroTorso) {
        boolean derecho = brazo == HumanoidArm.RIGHT;
        HumanoidModel.ArmPose original = derecho ? st.poseDer : st.poseIzq;
        net.minecraft.client.model.geom.ModelPart a = derecho ? m.rightArm : m.leftArm;
        float lado = derecho ? 1F : -1F;
        float c = (float) Math.cos(st.fase), s = st.s, corre = st.corre, aire = st.aire, at = st.aterriza;
        // braceo: contrario a la pierna de su lado; corriendo más grande, más adelante y con los codos hacia afuera
        float A = mezcla(corre, 0.62F, 1.05F) * s;
        float x = -lado * c * A - mezcla(corre, 0.04F, 0.28F) * s;
        float z = lado * (0.03F + mezcla(corre, 0.03F, 0.1F) * s);
        // en el aire: los brazos se abren un poco para equilibrar; al caer, un poco hacia adelante y afuera
        x = mezcla(aire, x, -0.35F) - 0.2F * at;
        z = mezcla(aire, z, lado * 0.32F) + lado * 0.12F * at;
        if (original == HumanoidModel.ArmPose.ITEM) {
            // con algo en la mano, el brazo va más quieto y un poco hacia adelante (como lo hace Minecraft)
            x = x * 0.5F - (float) Math.PI / 10F;
        }
        a.xRot = x;
        a.zRot = z;
        a.yRot = giroTorso;
        // el hombro va con el torso (igual que cuando Minecraft gira el torso al golpear)
        a.z = (float) Math.sin(giroTorso) * 5F * lado;
        a.x = -(float) Math.cos(giroTorso) * 5F * lado;
    }
    //#endif
}
