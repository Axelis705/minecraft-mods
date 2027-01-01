package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.MapaIsla;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Los cofres y barriles que trae la isla: cada jugador encuentra lo suyo, una sola vez. Lo que deja adentro lo espera. Lo de los cofres que ponen los
 * jugadores no cambia. Qué puede salir está en data/axelismon/botin.json. Los cofres de las ruinas (ver Lugares) traen más.
 */
public final class Botin {
    private Botin() {
    }

    public static final class Premio {
        public String item = "";
        public int min = 1;
        public int max = 1;
        public double peso = 1;
        /** Desde qué zona sale. */
        public int zona = 1;
    }

    private static final class Lista {
        int[] montones = {1, 3};
        List<Premio> premios = new ArrayList<>();
        /** Lo de los cofres de las ruinas: más y mejor. */
        int[] montonesRuina = {5, 7};
        List<Premio> ruinas = new ArrayList<>();
    }

    private static Lista lista;
    private static Set<Long> fijos;

    public static List<Premio> premios() {
        List<Premio> l = new ArrayList<>(lista().premios);
        l.addAll(lista().ruinas);
        return l;
    }

    private static Lista lista() {
        if (lista == null) {
            try (InputStreamReader r = new InputStreamReader(Botin.class.getResourceAsStream("/data/axelismon/botin.json"), StandardCharsets.UTF_8)) {
                lista = new Gson().fromJson(r, Lista.class);
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer el botín de los cofres", e);
                lista = new Lista();
            }
        }
        return lista;
    }

