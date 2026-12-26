package com.endupdate.faro;

import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/**
 * El plano de El Faro y su Reflejo, bloque por bloque. Lo hace {@code herramientas/faro/plano.py} y viene en {@code end_update/faro.dat},
 * partido en columnas de 16x16: cada pedazo del mundo abre solo las que le tocan.
 */
public final class Plano {
    /** El centro queda en (RADIO, RADIO); la altura es la del mundo (el mar de vidrio está en {@link #MAR}). */
    public static final int RADIO = 100, LADO = 2 * RADIO + 1, ALTO = 256, MAR = 128;
    /** 0: ahí no se toca lo que haya. 1: se vacía. */
    public static final int NADA = 0, AIRE = 1;
    private static final int TROZOS = (LADO + 15) / 16;

    private static Plano unico;
    private final BlockState[][] bloques;
    private final boolean[] escalon;
    private final byte[][] cerrados;
    private final SoftReference<byte[]>[] abiertos;

    public static synchronized Plano leer() {
        if (unico == null) {
            try (InputStream in = Plano.class.getResourceAsStream("/end_update/faro.dat"); DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(in))) {
                unico = new Plano(d);
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("END_UPDATE no se pudo leer el plano del faro", e);
            }
        }
        return unico;
    }

    @SuppressWarnings("unchecked")
    private Plano(DataInputStream d) throws IOException {
        byte[] marca = new byte[4];
        d.readFully(marca);
        int lado = d.readUnsignedShort(), alto = d.readUnsignedShort();
        d.readUnsignedShort();
        if (!new String(marca, StandardCharsets.US_ASCII).equals("FARO") || lado != LADO || alto != ALTO) {
            throw new IOException("no es el plano que se esperaba: " + lado + " x " + alto);
        }
        int n = d.readUnsignedShort();
        bloques = new BlockState[4][n];
        escalon = new boolean[n];
        for (int i = 0; i < n; i++) {
            byte[] b = new byte[d.readUnsignedShort()];
            d.readFully(b);
            if (i > AIRE) {
                BlockState s = bloque(new String(b, StandardCharsets.UTF_8));
                escalon[i] = s.getBlock() instanceof StairBlock;
                bloques[0][i] = s;
                bloques[1][i] = s.rotate(Rotation.CLOCKWISE_90);
                bloques[2][i] = s.rotate(Rotation.CLOCKWISE_180);
                bloques[3][i] = s.rotate(Rotation.COUNTERCLOCKWISE_90);
            }
        }
        cerrados = new byte[TROZOS * TROZOS][];
        abiertos = new SoftReference[TROZOS * TROZOS];
        for (int i = 0; i < cerrados.length; i++) {
            cerrados[i] = new byte[d.readInt()];
            d.readFully(cerrados[i]);
        }
    }

    /** "minecraft:quartz_stairs[facing=north,half=top]" */
    private static BlockState bloque(String t) {
        int c = t.indexOf('[');
        String n = (c < 0 ? t : t.substring(0, c)).replace("minecraft:", "");
        // (la cadena cambió de nombre en 1.21.9)
        BlockState s = n.equals("iron_chain") ? Ver.bloque("iron_chain", "chain") : Ver.bloque(n);
        if (!n.equals("obsidian") && s.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
            EndUpdate.LOGGER.warn("END_UPDATE el faro usa un bloque que no existe en esta versión: {}", n);
        }
        if (c >= 0) {
            for (String p : t.substring(c + 1, t.length() - 1).split(",")) {
                String[] q = p.split("=");
                Property<?> k = s.getBlock().getStateDefinition().getProperty(q[0]);
                if (k != null) {
                    s = con(s, k, q[1]);
                }
            }
        }
        return s;
    }

    private static <T extends Comparable<T>> BlockState con(BlockState s, Property<T> k, String v) {
        return k.getValue(v).map(x -> s.setValue(k, x)).orElse(s);
    }

    private byte[] trozo(int i) {
        SoftReference<byte[]> r = abiertos[i];
        byte[] b = r == null ? null : r.get();
        if (b == null) {
            try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(cerrados[i]))) {
                b = z.readAllBytes();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            abiertos[i] = new SoftReference<>(b);
        }
        return b;
    }

    /** Lo que va en ese lugar: {@code dx}, {@code dz} contados desde el centro, con el faro girado {@code giro} cuartos de vuelta. */
    public int que(int dx, int y, int dz, int giro) {
        int x, z;
        switch (giro & 3) {
            case 1 -> {
                x = dz;
                z = -dx;
            }
            case 2 -> {
                x = -dx;
                z = -dz;
            }
            case 3 -> {
                x = -dz;
                z = dx;
            }
            default -> {
                x = dx;
                z = dz;
            }
        }
        x += RADIO;
        z += RADIO;
        if (x < 0 || z < 0 || x >= LADO || z >= LADO || y <= 0 || y >= ALTO) {
            return NADA;
        }
        return trozo((x >> 4) * TROZOS + (z >> 4))[(y * 16 + (x & 15)) * 16 + (z & 15)] & 255;
    }

    public BlockState bloque(int que, int giro) {
        return bloques[giro & 3][que];
    }

    public boolean esEscalon(int que) {
        return escalon[que];
    }

    /** Un lugar del plano (contado desde el centro), ya girado. */
    public static int[] girar(int x, int z, int giro) {
        return switch (giro & 3) {
            case 1 -> new int[] {-z, x};
            case 2 -> new int[] {-x, -z};
            case 3 -> new int[] {z, -x};
            default -> new int[] {x, z};
        };
    }
}
