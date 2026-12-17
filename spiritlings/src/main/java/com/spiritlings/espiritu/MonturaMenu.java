package com.spiritlings.espiritu;

import com.spiritlings.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * La ventana de las monturas de un espiritín adulto (se abre agachándote y dándole clic con la mano vacía). Usa la ventana de una
 * tolva (5 huecos), así se ve igual en todas las versiones sin registrar nada: el hueco 1 es tu montura (para montarlo tú) y el 3
 * la de un amigo (para que vaya detrás de ti); los otros tres son letreros que no se pueden tomar.
 *
 * <p>Las monturas se guardan con el jugador, por elemento ({@link Espiritus#monturas}); aquí solo se ponen y se quitan. Todo lo
 * decide el servidor: los huecos solo aceptan monturas y los letreros no se mueven.
 */
public final class MonturaMenu extends HopperMenu {
    public static final int TU = 1, AMIGO = 3;
    private final Espiritin ent;
    private final SimpleContainer cont;

    private MonturaMenu(int id, Inventory inv, SimpleContainer c, Espiritin ent) {
        super(id, inv, c);
        this.ent = ent;
        this.cont = c;
        for (int i = 0; i < 5; i++) {
            Slot viejo = slots.get(i);
            Slot nuevo = new Hueco(c, i, viejo.x, viejo.y);
            nuevo.index = i;
            slots.set(i, nuevo);
        }
    }

    /** ¿Ese objeto es una montura (la de espíritu o la normal)? */
    public static boolean esMontura(ItemStack st) {
        return st.getItem() == ModRegistry.MONTURA.get() || st.getItem() == Items.SADDLE;
    }

    /** (Servidor) Abre la ventana de las monturas de ese espiritín. */
    public static void abrir(ServerPlayer p, Espiritin ent) {
        Runnable[] alCambiar = {null};
        SimpleContainer c = new SimpleContainer(5) {
            @Override
            public void setChanged() {
                super.setChanged();
                if (alCambiar[0] != null) {
                    alCambiar[0].run();
                }
            }
        };
        ItemStack[] m = Espiritus.monturas(p, ent.elemento());
        c.setItem(0, letrero(Items.PAPER, "spiritlings.monturas.jinete"));
        c.setItem(TU, m[0]);
        c.setItem(2, letrero(Items.AMETHYST_SHARD, "spiritlings.monturas.medio"));
        c.setItem(AMIGO, m[1]);
        c.setItem(4, letrero(Items.PAPER, "spiritlings.monturas.amigo"));
        alCambiar[0] = () -> {
            // cada vez que cambia algo, se guarda y se le pone (o se le quita) al espiritín
            if (!ent.isRemoved()) {
                Espiritus.monturas(p, ent, c.getItem(TU), c.getItem(AMIGO));
            }
        };
        p.openMenu(new SimpleMenuProvider((id, inv, q) -> new MonturaMenu(id, inv, c, ent),
                Component.translatable("spiritlings.monturas", ent.getName())));
    }

    private static ItemStack letrero(net.minecraft.world.item.Item que, String texto) {
        ItemStack st = new ItemStack(que);
        Component n = Component.translatable(texto).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA));
        //#if MC >= 1.20.5
        //$$ st.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, n);
        //#else
        st.setHoverName(n);
        //#endif
        return st;
    }

    @Override
    public boolean stillValid(Player p) {
        return !ent.isRemoved() && ent.isAlive() && p.distanceToSqr(ent) < 12 * 12 && p.getUUID().equals(ent.dueno());
    }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        // los letreros no salen de la ventana (ni con mayúscula + clic)
        if (i >= 0 && i < 5 && i != TU && i != AMIGO) {
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(p, i);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (!ent.isRemoved() && p instanceof ServerPlayer sp) {
            Espiritus.monturas(sp, ent, cont.getItem(TU), cont.getItem(AMIGO));
        }
    }

    /** Un hueco de la ventana: el 1 y el 3 aceptan una montura; los otros son letreros fijos. */
    private static final class Hueco extends Slot {
        Hueco(SimpleContainer c, int i, int x, int y) {
            super(c, i, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack st) {
            return (getContainerSlot() == TU || getContainerSlot() == AMIGO) && esMontura(st);
        }

        @Override
        public boolean mayPickup(Player p) {
            return getContainerSlot() == TU || getContainerSlot() == AMIGO;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
