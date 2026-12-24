package com.axeliscore.rendimiento;

import com.axeliscore.AxelisCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * (Servidor) Los orbes de experiencia que caen juntos se unen en uno que vale la suma de todos. Minecraft solo une los que valen
 * exactamente lo mismo y casi nunca, así que en una granja o al romper un horno lleno quedan cientos de orbes moviéndose a la vez.
 */
public final class Orbes {
    /** Lo más que puede valer un orbe (Minecraft lo guarda en un número corto). */
    private static final int MAXIMO = 32000;
    private static final List<ExperienceOrb> VIVOS = new ArrayList<>();
    private static int reloj;
    /** (Pruebas) Cuántos orbes se han unido a otro. */
    public static int unidos;

    private Orbes() {
    }

    static void init() {
        AxelisCore.onServerTick(Orbes::tick);
        //#if MC >= 26.1
        //$$ EntityJoinLevelEvent.BUS.addListener((java.util.function.Predicate<EntityJoinLevelEvent>) e ->
        //$$         alEntrar(e.getEntity(), e.getLevel() instanceof ServerLevel l ? l : null, e.loadedFromDisk()));
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (alEntrar(e.getEntity(), e.getLevel() instanceof ServerLevel l ? l : null, e.loadedFromDisk())) {
                e.setCanceled(true);
            }
        });
        //#endif
    }

    /** Un orbe nuevo va a aparecer: si ya hay otro al lado, se le suma (devuelve true: el nuevo ya no hace falta). */
    private static boolean alEntrar(Entity ent, ServerLevel level, boolean guardado) {
        if (!(ent instanceof ExperienceOrb nuevo) || level == null || !level.getServer().isSameThread()) {
            return false;
        }
        if (!Rendimiento.activa(Rendimiento.ORBES)) {
            return false;
        }
        try {
            if (!guardado && !nuevo.isRemoved()) {
                List<ExperienceOrb> cerca = level.getEntitiesOfClass(ExperienceOrb.class, nuevo.getBoundingBox().inflate(0.9),
                        o -> o != nuevo && o.isAlive());
                for (ExperienceOrb o : cerca) {
                    int suma = vale(o) + vale(nuevo);
                    if (suma > MAXIMO || suma <= 0) {
                        continue;
                    }
                    int dibujo = o.getIcon();
                    unidos++;
                    poner(o, suma);
                    //#if MC < 1.21.5
                    if (o.getIcon() != dibujo) {
                        // el tamaño del dibujo solo se manda cuando aparece: se queda el nuevo, con todo lo que valían
                        poner(nuevo, suma);
                        nuevo.setPos(o.getX(), o.getY(), o.getZ());
                        o.discard();
                        break;
                    }
                    //#endif
                    return true;
                }
            }
            VIVOS.add(nuevo);
        } catch (RuntimeException e) {
            AxelisCore.LOGGER.warn("Rendimiento: no se pudieron unir unos orbes ({})", e.toString());
        }
        return false;
    }

    /** Dos veces por segundo: los que se juntaron después de caer (por ejemplo, los que van hacia el jugador) también se unen. */
    private static void tick(MinecraftServer s) {
        if (++reloj % 10 != 0 || VIVOS.isEmpty()) {
            return;
        }
        VIVOS.removeIf(o -> !o.isAlive() || !(o.level() instanceof ServerLevel l) || l.getServer() != s);
        if (VIVOS.size() < 2 || !Rendimiento.activa(Rendimiento.ORBES)) {
            return;
        }
        Map<String, ExperienceOrb> porLugar = new HashMap<>();
        for (ExperienceOrb o : new ArrayList<>(VIVOS)) {
            String lugar = System.identityHashCode(o.level()) + " " + (o.getBlockX() >> 1) + " " + (o.getBlockY() >> 1) + " " + (o.getBlockZ() >> 1);
            ExperienceOrb otro = porLugar.putIfAbsent(lugar, o);
            if (otro == null || otro == o || otro.distanceToSqr(o) > 2.25) {
                continue;
            }
            int suma = vale(o) + vale(otro);
            if (suma > MAXIMO || suma <= 0) {
                continue;
            }
            int dibujo = otro.getIcon();
            poner(otro, suma);
            unidos++;
            Vec3 v = otro.getDeltaMovement();
            o.discard();
            if (otro.getIcon() != dibujo) {
                //#if MC < 1.21.5
                ExperienceOrb grande = new ExperienceOrb(otro.level(), otro.getX(), otro.getY(), otro.getZ(), suma);
                grande.setDeltaMovement(v);
                otro.discard();
                otro.level().addFreshEntity(grande);
                porLugar.put(lugar, grande);
                //#endif
            }
        }
    }

    /** Todo lo que da un orbe (Minecraft guarda cuántos iguales lleva dentro). */
    public static int vale(ExperienceOrb o) {
        //#if MC >= 1.21.5
        //$$ return o.getValue() * Math.max(1, cuantos(o));
        //#else
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        o.addAdditionalSaveData(t);
        return t.getShort("Value") * Math.max(1, t.getInt("Count"));
        //#endif
    }

    private static void poner(ExperienceOrb o, int valor) {
        //#if MC >= 1.21.5
        //$$ try {
        //$$     if (ponerValor == null) {
        //$$         ponerValor = ExperienceOrb.class.getDeclaredMethod("setValue", int.class);
        //$$         ponerValor.setAccessible(true);
        //$$     }
        //$$     cuantos(o);
        //$$     cuantos.setInt(o, 1);
        //$$     ponerValor.invoke(o, valor);
        //$$ } catch (ReflectiveOperationException e) {
        //$$     throw new IllegalStateException(e);
        //$$ }
        //#else
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        o.addAdditionalSaveData(t);
        t.putShort("Value", (short) valor);
        t.putInt("Count", 1);
        t.putShort("Age", (short) 0);
        o.readAdditionalSaveData(t);
        //#endif
    }

    //#if MC >= 1.21.5
    //$$ private static java.lang.reflect.Method ponerValor;
    //$$ private static java.lang.reflect.Field cuantos;
    //$$
    //$$ private static int cuantos(ExperienceOrb o) {
    //$$     try {
    //$$         if (cuantos == null) {
    //$$             cuantos = ExperienceOrb.class.getDeclaredField("count");
    //$$             cuantos.setAccessible(true);
    //$$         }
    //$$         return cuantos.getInt(o);
    //$$     } catch (ReflectiveOperationException e) {
    //$$         throw new IllegalStateException(e);
    //$$     }
    //$$ }
    //#endif
}
