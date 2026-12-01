"""Datos de Axelis Cocktails: idiomas (es_es, es_mx, en_us), recetas, botín de los bloques, efectos de partículas, animaciones del
jugador, modelos 2D de objetos sueltos y texturas de los líquidos que dibujan los renderers."""
import json
import math
import os

from px import ASSETS, DATA, c, guardar, img, mix, put
import datos_bebidas as DB

M = "axelis_cocktails"


def escribir_json(ruta, data):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=2, ensure_ascii=False)


# ================================================================================================================= textos
# (clave, español, inglés)
T = []


def t(k, es, en):
    T.append((k, es, en))


def it(id_, es, en, des_es=None, des_en=None):
    t(f"item.{M}.{id_}", es, en)
    if des_es:
        t(f"item.{M}.{id_}.desc", des_es, des_en)


def bl(id_, es, en):
    t(f"block.{M}.{id_}", es, en)


t(f"itemGroup.{M}", "Axelis Cocktails", "Axelis Cocktails")
t(f"key.{M}.flair", "Show de flair", "Flair show")
t(f"key.categories.{M}", "Axelis Cocktails", "Axelis Cocktails")
t(f"{M}.hola", "Axelis Cocktails listo (Axelis Core %s)", "Axelis Cocktails ready (Axelis Core %s)")
t(f"{M}.bienvenida", "🍸 Axelis Cocktails: te dejé un Recetario del Bartender en el inventario. ¡Ábrelo para aprender a hacer de todo!",
  "🍸 Axelis Cocktails: you got a Bartender's Recipe Book. Open it to learn everything!")

# ---------------------------------------------------------------- ingredientes
ING = {
    "uva_roja": ("Uva tinta", "Red grapes", "Para vino tinto. Písala en la tina.", "For red wine. Stomp it in the tub."),
    "uva_blanca": ("Uva blanca", "White grapes", "Para vino blanco. Mézclala con tinta para rosado.", "For white wine. Mix with red for rosé."),
    "lupulo": ("Lúpulo", "Hops", "Le da el amargor a la cerveza.", "Gives beer its bitterness."),
    "pina_agave": ("Piña de agave", "Agave heart", "Cuécela en el horno o en una fogata.", "Cook it in a furnace or on a campfire."),
    "agave_cocido": ("Agave cocido", "Cooked agave", "Písalo en la tina: sale mosto para tequila.", "Stomp it in the tub to make tequila must."),
    "agave_ahumado": ("Agave ahumado", "Smoked agave", "Cocido en fogata. Su mosto da mezcal.", "Cooked on a campfire. Its must makes mezcal."),
    "limon": ("Limón", "Lime", "El ingrediente más usado de la barra.", "The most used ingredient at the bar."),
    "naranja": ("Naranja", "Orange", "Jugosa y dulce.", "Juicy and sweet."),
    "pina": ("Piña", "Pineapple", "Para la piña colada.", "For the piña colada."),
    "menta": ("Menta", "Mint", "Fresca. Para el mojito.", "Fresh. For the mojito."),
    "granos_cafe": ("Granos de café", "Coffee beans", "Para el carajillo y el licor de café.", "For carajillo and coffee liqueur."),
    "chile": ("Chile", "Chili pepper", "Pica. Para la michelada.", "Spicy. For the michelada."),
    "malta": ("Malta", "Malt", "Trigo tostado en el horno. Base de la cerveza.", "Wheat roasted in a furnace. The base of beer."),
    "levadura": ("Levadura", "Yeast", "Hace que el barril fermente.", "Makes the barrel ferment."),
    "sal": ("Sal", "Salt", "Para escarchar el borde de la copa.", "For rimming the glass."),
    "hielo": ("Hielo", "Ice cubes", "Casi todos los cócteles lo llevan.", "Almost every cocktail needs it."),
}
for k, (es, en, de, dn) in ING.items():
    it(k, es, en, de, dn)

SEM = {
    "semillas_uva_roja": ("Sarmiento de uva tinta", "Red grape cutting"),
    "semillas_uva_blanca": ("Sarmiento de uva blanca", "White grape cutting"),
    "semillas_lupulo": ("Rizoma de lúpulo", "Hop rhizome"),
    "hijuelo_agave": ("Hijuelo de agave", "Agave pup"),
    "semilla_limonero": ("Semilla de limonero", "Lime tree seed"),
    "semilla_naranjo": ("Semilla de naranjo", "Orange tree seed"),
    "semillas_cafe": ("Semillas de café", "Coffee seeds"),
    "corona_pina": ("Corona de piña", "Pineapple crown"),
    "semillas_menta": ("Semillas de menta", "Mint seeds"),
    "semillas_chile": ("Semillas de chile", "Chili seeds"),
}
for k, (es, en) in SEM.items():
    it(k, es, en)
t(f"{M}.plantar.espaldera", "Se planta en una espaldera puesta sobre tierra o tierra arada.", "Plant it on a trellis placed on dirt or farmland.")
t(f"{M}.plantar.desierto", "Se planta en arena o tierra.", "Plant it on sand or dirt.")
t(f"{M}.plantar.arbusto", "Se planta en tierra, césped o tierra arada.", "Plant it on dirt, grass or farmland.")
t(f"{M}.plantar.huerto", "Se planta en tierra arada.", "Plant it on farmland.")

# ---------------------------------------------------------------- licores, mostos y mezcladores
LIC = {
    "vino_tinto": ("Vino tinto", "Red wine", "Viña Axelis. Seco y profundo. Se sirve en copa de vino.", "Viña Axelis. Dry and deep. Served in a wine glass."),
    "vino_blanco": ("Vino blanco", "White wine", "Viña Axelis Blanco. Fresco y frutal.", "Viña Axelis Blanco. Fresh and fruity."),
    "vino_rosado": ("Vino rosado", "Rosé wine", "Valle Rosa. De uvas tintas y blancas juntas.", "Valle Rosa. Made from red and white grapes."),
    "espumoso": ("Vino espumoso", "Sparkling wine", "Burbuja Real. Para celebrar.", "Burbuja Real. For celebrating."),
    "sidra": ("Sidra", "Cider", "Sidra del Monte. Manzana fermentada.", "Sidra del Monte. Fermented apple."),
    "cerveza": ("Cerveza", "Beer", "La Dorada. Malta, lúpulo y paciencia.", "La Dorada. Malt, hops and patience."),
    "brandy": ("Brandy", "Brandy", "Solera Vieja. Vino destilado.", "Solera Vieja. Distilled wine."),
    "ron_blanco": ("Ron blanco", "White rum", "Caribe Claro. De caña de azúcar.", "Caribe Claro. Made from sugar cane."),
    "ron_anejo": ("Ron añejo", "Aged rum", "Pata de Palo. Ron blanco que descansó en barril.", "Pata de Palo. White rum rested in a barrel."),
    "tequila_blanco": ("Tequila blanco", "Silver tequila", "Sol de Agave. Directo del alambique.", "Sol de Agave. Straight from the still."),
    "tequila_reposado": ("Tequila reposado", "Reposado tequila", "Sol de Agave Reposado. Un día en barril.", "Sol de Agave Reposado. A day in a barrel."),
    "mezcal": ("Mezcal", "Mezcal", "Alma de Barro. Agave ahumado, sabor a fogata.", "Alma de Barro. Smoked agave, campfire flavor."),
    "vodka": ("Vodka", "Vodka", "Estepa. De papa, limpio y fuerte.", "Estepa. From potatoes, clean and strong."),
    "ginebra": ("Ginebra", "Gin", "Enebro Real. Grano destilado con bayas.", "Enebro Real. Grain distilled with berries."),
    "whisky": ("Whisky", "Whisky", "Roble Negro. Grano destilado.", "Roble Negro. Distilled grain."),
    "licor_cafe": ("Licor de café", "Coffee liqueur", "Grano Negro. Ron con café y azúcar.", "Grano Negro. Rum with coffee and sugar."),
    "licor_naranja": ("Licor de naranja", "Orange liqueur", "Triple Naranja. Vodka con naranja.", "Triple Naranja. Vodka with orange."),
    "licor_dorado": ("Licor dorado", "Golden liqueur", "Oro Dulce. Ron con miel y naranja.", "Oro Dulce. Rum with honey and orange."),
    "absenta": ("Absenta", "Absinthe", "Hada Verde. Muy fuerte: ¡cuidado!", "Hada Verde. Very strong: careful!"),
}
for k, (es, en, de, dn) in LIC.items():
    it("botella_" + k, es, en, de, dn)
