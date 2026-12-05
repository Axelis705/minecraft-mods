#!/usr/bin/env python3
"""Textos de la gran actualización (4-dic-2026): el ciclo navideño (Nochebuena cada N días), la aurora, el Krampus netherite,
los animales nuevos y el capítulo nuevo del libro. Uso: python3 herramientas/lang_gran.py"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from lang_cosas import aplicar  # noqa: E402

T = {
    # ---- el ciclo
    'navidad.ciclo.faltan': ('❄ Faltan %s noches para Nochebuena', '❄ %s nights left until Christmas Eve'),
    'navidad.ciclo.falta_una': ('❄ ¡Mañana es Nochebuena! Adorna tu árbol y deja galletas', '❄ Tomorrow is Christmas Eve! Decorate your tree and leave cookies'),
    'navidad.ciclo.hoy': ('★ ¡Hoy es Nochebuena! Al anochecer, mira al cielo', '★ Today is Christmas Eve! At dusk, look at the sky'),
    'navidad.ciclo.titulo': ('Nochebuena', 'Christmas Eve'),
    'navidad.ciclo.subtitulo': ('Mira al cielo: Santa viene esta noche', 'Look at the sky: Santa is coming tonight'),
    'navidad.ciclo.chat': ('★ ¡Es Nochebuena! Sal al aire libre: el cielo se llena de luces y Santa pasa con su trineo. A medianoche llena los calcetines y se come las galletas; mañana tu árbol tendrá regalos.',
                           '★ It\'s Christmas Eve! Go outside: the sky fills with lights and Santa flies by in his sleigh. At midnight he fills the stockings and eats the cookies; tomorrow your tree will have gifts.'),
    'navidad.ciclo.feliz': ('¡Feliz Navidad!', 'Merry Christmas!'),
    'navidad.ciclo.feliz_sub': ('Santa dejó regalos en tu árbol', 'Santa left gifts under your tree'),
    'navidad.ciclo.info': ('Nochebuena cada %s días. Faltan %s. Nochebuenas que han pasado: %s.',
                           'Christmas Eve every %s days. %s left. Christmas Eves so far: %s.'),
    'navidad.ciclo.cambiado': ('Ahora hay Nochebuena cada %s días.', 'Christmas Eve now comes every %s days.'),
    'navidad.ciclo.forzada': ('★ Hoy es Nochebuena (y ya atardece).', '★ Today is Christmas Eve (and the sun is setting).'),
    'navidad.libro.nochebuena_en': ('❄ Nochebuena en %s noches', '❄ Christmas Eve in %s nights'),
    'navidad.libro.nochebuena_manana': ('❄ ¡Nochebuena mañana!', '❄ Christmas Eve tomorrow!'),
    'navidad.libro.nochebuena_hoy': ('★ ¡Hoy es Nochebuena!', '★ Christmas Eve today!'),
    'navidad.libro.es_nochebuena': ('★ ¡Es Nochebuena!', '★ It\'s Christmas Eve!'),
    # ---- el Krampus netherite
    'navidad.krampus.titulo': ('KRAMPUS', 'KRAMPUS'),
    'navidad.krampus.titulo_sub': ('El castigo de Navidad', 'The punishment of Christmas'),
    'navidad.krampus.fase4': ('¡DESATADO!', 'UNLEASHED!'),
    'navidad.krampus.fase4_sub': ('Sus cuernos arden: ya no se esconde', 'His horns are burning: no more hiding'),
    # ---- textos que decían "cada mañana" o "cada noche"
    'navidad.galletas.manana': ('Santa ya se comió tus galletas. Déjale otras para la próxima Nochebuena.',
                                'Santa already ate your cookies. Leave more for the next Christmas Eve.'),
    'navidad.calcetin.vacio': ('El calcetín está vacío... Santa lo llena en Nochebuena, a medianoche.',
                               'The stocking is empty... Santa fills it on Christmas Eve, at midnight.'),
    'navidad.arbol.tuyo': ('★ ¡Este es tu árbol de Navidad! Cada Nochebuena Santa te dejará regalos debajo. Entre más adornado, mejores regalos.',
                           '★ This is your Christmas tree! Every Christmas Eve Santa will leave gifts under it. The more decorated, the better the gifts.'),
    'navidad.galletas.puestas': ('★ Le dejaste galletas y leche a Santa. Pasará por ellas en Nochebuena, a medianoche...',
                                 '★ You left cookies and milk for Santa. He will come for them on Christmas Eve, at midnight...'),
    'navidad.reinicio.santa': ('Tus calcetines y tus galletas cuentan otra vez, y puedes mandar otra carta. Santa pasa en la próxima Nochebuena (/navidad nochebuena para que sea hoy).',
                               'Your stockings and cookies count again, and you can send another letter. Santa comes on the next Christmas Eve (/navidad nochebuena to make it today).'),
    # ---- bienvenida y libro: Santa viene en Nochebuena (cada pocos días), no cada mañana
    'navidad.bienvenida.1': ('• Pon tu Pino de Navidad y cuélgale adornos: entre más bonito, mejores regalos te deja Santa cada Nochebuena (hay una cada pocos días). Tu Libro de Navidad te dice qué hacer.',
                             '• Place your Christmas pine and hang ornaments on it: the prettier it is, the better the gifts Santa leaves every Christmas Eve (there is one every few days). Your Christmas Book tells you what to do.'),
    'navidad.bienvenida.2': ('• En Nochebuena sale la aurora y Santa cruza el cielo con su trineo soltando regalos en paracaídas. ¡Atrápalos!',
                             '• On Christmas Eve the northern lights come out and Santa crosses the sky in his sleigh, dropping gifts on parachutes. Catch them!'),
    'navidad.bienvenida.3': ('• En la nieve hay pingüinos, renitos, búhos nivales y focas bebé: algunos se vuelven tuyos (pescado, zanahorias, carne cruda).',
                             '• In the snow there are penguins, baby reindeer, snowy owls and baby seals: some become yours (fish, carrots, raw meat).'),
    'navidad.calcetin.ayuda': ('En temporada, Santa lo llena en cada Nochebuena, a medianoche: clic derecho para sacar lo que dejó.',
                               'In season, Santa fills it every Christmas Eve at midnight: right-click to take what he left.'),
    'navidad.libro.sin_arbol': ('Todavía no pones tu Pino de Navidad. Ponlo en tu casa y cuélgale adornos: entre más bonito esté, mejores regalos te deja Santa en Nochebuena.',
                                "You haven't placed your Christmas pine yet. Put it in your house and hang ornaments on it: the prettier it is, the better the gifts Santa leaves on Christmas Eve."),
    'navidad.libro.da.5': ('3 regalos + 1 adorno siempre', '3 gifts + 1 ornament every time'),
    'navidad.libro.regalos_nivel': ('Lo que deja Santa en Nochebuena', 'What Santa leaves on Christmas Eve'),
    # ---- el búho nival y la foca bebé
    'entity.navidad.buho': ('Búho nival', 'Snowy Owl'),
    'entity.navidad.foca': ('Foca bebé', 'Baby Seal'),
    'item.navidad.huevo_buho': ('Huevo generador de búho nival', 'Snowy Owl Spawn Egg'),
    'item.navidad.huevo_foca': ('Huevo generador de foca bebé', 'Baby Seal Spawn Egg'),
    'navidad.sub.buho_ulula': ('Un búho ulula', 'Owl hoots'),
    'navidad.sub.buho_dolor': ('Búho lastimado', 'Owl hurts'),
    'navidad.sub.foca_hola': ('Una foca bebé llama', 'Baby seal calls'),
    'navidad.sub.foca_feliz': ('Una foca aplaude', 'Seal claps'),
    'navidad.sub.foca_dolor': ('Foca lastimada', 'Seal hurts'),
    'navidad.buho.tuyo': ('🦉 ¡El búho ahora es tuyo! De noche vigila: te avisa de los monstruos que se acercan', '🦉 The owl is yours now! At night it keeps watch: it warns you about approaching monsters'),
    'navidad.buho.posa': ('El búho se queda posado aquí', 'The owl stays perched here'),
    'navidad.buho.sigue': ('El búho te sigue', 'The owl follows you'),
    'navidad.buho.aviso': ('🦉 ¡Uh-uuh! Tu búho vio %s monstruo(s) cerca (brillan)', '🦉 Hoo-hoo! Your owl spotted %s monster(s) nearby (they glow)'),
    'navidad.foca.regalo': ('🎁 ¡La foca te regaló una cajita!', '🎁 The seal gave you a little gift box!'),
    # ---- el capítulo 5 del libro
    'navidad.libro.cap.4': ('Bajo la aurora', 'Under the Aurora'),
    'navidad.libro.cap.4.texto': ('La Navidad vuelve cada pocos días: vive varias Nochebuenas, hazte amigo de los búhos y las focas, y vence al Krampus desatado junto con tus amigos.',
                                  'Christmas comes back every few days: live through several Christmas Eves, befriend owls and seals, and defeat the unleashed Krampus with your friends.'),
    'navidad.libro.tarea.feliz': ('Despierta en Navidad', 'Wake up on Christmas'),
    'navidad.libro.tarea.buho': ('Haz tuyo a un búho nival', 'Befriend a snowy owl'),
    'navidad.libro.tarea.foca': ('Haz aplaudir a una foca', 'Make a seal clap'),
    'navidad.libro.tarea.tres_nochebuenas': ('Vive 3 Nochebuenas', 'Live through 3 Christmas Eves'),
    'navidad.libro.tarea.juntos': ('Vence al Krampus con un amigo', 'Defeat Krampus with a friend'),
    'navidad.libro.tarea.krampus_dos': ('Vence al Krampus 2 veces', 'Defeat Krampus twice'),
}

if __name__ == '__main__':
    aplicar(T)