    /** Los pocos que el mapa trae con cosas ya puestas (los demás las sortean al abrirse). */
    private static Set<Long> fijos() {
        if (fijos == null) {
            fijos = new HashSet<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(Botin.class.getResourceAsStream("/data/axelismon/cofres_fijos.txt"), StandardCharsets.UTF_8))) {
                r.lines().map(l -> l.split(" ")).forEach(q -> fijos.add(BlockPos.asLong(Integer.parseInt(q[0]), Integer.parseInt(q[1]), Integer.parseInt(q[2]))));
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer cuáles cofres traen cosas", e);
            }
        }
        return fijos;
    }

    // ------------------------------------------------------------------ lo de cada quien

    /** Jugador → lugar → lo que le queda. Se guarda con el mundo. */
    static final class Guardado extends SavedData {
        final Map<UUID, Map<Long, NonNullList<ItemStack>>> todo = new HashMap<>();

        static Guardado leer(CompoundTag t, HolderLookup.Provider r) {
            Guardado g = new Guardado();
            for (String k : t.getAllKeys()) {
                Map<Long, NonNullList<ItemStack>> m = new HashMap<>();
                for (Tag q : t.getList(k, Tag.TAG_COMPOUND)) {
                    NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
                    ContainerHelper.loadAllItems((CompoundTag) q, l, r);
                    m.put(((CompoundTag) q).getLong("pos"), l);
                }
                g.todo.put(UUID.fromString(k), m);
            }
            return g;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            todo.forEach((id, m) -> {
                net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
                m.forEach((p, cosas) -> {
                    CompoundTag c = new CompoundTag();
                    c.putLong("pos", p);
                    ContainerHelper.saveAllItems(c, cosas, false, r);
                    l.add(c);
                });
                t.put(id.toString(), l);
            });
            return t;
        }
    }

    private static Guardado guardado(ServerLevel w) {
        return w.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Guardado::new, Guardado::leer, net.minecraft.util.datafix.DataFixTypes.LEVEL), "axelismon_botin");
    }

    /** Lo que le toca a ese jugador en ese cofre (siempre lo mismo, aunque el mundo se cierre sin guardar). */
    static NonNullList<ItemStack> sortear(long semilla, UUID quien, BlockPos p) {
        Lista l = lista();
        Random z = new Random(semilla ^ quien.getMostSignificantBits() * 31 ^ quien.getLeastSignificantBits() ^ p.asLong() * 0x9E3779B97F4A7C15L);
        int zona = MapaIsla.zona(p.getX(), p.getZ());
        boolean ruina = Lugares.cofre(p);
        int[] montones = ruina ? l.montonesRuina : l.montones;
        List<Premio> van = (ruina ? l.ruinas : l.premios).stream().filter(x -> x.zona <= zona).toList();
        double total = van.stream().mapToDouble(x -> x.peso).sum();
        NonNullList<ItemStack> r = NonNullList.withSize(27, ItemStack.EMPTY);
        for (int n = montones[0] + z.nextInt(montones[1] - montones[0] + 1); n > 0; n--) {
            double q = z.nextDouble() * total;
            for (Premio x : van) {
                q -= x.peso;
                if (q < 0) {
                    Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(x.item));
                    int lugar = z.nextInt(27);
                    while (ruina && !r.get(lugar).isEmpty()) {
                        lugar = z.nextInt(27);
                    }
                    if (r.get(lugar).isEmpty()) {
                        r.set(lugar, new ItemStack(it, x.min + z.nextInt(x.max - x.min + 1)));
                    }
                    break;
                }
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ abrirlos

    /** ¿Es un cofre de la isla, de los que dan botín? */
    static boolean es(Level w, BlockPos p) {
        return w.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c && (c.getLootTable() != null || fijos().contains(p.asLong()) || Lugares.cofre(p)) && !Proteccion.puesto(w, p)
                && Parcelas.en(w, p) == null;
    }

    private static BlockPos otraMitad(BlockState b, BlockPos p) {
        return b.getBlock() instanceof ChestBlock && b.getValue(ChestBlock.TYPE) != ChestType.SINGLE ? p.relative(ChestBlock.getConnectedDirection(b)) : p;
    }

    static void registrar() {
        UseBlockCallback.EVENT.register((p, w, mano, hit) -> {
            if (w.isClientSide || p.isSpectator() || !Proteccion.activa(w)) {
                return InteractionResult.PASS;
            }
            BlockPos a = hit.getBlockPos();
            BlockState b = w.getBlockState(a);
            BlockPos o = otraMitad(b, a);
            if (!es(w, a) && (o.equals(a) || !es(w, o)) || p.isSecondaryUseActive() && !p.getItemInHand(mano).isEmpty()) {
                return InteractionResult.PASS;
            }
            if (mano == InteractionHand.MAIN_HAND && p instanceof ServerPlayer sp) {
                abrir(sp, (ServerLevel) w, a.asLong() <= o.asLong() ? a : o, a);
            }
            return InteractionResult.SUCCESS;
        });
    }

    public static SimpleContainer abrir(ServerPlayer p, ServerLevel w, BlockPos lugar, BlockPos clic) {
        Guardado g = guardado(w);
        Map<Long, NonNullList<ItemStack>> mios = g.todo.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        boolean nuevo = !mios.containsKey(lugar.asLong());
        NonNullList<ItemStack> l = mios.computeIfAbsent(lugar.asLong(), k -> sortear(w.getSeed(), p.getUUID(), lugar));
        g.setDirty();
        SimpleContainer c = new SimpleContainer(27) {
            @Override
            public void startOpen(Player q) {
                tapa(w, clic, true);
            }

            @Override
            public void stopOpen(Player q) {
                tapa(w, clic, false);
            }

            @Override
            public boolean stillValid(Player q) {
                return q.canInteractWithBlock(clic, 4);
            }

            @Override
            public void setChanged() {
                super.setChanged();
                for (int i = 0; i < 27; i++) {
                    l.set(i, getItem(i));
                }
                g.setDirty();
            }
        };
        for (int i = 0; i < 27; i++) {
            c.getItems().set(i, l.get(i));
        }
        if (!nuevo && c.isEmpty()) {
            Aviso.mandar(p, "botin", Aviso.Icono.ESTRELLA, Aviso.AZUL, "Ya lo revisaste", "Aquí ya no queda nada para ti", "");
        }
        p.openMenu(new SimpleMenuProvider((id, inv, q) -> ChestMenu.threeRows(id, inv, c), Component.literal(Lugares.cofre(lugar) ? "Tu tesoro" : "Tu botín")));
        return c;
    }

    private static void tapa(ServerLevel w, BlockPos p, boolean abre) {
        BlockState b = w.getBlockState(p);
        if (b.getBlock() instanceof BarrelBlock) {
            w.setBlock(p, b.setValue(BarrelBlock.OPEN, abre), 3);
            w.playSound(null, p, abre ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5f, 0.95f);
        } else if (b.getBlock() instanceof ChestBlock) {
            w.blockEvent(p, b.getBlock(), 1, abre ? 1 : 0);
            w.playSound(null, p, abre ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5f, 0.95f);
        }
    }
}