OTROS = {
    "mosto_tinto": ("Mosto tinto", "Red grape must", "Jugo de uva tinta. En el barril se vuelve vino.", "Red grape juice. Becomes wine in a barrel."),
    "mosto_blanco": ("Mosto blanco", "White grape must", "Jugo de uva blanca. En el barril se vuelve vino.", "White grape juice. Becomes wine in a barrel."),
    "mosto_rosado": ("Mosto rosado", "Rosé must", "Uvas tintas y blancas juntas.", "Red and white grapes together."),
    "mosto_manzana": ("Mosto de manzana", "Apple must", "En el barril se vuelve sidra.", "Becomes cider in a barrel."),
    "guarapo": ("Guarapo", "Cane juice", "Jugo de caña. Con levadura fermenta para ron.", "Sugar cane juice. Ferments into rum mash with yeast."),
    "mosto_agave": ("Mosto de agave", "Agave must", "Con levadura fermenta para tequila.", "Ferments into tequila mash with yeast."),
    "mosto_agave_ahumado": ("Mosto de agave ahumado", "Smoked agave must", "Con levadura fermenta para mezcal.", "Ferments into mezcal mash with yeast."),
    "fermento_cana": ("Fermento de caña", "Cane wash", "Destílalo en el alambique: sale ron blanco.", "Distill it: makes white rum."),
    "fermento_agave": ("Fermento de agave", "Agave wash", "Destílalo en el alambique: sale tequila.", "Distill it: makes tequila."),
    "fermento_agave_ahumado": ("Fermento de agave ahumado", "Smoked agave wash", "Destílalo en el alambique: sale mezcal.", "Distill it: makes mezcal."),
    "fermento_grano": ("Fermento de grano", "Grain wash", "Destílalo: whisky (o ginebra con bayas).", "Distill it: whisky (or gin with berries)."),
    "fermento_papa": ("Fermento de papa", "Potato wash", "Destílalo en el alambique: sale vodka.", "Distill it: makes vodka."),
    "soda": ("Soda", "Soda water", "Agua con gas del dispensador.", "Sparkling water from the dispenser."),
    "refresco_cola": ("Refresco de cola", "Cola", "Para la cuba libre.", "For the Cuba libre."),
    "refresco_limon": ("Refresco de limón", "Lemon soda", "Para la paloma y el tinto de verano.", "For the paloma and tinto de verano."),
    "tonica": ("Agua tónica", "Tonic water", "Amarga y con burbujas. Para el gin tonic.", "Bitter and bubbly. For the gin and tonic."),
    "jarabe": ("Jarabe", "Simple syrup", "Azúcar disuelta en soda.", "Sugar dissolved in soda."),
    "granadina": ("Granadina", "Grenadine", "Roja y dulce. Para el tequila sunrise.", "Red and sweet. For the tequila sunrise."),
    "crema_dulce": ("Crema dulce", "Sweet cream", "Leche con azúcar.", "Milk with sugar."),
}
for k, (es, en, de, dn) in OTROS.items():
    it(k, es, en, de, dn)

# ---------------------------------------------------------------- vasos
VAS = {"copa_vino": ("Copa de vino", "Wine glass"), "copa_flauta": ("Copa flauta", "Flute glass"), "copa_coctel": ("Copa de cóctel", "Cocktail glass"),
       "copa_margarita": ("Copa margarita", "Margarita glass"), "vaso_corto": ("Vaso corto", "Rocks glass"), "vaso_alto": ("Vaso alto", "Highball glass"),
       "caballito": ("Caballito", "Shot glass"), "tarro": ("Tarro", "Beer mug"), "copa_huracan": ("Copa huracán", "Hurricane glass"),
       "copa_balon": ("Copa balón", "Balloon glass")}
for k, (es, en) in VAS.items():
    it(k, es, en)

# ---------------------------------------------------------------- tragos solos y cócteles
SOLO = {
    "vino_tinto": ("Copa de vino tinto", "Glass of red wine"), "vino_blanco": ("Copa de vino blanco", "Glass of white wine"),
    "vino_rosado": ("Copa de vino rosado", "Glass of rosé"), "espumoso": ("Copa de espumoso", "Glass of sparkling wine"),
    "sidra": ("Tarro de sidra", "Mug of cider"), "cerveza": ("Tarro de cerveza", "Mug of beer"), "brandy": ("Copa de brandy", "Glass of brandy"),
    "ron_blanco": ("Vaso de ron blanco", "Glass of white rum"), "ron_anejo": ("Ron añejo en las rocas", "Aged rum on the rocks"),
    "tequila_blanco": ("Caballito de tequila", "Shot of tequila"), "tequila_reposado": ("Caballito de reposado", "Shot of reposado"),
    "mezcal": ("Caballito de mezcal", "Shot of mezcal"), "vodka": ("Caballito de vodka", "Shot of vodka"),
    "ginebra": ("Ginebra con hielo", "Gin on the rocks"), "whisky": ("Whisky en las rocas", "Whisky on the rocks"),
    "licor_cafe": ("Caballito de licor de café", "Shot of coffee liqueur"), "licor_naranja": ("Caballito de licor de naranja", "Shot of orange liqueur"),
    "licor_dorado": ("Caballito de licor dorado", "Shot of golden liqueur"), "absenta": ("Caballito de absenta", "Shot of absinthe"),
}
for k, (es, en) in SOLO.items():
    it("trago_" + k, es, en, "Servido solo, directo de la botella.", "Served neat, straight from the bottle.")
COC = {
    "mojito": ("Mojito", "Mojito", "Ron, limón, menta, azúcar y soda. Fresquísimo.", "Rum, lime, mint, sugar and soda. Super fresh."),
    "margarita": ("Margarita", "Margarita", "Tequila, licor de naranja y limón, con sal en el borde.", "Tequila, orange liqueur and lime, salt rim."),
    "pina_colada": ("Piña colada", "Piña colada", "Ron, piña y crema. Sabe a playa.", "Rum, pineapple and cream. Tastes like the beach."),
    "daiquiri": ("Daiquiri", "Daiquiri", "Ron, limón y jarabe. Simple y perfecto.", "Rum, lime and syrup. Simple and perfect."),
    "cuba_libre": ("Cuba libre", "Cuba libre", "Ron añejo con cola y limón.", "Aged rum with cola and lime."),
    "martini": ("Martini", "Martini", "Ginebra y vino blanco, con aceituna. Muy elegante.", "Gin and white wine, with an olive. Very classy."),
    "cosmopolitan": ("Cosmopolitan", "Cosmopolitan", "Vodka, licor de naranja, bayas y limón.", "Vodka, orange liqueur, berries and lime."),
    "old_fashioned": ("Old fashioned", "Old fashioned", "Whisky, azúcar y naranja. Un clásico.", "Whisky, sugar and orange. A classic."),
    "tequila_sunrise": ("Tequila sunrise", "Tequila sunrise", "Tequila, naranja y granadina: un amanecer.", "Tequila, orange and grenadine: a sunrise."),
    "sangria": ("Sangría", "Sangria", "Vino tinto con fruta y soda.", "Red wine with fruit and soda."),
    "mimosa": ("Mimosa", "Mimosa", "Espumoso con naranja. Para el desayuno de fiesta.", "Sparkling wine with orange. Party breakfast."),
    "gin_tonic": ("Gin tonic", "Gin and tonic", "Ginebra con tónica y limón.", "Gin with tonic and lime."),
    "whisky_sour": ("Whisky sour", "Whisky sour", "Whisky, limón, jarabe y clara de huevo.", "Whisky, lime, syrup and egg white."),
    "paloma": ("Paloma", "Paloma", "Tequila con refresco de limón y sal.", "Tequila with lemon soda and salt."),
    "michelada": ("Michelada", "Michelada", "Cerveza con limón, sal y chile.", "Beer with lime, salt and chili."),
    "carajillo": ("Carajillo", "Carajillo", "Licor dorado con café y hielo.", "Golden liqueur with coffee and ice."),
    "caipirina": ("Caipiriña", "Caipirinha", "Ron con mucho limón y azúcar.", "Rum with lots of lime and sugar."),
    "destornillador": ("Destornillador", "Screwdriver", "Vodka con naranja.", "Vodka with orange."),
    "ruso_blanco": ("Ruso blanco", "White Russian", "Vodka, licor de café y crema.", "Vodka, coffee liqueur and cream."),
    "long_island": ("Long Island", "Long Island", "Cinco licores y cola. El más fuerte de la carta.", "Five spirits and cola. The strongest on the menu."),
    "tinto_de_verano": ("Tinto de verano", "Tinto de verano", "Vino tinto con refresco de limón.", "Red wine with lemon soda."),
    "calimocho": ("Calimocho", "Kalimotxo", "Vino tinto con cola.", "Red wine with cola."),
    "cafe_irlandes": ("Café irlandés", "Irish coffee", "Whisky, café, azúcar y crema encima.", "Whisky, coffee, sugar and cream on top."),
    "coctel_axelis": ("Cóctel Axelis", "Axelis Cocktail", "La receta secreta de la casa: brilla en la oscuridad.", "The house secret recipe: it glows in the dark."),
    "mojito_virgen": ("Mojito virgen", "Virgin mojito", "Todo el sabor del mojito, sin alcohol.", "All the mojito flavor, no alcohol."),
    "limonada": ("Limonada", "Lemonade", "Limón, azúcar y soda. Sin alcohol.", "Lime, sugar and soda. Alcohol-free."),
    "cafe_de_olla": ("Café de olla", "Café de olla", "Café dulce y calientito. Quita la borrachera.", "Sweet hot coffee. Sobers you up."),
    "mezcla_rara": ("Mezcla rara", "Weird mix", "Esto no está en ninguna carta... ¿te atreves?", "This isn't on any menu... dare you?"),
}
for k, (es, en, de, dn) in COC.items():
    it(k, es, en, de, dn)
