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
}

if __name__ == '__main__':
    aplicar(T)
