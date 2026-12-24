package com.axeliscore.rendimiento.client;

//#if MC < 1.21.2
import com.axeliscore.AxelisCore;
import com.axeliscore.rendimiento.Rendimiento;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
//#endif

/**
 * (Cliente) Los modelos de los bloques están hechos de caritas, y miles son idénticas (todas las caras de abajo de un bloque entero con la
 * misma textura, por ejemplo). Al terminar de cargar los modelos, las iguales pasan a compartir la misma lista de números. (Desde 1.21.2
 * el juego guarda los modelos de otra forma.)
 */
public final class ModelosIguales {
    /** (Pruebas) Caritas revisadas y cuántas dejaron de guardar su propia copia. */
    public static int caras, repetidas;

    private ModelosIguales() {
    }

    //#if MC < 1.21.2
    private record Numeros(int[] v, int h) {
        @Override
        public boolean equals(Object o) {
            return o instanceof Numeros n && n.h == h && Arrays.equals(n.v, v);
        }

        @Override
        public int hashCode() {
            return h;
        }
    }

    /** (Core) Con todos los modelos ya armados. */
    public static void alCargarModelos(net.minecraftforge.client.event.ModelEvent.BakingCompleted e) {
        if (!Rendimiento.activa(Rendimiento.MEMORIA)) {
            return;
        }
        long t0 = System.nanoTime();
        try {
            Field numeros = null;
            for (Field f : BakedQuad.class.getDeclaredFields()) {
                if (f.getType() == int[].class) {
                    numeros = f;
                }
            }
            if (numeros == null) {
                return;
            }
            numeros.setAccessible(true);
            Set<BakedModel> modelos = Collections.newSetFromMap(new IdentityHashMap<>());
            juntar(e.getModels(), modelos);
            // los que van dentro de otros (vallas, redstone, variantes al azar) están en las listas del horno de modelos
            for (Field f : e.getModelBakery().getClass().getDeclaredFields()) {
                if (Map.class.isAssignableFrom(f.getType()) && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    juntar((Map<?, ?>) f.get(e.getModelBakery()), modelos);
                }
            }
            long kb = Rendimiento.usada();
            t0 = System.nanoTime();
            Map<Numeros, int[]> unicos = new HashMap<>();
            RandomSource azar = RandomSource.create(42);
            caras = repetidas = 0;
            for (BakedModel m : modelos) {
                compartir(m.getQuads(null, null, azar), numeros, unicos);
                for (Direction d : Direction.values()) {
                    compartir(m.getQuads(null, d, azar), numeros, unicos);
                }
            }
            AxelisCore.LOGGER.info("Rendimiento: {} de {} caras de modelos comparten sus datos ({} KB menos) en {} ms", repetidas, caras,
                    repetidas * 144L / 1024, (System.nanoTime() - t0) / 1_000_000);
            if (kb > 0) {
                unicos.clear();
                AxelisCore.LOGGER.info("AXCORE_MEMORIA modelos: {} KB menos", kb - Rendimiento.usada());
            }
        } catch (Throwable ex) {
            AxelisCore.LOGGER.warn("Rendimiento: no se pudo ahorrar memoria en los modelos ({})", ex.toString());
        }
    }

    private static void juntar(Map<?, ?> mapa, Set<BakedModel> modelos) {
        if (mapa == null) {
            return;
        }
        for (Object o : mapa.values()) {
            // solo los modelos sencillos de Minecraft: los de otros mods pueden cambiar sus caras al vuelo
            if (o != null && o.getClass() == SimpleBakedModel.class) {
                modelos.add((BakedModel) o);
            }
        }
    }

    private static void compartir(List<BakedQuad> lista, Field numeros, Map<Numeros, int[]> unicos) throws IllegalAccessException {
        for (BakedQuad q : lista) {
            if (q.getClass() != BakedQuad.class) {
                continue;
            }
            int[] v = (int[]) numeros.get(q);
            if (v == null) {
                continue;
            }
            caras++;
            int[] u = unicos.putIfAbsent(new Numeros(v, Arrays.hashCode(v)), v);
            if (u != null && u != v) {
                numeros.set(q, u);
                repetidas++;
            }
        }
    }
    //#endif
}
