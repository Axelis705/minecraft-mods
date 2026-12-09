package com.axeliscore.character;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animator;
import com.axeliscore.anim.Clip;
import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.plat.Plat;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Set;

/**
 * Persona: el humano "Minecraft mejorado" del Core. Camina y corre con pasos que no resbalan (la animación va a la velocidad real),
 * mira a quien tiene cerca con cabeza y pecho, parpadea, mueve la boca al hablar y hace gestos (saludar, señalar, reír, festejar,
 * pensar, sentarse, pescar, bailar...). Cualquier mod puede usarla tal cual (con su propia piel) o heredar de ella.
 * <p>
 * Comportamiento de muestra: pasea, saluda con la mano a quien se acerca, al hacerle clic se pone a platicar y a veces hace un gesto
 * por su cuenta.
 */
public class Persona extends CoreMob {
    /** Pieles de muestra (textures/entity/persona/&lt;nombre&gt;.png). */
    public static final String[] SKINS = {"mara", "iker", "lu", "nilo", "sol"};
    /** Animaciones que mueven todo el cuerpo (las demás solo de la cintura para arriba, así se puede saludar caminando). */
    public static final Set<String> FULL_BODY = Set.of("cheer", "sit", "death", "dance", "fish_cast");

    private int greetCooldown;
    private int nextIdleGesture = 300;

    public Persona(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || showcasing()) {
            return;
        }
        if (greetCooldown > 0) {
            greetCooldown--;
        }
        if (tickCount % 10 == 0 && greetCooldown == 0) {
            Player p = level().getNearestPlayer(this, 6.0);
            if (p != null && !p.isSpectator() && hasLineOfSight(p)) {
                getLookControl().setLookAt(p, 40F, 40F);
                playAction("wave");
                greetCooldown = 1200;
            }
        }
        if (--nextIdleGesture <= 0) {
            nextIdleGesture = 400 + getRandom().nextInt(700);
            if (getNavigation().isDone() && tickCount - lastActionTick > 200) {
                String[] g = {"look_around", "look_around", "think", "nod", "laugh"};
                playAction(g[getRandom().nextInt(g.length)], 60);
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide()) {
            getNavigation().stop();
            getLookControl().setLookAt(player, 60F, 60F);
            String[] g = {"talk", "talk", "laugh", "nod", "point", "shake_head"};
            String pick = g[getRandom().nextInt(g.length)];
            playAction(pick, pick.equals("talk") ? 80 : 0);
            if (!hasCustomName()) {
                Plat.msg(player, Component.translatable("axelis_core.persona.hola", Component.translatable(
                        "axelis_core.persona." + SKINS[Math.floorMod(variant(), SKINS.length)])), true);
            }
        }
        return Plat.ok(level().isClientSide());
    }

    @Override
    protected Component axInfoHint() {
        return Component.translatable("axelis_core.info.platicar");
    }

    // ------------------------------------------------------------------ animación (cliente)