it("recetario", "Recetario del Bartender", "Bartender's Recipe Book", "Clic derecho: cócteles, licores, cultivos y guía.",
   "Right-click: cocktails, spirits, crops and guide.")
it("coctelera", "Coctelera", "Cocktail shaker", "Haz el show de flair (V) con una botella en la mano.", "Do the flair show (V) holding a bottle.")

# ---------------------------------------------------------------- bloques
for k, es, en in (("espaldera", "Espaldera", "Trellis"), ("tina", "Tina de pisar", "Stomping tub"), ("barril", "Barril", "Cask"),
                  ("alambique", "Alambique", "Copper still"), ("estacion_coctel", "Estación de coctelería", "Cocktail station"),
                  ("dispensador_soda", "Dispensador de soda", "Soda dispenser"), ("barra_roble", "Barra de roble", "Oak bar counter"),
                  ("barra_oscura", "Barra oscura", "Dark bar counter"), ("barra_marmol", "Barra de mármol", "Marble bar counter"),
                  ("taburete_rojo", "Taburete rojo", "Red bar stool"), ("taburete_negro", "Taburete negro", "Black bar stool"),
                  ("taburete_cafe", "Taburete café", "Brown bar stool"), ("taburete_verde", "Taburete verde", "Green bar stool"),
                  ("estante_botellas", "Estante de botellas", "Bottle shelf"), ("letrero_bar", "Letrero de neón", "Neon sign"),
                  ("puesto", "Bebida puesta", "Placed drink"), ("vid_roja", "Vid de uva tinta", "Red grapevine"),
                  ("vid_blanca", "Vid de uva blanca", "White grapevine"), ("lupulo_planta", "Planta de lúpulo", "Hop plant"),
                  ("agave_planta", "Agave", "Agave"), ("limonero", "Limonero", "Lime tree"), ("naranjo", "Naranjo", "Orange tree"),
                  ("cafeto", "Cafeto", "Coffee plant"), ("pina_planta", "Planta de piña", "Pineapple plant"),
                  ("menta_planta", "Planta de menta", "Mint plant"), ("chile_planta", "Planta de chile", "Chili plant")):
    bl(k, es, en)

# ---------------------------------------------------------------- calidad, tips
for i, (es, en) in enumerate((("Mala", "Poor"), ("Normal", "Fair"), ("Buena", "Good"), ("Muy buena", "Great"), ("Excelente", "Excellent")), 1):
    t(f"{M}.calidad.{i}", es, en)
t(f"{M}.tip.calidad", "Calidad", "Quality")
t(f"{M}.tip.alcohol", "Alcohol", "Alcohol")
t(f"{M}.tip.quedan", "Quedan", "Left")
t(f"{M}.tip.tragos", "Le quedan %s de %s tragos", "%s of %s servings left")
t(f"{M}.tip.anejo", "Añejado %s días", "Aged %s days")
t(f"{M}.tip.anejado", "Añejado", "Aged")
t(f"{M}.tip.dias", "%s días", "%s days")
t(f"{M}.tip.para", "Para: %s", "For: %s")
t(f"{M}.tip.servir", "Úsala en la estación de coctelería (una medida por clic).", "Use it at the cocktail station (one pour per click).")
t(f"{M}.tip.poner", "Shift + clic derecho en una mesa para ponerla encima.", "Shift + right-click a table to set it down.")
t(f"{M}.tip.brindar", "Clic derecho a otro jugador para brindar. ¡Salud!", "Right-click another player to toast. Cheers!")
t(f"{M}.tip.shift_receta", "Mantén Shift para ver la receta.", "Hold Shift to see the recipe.")
t(f"{M}.tip.sin_alcohol", "Sin alcohol", "Alcohol-free")
t(f"{M}.tip.coctel", "Cóctel", "Cocktail")
t(f"{M}.tip.solo", "Trago solo", "Neat")
for i, (es, en) in enumerate((("Suave", "Mild"), ("Medio", "Medium"), ("Fuerte", "Strong"), ("Muy fuerte", "Very strong"))):
    t(f"{M}.tip.fuerza.{i}", es, en)
for k, es, en in (("licor", "Licor", "Spirit"), ("mosto", "Mosto (para el barril)", "Must (for the cask)"),
                  ("fermento", "Fermento (para el alambique)", "Wash (for the still)"), ("mezclador", "Mezclador", "Mixer")):
    t(f"{M}.tip.tipo.{k}", es, en)

# ---------------------------------------------------------------- cultivos
t(f"{M}.info.crecimiento", "Crecimiento", "Growth")
t(f"{M}.info.madura", "¡Madura!", "Ripe!")
t(f"{M}.info.cosechar", "Clic derecho para cosechar.", "Right-click to harvest.")
t(f"{M}.info.arrancar", "Clic derecho para arrancarla (deja hijuelos).", "Right-click to uproot it (drops pups).")
t(f"{M}.info.poca_luz", "Le falta luz para crecer.", "Not enough light to grow.")
t(f"{M}.info.avance", "Avance", "Progress")
t(f"{M}.info.listo", "¡Listo!", "Done!")
for i, (es, en) in enumerate((("Brote", "Sprout"), ("Primeras hojas", "First leaves"), ("Trepando", "Climbing"), ("Frondosa", "Leafy"),
                               ("En flor", "Flowering"), ("Fruto verde", "Green fruit"), ("Cambiando de color", "Ripening"),
                               ("Lista para la vendimia", "Ready for harvest"))):
    t(f"{M}.vid.etapa.{i}", es, en)
t(f"{M}.vid.podada", "✂ ¡Podada! La uva saldrá mejor.", "✂ Pruned! The grapes will be better.")
t(f"{M}.vid.ya_podada", "Ya está podada.", "Already pruned.")
t(f"{M}.vid.podada_info", "Podada: +1 de calidad y zona perfecta más grande.", "Pruned: +1 quality and a bigger perfect zone.")
t(f"{M}.vid.podar_pista", "Pódala con tijeras para mejorar la uva.", "Prune it with shears for better grapes.")
t(f"{M}.vid.forzada_info", "Forzada con polvo de hueso: -1 de calidad.", "Forced with bone meal: -1 quality.")
t(f"{M}.vid.vendimia_pista", "Clic derecho: vendimia (minijuego). Shift: cosecha rápida.", "Right-click: harvest minigame. Shift: quick harvest.")

# ---------------------------------------------------------------- tina
t(f"{M}.tina.como", "Echa fruta (uvas, manzanas, caña o agave cocido) y súbete a pisarla.", "Add fruit (grapes, apples, cane or cooked agave) and jump in to stomp.")
t(f"{M}.tina.llena", "La tina está llena.", "The tub is full.")
t(f"{M}.tina.no_mezclar", "Esa fruta no se mezcla con la que ya hay.", "That fruit doesn't mix with what's inside.")
t(f"{M}.tina.saca_mosto", "Primero saca el mosto con botellas de vidrio.", "Take out the must with glass bottles first.")
t(f"{M}.tina.sin_mosto", "Todavía no hay mosto: ¡písala!", "No must yet: stomp it!")
t(f"{M}.tina.listo", "¡Salieron %s de %s! %s", "You got %s of %s! %s")
t(f"{M}.tina.pista_botella", "Usa botellas de vidrio para sacar el mosto.", "Use glass bottles to take the must.")
t(f"{M}.tina.pista_pisar", "Súbete a la tina y salta al ritmo para pisar.", "Stand in the tub and jump to the beat to stomp.")
for k, es, en in (("uva_roja", "Uva tinta", "Red grapes"), ("uva_blanca", "Uva blanca", "White grapes"), ("uva_mezcla", "Uvas mezcladas", "Mixed grapes"),
                  ("manzana", "Manzanas", "Apples"), ("cana", "Caña de azúcar", "Sugar cane"), ("agave_cocido", "Agave cocido", "Cooked agave"),
                  ("agave_ahumado", "Agave ahumado", "Smoked agave")):
    t(f"{M}.tina.fruta.{k}", es, en)

# ---------------------------------------------------------------- barril
t(f"{M}.barril.como", "Mete mostos, licores o ingredientes y ciérralo (Shift + clic con la mano vacía).",
  "Add musts, spirits or ingredients and seal it (Shift + right-click with an empty hand).")
