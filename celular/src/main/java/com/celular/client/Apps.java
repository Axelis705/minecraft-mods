package com.celular.client;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Las apps que hay en Appcraft y cuáles tiene instaladas este jugador. Las básicas (teléfono, mensajes, cámara...) no se pueden quitar.
 * Lo instalado se guarda en los ajustes del celular ({@link Prefs}), en el orden en que se instaló.
 */
final class Apps {
    /** Categorías, en el orden en que salen en la tienda. */
    static final String[] CATS = {"games", "social", "world", "style", "tools"};

    /** Una app: su lugar en la lista de apps del celular, su clave y su categoría. */
    record Info(int id, String key, int cat) {
        String name() {
            return Component.translatable("celular.app." + key).getString();
        }

        String tag() {
            return Component.translatable("celular.store.tag." + key).getString();
        }

        String about() {
            return Component.translatable("celular.store.about." + key).getString();
        }

        /** Los pasos para usarla. */
        String[] steps() {
            return Component.translatable("celular.store.use." + key).getString().split("\\|");
        }
    }

    /** En el orden de la tienda (el número es el de PhoneScreen.apps, que es el mismo de D.APP_...). */
    static final Info[] ALL = {
            new Info(17, "pet", 0), new Info(24, "doodle", 0), new Info(25, "draft", 0), new Info(18, "boom", 0),
            new Info(0, "insta", 1), new Info(21, "xcraft", 1), new Info(16, "shop", 1), new Info(14, "wallet", 1),
            new Info(20, "mobdex", 2), new Info(13, "map", 2), new Info(8, "compass", 2), new Info(7, "weather", 2), new Info(19, "sleep", 2),
            new Info(15, "activity", 2),
            new Info(22, "cases", 3), new Info(6, "music", 3), new Info(4, "patreon", 3),
            new Info(10, "flash", 4), new Info(12, "notes", 4), new Info(9, "calc", 4),
            new Info(3, "phone", 4), new Info(11, "messages", 4), new Info(1, "camera", 4), new Info(2, "gallery", 4), new Info(5, "settings", 4)};

    static final int STORE = 23;
    /** No se pueden quitar. */
    private static final Set<Integer> BASICAS = Set.of(3, 11, 1, 2, 5, STORE);
    /** Lo que trae un celular nuevo. */
    static final int[] DE_FABRICA = {3, 11, 1, 6, STORE, 2, 5, 4};
    /** Las que ya tenía quien jugaba con la versión 1.0.1 (a nadie se le quita nada al actualizar). */
    static final int[] DE_ANTES = {3, 11, 0, 6, STORE, 1, 2, 7, 13, 12, 14, 15, 8, 9, 10, 4, 5};
    /** Las destacadas; en diciembre y los primeros días de enero, las fundas van primero. */
    private static final int[] DESTACADAS = {17, 25, 24, 20, 16, 18, 21, 22, 0};

    private static final List<Integer> INSTALADAS = new ArrayList<>();
    /** Recién bajadas y sin abrir (llevan un puntito azul). */
    private static final Set<Integer> NUEVAS = new java.util.HashSet<>();
    /** Apps cuya hojita de "cómo se usa" ya se vio. */
    private static final Set<Integer> VISTAS = new java.util.HashSet<>();
    /** Descargas en curso: app → cuándo empezó. */
    private static final java.util.Map<Integer, Long> BAJANDO = new java.util.HashMap<>();
    static final long BAJAR_MS = 1500;
    /** ¿Ya se abrió la tienda alguna vez? (mientras no, lleva un globito) */
    static boolean tiendaVista;

    private Apps() {
    }

    static Info info(int id) {
        for (Info i : ALL) {
            if (i.id == id) {
                return i;
            }
        }
        return null;
    }

    static Info info(String key) {
        for (Info i : ALL) {
            if (i.key.equals(key)) {
                return i;
            }
        }
        return null;
    }

    static List<Integer> instaladas() {
        Prefs.load();
        return INSTALADAS;
    }

    static boolean instalada(int id) {
        Prefs.load();
        return INSTALADAS.contains(id);
    }

    static boolean basica(int id) {
        return BASICAS.contains(id);
    }

    static boolean nueva(int id) {
        return NUEVAS.contains(id);
    }

    static void abierta(int id) {
        if (NUEVAS.remove(id)) {
            Prefs.save();
        }
    }

    static boolean vista(int id) {
        return VISTAS.contains(id);
    }

    static void marcarVista(int id) {
        if (VISTAS.add(id)) {
            Prefs.save();
        }
    }

    // ------------------------------------------------------------------ bajar y quitar

    static void bajar(int id) {
        if (!instalada(id) && !BAJANDO.containsKey(id)) {
            BAJANDO.put(id, System.currentTimeMillis());
        }
    }

    /** Cuánto lleva la descarga (0..1) o -1 si no se está bajando. */
    static float avance(int id) {
        Long t = BAJANDO.get(id);
        if (t == null) {
            return -1;
        }
        float k = Math.min(1F, (System.currentTimeMillis() - t) / (float) BAJAR_MS);
        return k * (0.35F + 0.65F * k);          // empieza lento y acelera
    }

