package com.axeliscore.rendimiento;

//#if MC < 1.21.2
import com.axeliscore.AxelisCore;
import com.google.common.collect.ForwardingTable;
import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;

import java.lang.reflect.Field;
import java.util.List;
//#endif

/**
 * Cada estado de un bloque (una puerta abierta mirando al norte, por ejemplo) lleva una tabla propia con todos sus "vecinos": a qué
 * estado se pasa al cambiar cada propiedad. Son decenas de miles de tablas casi iguales. Aquí se cambian por una sola lista por bloque,
 * en la que el vecino se encuentra con una cuenta. El resultado es exactamente el mismo; solo ocupa mucho menos. (Desde 1.21.2 el juego
 * ya usa algo parecido.)
 */
public final class Memoria {
    /** (Pruebas) Cuántos estados se cambiaron y cuántos se dejaron como estaban. */
    public static int cambiados, dejados;

    private Memoria() {
    }

    /** (Core) Con todos los mods ya cargados. */
    public static void alTerminarDeCargar() {
        //#if MC < 1.21.2
        if (!Rendimiento.activa(Rendimiento.MEMORIA)) {
            return;
        }
        long t0 = System.nanoTime();
        try {
            Field tabla = null;
            for (Field f : StateHolder.class.getDeclaredFields()) {
                if (Table.class.isAssignableFrom(f.getType())) {
                    tabla = f;
                }
            }
            if (tabla == null) {
                AxelisCore.LOGGER.info("Rendimiento: otro mod ya cambió las tablas de los bloques; no se toca nada");
                return;
            }
            tabla.setAccessible(true);
            long kb = Rendimiento.usada();
            t0 = System.nanoTime();
            for (var b : BuiltInRegistries.BLOCK) {
                compactar(b.getStateDefinition(), tabla);
            }
            for (var f : BuiltInRegistries.FLUID) {
                compactar(f.getStateDefinition(), tabla);
            }
            AxelisCore.LOGGER.info("Rendimiento: {} estados de bloques comparten su lista de vecinos ({} se dejaron igual) en {} ms", cambiados,
                    dejados, (System.nanoTime() - t0) / 1_000_000);
            if (kb > 0) {
                AxelisCore.LOGGER.info("AXCORE_MEMORIA estados: {} KB menos", kb - Rendimiento.usada());
            }
        } catch (Throwable e) {
            AxelisCore.LOGGER.warn("Rendimiento: no se pudo ahorrar memoria en los estados de los bloques ({})", e.toString());
        }
        //#endif
    }

    //#if MC < 1.21.2
    private static void compactar(StateDefinition<?, ?> def, Field campo) throws IllegalAccessException {
        List<?> estados = def.getPossibleStates();
        Property<?>[] props = def.getProperties().toArray(new Property<?>[0]);
        if (props.length == 0) {
            return;
        }
        Object[][] valores = new Object[props.length][];
        int[] paso = new int[props.length];
        int n = 1;
        for (int i = props.length - 1; i >= 0; i--) {
            valores[i] = props[i].getPossibleValues().toArray();
            paso[i] = n;
            n *= valores[i].length;
        }
        if (n != estados.size()) {
            dejados += estados.size();
            return;
        }
        // se comprueba que la cuenta da siempre el estado correcto; si no (un mod con estados propios), ese bloque no se toca
        for (int k = 0; k < n; k++) {
            StateHolder<?, ?> e = (StateHolder<?, ?>) estados.get(k);
            Object tabla = campo.get(e);
            boolean bien = tabla == null || tabla.getClass().getName().startsWith("com.google.common.collect.");
            for (int i = 0; bien && i < props.length; i++) {
                bien = valores[i][k / paso[i] % valores[i].length].equals(e.getValue(props[i]));
            }
            if (!bien) {
                dejados += n;
                return;
            }
        }
        Familia f = new Familia(estados.toArray(), props, valores, paso);
        for (int k = 0; k < n; k++) {
            campo.set(estados.get(k), new Vecinos(f, k));
            cambiados++;
        }
    }

    /** Lo que comparten todos los estados de un bloque. */
    private record Familia(Object[] estados, Property<?>[] props, Object[][] valores, int[] paso) {
    }

    /** La tabla de un estado: solo recuerda su lugar en la lista. {@code get} es lo único que usa el juego. */
    private static final class Vecinos extends ForwardingTable<Property<?>, Comparable<?>, Object> {
        private final Familia f;
        private final int k;

        Vecinos(Familia f, int k) {
            this.f = f;
            this.k = k;
        }

        @Override
        public Object get(Object prop, Object valor) {
            Property<?>[] ps = f.props;
            for (int i = 0; i < ps.length; i++) {
                if (ps[i] == prop || ps[i].equals(prop)) {
                    Object[] vs = f.valores[i];
                    int paso = f.paso[i], v = lugar(vs, valor);
                    return v < 0 ? null : f.estados[k + (v - k / paso % vs.length) * paso];
                }
            }
            return null;
        }

        private static int lugar(Object[] vs, Object valor) {
            for (int i = 0; i < vs.length; i++) {
                if (vs[i] == valor) {
                    return i;
                }
            }
            for (int i = 0; i < vs.length; i++) {
                if (vs[i].equals(valor)) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public boolean contains(Object prop, Object valor) {
            return get(prop, valor) != null;
        }

        /** Para quien la quiera ver entera (algún mod): se arma en el momento, igual que la de siempre. */
        @Override
        protected Table<Property<?>, Comparable<?>, Object> delegate() {
            Table<Property<?>, Comparable<?>, Object> t = HashBasedTable.create();
            for (int i = 0; i < f.props.length; i++) {
                Object[] vs = f.valores[i];
                int yo = k / f.paso[i] % vs.length;
                for (int v = 0; v < vs.length; v++) {
                    if (v != yo) {
                        t.put(f.props[i], (Comparable<?>) vs[v], f.estados[k + (v - yo) * f.paso[i]]);
                    }
                }
            }
            return t;
        }
    }
    //#endif
}