t(f"{M}.barril.cerrado", "Está cerrado. Shift + clic con la mano vacía para abrirlo.", "It's sealed. Shift + right-click with an empty hand to open it.")
t(f"{M}.barril.lleno", "El barril está lleno.", "The cask is full.")
t(f"{M}.barril.saca_primero", "Primero saca lo que está listo con botellas de vidrio.", "Take out what's ready with glass bottles first.")
t(f"{M}.barril.saca_botellas", "Usa botellas de vidrio para sacarlo.", "Use glass bottles to take it out.")
t(f"{M}.barril.sin_receta", "Así no sale nada. Revisa la guía del recetario.", "Nothing comes out of this. Check the recipe book guide.")
t(f"{M}.barril.falta", "Todavía le falta: unos %s minutos.", "Not ready yet: about %s minutes left.")
t(f"{M}.barril.listo", "¡Listo! Hay %s de %s.", "Done! There's %s of %s.")
t(f"{M}.barril.con_agua", "Tiene agua.", "Has water.")
t(f"{M}.barril.pista_abrir", "Shift + clic con la mano vacía para abrirlo.", "Shift + right-click with an empty hand to open it.")
t(f"{M}.barril.pista_esperar", "Déjalo cerrado y espera.", "Keep it sealed and wait.")
t(f"{M}.barril.pista_anejar", "Mientras más días, mejor sale.", "The more days, the better.")
t(f"{M}.barril.pista_cerrar", "Shift + clic con la mano vacía para cerrarlo.", "Shift + right-click with an empty hand to seal it.")
PROC = {"fermentar": ("Fermentando %s", "Se va a fermentar: %s", "Cerrado: fermentando %s.", "Fermenting %s", "Will ferment into: %s", "Sealed: fermenting %s."),
        "macerar": ("Macerando %s", "Se va a macerar: %s", "Cerrado: macerando %s.", "Infusing %s", "Will infuse into: %s", "Sealed: infusing %s."),
        "anejar": ("Añejando %s", "Se va a añejar: %s", "Cerrado: añejando %s. ¡Cada día mejora!", "Aging %s", "Will age: %s", "Sealed: aging %s. Better every day!"),
        "cerveza": ("Haciendo %s", "Va a salir: %s", "Cerrado: haciendo %s.", "Brewing %s", "Will brew: %s", "Sealed: brewing %s."),
        "grano": ("Fermentando %s", "Va a salir: %s", "Cerrado: fermentando %s.", "Fermenting %s", "Will make: %s", "Sealed: fermenting %s."),
        "papa": ("Fermentando %s", "Va a salir: %s", "Cerrado: fermentando %s.", "Fermenting %s", "Will make: %s", "Sealed: fermenting %s.")}
for k, (h, v, ce, he, ve, cee) in PROC.items():
    t(f"{M}.barril.haciendo.{k}", h, he)
    t(f"{M}.barril.va_a.{k}", v, ve)
    t(f"{M}.barril.cerrar.{k}", ce, cee)

# ---------------------------------------------------------------- alambique
t(f"{M}.alambique.como", "Mete fermentos (o vino) y destila con clic derecho, con fuego debajo.", "Add washes (or wine) and right-click to distill, with fire below.")
t(f"{M}.alambique.con_fuego", "🔥 Tiene fuego debajo.", "🔥 Fire below.")
t(f"{M}.alambique.sin_fuego", "Necesita fuego debajo (fogata, horno prendido, lava o magma).", "Needs fire below (campfire, lit furnace, lava or magma).")
t(f"{M}.alambique.lleno", "El alambique está lleno.", "The still is full.")
t(f"{M}.alambique.saca_primero", "Primero saca lo destilado con botellas de vidrio.", "Take out the spirit with glass bottles first.")
t(f"{M}.alambique.saca_botellas", "Usa botellas de vidrio para sacar el licor.", "Use glass bottles to take the spirit.")
t(f"{M}.alambique.sin_receta", "Eso no se puede destilar junto.", "That can't be distilled together.")
t(f"{M}.alambique.va_a", "Va a salir: %s", "Will make: %s")
t(f"{M}.alambique.pista_destilar", "Clic derecho con la mano vacía para destilar.", "Right-click with an empty hand to distill.")
t(f"{M}.alambique.listo", "¡Destilado! %s de %s %s", "Distilled! %s of %s %s")

# ---------------------------------------------------------------- barra
t(f"{M}.barra.como", "Pon una copa, echa los ingredientes y agita con la mano vacía.", "Place a glass, add the ingredients and shake with an empty hand.")
t(f"{M}.barra.vaso", "Copa", "Glass")
t(f"{M}.barra.falta_vaso", "Falta la copa: pon una con clic derecho.", "No glass: place one with right-click.")
t(f"{M}.barra.ya_hay_vaso", "Ya hay una copa.", "There's already a glass.")
t(f"{M}.barra.llena", "La coctelera está llena.", "The shaker is full.")
t(f"{M}.barra.no_sirve", "Eso no va en la barra.", "That doesn't go on the bar.")
t(f"{M}.barra.toma_primero", "Primero toma la bebida servida.", "Take the served drink first.")
t(f"{M}.barra.tirado", "Tiraste lo que había.", "You dumped it out.")
t(f"{M}.barra.servido", "Servido: %s", "Served: %s")
t(f"{M}.barra.listo", "🍸 ¡%s listo! %s", "🍸 %s ready! %s")
t(f"{M}.barra.otra_copa", "Tip: sabe mejor en %s.", "Tip: it's better in a %s.")
t(f"{M}.barra.rara", "Hmm... salió una mezcla rara.", "Hmm... that's a weird mix.")
t(f"{M}.barra.va_a_salir", "Va a salir: %s", "It'll be: %s")
t(f"{M}.barra.medidas", "Las medidas no están exactas.", "The measures aren't exact.")
t(f"{M}.barra.parece", "Se parece a: %s", "Looks like: %s")
t(f"{M}.barra.falta", "Falta: %s", "Missing: %s")
t(f"{M}.barra.sobra", "Sobra: %s", "Too much: %s")
t(f"{M}.barra.nada", "No se parece a nada de la carta.", "Doesn't look like anything on the menu.")
t(f"{M}.barra.pista_tomar", "Clic derecho con la mano vacía para tomarla.", "Right-click with an empty hand to take it.")
t(f"{M}.barra.pista_vaso", "Pon una copa o un vaso.", "Place a glass.")
t(f"{M}.barra.pista_echar", "Echa ingredientes y botellas.", "Add ingredients and bottles.")
t(f"{M}.barra.pista_agitar", "Clic derecho con la mano vacía para agitar.", "Right-click with an empty hand to shake.")
t(f"{M}.soda.agua", "Agua", "Water")
t(f"{M}.soda.vacia", "Está vacío: rellénalo con una cubeta de agua.", "It's empty: refill it with a water bucket.")
t(f"{M}.soda.pista", "Clic con una botella de vidrio: soda.", "Click with a glass bottle: soda.")
t(f"{M}.soda.llenar", "Rellénalo con una cubeta de agua.", "Refill it with a water bucket.")

# ---------------------------------------------------------------- borrachera, brindis, flair, logros
t(f"{M}.borrachera.sobrio", "Te sientes bien.", "You feel fine.")
t(f"{M}.borrachera.alegre", "🙂 Te sientes alegre.", "🙂 You feel tipsy.")
t(f"{M}.borrachera.mareado", "😵 Todo da vueltas...", "😵 Everything is spinning...")
t(f"{M}.borrachera.borracho", "🥴 ¡Estás borracho! Los controles no responden bien.", "🥴 You're drunk! The controls feel weird.")
t(f"{M}.borrachera.muy_borracho", "🤢 Muy borracho... ya no tomes más.", "🤢 Very drunk... stop drinking.")
t(f"{M}.borrachera.baja", "Se te está pasando.", "It's wearing off.")
t(f"{M}.borrachera.desmayo", "💫 Te desmayaste de tanto tomar...", "💫 You passed out from drinking too much...")
t(f"{M}.borrachera.resaca", "🤕 Qué resaca...", "🤕 What a hangover...")
t(f"{M}.brindis", "🥂 ¡Salud con %s!", "🥂 Cheers with %s!")
t(f"{M}.flair.necesita", "Necesitas una botella de licor en la mano.", "You need a spirit bottle in your hand.")
t(f"{M}.flair.fin", "Show terminado: %s puntos — %s", "Show over: %s points — %s")
for i, (es, en) in enumerate((("Se te cayó todo", "Butterfingers"), ("Le falta práctica", "Needs practice"), ("¡Buen show!", "Nice show!"),
                               ("¡Gran show!", "Great show!"), ("¡LEGENDARIO!", "LEGENDARY!")), 1):
    t(f"{M}.flair.estilo.{i}", es, en)
for k, es, en in (("lanzar", "Lanzar", "Toss"), ("atrapar", "Atrapar", "Catch"), ("pasar", "Pasar", "Pass"), ("espalda", "Por la espalda", "Behind the back"),
                  ("equilibrar", "Equilibrar", "Balance"), ("lanzar_alto", "¡Bien alto!", "Up high!"), ("girar", "Girar", "Spin"),
                  ("servir", "Servir", "Pour"), ("remate", "Remate", "Finish")):
    t(f"{M}.flair.paso.{k}", es, en)
t(f"{M}.logro.nuevo", "¡Nueva bebida preparada!", "New drink made!")
t(f"{M}.juego.vendimia", "Vendimia", "Grape harvest")
t(f"{M}.juego.vendimia.ayuda", "Corta el racimo cuando la marca pase por la zona verde (la dorada es perfecta). ESPACIO o clic.",
  "Cut the bunch when the marker is in the green zone (gold is perfect). SPACE or click.")