    /** Termina las descargas que ya se cumplieron (cada cuadro, aunque se salga de la tienda). */
    static void frame() {
        if (BAJANDO.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (var it = BAJANDO.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (now - e.getValue() >= BAJAR_MS) {
                it.remove();
                poner(e.getKey());
                NUEVAS.add(e.getKey());
                Prefs.save();
                ClientHooks.play(com.celular.CelularReg.NOTIFY.get(), 1.5F, 0.45F);
            }
        }
    }

    private static void poner(int id) {
        if (!INSTALADAS.contains(id)) {
            INSTALADAS.add(id);
        }
    }

    static void quitar(int id) {
        if (!basica(id) && INSTALADAS.remove((Integer) id)) {
            NUEVAS.remove(id);
            // sin la app no habría cómo apagarlas
            if (id == D.APP_MUSIC && com.celular.music.MusicPlayer.current != null) {
                if (com.celular.music.MusicPlayer.playing) {
                    Radio.toggle();
                }
                com.celular.music.MusicPlayer.stop();
            } else if (id == D.APP_FLASH && Flash.on) {
                Flash.toggle();
            }
            Prefs.save();
        }
    }

    /** Cambia el orden (son las mismas apps, acomodadas de otra forma). Quien llama guarda al terminar. */
    static void ordenar(List<Integer> l) {
        if (l.size() == INSTALADAS.size() && INSTALADAS.containsAll(l)) {
            INSTALADAS.clear();
            INSTALADAS.addAll(l);
        }
    }

    /** La app destacada de hoy: las fundas en Navidad; si no, cambia cada día entre las que no tienes. */
    static Info destacada() {
        java.time.LocalDate d = java.time.LocalDate.now();
        boolean fiestas = d.getMonthValue() == 12 || d.getMonthValue() == 1 && d.getDayOfMonth() <= 6;
        if (fiestas && !instalada(22)) {
            return info(22);
        }
        List<Integer> l = new ArrayList<>();
        for (int i : DESTACADAS) {
            if (!instalada(i)) {
                l.add(i);
            }
        }
        return l.isEmpty() ? info(DESTACADAS[d.getDayOfYear() % DESTACADAS.length]) : info(l.get(d.getDayOfYear() % l.size()));
    }

    // ------------------------------------------------------------------ guardar

    static void reiniciar(int[] ids) {
        INSTALADAS.clear();
        for (int i : ids) {
            poner(i);
        }
    }

    /** Para la prueba automática y los videos: todo instalado y sin hojitas de ayuda. */
    static void todas() {
        Prefs.load();
        for (Info i : ALL) {
            poner(i.id);
            VISTAS.add(i.id);
        }
        NUEVAS.clear();
        tiendaVista = true;
    }

    /** Para la prueba automática: como un celular nuevo. */
    static void deFabrica() {
        Prefs.load();
        reiniciar(DE_FABRICA);
        NUEVAS.clear();
        VISTAS.clear();
        BAJANDO.clear();
        tiendaVista = false;
    }

    private static String texto(Iterable<Integer> l) {
        StringBuilder b = new StringBuilder();
        for (int i : l) {
            Info f = info(i);
            String k = i == STORE ? "store" : f == null ? null : f.key;
            if (k != null) {
                b.append(b.length() == 0 ? "" : ",").append(k);
            }
        }
        return b.toString();
    }

    private static List<Integer> leer(String s) {
        List<Integer> l = new ArrayList<>();
        for (String k : s.split(",")) {
            Info f = info(k.trim());
            if (k.trim().equals("store")) {
                l.add(STORE);
            } else if (f != null) {
                l.add(f.id);
            }
        }
        return l;
    }

    static void guardar(java.util.Properties p) {
        p.setProperty("apps", texto(INSTALADAS));
        p.setProperty("apps_nuevas", texto(NUEVAS));
        p.setProperty("apps_vistas", texto(VISTAS));
        p.setProperty("tienda_vista", Boolean.toString(tiendaVista));
    }

    /** {@code p} vacío = celular nuevo. */
    static void cargar(java.util.Properties p) {
        String a = p.getProperty("apps");
        if (a != null) {
            reiniciar(leer(a).stream().mapToInt(Integer::intValue).toArray());
        } else {
            // sin la lista: quien ya jugaba con la 1.0.1 (tiene ajustes, pero sin "estilo") conserva las suyas
            reiniciar(!p.isEmpty() && p.getProperty("estilo") == null ? DE_ANTES : DE_FABRICA);
            if (!p.isEmpty() && p.getProperty("estilo") == null) {
                for (int i : DE_ANTES) {
                    VISTAS.add(i);
                }
            }
        }
        for (int b : BASICAS) {
            poner(b);
        }
        NUEVAS.addAll(leer(p.getProperty("apps_nuevas", "")));
        VISTAS.addAll(leer(p.getProperty("apps_vistas", "")));
        tiendaVista = Boolean.parseBoolean(p.getProperty("tienda_vista", "false"));
    }
}
