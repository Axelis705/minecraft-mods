package com.axeliscocktails.proceso;

import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.plat.ItemTag;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Lo que sale del barril según lo que se le eche (se decide al cerrarlo):
 * <ul>
 *     <li><b>Fermentar</b>: mostos de uva o manzana → vino tinto, blanco, rosado o sidra (2 mostos = 1 botella). Guarapo o mosto de agave
 *     + levadura → fermento para el alambique (1 a 1).</li>
 *     <li><b>Cerveza</b>: agua + 3 malta + 1 lúpulo + 1 levadura → 2 botellas. Sin lúpulo → 4 fermentos de grano. Agua + 4 papas +
 *     levadura → 4 fermentos de papa.</li>
 *     <li><b>Macerar</b> (por cada botella): ron blanco + 2 granos de café + 1 azúcar → licor de café; vodka + 2 naranjas + 1 azúcar →
 *     licor de naranja; ron blanco + 1 miel + 1 naranja → licor dorado.</li>
 *     <li><b>Añejar</b>: solo botellas de ron, tequila, mezcal, whisky, brandy o vino tinto: mientras está cerrado mejoran (cada 3 días del
 *     barril +1 de calidad, hasta +2); el ron blanco se vuelve añejo (2 días) y el tequila blanco reposado (1 día).</li>
 * </ul>
 * Un día de barril son 10 minutos.
 */
public final class Barricas {
    public static final int DIA = 12000;
    private static final Set<Licor> ANEJABLES = Set.of(Licor.RON_BLANCO, Licor.RON_ANEJO, Licor.TEQUILA_BLANCO, Licor.TEQUILA_REPOSADO,
            Licor.MEZCAL, Licor.WHISKY, Licor.BRANDY, Licor.VINO_TINTO);

    /** Qué va a pasar: proceso, cuánto tarda (ticks; 0 = añejar, sin fin), qué sale y cuánto. */
    public record Plan(String proceso, int ticks, Licor producto, int unidades, int calidad) {
    }

    private Barricas() {
    }

    private static int contar(List<ItemStack> d, Predicate<ItemStack> f) {
        int n = 0;
        for (ItemStack st : d) {
            if (f.test(st)) {
                n += st.getCount();
            }
        }
        return n;
    }

    private static boolean es(ItemStack st, String id) {
        return Plat.itemId(st.getItem()).equals("axelis_cocktails:" + id);
    }

    private static Licor licor(ItemStack st) {
        return st.getItem() instanceof BebidaItem b ? b.licor : null;
    }

    private static int calidadMedia(List<ItemStack> d, Predicate<ItemStack> f) {
        int s = 0, n = 0;
        for (ItemStack st : d) {
            if (f.test(st)) {
                s += Calidad.oTres(st) * st.getCount();
                n += st.getCount();
            }
        }
        return n == 0 ? 3 : Math.round(s / (float) n);
    }