t(f"{M}.juego.pisar", "Pisar la uva", "Grape stomping")
t(f"{M}.juego.pisar.ayuda", "Salta al ritmo: aprieta ESPACIO cuando la nota llegue a la línea.", "Jump to the beat: press SPACE when the note hits the line.")
t(f"{M}.juego.agitar", "Agitar", "Shaking")
t(f"{M}.juego.agitar.ayuda", "Agita al ritmo: ESPACIO en cada golpe.", "Shake to the beat: SPACE on every hit.")
t(f"{M}.juego.destilar", "Destilar", "Distilling")
t(f"{M}.juego.destilar.ayuda", "Mantén la aguja en la zona buena con ESPACIO. Corta la cabeza y la cola cuando te avise.",
  "Keep the needle in the good zone with SPACE. Cut the heads and tails when told.")
t(f"{M}.juego.frio", "Frío", "Cold")
t(f"{M}.juego.hirviendo", "Hirviendo", "Boiling")
t(f"{M}.juego.flair", "Show de flair", "Flair show")
t(f"{M}.juego.flair.ayuda", "Aprieta la tecla que aparece justo cuando llega a la línea: W lanzar, A/D pasar, S por la espalda, E servir, ESPACIO atrapar.",
  "Press the key shown right when it reaches the line: W toss, A/D pass, S behind the back, E pour, SPACE catch.")

# ---------------------------------------------------------------- recetario
t(f"{M}.recetario.titulo", "Recetario del Bartender", "Bartender's Recipe Book")
t(f"{M}.recetario.cocteles", "Cócteles", "Cocktails")
t(f"{M}.recetario.licores", "Licores", "Spirits")
t(f"{M}.recetario.cultivos", "Cultivos", "Crops")
t(f"{M}.recetario.guia", "Guía", "Guide")
t(f"{M}.recetario.elige", "Elige una bebida para ver su receta.", "Pick a drink to see its recipe.")
t(f"{M}.recetario.en", "Se sirve en: %s", "Served in: %s")
t(f"{M}.recetario.lleva", "Lleva (en dorado, medidas de botella):", "Ingredients (gold = pours):")
t(f"{M}.recetario.medidas", "medidas de", "pours of")
t(f"{M}.recetario.progreso", "Preparados: %s de %s", "Made: %s of %s")
t(f"{M}.recetario.record", "Récord de flair: %s", "Flair record: %s")
t(f"{M}.recetario.hecho", "Ya lo preparaste", "Already made")
t(f"{M}.recetario.no_hecho", "Todavía no", "Not yet")
t(f"{M}.recetario.semilla", "Se planta", "Plant")
COMO = {
    "vino_tinto": ("Uva tinta → tina (mosto) → barril cerrado.", "Red grapes → tub (must) → sealed cask."),
    "vino_blanco": ("Uva blanca → tina (mosto) → barril cerrado.", "White grapes → tub (must) → sealed cask."),
    "vino_rosado": ("Uvas tintas y blancas juntas → tina → barril.", "Red and white grapes together → tub → cask."),
    "espumoso": ("Vino blanco + azúcar + levadura → barril.", "White wine + sugar + yeast → cask."),
    "sidra": ("Manzanas → tina (mosto) → barril cerrado.", "Apples → tub (must) → sealed cask."),
    "cerveza": ("Cubeta de agua + 3 malta + lúpulo + levadura → barril.", "Water bucket + 3 malt + hops + yeast → cask."),
    "brandy": ("Vino → alambique.", "Wine → still."),
    "ron_blanco": ("Caña → tina (guarapo) → barril con levadura → alambique.", "Cane → tub → cask with yeast → still."),
    "ron_anejo": ("Ron blanco en barril cerrado 2 días o más.", "White rum in a sealed cask for 2+ days."),
    "tequila_blanco": ("Agave cocido → tina → barril con levadura → alambique.", "Cooked agave → tub → cask with yeast → still."),
    "tequila_reposado": ("Tequila blanco en barril cerrado 1 día o más.", "Silver tequila in a sealed cask for 1+ day."),
    "mezcal": ("Agave ahumado (fogata) → tina → barril con levadura → alambique.", "Smoked agave → tub → cask with yeast → still."),
    "vodka": ("Agua + 4 papas + levadura → barril → alambique.", "Water + 4 potatoes + yeast → cask → still."),
    "ginebra": ("Fermento de grano + 2 bayas dulces → alambique.", "Grain wash + 2 sweet berries → still."),
    "whisky": ("Agua + 3 malta + levadura → barril → alambique.", "Water + 3 malt + yeast → cask → still."),
    "licor_cafe": ("Ron blanco + 2 granos de café + azúcar → barril.", "White rum + 2 coffee beans + sugar → cask."),
    "licor_naranja": ("Vodka + 2 naranjas + azúcar → barril.", "Vodka + 2 oranges + sugar → cask."),
    "licor_dorado": ("Ron blanco + miel + naranja → barril.", "White rum + honey + orange → cask."),
    "absenta": ("Fermento de grano + 2 menta + helecho → alambique.", "Grain wash + 2 mint + fern → still."),
}
for k, (es, en) in COMO.items():
    t(f"{M}.recetario.como.{k}", es, en)
SEMILLA = {
    "uva_roja": ("Sale al cortar pasto en llanuras y bosques (a veces). Va en espaldera.", "Drops from grass in plains and forests (sometimes). Goes on a trellis."),
    "uva_blanca": ("Sale al cortar pasto en llanuras, bosques y taigas. Va en espaldera.", "Drops from grass in plains, forests and taigas. Goes on a trellis."),
    "lupulo": ("Sale al cortar pasto o helechos en bosques y taigas. Va en espaldera.", "Drops from grass or ferns in forests and taigas. Goes on a trellis."),
    "agave": ("Sale al romper arbustos secos en el desierto.", "Drops from dead bushes in the desert."),
    "limonero": ("Sale al cortar pasto en la sabana o en llanuras.", "Drops from grass in savannas or plains."),
    "naranjo": ("Sale al cortar pasto en la selva o la sabana.", "Drops from grass in jungles or savannas."),
    "cafeto": ("Sale al cortar pasto en la selva.", "Drops from grass in jungles."),
    "pina": ("Sale al cortar pasto en la selva. La corona de una piña también se planta.", "Drops from jungle grass. A pineapple's crown can be planted too."),
    "menta": ("Sale al cortar pasto en llanuras, bosques y taigas.", "Drops from grass in plains, forests and taigas."),
    "chile": ("Sale al cortar pasto en la sabana o en llanuras.", "Drops from grass in savannas or plains."),
}
for k, (es, en) in SEMILLA.items():
    t(f"{M}.recetario.semilla.{k}", es, en)
