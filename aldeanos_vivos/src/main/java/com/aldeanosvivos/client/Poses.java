package com.aldeanosvivos.client;

import com.aldeanosvivos.AldeanosVivos;
import com.aldeanosvivos.Asiento;
import com.aldeanosvivos.plat.Tipos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * (Cliente) Las poses que Minecraft no trae: el aldeano sentado (en la orilla, con las piernas colgando y meciéndolas; en el pasto, con
 * las piernas estiradas) y el golem con los brazos arriba cuando carga a un niño (los brazos siguen al niño cuando lo avienta).
 * <p>
 * Se cambia el modelo del dibujante de Minecraft por uno igual que, además, acomoda esas partes. No se reemplaza el dibujante (así las
 * capas de otros mods siguen igual); si otro mod ya cambió el modelo, se deja el suyo.
 */
public final class Poses {
    /** Cómo está sentado: no está sentado, en una orilla o en el pasto. */
    public static final int NO = 0, ORILLA = 1, SUELO = 2;

    private Poses() {
    }

    // ------------------------------------------------------------------ cambiar el modelo de un dibujante

    /**
     * Busca en el dibujante (y sus padres) los modelos que son exactamente de la clase {@code vieja} y los cambia por el nuevo (hecho
     * con las mismas partes). En 26.x el dibujante guarda el modelo del grande y el del bebé; en 1.20.1, uno solo.
     */
    static int cambiar(Object dibujante, Class<?> vieja, Function<ModelPart, EntityModel<?>> nuevo) {
        if (dibujante == null) {
            return 0;
        }
        Map<Object, Object> hechos = new IdentityHashMap<>();
        int n = 0;
        for (Class<?> c = dibujante.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !EntityModel.class.isAssignableFrom(f.getType())) {
                    continue;
                }
                try {
                    f.setAccessible(true);
                    Object m = f.get(dibujante);
                    if (m == null || m.getClass() != vieja) {
                        continue;
                    }
                    Object hecho = hechos.computeIfAbsent(m, k -> nuevo.apply(raiz(k)));
                    f.set(dibujante, hecho);
                    n++;
                } catch (ReflectiveOperationException | RuntimeException e) {
                    AldeanosVivos.LOGGER.warn("Aldeanos con vida: no se pudo cambiar el modelo de {} ({})", vieja.getSimpleName(), e.toString());
                }
            }
        }
        return n;
    }

    private static ModelPart raiz(Object modelo) {
        //#if MC >= 26.1
        //$$ return ((net.minecraft.client.model.Model<?>) modelo).root();
        //#else
        return ((net.minecraft.client.model.HierarchicalModel<?>) modelo).root();
        //#endif
    }

    /** La parte con ese nombre, directo en la raíz o dentro del cuerpo (null si este modelo no la tiene). */
    static ModelPart parte(ModelPart raiz, String nombre) {
        if (raiz.hasChild(nombre)) {
            return raiz.getChild(nombre);
        }
        if (raiz.hasChild("body") && raiz.getChild("body").hasChild(nombre)) {
            return raiz.getChild("body").getChild(nombre);
        }
        return null;
    }

    // ------------------------------------------------------------------ el aldeano sentado

    /** ¿Está sentado este aldeano? (y cómo) */
    static int sentado(Entity v) {
        if (!(v.getVehicle() instanceof Asiento a)) {
            return NO;
        }
        double cadera = 0.75 * 0.9375 * (v instanceof Mob m && m.isBaby() ? 0.5 : 1.0);
        double yaw = Math.toRadians(a.getYRot());
        // ¿debajo de las piernas hay piso (en el pasto) o aire o agua (la orilla)?
        BlockPos p = BlockPos.containing(v.getX() - Math.sin(yaw) * 0.6, v.getY() + cadera - 0.3, v.getZ() + Math.cos(yaw) * 0.6);
        return v.level().getBlockState(p).getCollisionShape(v.level(), p).isEmpty() ? ORILLA : SUELO;
    }

    /** (26.x) El estado de dibujo no trae la entidad: se busca el aldeano sentado que está en ese lugar. */
    static int sentadoEn(double x, double y, double z) {
        Level l = Minecraft.getInstance().level;
        if (l == null) {
            return NO;
        }
        for (Asiento a : l.getEntitiesOfClass(Asiento.class, new AABB(x - 1.5, y - 1.5, z - 1.5, x + 1.5, y + 1.5, z + 1.5))) {
            Entity v = a.getFirstPassenger();
            if (v != null && v.distanceToSqr(x, y, z) < 0.3 * 0.3) {
                return sentado(v);
            }
        }
        return NO;
    }

    /**
     * Acomoda las piernas y el saco del aldeano. Sentado, el saco (que le llega casi a los pies) se acorta hasta la cadera para que no
     * se meta en el bloque. Las piernas no tienen rodilla: en la orilla van hacia adelante y abajo, meciéndose; en el pasto, estiradas.
     */
    static void piernas(ModelPart der, ModelPart izq, ModelPart saco, int como, float edad) {
        if (der == null || izq == null) {
            return;
        }
        if (como == NO) {
            der.zRot = 0F;
            izq.zRot = 0F;
            if (saco != null) {
                saco.yScale = 1F;
            }
            return;
        }
        if (como == ORILLA) {
            float vaiven = Mth.sin(edad * 0.09F) * 0.16F;
            der.xRot = -1.25F + vaiven;
            izq.xRot = -1.25F - vaiven * 0.8F;
            der.yRot = 0.08F;
            izq.yRot = -0.08F;
        } else {
            der.xRot = -Mth.HALF_PI;
            izq.xRot = -Mth.HALF_PI;
            der.yRot = 0.06F;
            izq.yRot = -0.06F;
        }
        der.zRot = 0.03F;
        izq.zRot = -0.03F;
        if (saco != null) {
            saco.yScale = 0.6F;
        }
    }

    // ------------------------------------------------------------------ el golem que carga a un niño

    /**
     * El niño que trae en brazos el golem (que está en x, y, z mirando hacia {@code giro}): qué tan adelante y qué tan arriba de los
     * hombros está su centro. null si no carga a nadie.
     */
    static float[] nino(Level l, double x, double y, double z, float giro) {
        if (l == null) {
            return null;
        }
        double a = Math.toRadians(giro), fx = -Math.sin(a), fz = Math.cos(a);
        for (Entity e : l.getEntities((Entity) null, new AABB(x - 3, y + 0.6, z - 3, x + 3, y + 5.5, z + 3),
                e -> e.getType() == Tipos.VILLAGER && e.isNoGravity() && e instanceof Mob m && m.isBaby())) {
            double dx = e.getX() - x, dz = e.getZ() - z;
            double adelante = dx * fx + dz * fz, lado = dx * fz - dz * fx;
            if (adelante < 0.6 || adelante > 2.6 || Math.abs(lado) > 0.8) {
                continue;
            }
            return new float[]{(float) adelante, (float) (e.getY() + e.getBbHeight() * 0.5 - (y + HOMBROS))};
        }
        return null;
    }

    /** Los hombros del golem (donde giran los brazos): 31 px sobre los pies. */
    static final double HOMBROS = 31 / 16.0;

    /** Los dos brazos apuntan al niño y se cierran un poco para tenerlo entre las manos. */
    static void brazos(ModelPart der, ModelPart izq, float[] n) {
        if (der == null || izq == null) {
            return;
        }
        if (n == null) {
            der.yRot = 0F;
            izq.yRot = 0F;
            return;
        }
        float a = (float) Mth.clamp(Math.atan2(n[0], -n[1]), 0.8, 2.9); // desde abajo hacia adelante y arriba
        der.xRot = -a;
        izq.xRot = -a;
        der.yRot = -0.26F;
        izq.yRot = 0.26F;
        der.zRot = 0F;
        izq.zRot = 0F;
    }

    /** Para la prueba: cuántos modelos se cambiaron. */
    static int aldeanos, golems;

    static void registrar(Object aldeano, Object golem) {
        //#if MC >= 26.1
        //$$ aldeanos = cambiar(aldeano, net.minecraft.client.model.npc.VillagerModel.class, ModeloAldeano::new)
        //$$         + cambiar(aldeano, net.minecraft.client.model.npc.BabyVillagerModel.class, ModeloAldeanoBebe::new);
        //$$ golems = cambiar(golem, net.minecraft.client.model.animal.golem.IronGolemModel.class, ModeloGolem::new);
        //#else
        aldeanos = cambiar(aldeano, net.minecraft.client.model.VillagerModel.class, ModeloAldeano::new);
        golems = cambiar(golem, net.minecraft.client.model.IronGolemModel.class, ModeloGolem::new);
        //#endif
        AldeanosVivos.LOGGER.info("ALDEANOS_POSES aldeano={} golem={}", aldeanos, golems);
    }

}
