//#if MC < 1.20.5
package com.axeliscore.video.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * (Cliente; para grabar, 1.20.1) El jugador propio como actor: lo mismo que un {@link Actor} (caminar, correr, saltar, mirar, gestos,
 * comer), pero de verdad: camina con sus propias piernas (con el movimiento de Minecraft, choca con bloques, sube escalones, se oyen sus
 * pasos) y puede <b>usar las cosas del mod</b> ({@link #usarEn}, {@link #usar}, {@link #atacar}). Para grabarlo en tercera persona con su
 * skin: {@link Pieles} y una toma con {@code .conJugador()} y un {@link Camarografo}.
 * <pre>
 * Protagonista.get().caminar(pino).mirar(pino).usarEn(pos.below(), Direction.UP).gesto(Gestos.FESTEJAR);
 * </pre>
 * Mientras tiene guion, el teclado no lo mueve; {@link #soltar()} se lo regresa.
 */
public final class Protagonista extends Papel<Protagonista> {
    private static final Protagonista YO = new Protagonista();
    private Input antes;
    private Guiado guiado;

    private Protagonista() {
        super("protagonista");
    }

    /** El jugador propio (empieza a moverlo su guion). */
    public static Protagonista get() {
        YO.tomar();
        return YO;
    }

    /** Para un {@link Camarografo}: {@code Camarografo.detras(Protagonista::entidad)}. */
    public static Entity entidadJugador() {
        return Minecraft.getInstance().player;
    }

    @Override
    public Entity entidad() {
        return Minecraft.getInstance().player;
    }

    /** El teclado vuelve a mover al jugador. */
    public static void soltar() {
        YO.cortar();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && p.input == YO.guiado && YO.antes != null) {
            p.input = YO.antes;
        }
        YO.guiado = null;
        YO.antes = null;
    }

    private void tomar() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        if (p.input != guiado || guiado == null) {
            antes = p.input instanceof Guiado ? antes : p.input;
            guiado = new Guiado();
            p.input = guiado;
            p.getAbilities().flying = false;
        }
    }

    // ------------------------------------------------------------------ usar cosas (en este punto del guion)

    /** Usa lo que trae en la mano sobre un bloque (poner un bloque, abrir una caja...), con el brazo. */
    public Protagonista usarEn(BlockPos bloque, Direction cara) {
        hacer(() -> usarBloque(bloque, cara, Vec3.atCenterOf(bloque).add(Vec3.atLowerCornerOf(cara.getNormal()).scale(0.5))));
        return this;
    }

    /** Usa lo que trae en la mano (comer, lanzar, disparar...). */
    public Protagonista usar() {
        hacer(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.gameMode != null) {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
        });
        return this;
    }

    /** Golpea (o atrapa) a una entidad. */
    public Protagonista atacar(Supplier<? extends Entity> quien) {
        hacer(() -> {
            Minecraft mc = Minecraft.getInstance();
            Entity e = quien.get();
            if (mc.player != null && mc.gameMode != null && e != null) {
                mc.gameMode.attack(mc.player, e);
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
        });
        return this;
    }

    /** Un comando de servidor en este punto del guion (por ejemplo, darle algo en la mano). */
    public Protagonista comando(String c) {
        hacer(() -> {
            var s = Minecraft.getInstance().getSingleplayerServer();
            if (s != null) {
                s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), c));
            }
        });
        return this;
    }

    /** Usa lo que trae en la mano sobre un bloque, ahora mismo. */
    public static void usarBloque(BlockPos bloque, Direction cara, Vec3 punto) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.gameMode != null) {
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(punto, cara, bloque, false));
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    @Override
    public Protagonista ponerEn(Vec3 donde, float mirando) {
        reiniciarMovimiento();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.moveTo(donde.x, donde.y, donde.z, mirando, 0F);
            p.setOldPosAndRot();
            p.setYHeadRot(mirando);
            p.yHeadRotO = mirando;
            p.yBodyRot = mirando;
            p.yBodyRotO = mirando;
            p.setDeltaMovement(Vec3.ZERO);
        }
        return this;
    }

    /** Las "teclas" del jugador mientras tiene guion: las pone su guion cada tick. */
    private final class Guiado extends Input {
        @Override
        public void tick(boolean lento, float factor) {
            LocalPlayer p = Minecraft.getInstance().player;
            up = down = left = right = jumping = false;
            leftImpulse = forwardImpulse = 0;
            if (p == null) {
                return;
            }
            tickGuion();
            shiftKeyDown = agachado;
            // a dónde ve (la vista del jugador = su cabeza; vueltas suaves de 0.3 a 0.5 s)
            Vec3 ir = quiereIr();
            float[] r = mirada(p, p.getYRot(), p.getXRot(), ir);
            p.setYRot(r[0]);
            p.setXRot(r[1]);
            // las teclas para ir hacia allá, aunque vea a otro lado
            if (ir.lengthSqr() > 1e-6) {
                double yaw = Math.toRadians(p.getYRot());
                Vec3 f = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), izq = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
                Vec3 d = ir.normalize();
                // la fuerza de la "tecla" sale de la velocidad que lleva su guion (que ya acelera y frena poco a poco):
                // así arranca, camina despacio o frena igual que alguien soltando la tecla, sin deslizarse
                double quiere = ir.length() * 20.0;
                boolean correr = velocidad > CAMINAR + 0.1F && quiere > CAMINAR * 0.97 && d.dot(f) > 0.8;
                double k = Mth.clamp(quiere / (correr ? CORRER : CAMINAR), 0.0, 1.0);
                forwardImpulse = (float) (d.dot(f) * k);
                leftImpulse = (float) (d.dot(izq) * k);
                up = forwardImpulse > 0.1F;
                down = forwardImpulse < -0.1F;
                left = leftImpulse > 0.1F;
                right = leftImpulse < -0.1F;
                p.setSprinting(correr);
            } else if (p.isSprinting()) {
                p.setSprinting(false);
            }
            if (agachado) {
                leftImpulse *= factor;
                forwardImpulse *= factor;
            }
            jumping = tomarSalto();
        }
    }
}
//#endif