GUIA = {
    "vendimia": ("🍇 Vendimia", "🍇 Grape harvest",
                 "Pon una espaldera sobre tierra y planta el sarmiento en ella. La vid crece en 8 etapas y trepa hasta 3 espalderas de alto. "
                 "Cuando tenga racimos maduros, clic derecho: corta en el momento justo (zona verde, la dorada es perfecta). Más estrellas = mejor uva.",
                 "Place a trellis on dirt and plant the cutting on it. The vine grows in 8 stages and climbs up to 3 trellises. When the bunches "
                 "are ripe, right-click and cut at the right moment (green zone, gold is perfect). More stars = better grapes."),
    "poda": ("✂ Poda", "✂ Pruning",
             "Con tijeras, clic derecho en una vid con hojas (antes de que madure): la uva sale con +1 de calidad y la zona perfecta es más grande. "
             "El polvo de hueso la apura, pero la uva sale peor.",
             "Right-click a leafy vine with shears before it ripens: +1 grape quality and a bigger perfect zone. Bone meal speeds it up, "
             "but the grapes come out worse."),
    "tina": ("🦶 Tina de pisar", "🦶 Stomping tub",
             "Echa la fruta (hasta 16), súbete y salta al ritmo. Luego saca el mosto con botellas de vidrio. Uvas tintas = mosto tinto, "
             "blancas = blanco, juntas = rosado. También manzanas, caña y agave cocido.",
             "Add fruit (up to 16), stand in the tub and jump to the beat. Then take the must with glass bottles. Red grapes = red must, "
             "white = white, both = rosé. Apples, cane and cooked agave work too."),
    "barril": ("🛢 Barril", "🛢 Cask",
               "Mete los mostos (todos iguales) y ciérralo con Shift + clic con la mano vacía. Medio día después, ábrelo y saca con botellas. "
               "Guarapo y mosto de agave necesitan levadura. La guía de Licores dice qué lleva cada uno.",
               "Add the musts (all the same) and seal it with Shift + right-click with an empty hand. Half a day later, open it and fill "
               "bottles. Cane and agave musts need yeast. The Spirits tab shows each recipe."),
    "cerveza": ("🍺 Cerveza", "🍺 Beer",
                "Barril con una cubeta de agua, 3 de malta (trigo al horno), 1 de lúpulo y levadura. Con 6 maltas salen 3 botellas; con 2 "
                "lúpulos, mejor calidad.",
                "Cask with a water bucket, 3 malt (furnace-roasted wheat), 1 hops and yeast. With 6 malt you get 3 bottles; with 2 hops, "
                "better quality."),
    "alambique": ("🔥 Alambique", "🔥 Still",
                  "Ponlo sobre una fogata o un horno prendido. Mete fermentos (hasta 4) y clic derecho con la mano vacía para destilar: "
                  "mantén la aguja en lo verde y corta cuando te avise. De cada 2 fermentos sale 1 botella.",
                  "Put it on a campfire or lit furnace. Add washes (up to 4) and right-click with an empty hand: keep the needle in the green "
                  "and cut when told. Every 2 washes make 1 bottle."),
    "anejar": ("⏳ Añejar", "⏳ Aging",
               "Botellas de ron, tequila, whisky o brandy en un barril cerrado mejoran cada día (+1 de calidad cada 3 días). El ron blanco se "
               "vuelve añejo en 2 días y el tequila, reposado en 1.",
               "Rum, tequila, whisky or brandy bottles in a sealed cask improve every day (+1 quality every 3 days). White rum becomes aged in "
               "2 days and tequila becomes reposado in 1."),
    "licores": ("🍾 Licores", "🍾 Spirits",
                "Cada botella da 8 tragos. Con Shift + clic la pones sobre una mesa o barra. En la estación de coctelería cada clic es una medida.",
                "Each bottle has 8 servings. Shift + click to set it on a table or bar. At the cocktail station each click is one pour."),
    "barra": ("🍸 Coctelería", "🍸 Mixing",
              "En la estación: pon la copa, echa las medidas y los ingredientes y agita con la mano vacía al ritmo. Si la copa y las medidas "
              "son exactas, sale mejor. Para un trago solo: pon su copa y dale clic con la botella.",
              "At the station: place the glass, add the pours and ingredients and shake to the beat with an empty hand. The right glass and "
              "exact measures give better drinks. For a neat drink: place its glass and click with the bottle."),
    "flair": ("🤹 Show de flair", "🤹 Flair show",
              "Con una botella en la mano aprieta V: lanza, gira y atrapa al ritmo. Si te va bien, la siguiente bebida que sirvas sale con una "
              "estrella más. ¡Si fallas, se rompe un trago!",
              "Hold a bottle and press V: toss, spin and catch to the rhythm. Do well and your next drink gets an extra star. Miss, and you "
              "spill a serving!"),
    "brindis": ("🥂 Brindis", "🥂 Toasting",
                "Con una bebida en la mano, clic derecho a otro jugador cerca: ¡chocan las copas y los dos reciben suerte y regeneración!",
                "Holding a drink, right-click a nearby player: you clink glasses and both get luck and regeneration!"),
    "borrachera": ("🥴 Borrachera", "🥴 Drunkenness",
                   "Cada trago suma. Alegre, mareado, borracho... la pantalla se mueve, caminas solo y los controles se invierten. Si llegas al "
                   "límite te desmayas. Se baja con el tiempo; el café de olla ayuda.",
                   "Every drink adds up. Tipsy, dizzy, drunk... the screen sways, you wander and the controls flip. Hit the limit and you pass "
                   "out. It wears off with time; café de olla helps."),
    "muebles": ("🪑 Tu bar", "🪑 Your bar",
                "Barras de 3 maderas, taburetes para sentarse, estante para 3 botellas, letrero de neón y dispensador de soda (rellénalo con "
                "agua). Pon botellas y bebidas sobre la barra con Shift + clic.",
                "Bar counters in 3 woods, stools to sit on, a 3-bottle shelf, a neon sign and a soda dispenser (refill with water). Set bottles "
                "and drinks on the counter with Shift + click."),
}
for k, (ti, te, tx, txe) in GUIA.items():
    t(f"{M}.guia.{k}", ti, te)
    t(f"{M}.guia.{k}.texto", tx, txe)
for k, es, en in (("hipo", "Hipo", "Hiccup"), ("desmayo", "Alguien se desmaya", "Someone passes out"), ("servir", "Se sirve una bebida", "Drink poured"),
                  ("descorchar", "Descorchan una botella", "Bottle uncorked"), ("brindis", "Choque de copas", "Glasses clink"),
                  ("agitar", "Coctelera agitándose", "Shaker rattles"), ("pisar", "Uvas pisadas", "Grapes squish"),
                  ("burbujas", "Barril fermentando", "Cask bubbles"), ("goteo", "Alambique gotea", "Still drips"), ("lanzar", "Botella al aire", "Bottle tossed"),
                  ("atrapar", "Botella atrapada", "Bottle caught"), ("aplausos", "Aplausos", "Applause"), ("hielo", "Hielo en el vaso", "Ice clinks"),
                  ("tijeras", "Tijeras de podar", "Pruning shears"), ("tapa", "Tapa del barril", "Cask lid")):
    t(f"{M}.sub.{k}", es, en)


def limpio(v):
    """Sin emojis (la letra de Minecraft no los tiene y saldrían cuadritos): solo caracteres del plano básico."""
    v = "".join(ch for ch in v if ord(ch) <= 0xFFFF and ch != "\ufe0f")
    return v.strip()


def idiomas():
    es = {k: limpio(v) for k, v, _ in T}
    en = {k: limpio(v) for k, _, v in T}
    base = os.path.join(ASSETS, "lang")
    for nombre, d in (("es_es", es), ("es_mx", es), ("en_us", en)):
        p = os.path.join(base, nombre + ".json")
        viejo = {}
        if os.path.exists(p):
            viejo = json.load(open(p, encoding="utf-8"))
        viejo.update(d)
        escribir_json(p, viejo)
    return len(es)


# ================================================================================================================= recetas

def shaped(nombre, patron, clave, sale, n=1, cat="misc"):
    k = {}
    for ch, v in clave.items():
        k[ch] = {"tag": v[1:]} if v.startswith("#") else {"item": v}
    escribir_json(os.path.join(DATA, "recipes", nombre + ".json"),
                  {"type": "minecraft:crafting_shaped", "category": cat, "pattern": patron, "key": k,
                   "result": {"item": sale if ":" in sale else f"{M}:{sale}", "count": n}})


def shapeless(nombre, ingredientes, sale, n=1, cat="misc"):
    ing = [{"tag": v[1:]} if v.startswith("#") else {"item": v} for v in ingredientes]
    escribir_json(os.path.join(DATA, "recipes", nombre + ".json"),
                  {"type": "minecraft:crafting_shapeless", "category": cat, "ingredients": ing,
                   "result": {"item": sale if ":" in sale else f"{M}:{sale}", "count": n}})


def coccion(nombre, tipo, entra, sale, xp=0.2, tiempo=200):
    escribir_json(os.path.join(DATA, "recipes", nombre + ".json"),
                  {"type": f"minecraft:{tipo}", "category": "food", "ingredient": {"item": entra}, "result": f"{M}:{sale}",
                   "experience": xp, "cookingtime": tiempo})


def recetas():
    m = lambda x: f"{M}:{x}"
    P = "minecraft:glass_pane"
    vasos = {
        "copa_vino": (["P P", " P ", "PPP"], 3), "copa_flauta": (["P P", "P P", " P "], 3), "copa_coctel": (["P P", " P ", " P "], 3),
        "copa_margarita": (["PPP", " P ", " P "], 3), "copa_huracan": (["P P", "PPP", " P "], 3), "copa_balon": ([" P ", "P P", " P "], 2),
        "vaso_corto": (["P P", "PPP"], 4), "vaso_alto": (["P P", "P P", "PPP"], 4), "caballito": (["P P", " P "], 4), "tarro": (["PPP", "P P", "PPP"], 2),
    }
    for v, (pat, n) in vasos.items():
        shaped(v, pat, {"P": P}, v, n)
    shaped("espaldera", [" S ", "TST", " S "], {"S": "minecraft:stick", "T": "minecraft:string"}, "espaldera", 4)
    shaped("tina", ["P P", "I I", "PPP"], {"P": "#minecraft:planks", "I": "minecraft:iron_ingot"}, "tina")
    shaped("barril", ["PIP", "P P", "PIP"], {"P": "#minecraft:planks", "I": "minecraft:iron_ingot"}, "barril")
    shaped("alambique", [" C ", "CBC", "CCC"], {"C": "minecraft:copper_ingot", "B": "minecraft:bucket"}, "alambique")
    shaped("coctelera", [" N ", "I I", " I "], {"N": "minecraft:iron_nugget", "I": "minecraft:iron_ingot"}, "coctelera")
    shaped("estacion_coctel", ["IKI", "P P", "PPP"], {"I": "minecraft:iron_ingot", "K": m("coctelera"), "P": "#minecraft:planks"}, "estacion_coctel")
    shaped("dispensador_soda", ["IGI", "IBI", "III"], {"I": "minecraft:iron_ingot", "G": "minecraft:glass", "B": "minecraft:water_bucket"}, "dispensador_soda")
    shaped("barra_roble", ["SSS", "P P", "PPP"], {"S": "minecraft:oak_slab", "P": "minecraft:oak_planks"}, "barra_roble", 3)
    shaped("barra_oscura", ["SSS", "P P", "PPP"], {"S": "minecraft:dark_oak_slab", "P": "minecraft:dark_oak_planks"}, "barra_oscura", 3)
    shaped("barra_marmol", ["SSS", "P P", "PPP"], {"S": "minecraft:quartz_slab", "P": "minecraft:dark_oak_planks"}, "barra_marmol", 3)
    for color, lana in (("rojo", "red"), ("negro", "black"), ("cafe", "brown"), ("verde", "green")):
        shaped(f"taburete_{color}", [" W ", " I ", "NNN"], {"W": f"minecraft:{lana}_wool", "I": "minecraft:iron_ingot", "N": "minecraft:iron_nugget"},
               f"taburete_{color}", 2)
    shaped("estante_botellas", ["SSS", "N N"], {"S": "#minecraft:wooden_slabs", "N": "minecraft:iron_nugget"}, "estante_botellas", 2)
    shaped("letrero_bar", ["GDG", "DRD", "GDG"], {"G": P, "D": "minecraft:glowstone_dust", "R": "minecraft:redstone"}, "letrero_bar")
    shapeless("recetario", ["minecraft:book", "minecraft:glass_bottle"], "recetario")
    # ingredientes
    shapeless("levadura", ["minecraft:bread", "minecraft:sugar", "minecraft:brown_mushroom"], "levadura", 3)
    shapeless("hielo", ["minecraft:ice"], "hielo", 4)
    coccion("sal", "smelting", "minecraft:dried_kelp", "sal", 0.1)
    coccion("malta", "smelting", "minecraft:wheat", "malta", 0.2)
    coccion("malta_ahumador", "smoking", "minecraft:wheat", "malta", 0.2, 100)
    coccion("agave_cocido", "smelting", m("pina_agave"), "agave_cocido", 0.3)
    coccion("agave_cocido_ahumador", "smoking", m("pina_agave"), "agave_cocido", 0.3, 100)
    coccion("agave_ahumado", "campfire_cooking", m("pina_agave"), "agave_ahumado", 0.3, 600)
    # mezcladores (sobre una botella de soda)
    S = m("soda")
    shapeless("jarabe", [S, "minecraft:sugar", "minecraft:sugar"], "jarabe")
    shapeless("refresco_cola", [S, "minecraft:sugar", m("granos_cafe")], "refresco_cola")
    shapeless("refresco_limon", [S, "minecraft:sugar", m("limon")], "refresco_limon")
    shapeless("tonica", [S, m("limon"), m("naranja")], "tonica")
    shapeless("granadina", [S, "minecraft:sugar", "minecraft:sweet_berries", "minecraft:sweet_berries"], "granadina")
    shapeless("crema_dulce", ["minecraft:glass_bottle", "minecraft:milk_bucket", "minecraft:sugar"], "crema_dulce")
    # semillas de la fruta
    for fruta, semilla, n in (("uva_roja", "semillas_uva_roja", 1), ("uva_blanca", "semillas_uva_blanca", 1), ("lupulo", "semillas_lupulo", 1),
                              ("limon", "semilla_limonero", 2), ("naranja", "semilla_naranjo", 2), ("granos_cafe", "semillas_cafe", 2),
                              ("pina", "corona_pina", 1), ("menta", "semillas_menta", 2), ("chile", "semillas_chile", 2)):
        shapeless(semilla, [m(fruta)], semilla, n)