    @Override
    public void axAnimate(AnimHost h, float pt) {
        Animator an = h.animator();
        // gestos pedidos por el servidor
        String[] act = takeAction(h);
        if (act != null) {
            String layer = FULL_BODY.contains(act[0]) ? "full" : "upper";
            Clip c = h.clip(act[0]);
            if (c != null) {
                an.stop(layer.equals("full") ? "upper" : "full", 0.2F);
                an.play(layer, c, 0.22F, 1F, true);
                int ticks = Integer.parseInt(act[1]);
                h.data.put("actEnd", ticks > 0 ? tickCount + ticks : -1);
                h.data.put("actLayer", layer);
                h.data.put("talkUntil", act[0].equals("talk") ? tickCount + (ticks > 0 ? ticks : 60) : 0);
            }
        }
        Object end = h.data.get("actEnd");
        if (end instanceof Integer e && e > 0 && tickCount >= e) {
            an.stop((String) h.data.get("actLayer"), 0.35F);
            h.data.put("actEnd", -1);
        }
        if (deathTime > 0) {
            if (!"death".equals(h.data.get("dead"))) {
                h.data.put("dead", "death");
                an.stop("upper", 0.1F);
                h.play("full", "death", 0.1F);
            }
            return;
        }
        if (hurtTime > 0 && hurtTime == hurtDuration && !Integer.valueOf(tickCount).equals(h.data.get("hurtAt"))) {
            h.data.put("hurtAt", tickCount);
            Clip hc = h.clip("hurt");
            if (hc != null && an.finished("upper")) {
                an.play("upper", hc, 0.05F, 1F, true);
            }
        }
        // caminar / correr / quieto, a la velocidad real (los pies no resbalan)
        float spd = smoothSpeed(h);
        if (isPassenger()) {
            h.play("base", "sit", 0.3F);
        } else if (spd > 3.0F) {
            an.play("base", h.clip("run"), 0.25F, Mth.clamp(spd / 3.7F, 0.7F, 1.6F), false);
        } else if (spd > 0.25F) {
            an.play("base", h.clip("walk"), 0.25F, Mth.clamp(spd / 1.31F, 0.5F, 1.9F), false);
        } else {
            an.play("base", h.clip("idle"), 0.35F, 1F, false);
        }
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        Geo geo = h.geo();
        // mirar: 70 % la cabeza, 30 % el pecho (si no está haciendo algo con todo el cuerpo)
        float headYaw = Mth.wrapDegrees(Mth.rotLerp(pt, yHeadRotO, yHeadRot) - Mth.rotLerp(pt, yBodyRotO, yBodyRot));
        float pitch = Mth.lerp(pt, xRotO, getXRot());
        headYaw = Mth.clamp(headYaw, -75F, 75F);
        boolean busy = deathTime > 0 || h.animator().get("full") != null && h.animator().get("full").playing();
        if (!busy) {
            float r = (float) Math.PI / 180F;
            pose.addRot(geo.bone("head"), pitch * 0.85F * r, headYaw * 0.7F * r, 0);
            pose.addRot(geo.bone("chest"), 0, headYaw * 0.3F * r, 0);
        }
        if (geo.bone("brow_r") >= 0) {
            // personajes del Core 2.0 (modelo propio): la cara que actúa
            cara(h, pose, geo, pt, headYaw);
            return;
        }
        // cara: parpadeo y boca
        for (String f : new String[] {"face_eyes", "face_mouth", "face_happy", "face_smile"}) {
            pose.hide(geo.bone(f), true);
        }
        float now = tickCount + pt;
        Object nb = h.data.get("blinkAt");
        float blinkAt = nb instanceof Float b ? b : now + 40 + getRandom().nextInt(60);
        if (now > blinkAt + 3) {
            blinkAt = now + 50 + getRandom().nextInt(90);
        }
        h.data.put("blinkAt", blinkAt);
        boolean dead = deathTime > 0;
        if (dead || now >= blinkAt && now <= blinkAt + 3) {
            pose.hide(geo.bone("face_eyes"), false);
        }
        Object tu = h.data.get("talkUntil");
        Clip upper = h.animator().get("upper") == null ? null : h.animator().get("upper").clip();
        boolean laughing = upper != null && upper.name.endsWith("laugh") && h.animator().get("upper").playing();
        boolean cheering = h.animator().get("full") != null && h.animator().get("full").playing() && h.animator().get("full").clip() != null
                && h.animator().get("full").clip().name.endsWith("cheer");
        if (laughing || cheering) {
            pose.hide(geo.bone("face_happy"), false);
            pose.hide(geo.bone("face_eyes"), true);
            pose.hide(geo.bone("face_smile"), false);
        } else if (tu instanceof Integer until && tickCount < until) {
            // sílabas: boca abierta/cerrada con un ritmo irregular
            int syl = (int) (now / 2.6F);
            boolean open = ((syl * 7919) % 5) < 3;
            pose.hide(geo.bone("face_mouth"), !open);
        }
    }