    /** El plan para lo que tiene el barril, o null si no es ninguna receta. */
    public static Plan plan(BarrilBE be) {
        List<ItemStack> d = be.dentro;
        int botellas = contar(d, st -> st.getItem() instanceof BebidaItem);
        int otros = contar(d, st -> !(st.getItem() instanceof BebidaItem));
        int levadura = contar(d, st -> es(st, "levadura"));
        if (botellas > 0) {
            Licor primero = licor(d.stream().filter(st -> st.getItem() instanceof BebidaItem).findFirst().orElse(ItemStack.EMPTY));
            boolean todasIguales = contar(d, st -> licor(st) == primero) == botellas;
            int cal = calidadMedia(d, st -> st.getItem() instanceof BebidaItem);
            if (primero != null && todasIguales && primero.tipo == Licor.Tipo.MOSTO && !be.agua) {
                Licor sale = switch (primero) {
                    case MOSTO_TINTO -> Licor.VINO_TINTO;
                    case MOSTO_BLANCO -> Licor.VINO_BLANCO;
                    case MOSTO_ROSADO -> Licor.VINO_ROSADO;
                    case MOSTO_MANZANA -> Licor.SIDRA;
                    case GUARAPO -> levadura > 0 ? Licor.FERMENTO_CANA : null;
                    case MOSTO_AGAVE -> levadura > 0 ? Licor.FERMENTO_AGAVE : null;
                    case MOSTO_AGAVE_AHUMADO -> levadura > 0 ? Licor.FERMENTO_AGAVE_AHUMADO : null;
                    default -> null;
                };
                if (sale == null || otros - levadura > 0) {
                    return null;
                }
                int u = sale.tipo == Licor.Tipo.LICOR ? (botellas + 1) / 2 : botellas;
                return new Plan("fermentar", 6000, sale, u, cal);
            }
            if (primero != null && todasIguales && primero.tipo == Licor.Tipo.LICOR && !be.agua) {
                int n = botellas;
                int cafe = contar(d, st -> es(st, "granos_cafe")), azucar = contar(d, st -> st.is(Items.SUGAR)),
                        naranja = contar(d, st -> es(st, "naranja")), miel = contar(d, st -> st.is(Items.HONEY_BOTTLE));
                if (primero == Licor.RON_BLANCO && cafe >= 2 * n && azucar >= n && naranja == 0 && miel == 0 && otros == cafe + azucar) {
                    return new Plan("macerar", 3600, Licor.LICOR_CAFE, n, cal);
                }
                if (primero == Licor.VODKA && naranja >= 2 * n && azucar >= n && otros == naranja + azucar) {
                    return new Plan("macerar", 3600, Licor.LICOR_NARANJA, n, cal);
                }
                if (primero == Licor.RON_BLANCO && miel >= n && naranja >= n && otros == miel + naranja) {
                    return new Plan("macerar", 3600, Licor.LICOR_DORADO, n, cal);
                }
                // espumoso: segunda fermentación del vino blanco con azúcar y levadura
                if (primero == Licor.VINO_BLANCO && azucar >= n && levadura >= 1 && otros == azucar + levadura) {
                    return new Plan("fermentar", 4800, Licor.ESPUMOSO, n, Math.min(5, cal + (levadura >= 2 ? 1 : 0)));
                }
                if (otros == 0 && ANEJABLES.contains(primero)) {
                    return new Plan("anejar", 0, primero, n, cal);
                }
            }
            // añejar con botellas distintas (todas añejables)
            if (otros == 0 && !be.agua && contar(d, st -> ANEJABLES.contains(licor(st))) == botellas) {
                return new Plan("anejar", 0, primero, botellas, cal);
            }
            return null;
        }
        if (!be.agua || levadura < 1) {
            return null;
        }
        int malta = contar(d, st -> es(st, "malta")), lupulo = contar(d, st -> es(st, "lupulo")), papa = contar(d, st -> st.is(Items.POTATO));
        if (malta >= 3 && lupulo >= 1 && papa == 0 && otros == malta + lupulo + levadura) {
            return new Plan("cerveza", 6000, Licor.CERVEZA, 2 + (malta >= 6 ? 1 : 0), 3 + (lupulo >= 2 ? 1 : 0));
        }
        if (malta >= 3 && lupulo == 0 && papa == 0 && otros == malta + levadura) {
            return new Plan("grano", 4800, Licor.FERMENTO_GRANO, 4, 3);
        }
        if (papa >= 4 && malta == 0 && lupulo == 0 && otros == papa + levadura) {
            return new Plan("papa", 4800, Licor.FERMENTO_PAPA, 4, 3);
        }
        return null;
    }

    /** Añeja las botellas que estuvieron cerradas {@code ticks}: cambia las que se vuelven otra cosa y sube la calidad. */
    public static void anejar(BarrilBE be, long ticks) {
        int dias = (int) (ticks / DIA);
        if (dias <= 0) {
            return;
        }
        for (int i = 0; i < be.dentro.size(); i++) {
            ItemStack st = be.dentro.get(i);
            Licor l = licor(st);
            if (l == null || !ANEJABLES.contains(l)) {
                continue;
            }
            var tag = ItemTag.get(st);
            int total = Nbt.i(tag, "anejo") + dias;
            int bonoViejo = Nbt.i(tag, "bono");
            int bono = Math.min(2, total / 3);
            int cal = Calidad.oTres(st) + (bono - bonoViejo);
            Licor nuevo = l;
            if (l == Licor.RON_BLANCO && total >= 2) {
                nuevo = Licor.RON_ANEJO;
            } else if (l == Licor.TEQUILA_BLANCO && total >= 1) {
                nuevo = Licor.TEQUILA_REPOSADO;
            }
            ItemStack out = nuevo == l ? st : new ItemStack(ModRegistry.item(nuevo.itemId()));
            if (out != st) {
                int tragos = BebidaItem.tragos(st);
                BebidaItem.tragos(out, tragos);
            }
            Calidad.poner(out, cal);
            ItemTag.edit(out, t -> {
                t.putInt("anejo", total);
                t.putInt("bono", bono);
            });
            be.dentro.set(i, out);
        }
    }
}
