package com.celular.client;

import com.axeliscore.test.ClientTest;
import com.celular.net.MascotaNet;
import net.minecraft.client.Minecraft;

/** Fotos de cada app a 1080p con sus zonas de clic numeradas, para escribir los movimientos del ratón de los videos. */
final class MapaBotones {
    private MapaBotones() {
    }

    private static PhoneScreen cel() {
        return (PhoneScreen) Minecraft.getInstance().screen;
    }

    private static void foto(ClientTest.Script t, String n, long espera, Runnable r) {
        t.add("prepara " + n, espera, r);
        t.add("foto " + n, 400, () -> {
            StringBuilder b = new StringBuilder("ZONAS " + n);
            if (Minecraft.getInstance().screen instanceof PhoneScreen c) {
                b.append(" cel=").append(c.px).append(',').append(c.py).append(',').append(c.pw).append(',').append(c.ph);
            }
            int i = 0;
            for (Raton.Zona z : Raton.zonas()) {
                b.append(' ').append(i++).append(':').append(z.x0()).append(',').append(z.y0()).append(',').append(z.x1()).append(',').append(z.y1());
            }
            t.log(b.toString());
            t.shot(n);
        });
    }

    static void escenario(ClientTest.Script t) {
        t.add("reglas", 2000, () -> {
            Raton.mapa = true;
            t.cmd("gamemode creative @a");
            t.cmd("time set 6000");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("weather clear 999999");
            t.cmd("clear @a");
            t.cmd("item replace entity @a hotbar.0 with celular:phone");
            Prefs.load();
            Prefs.lockScreen = false;
            PhoneScreen.recuerda = false;
            Apps.deFabrica();
            var mc = Minecraft.getInstance();
            t.log("ventana gui=" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight() + " escala=" + mc.getWindow().getGuiScale());
        });
        foto(t, "inicio_fabrica", 2500, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        foto(t, "store", 1800, () -> ClientHooks.open(new PhoneScreen(0, "store")));
        foto(t, "store_ficha", 1500, () -> ((AppcraftApp) cel().apps[Apps.STORE]).abrir("doodle"));
        t.add("todas", 500, Apps::todas);
        foto(t, "inicio", 1800, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        t.add("tiendas", 3000, () -> AutoTest.onServer(sp -> com.celular.tienda.Tiendas.examples(com.celular.plat.Plat.server(sp), sp.getX(), sp.getY(), sp.getZ(), CompassApp.currentDim())));
        foto(t, "shop", 2500, () -> ClientHooks.open(new PhoneScreen(0, "shop")));
        foto(t, "shop_tienda", 2500, () -> AutoTest.shop().openShop(AutoTest.demoOwner("herreria")));
        foto(t, "shop_info", 1500, () -> AutoTest.shop().testGo("tab1"));
        foto(t, "shop_resenas", 1500, () -> AutoTest.shop().testGo("tab3"));
        t.add("adoptar", 2500, () -> {
            ClientHooks.open(new PhoneScreen(0, "pet"));
            Mascota.send(MascotaNet.Pide.CREATE, "{\"name\":\"Nube\",\"color\":2}", 2);
        });
        foto(t, "pet", 2500, () -> AutoTest.onServer(sp -> {
            com.celular.mascota.Mascotas.grow(sp, 2);
            com.celular.mascota.Mascotas.coins(sp, 600);
        }));
        foto(t, "pet_refri", 1500, () -> AutoTest.pet().testGo("fridge"));
        foto(t, "pet_tienda_ropa", 1500, () -> AutoTest.pet().testGo("shop2"));
        foto(t, "pet_misiones", 1500, () -> AutoTest.pet().testGo("missions"));
        t.add("xcraft ejemplos", 1500, () -> AutoTest.onServer(sp -> com.celular.xcraft.Xcraft.examples(com.celular.plat.Plat.server(sp), sp)));
        foto(t, "xcraft", 2500, () -> ClientHooks.open(new PhoneScreen(0, "xcraft")));
        foto(t, "xcraft_escribir", 1500, () -> AutoTest.xcraft().testGo(XcraftApp.COMPOSE, "Hoy abro mi tienda #trueque"));
        t.add("fotos", 1200, () -> ClientHooks.open(new CameraScreen(0)));
        foto(t, "camara", 2500, () -> { });
        t.add("tomar", 2500, () -> ((CameraScreen) Minecraft.getInstance().screen).pruebaFoto());
        foto(t, "insta_vacia", 2500, () -> ClientHooks.open(new PhoneScreen(0, "insta")));
        t.add("publicar", 2500, () -> ((InstaApp) cel().apps[0]).prueba(Photos.gallery().get(0), 0, "¡Mi primera foto!"));
        foto(t, "insta", 2500, () -> ClientHooks.open(new PhoneScreen(0, "insta")));
        foto(t, "galeria", 2500, () -> ClientHooks.open(new PhoneScreen(0, "gallery")));
        foto(t, "galeria_foto", 1500, () -> ((GalleryApp) cel().apps[2]).pruebaAbrir());
        t.add("mobdex", 1500, () -> AutoTest.onServer(sp -> {
            var d = com.celular.mobdex.Mobdex.dex();
            for (int i = 0; i < 20; i++) {
                com.celular.mobdex.Mobdex.forceCapture(sp, d.get(i * 2));
            }
        }));
        foto(t, "mobdex", 2500, () -> ClientHooks.open(new PhoneScreen(0, "mobdex")));
        foto(t, "cases", 2000, () -> ClientHooks.open(new PhoneScreen(0, "cases")));
        for (String a : new String[]{"music", "weather", "map", "sleep", "activity", "compass", "phone", "messages", "notes", "settings", "flash", "boom", "doodle", "draft"}) {
            foto(t, a, 2000, () -> ClientHooks.open(new PhoneScreen(0, a)));
        }
        foto(t, "doodle_libre", 2000, () -> ClientHooks.open(new DoodleScreen(true)));
        t.add("boom", 6500, () -> {
            com.celular.client.Boom.send(com.celular.net.BoomNet.Pide.CREATE, 3, -1);
            com.celular.client.Boom.send(com.celular.net.BoomNet.Pide.START);
            ClientHooks.open(new BoomScreen(false));
        });
        foto(t, "boom_mesa", 1000, () -> { });
        t.add("draft", 3000, () -> {
            com.celular.client.Boom.send(com.celular.net.BoomNet.Pide.LEAVE);
            Draft.send(com.celular.net.DraftNet.Pide.CREATE, 3, "mobs");
            ClientHooks.open(new DraftScreen());
        });
        foto(t, "draft_sala", 500, () -> { });
        foto(t, "draft_subasta", 2500, () -> Draft.send(com.celular.net.DraftNet.Pide.START));
        t.add("cerrar", 800, () -> {
            Draft.send(com.celular.net.DraftNet.Pide.LEAVE);
            AutoTest.close();
        });
    }
}