    /**
     * Además de la cara, el cuerpo acompaña a la emoción con su gesto (los personajes de modelo propio tienen esos gestos; a los de
     * forma de jugador solo les cambia lo que ya tenían: triste y pensar).
     */
    @Override
    public void emocion(String e) {
        super.emocion(e);
        if (level().isClientSide() || e == null) {
            return;
        }
        switch (e) {
            case "enojado" -> playAction("angry");
            case "sorprendido" -> playAction("surprised");
            case "asustado" -> playAction("scared", 60);
            case "triste" -> playAction("sad", 60);
            case "pensativo" -> playAction("think", 60);
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ la cara que actúa (personajes con modelo propio)

    /**
     * Una cara. sonrisa: -1 (comisuras abajo) a 1 (arriba); abierta: 0 a 1; dientes: apretados (enojo); cejas: giro en grados (positivo
     * = ceño fruncido, negativo = cejas de tristeza) y cuánto suben en píxeles; parpado: 0 abierto a 1 cerrado; mejilla: cuánto sube
     * el párpado de abajo (la sonrisa de verdad se ve en los ojos); pupila: -1 a 1 (mirar de lado); rubor.
     */
    public record Cara(float sonrisa, float abierta, boolean dientes, float giroCejas, float subeCejas, float parpado, float mejilla,
            float pupila, boolean rubor) {
    }

    private static final java.util.Map<String, Cara> CARAS = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        // los mismos números que herramientas/personaje.py (EMOCIONES)
        cara("", 0F, 0F, false, 0, 0F, 0F, 0F, 0F, false);
        cara("contento", 0.45F, 0F, false, 0, 0.2F, 0F, 0.3F, 0F, false);
        cara("feliz", 0.8F, 0.3F, false, -3, 0.5F, 0F, 0.55F, 0F, false);
        cara("alegre", 1F, 0.75F, false, -4, 0.7F, 0.1F, 0.75F, 0F, true);
        cara("serio", -0.1F, 0F, false, 6, -0.2F, 0.1F, 0F, 0F, false);
        cara("aburrido", -0.15F, 0F, false, -4, -0.3F, 0.5F, 0F, 0F, false);
        cara("curioso", 0.2F, 0.15F, false, -2, 0.9F, 0F, 0F, 0.5F, false);
        cara("apenado", 0.3F, 0F, false, -10, 0.3F, 0.15F, 0.3F, -0.6F, true);
        cara("preocupado", -0.45F, 0.1F, false, -14, 0.4F, 0F, 0F, 0F, false);
        cara("pensativo", 0.05F, 0F, false, 10, 0.3F, 0.2F, 0F, 0.7F, false);
        cara("triste", -0.8F, 0F, false, -20, 0.2F, 0.35F, 0F, 0F, false);
        cara("enojado", -0.5F, 0F, true, 22, -0.7F, 0.3F, 0.2F, 0F, false);
        cara("sorprendido", 0F, 0.9F, false, 0, 1.2F, 0F, 0F, 0F, false);
        cara("asustado", -0.5F, 1F, false, -16, 1F, 0F, 0F, 0F, false);
        cara("dormido", 0F, 0.1F, false, -4, -0.2F, 1F, 0F, 0F, false);
    }

    /** Registra (o cambia) una emoción para {@link #emocion(String)} (ver {@link Cara}). */
    public static void cara(String emocion, float sonrisa, float abierta, boolean dientes, float giroCejas, float subeCejas, float parpado,
            float mejilla, float pupila, boolean rubor) {
        CARAS.put(emocion, new Cara(sonrisa, abierta, dientes, giroCejas, subeCejas, parpado, mejilla, pupila, rubor));
    }

    /** Tono de la voz al hablar (1 normal; 0 = sin voz). Los NPC lo toman de su definición. */
    protected float voz() {
        return 1F;
    }

    private static float hacia(AnimHost h, String clave, float objetivo, float paso) {
        Object o = h.data.get(clave);
        float v = o instanceof Float f ? f : objetivo;
        v += (objetivo - v) * Math.min(1F, paso);
        h.data.put(clave, v);
        return v;
    }

    private void cara(AnimHost h, Pose pose, Geo geo, float pt, float headYaw) {
        float now = tickCount + pt;
        Object antes = h.data.get("caraT");
        float dt = antes instanceof Float f ? Mth.clamp(now - f, 0F, 4F) : 1F;
        h.data.put("caraT", now);
        // qué emoción: la que puso el servidor; reír o festejar pone cara feliz; muerto, ojos cerrados
        Clip upper = h.animator().get("upper") == null ? null : h.animator().get("upper").clip();
        boolean riendo = upper != null && upper.name.endsWith("laugh") && h.animator().get("upper").playing();
        boolean festeja = h.animator().get("full") != null && h.animator().get("full").playing() && h.animator().get("full").clip() != null
                && h.animator().get("full").clip().name.endsWith("cheer");
        String emo = deathTime > 0 ? "dormido" : emocion();
        if (emo.isEmpty() && (riendo || festeja)) {
            emo = "alegre";
        }
        Cara c = CARAS.getOrDefault(emo, CARAS.get(""));
        // el sonido de la emoción, una vez al cambiar
        Object ultima = h.data.put("caraEmo", emo);
        if (ultima instanceof String u && !u.equals(emo) && voz() > 0F && deathTime <= 0) {
            String snd = switch (emo) {
                case "alegre" -> "voz.risa";
                case "sorprendido", "asustado" -> "voz.sorpresa";
                case "triste" -> "voz.suspiro";
                case "enojado" -> "voz.grunido";
                default -> "";
            };
            sonarVoz(snd, 0.8F);
        }
        // cejas y párpados van suaves hacia su sitio (no saltan)
        float giro = hacia(h, "caraGiro", c.giroCejas, dt * 0.35F);
        float sube = hacia(h, "caraSube", c.subeCejas, dt * 0.35F);
        float lid = hacia(h, "caraLid", c.parpado, dt * 0.3F);
        float pup = hacia(h, "caraPup", Mth.clamp(c.pupila + headYaw / 75F * 0.6F, -1F, 1F), dt * 0.4F);
        float sonrisa = hacia(h, "caraSon", c.sonrisa, dt * 0.3F);
        float mejilla = hacia(h, "caraMej", c.mejilla, dt * 0.3F);
        float abiertaObjetivo = c.abierta;
        // parpadeo
        Object nb = h.data.get("blinkAt");
        float blinkAt = nb instanceof Float b ? b : now + 40 + getRandom().nextInt(60);
        if (now > blinkAt + 3) {
            blinkAt = now + 50 + getRandom().nextInt(90);
        }
        h.data.put("blinkAt", blinkAt);
        if (now >= blinkAt && now <= blinkAt + 3) {
            lid = 1F;
        }
        // hablar: la boca se abre y se cierra por sílabas, con su voz
        Object tu = h.data.get("talkUntil");
        if (tu instanceof Integer hasta && tickCount < hasta && deathTime <= 0) {
            int sil = (int) (now / 2.6F);
            boolean abre = ((sil * 7919) % 5) < 3;
            if (abre) {
                abiertaObjetivo = Math.max(abiertaObjetivo, (sil & 1) == 0 ? 0.75F : 0.45F);
            }
            Object us = h.data.put("caraSil", sil);
            if (abre && (!(us instanceof Integer i) || i != sil)) {
                sonarVoz("voz.silaba", 0.55F);
            }
        }
        float abierta = hacia(h, "caraAbre", abiertaObjetivo, dt * 0.55F);
        float r = (float) Math.PI / 180F;
        // la boca viva: las comisuras giran (sonrisa o tristeza), el hueco se estira al abrir y los dientes salen con el enojo
        int hueco = geo.bone("mouth_open");
        if (abierta < 0.06F) {
            pose.hide(hueco, true);
        } else {
            pose.mulScale(hueco, 1F, abierta, 1F);
        }
        pose.hide(geo.bone("mouth_teeth"), !c.dientes);
        pose.hide(geo.bone("blush"), !c.rubor);
        for (int lado = -1; lado <= 1; lado += 2) {
            String l = lado < 0 ? "r" : "l";
            int ceja = geo.bone("brow_" + l), tapa = geo.bone("lid_" + l), pupila = geo.bone("pupil_" + l);
            int comisura = geo.bone("mouth_" + l), abajo = geo.bone("cheek_" + l);
            // (mismos signos que herramientas/personaje.py; al abrir mucho la boca las comisuras se acortan: boca de "o")
            pose.addRot(comisura, 0, 0, -sonrisa * 40F * lado * r);
            pose.mulScale(comisura, 1F - 0.7F * abierta, 1F, 1F);
            if (mejilla < 0.06F) {
                pose.hide(abajo, true);
            } else {
                pose.mulScale(abajo, 1F, mejilla, 1F);
            }
            // (en la pose del juego el giro y la altura van al revés que en el modelo: comprobado con fotos)
            pose.addRot(ceja, 0, 0, -giro * lado * r);
            pose.addPos(ceja, 0, -sube * 0.5F, 0);
            if (lid < 0.06F) {
                pose.hide(tapa, true);
            } else {
                pose.mulScale(tapa, 1F, lid, 1F);
            }
            pose.addPos(pupila, pup * 0.5F, 0, 0);
        }
    }

    /** Un sonido de voz de este personaje, con su tono. */
    private void sonarVoz(String nombre, float volumen) {
        if (nombre.isEmpty() || voz() <= 0F) {
            return;
        }
        try {
            net.minecraft.sounds.SoundEvent s = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(com.axeliscore.plat.Ids.core(nombre));
            level().playLocalSound(getX(), getY() + 1.5, getZ(), s, getSoundSource(), volumen, voz() * (0.94F + getRandom().nextFloat() * 0.12F),
                    false);
        } catch (RuntimeException e) {
            // sin sonido: no pasa nada
        }
    }
}