def botin():
    def tabla(bloque, entradas):
        pools = [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": e}]} for e in entradas]
        escribir_json(os.path.join(DATA, "loot_tables", "blocks", bloque + ".json"), {"type": "minecraft:block", "pools": pools})
    for b in ("espaldera", "tina", "barril", "alambique", "estacion_coctel", "dispensador_soda", "barra_roble", "barra_oscura", "barra_marmol",
              "taburete_rojo", "taburete_negro", "taburete_cafe", "taburete_verde", "estante_botellas", "letrero_bar"):
        tabla(b, [f"{M}:{b}"])
    for vid, sem in (("vid_roja", "semillas_uva_roja"), ("vid_blanca", "semillas_uva_blanca"), ("lupulo_planta", "semillas_lupulo")):
        tabla(vid, [f"{M}:espaldera", f"{M}:{sem}"])
    for cul, sem in (("agave_planta", "hijuelo_agave"), ("limonero", "semilla_limonero"), ("naranjo", "semilla_naranjo"), ("cafeto", "semillas_cafe"),
                     ("pina_planta", "corona_pina"), ("menta_planta", "semillas_menta"), ("chile_planta", "semillas_chile")):
        tabla(cul, [f"{M}:{sem}"])


# ================================================================================================================= efectos

def capa(particula, forma, cuantas, velocidad, hacia, **kw):
    d = {"particula": particula, "forma": forma, "cuantas": cuantas, "velocidad": velocidad, "hacia": hacia}
    d.update(kw)
    return d


def efectos():
    base = os.path.join(ASSETS, "efectos")
    E = {
        "brindis": {"capas": [capa("polvo", "esfera", 14, 0.18, "afuera", color="#FFE27A", color2="#FFFFFF", tam=0.8, radio=0.15),
                              capa("feliz", "esfera", 6, 0.1, "arriba", radio=0.4),
                              capa("brillo", "punto", 5, 0.12, "azar")]},
        "servido": {"capas": [capa("polvo", "anillo", 16, 0.08, "arriba", color="#FFFFFF", color2="#FFD27A", tam=0.6, radio=0.35),
                              capa("brillo", "punto", 3, 0.1, "arriba")]},
        "servido_perfecto": {"sonido": "minecraft:block.amethyst_block.chime", "volumen": 0.8, "tono": 1.4,
                             "capas": [capa("polvo", "espiral", 40, 0, "nada", color="#FFD84A", color2="#FFFFFF", tam=0.9, radio=0.4, alto=1.0,
                                            vueltas=2, duracion=12),
                                       capa("brillo", "esfera", 10, 0.2, "afuera", radio=0.2),
                                       capa("feliz", "anillo", 8, 0.05, "arriba", radio=0.5)]},
        "destilado": {"capas": [capa("nube", "punto", 6, 0.05, "arriba"),
                                capa("polvo", "esfera", 12, 0.12, "afuera", color="#E8A050", color2="#FFF0C0", tam=0.7, radio=0.2)]},
        "confeti": {"capas": [capa("polvo", "esfera", 18, 0.28, "afuera", color="#FF3B6B", color2="#FFD23A", tam=1.1, radio=0.3),
                              capa("polvo", "esfera", 18, 0.28, "afuera", color="#3BD1C8", color2="#7A4CF0", tam=1.1, radio=0.3),
                              capa("polvo", "esfera", 12, 0.22, "afuera", color="#7AFF5A", color2="#FFFFFF", tam=1.0, radio=0.3),
                              capa("feliz", "esfera", 8, 0.1, "arriba", radio=0.6)]},
        "destello": {"capas": [capa("polvo", "esfera", 8, 0.1, "afuera", color="#FFFFFF", color2="#FFE27A", tam=0.5, radio=0.05),
                               capa("brillo", "punto", 2, 0.05, "azar")]},
        "chorro": {"capas": [capa("salpicar", "punto", 6, 0.08, "arriba")]},
        "pisada_tinto": {"capas": [capa("polvo", "disco", 14, 0.18, "arriba", color="#5A0A2A", color2="#9A1A4A", tam=0.9, radio=0.35)]},
        "pisada_rosado": {"capas": [capa("polvo", "disco", 14, 0.18, "arriba", color="#E87A98", color2="#FFB0C0", tam=0.9, radio=0.35)]},
        "pisada_blanco": {"capas": [capa("polvo", "disco", 14, 0.18, "arriba", color="#C8C060", color2="#F0F0A0", tam=0.9, radio=0.35)]},
        "pisada_ambar": {"capas": [capa("polvo", "disco", 14, 0.18, "arriba", color="#C88A30", color2="#F0C060", tam=0.9, radio=0.35)]},
    }
    for k, v in E.items():
        escribir_json(os.path.join(base, k + ".json"), v)


# ================================================================================================================= animaciones del jugador

def kf(*pares):
    """kf((t, [x,y,z]), ...) -> {"0.0": [..], ...}"""
    return {f"{t:.2f}".rstrip("0").rstrip(".") if t else "0.0": list(v) for t, v in pares}


def anim(largo, huesos, loop=False):
    return {"loop": loop, "animation_length": largo, "bones": {b: {"rotation": kf(*r)} if isinstance(r, tuple) else r for b, r in huesos.items()}}


def rot(*pares):
    return {"rotation": kf(*pares)}


def animaciones():
    R0, L0 = [-40, 0, 0], [-30, 0, 0]
    A = {}
    A["flair_volteo"] = anim(1.45, {
        "right_arm": rot((0, R0), (0.15, [-20, 0, 5]), (0.25, [-150, 0, -5]), (0.45, [-130, 0, 0]), (0.85, [-120, 0, 5]), (1.05, [-110, 0, 0]),
                         (1.25, [-55, 0, 0]), (1.45, R0)),
        "left_arm": rot((0, L0), (0.5, [-60, 0, -15]), (1.0, [-50, 0, -10]), (1.45, L0)),
        "head": rot((0, [0, 0, 0]), (0.35, [-30, 0, 0]), (0.9, [-25, 0, 0]), (1.2, [0, 0, 0])),
        "body": rot((0, [0, 0, 0]), (0.25, [-3, 0, 0]), (1.05, [3, 0, 0]), (1.45, [0, 0, 0]))})
    A["flair_pase"] = anim(1.4, {
        "right_arm": rot((0, R0), (0.12, [-30, 20, 10]), (0.22, [-70, -30, -20]), (0.45, [-45, 0, 5]), (0.9, [-45, 10, 10]), (1.12, [-55, -10, 0]),
                         (1.22, [-60, -15, -5]), (1.4, R0)),
        "left_arm": rot((0, L0), (0.4, [-55, 15, 10]), (0.62, [-60, 15, 5]), (0.72, [-45, -15, -10]), (0.82, [-75, 30, 25]), (1.0, [-40, 0, 0]),
                        (1.4, L0)),
        "head": rot((0, [0, 0, 0]), (0.4, [-10, 20, 0]), (0.62, [-5, 25, 0]), (1.0, [-10, -20, 0]), (1.22, [-5, -20, 0]), (1.4, [0, 0, 0])),
        "body": rot((0, [0, 0, 0]), (0.6, [0, 10, 0]), (1.2, [0, -10, 0]), (1.4, [0, 0, 0]))})
    A["flair_espalda"] = anim(1.7, {
        "right_arm": rot((0, R0), (0.2, [10, 0, 15]), (0.4, [35, 0, -25]), (0.6, [20, 0, 0]), (1.2, [-30, 0, 0]), (1.45, [-55, -10, 0]),
                         (1.55, [-60, -15, 0]), (1.7, R0)),
        "left_arm": rot((0, L0), (0.6, [-90, 0, -20]), (1.1, [-100, 0, -15]), (1.2, [-70, 0, -10]), (1.3, [-60, -20, 10]), (1.7, L0)),
        "body": rot((0, [0, 0, 0]), (0.3, [0, -20, 0]), (0.5, [5, -25, 0]), (0.9, [0, 10, 0]), (1.3, [0, 0, 0])),
        "head": rot((0, [0, 0, 0]), (0.5, [-15, 35, 0]), (1.0, [-30, 15, 0]), (1.3, [0, -10, 0]), (1.7, [0, 0, 0]))})
    A["flair_torre"] = anim(1.85, {
        "right_arm": rot((0, R0), (0.12, [-25, 0, 0]), (0.22, [-100, 0, 0]), (0.45, [-80, 0, 0]), (0.62, [-78, 0, 0]), (0.8, [-82, 0, 3]),
                         (0.95, [-76, 0, -3]), (1.0, [-70, 0, 0]), (1.1, [-120, 0, 0]), (1.4, [-115, 0, 5]), (1.6, [-105, 0, 0]), (1.85, R0)),
        "left_arm": rot((0, L0), (0.62, [-45, 0, -30]), (0.9, [-40, 0, -40]), (1.2, [-35, 0, -20]), (1.85, L0)),
        "head": rot((0, [0, 0, 0]), (0.4, [-25, 0, 0]), (0.62, [10, 0, 0]), (1.1, [-10, 0, 0]), (1.3, [-35, 0, 0]), (1.6, [-20, 0, 0]), (1.85, [0, 0, 0])),
        "body": rot((0, [0, 0, 0]), (0.62, [0, 0, 0]), (0.8, [0, 0, 3]), (0.95, [0, 0, -3]), (1.1, [0, 0, 0]))})
    A["flair_giro"] = anim(2.2, {
        "right_arm": rot((0, R0), (0.18, [-20, 0, 0]), (0.3, [-170, 0, 0]), (0.5, [-140, 0, 10]), (0.75, [-80, 0, 70]), (1.1, [-80, 0, 75]),
                         (1.5, [-100, 0, 20]), (1.7, [-140, 0, 5]), (1.85, [-130, 0, 0]), (2.05, [-60, 0, 0]), (2.2, R0)),
        "left_arm": rot((0, L0), (0.3, [-40, 0, -20]), (0.75, [-80, 0, -70]), (1.1, [-80, 0, -75]), (1.5, [-80, 0, -30]), (1.85, [-60, 0, -15]),
                        (2.2, L0)),
        "root": rot((0, [0, 0, 0]), (0.75, [0, 0, 0]), (0.95, [0, -50, 0]), (1.3, [0, -310, 0]), (1.5, [0, -360, 0]), (2.2, [0, -360, 0])),
        "head": rot((0, [0, 0, 0]), (0.4, [-45, 0, 0]), (0.75, [-20, 0, 0]), (1.1, [-20, 0, 0]), (1.5, [-50, 0, 0]), (1.85, [-35, 0, 0]),
                    (2.2, [0, 0, 0])),
        "right_leg": rot((0, [0, 0, 0]), (0.9, [-15, 0, 0]), (1.3, [10, 0, 0]), (1.5, [0, 0, 0])),
        "left_leg": rot((0, [0, 0, 0]), (0.9, [15, 0, 0]), (1.3, [-10, 0, 0]), (1.5, [0, 0, 0]))})
    A["flair_cascada"] = anim(1.9, {
        "right_arm": rot((0, R0), (0.4, [-165, 0, -10]), (0.55, [-170, 0, -15]), (1.2, [-170, 0, -15]), (1.4, [-150, 0, 10]), (1.5, [-170, 0, 30]),
                         (1.75, [-70, 0, 10]), (1.9, R0)),
        "left_arm": rot((0, L0), (0.4, [-50, 0, -10]), (0.55, [-55, 0, -5]), (1.4, [-55, 0, -5]), (1.5, [-30, 0, -60]), (1.75, [-20, 0, -30]),
                        (1.9, L0)),
        "head": rot((0, [0, 0, 0]), (0.55, [25, 0, 0]), (1.4, [20, 0, 0]), (1.6, [-10, 0, 0]), (1.9, [0, 0, 0]))})
    A["brindis"] = anim(1.5, {
        "right_arm": rot((0, [-30, 0, 0]), (0.3, [-110, 0, -10]), (0.42, [-118, -10, -15]), (0.55, [-110, 0, -10]), (0.85, [-115, 25, 25]),
                         (1.2, [-115, 25, 25]), (1.5, [-30, 0, 0])),
        "head": rot((0, [0, 0, 0]), (0.4, [-8, 0, 0]), (0.85, [-25, 0, 0]), (1.2, [-25, 0, 0]), (1.5, [0, 0, 0]))})
    A["servir"] = anim(1.2, {
        "right_arm": rot((0, [-35, 0, 0]), (0.3, [-75, 15, 0]), (0.5, [-80, 25, -25]), (0.9, [-80, 25, -25]), (1.2, [-35, 0, 0])),
        "left_arm": rot((0, L0), (0.3, [-45, -10, 0]), (0.9, [-45, -10, 0]), (1.2, L0)),
        "head": rot((0, [0, 0, 0]), (0.4, [20, 0, 0]), (0.9, [20, 0, 0]), (1.2, [0, 0, 0]))})
    A["agitar"] = anim(0.45, {
        "right_arm": rot((0, [-110, 0, -25]), (0.11, [-125, 0, -30]), (0.22, [-100, 0, -20]), (0.33, [-125, 0, -30]), (0.45, [-110, 0, -25])),
        "left_arm": rot((0, [-110, 0, 25]), (0.11, [-125, 0, 30]), (0.22, [-100, 0, 20]), (0.33, [-125, 0, 30]), (0.45, [-110, 0, 25])),
        "head": rot((0, [0, 0, 0]), (0.22, [3, 0, 0]), (0.45, [0, 0, 0]))})
    A["cortar"] = anim(0.6, {
        "right_arm": rot((0, [-40, 0, 0]), (0.15, [-95, 0, 10]), (0.3, [-55, 10, -10]), (0.6, [-40, 0, 0])),
        "left_arm": rot((0, [-50, 0, 0]), (0.3, [-60, 0, -5]), (0.6, [-50, 0, 0])),
        "head": rot((0, [0, 0, 0]), (0.2, [15, 0, 0]), (0.6, [0, 0, 0]))})
    data = {"format_version": "1.8.0", "animations": {f"animation.jugador.{k}": v for k, v in A.items()}}
    escribir_json(os.path.join(ASSETS, "animations", "jugador.animation.json"), data)


# ================================================================================================================= objetos 2D y líquidos

def modelos_2d():
    ids = list(ING) + list(SEM) + list(OTROS) + ["recetario"]
    for i in ids:
        escribir_json(os.path.join(ASSETS, "models", "item", i + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"{M}:item/{i}"}})


def liquidos():
    """Texturas en gris claro que se tiñen con el color de cada líquido (tina y chorro de la barra)."""
    im = img(16, 16)
    for y in range(16):
        for x in range(16):
            v = 0.82 + 0.12 * math.sin(x * 0.8 + y * 0.35) * math.cos(y * 0.6 - x * 0.2)
            if (x * 7 + y * 3) % 17 == 0:
                v = 1.0
            g = int(255 * v)
            put(im, x, y, (g, g, g, 230))
    guardar(im, "entity/liquido.png")
    ch = img(16, 16)
    for y in range(16):
        for x in range(16):
            borde = x in (0, 15)
            v = 0.88 + 0.12 * math.sin(y * 1.1 + x * 0.3)
            if x in (3, 4) and y % 5 != 0:
                v = 1.0
            g = int(255 * v)
            put(ch, x, y, (g, g, g, 150 if borde else 215))
    guardar(ch, "entity/chorro.png")


def generar():
    n = idiomas()
    recetas()
    botin()
    efectos()
    animaciones()
    modelos_2d()
    liquidos()
    return n


if __name__ == "__main__":
    print("textos:", generar())
