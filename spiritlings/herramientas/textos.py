#!/usr/bin/env python3
"""Los textos de Spiritlings en español (es_mx y es_es, iguales) e inglés.

    python3 spiritlings/herramientas/textos.py
"""
import json
import os

L = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "spiritlings", "lang")

# clave: (español, inglés)
T = {
    "itemGroup.spiritlings": ("Spiritlings", "Spiritlings"),
    "key.categories.spiritlings": ("Spiritlings", "Spiritlings"),
    "key.spiritlings.truco": ("Truco de mi espiritín", "My spiritling's trick"),
    "key.spiritlings.ventana": ("Ver mis espiritines", "View my spiritlings"),
    "key.spiritlings.llamar": ("Llamar o guardar a mi espiritín", "Call or store my spiritling"),
    "item.spiritlings.semilla": ("Semilla de espíritu", "Spirit Seed"),
    "item.spiritlings.semilla.ayuda": ("Úsala sobre un bloque: el lugar decide quién nace.", "Use it on a block: the place decides who is born."),
    "item.spiritlings.golosina": ("Golosina de espíritu", "Spirit Treat"),
    "item.spiritlings.golosina.ayuda": ("Clic derecho: tu compañero se la come y su lazo crece.", "Right click: your companion eats it and its bond grows."),
    "entity.spiritlings.espiritin": ("Espiritín", "Spiritling"),
    "spiritlings.hola": ("Spiritlings funciona con %s", "Spiritlings works with %s"),
    "spiritlings.titulo": ("Espiritines", "Spiritlings"),
    "spiritlings.elemento.fuego": ("Fuego", "Fire"),
    "spiritlings.elemento.agua": ("Agua", "Water"),
    "spiritlings.elemento.tierra": ("Tierra", "Earth"),
    "spiritlings.elemento.aire": ("Aire", "Air"),
    "spiritlings.elemento.luz": ("Luz", "Light"),
    "spiritlings.elemento.sombra": ("Sombra", "Shadow"),
    "spiritlings.nombre.sombra": ("Umbra", "Umbra"),
    "spiritlings.truco.sombra": ("Velo", "Veil"),
    "spiritlings.truco.sombra.desc": ("Te vuelve invisible y veloz; los monstruos que te seguían te pierden y quedan torpes.",
                                      "Turns you invisible and swift; monsters chasing you lose track and grow clumsy."),
    "spiritlings.pasivo.sombra": ("Agachado, nadie te ve.", "While sneaking, no one can see you."),
    "spiritlings.pasivo.sombra.evo": ("Agachado, nadie te ve; y de noche corres más rápido.", "While sneaking, no one can see you; at night you run faster."),
    "spiritlings.nace.sombra": ("donde no llega la luz", "where light does not reach"),
    "spiritlings.nace.sombra.largo": ("Dicen que hay un sexto espiritín, y que nace sobre lo más oscuro que existe...",
                                      "They say there is a sixth spiritling, born on the darkest things there are..."),
    "spiritlings.nombre.fuego": ("Brasa", "Ember"),
    "spiritlings.nombre.agua": ("Gota", "Droplet"),
    "spiritlings.nombre.tierra": ("Brote", "Sprout"),
    "spiritlings.nombre.aire": ("Soplo", "Puff"),
    "spiritlings.nombre.luz": ("Lucero", "Glim"),
    "spiritlings.truco.fuego": ("Llamarada", "Flare"),
    "spiritlings.truco.agua": ("Marea", "Tide"),
    "spiritlings.truco.tierra": ("Raíces", "Roots"),
    "spiritlings.truco.aire": ("Ráfaga", "Gust"),
    "spiritlings.truco.luz": ("Destello", "Flash"),
    "spiritlings.truco.fuego.desc": ("Un anillo de fuego quema a los enemigos cercanos y cocina la comida cruda tirada.",
                                     "A ring of fire burns nearby enemies and cooks raw food lying on the ground."),
    "spiritlings.truco.agua.desc": ("Te cura, te apaga el fuego y hace crecer los cultivos cercanos.", "Heals you, puts out fire and grows nearby crops."),
    "spiritlings.truco.tierra.desc": ("Trae a tus pies los objetos y la experiencia de alrededor y enreda a los enemigos.",
                                      "Pulls nearby items and experience to your feet and roots enemies in place."),
    "spiritlings.truco.aire.desc": ("Te lanza hacia donde miras y aparta a los enemigos.", "Launches you where you look and blows enemies away."),
    "spiritlings.truco.luz.desc": ("Delata y debilita a los monstruos cercanos; a los no muertos los quema.",
                                   "Reveals and weakens nearby monsters; the undead burn."),
    "spiritlings.pasivo.fuego": ("Alumbra tu camino a donde vayas.", "Lights your way wherever you go."),
    "spiritlings.pasivo.fuego.evo": ("Alumbra más, y el fuego y la lava no te queman.", "Shines brighter, and fire and lava cannot burn you."),
    "spiritlings.pasivo.agua": ("Respiras bajo el agua.", "You breathe underwater."),
    "spiritlings.pasivo.agua.evo": ("Respiras bajo el agua y nadas mucho más rápido.", "You breathe underwater and swim much faster."),
    "spiritlings.pasivo.tierra": ("Picas y cavas más rápido.", "You mine and dig faster."),
    "spiritlings.pasivo.tierra.evo": ("Picas y cavas mucho más rápido.", "You mine and dig much faster."),
    "spiritlings.pasivo.aire": ("Las caídas no te lastiman: te frena en el aire.", "Falls cannot hurt you: it slows you in the air."),
    "spiritlings.pasivo.aire.evo": ("Las caídas no te lastiman y saltas más alto.", "Falls cannot hurt you and you jump higher."),
    "spiritlings.pasivo.luz": ("Ves en la oscuridad y alumbra como una antorcha.", "You see in the dark and it glows like a torch."),
    "spiritlings.pasivo.luz.evo": ("Ves en la oscuridad y delata a los monstruos cercanos.", "You see in the dark and it reveals nearby monsters."),
    "spiritlings.nace.fuego": ("fogata, magma u horno", "campfire, magma or furnace"),
    "spiritlings.nace.agua": ("agua, hielo o prismarina", "water, ice or prismarine"),
    "spiritlings.nace.tierra": ("pasto, tierra, hojas o musgo", "grass, dirt, leaves or moss"),
    "spiritlings.nace.aire": ("lana, nieve o muy alto en el cielo", "wool, snow or very high in the sky"),
    "spiritlings.nace.luz": ("piedra luminosa, linterna o antorcha", "glowstone, lantern or torch"),
    "spiritlings.nace.fuego.largo": ("Usa una semilla de espíritu sobre una fogata, un bloque de magma o un horno.",
                                     "Use a spirit seed on a campfire, a magma block or a furnace."),
    "spiritlings.nace.agua.largo": ("Usa una semilla de espíritu junto al agua, o sobre hielo o prismarina.",
                                    "Use a spirit seed next to water, or on ice or prismarine."),
    "spiritlings.nace.tierra.largo": ("Usa una semilla de espíritu sobre pasto, tierra, hojas o musgo.", "Use a spirit seed on grass, dirt, leaves or moss."),
    "spiritlings.nace.aire.largo": ("Usa una semilla de espíritu sobre lana o nieve, o en lo más alto de una montaña.",
                                    "Use a spirit seed on wool or snow, or at the very top of a mountain."),
    "spiritlings.nace.luz.largo": ("Usa una semilla de espíritu sobre piedra luminosa, una linterna o una antorcha.",
                                   "Use a spirit seed on glowstone, a lantern or a torch."),
    "spiritlings.nacio": ("Nació un espiritín de %s", "A %s spiritling was born"),
    "spiritlings.aviso.nuevo": ("%s es tu compañero", "%s is your companion"),
    "spiritlings.aviso.teclas": ("V: truco · B: tus espiritines · H: guardar", "V: trick · B: your spiritlings · H: store"),
    "spiritlings.aviso.nivel": ("%s subió a nivel %s", "%s reached level %s"),
    "spiritlings.aviso.nivel_sub": ("Su lazo contigo crece", "Its bond with you grows"),
    "spiritlings.aviso.nivel_max": ("¡Llegó al nivel máximo!", "It reached the top level!"),
    "spiritlings.evoluciono": ("¡%s evolucionó!", "%s evolved!"),
    "spiritlings.evoluciono.sub": ("¡Evolucionó!", "It evolved!"),
    "spiritlings.sin_espiritu": ("Todavía no tienes un espiritín: usa una semilla de espíritu", "You have no spiritling yet: use a spirit seed"),
    "spiritlings.guardado": ("Tu espiritín está guardado: llámalo primero", "Your spiritling is stored: call it first"),
    "spiritlings.truco.espera": ("El truco vuelve en %s s", "The trick is back in %s s"),
    "spiritlings.semilla.nada": ("Aquí no nace nada. Prueba con fuego, agua, tierra, lana o una luz.",
                                 "Nothing is born here. Try fire, water, earth, wool or a light."),
    "spiritlings.semilla.repetido": ("Ya tienes a %s (%s)", "You already have %s (%s)"),
    "spiritlings.lleno": ("%s ya está en su nivel máximo", "%s is already at its top level"),
    "spiritlings.nv": ("Nv %s", "Lv %s"),
    "spiritlings.hud.guardado": ("guardado", "stored"),
    "spiritlings.falta": ("todavía no lo tienes", "not yours yet"),
    "spiritlings.rotulo.nace": ("dónde nace", "where it is born"),
    "spiritlings.rotulo.ayuda": ("su ayuda", "its help"),
    "spiritlings.rotulo.tecla": ("tecla %s", "key %s"),
    "spiritlings.forma.cria": ("cría", "baby"),
    "spiritlings.forma.evo": ("evolucionado", "evolved"),
    "spiritlings.lazo": ("lazo %s / %s", "bond %s / %s"),
    "spiritlings.lazo.max": ("lazo al máximo", "bond maxed"),
    "spiritlings.evoluciona_en": ("Evoluciona en el nivel %s", "Evolves at level %s"),
    "spiritlings.boton.elegir": ("Que me acompañe", "Come with me"),
    "spiritlings.boton.guardar": ("Guardar", "Store"),
    "spiritlings.boton.llamar": ("Llamar", "Call"),
    "subtitles.spiritlings.voz": ("Un espiritín canturrea", "Spiritling chirps"),
    "subtitles.spiritlings.nacer": ("Nace un espiritín", "Spiritling is born"),
    "subtitles.spiritlings.evolucion": ("Un espiritín evoluciona", "Spiritling evolves"),
    "subtitles.spiritlings.truco": ("Un espiritín hace su truco", "Spiritling does its trick"),
}


def main():
    os.makedirs(L, exist_ok=True)
    for nombre, i in (("es_mx", 0), ("es_es", 0), ("en_us", 1)):
        with open(os.path.join(L, nombre + ".json"), "w", encoding="utf-8") as f:
            json.dump({k: v[i] for k, v in T.items()}, f, ensure_ascii=False, indent=2)
    print("textos:", len(T))


if __name__ == "__main__":
    main()
