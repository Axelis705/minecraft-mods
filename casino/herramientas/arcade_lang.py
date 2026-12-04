#!/usr/bin/env python3
"""Textos de la sala recreativa (casino Divertido), garra, empuja-monedas de dos pisos, carrera de patos y canasta.
Luego: lang_variants.py y lang_build.py.

    python3 casino/herramientas/arcade_lang.py
"""
import json
import os

L = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "casino", "lang")

DUCKS_ES = ["Patito Turbo", "Cuac Cuac", "Plumas Veloz", "Don Pato", "Capitán Hule", "Burbujas", "Remolino", "Pato Rayo", "La Duquesa",
            "Chapoteo", "Pico de Oro", "Señor Cuac", "Patín", "Tormenta", "Gelatina", "Bombón", "El Almirante", "Patricio", "Coco Loco",
            "Pirata", "Nube", "Cohete", "Pepita", "Galleta"]
DUCKS_EN = ["Turbo Duckling", "Quackers", "Swift Feathers", "Sir Duck", "Captain Rubber", "Bubbles", "Whirlpool", "Duck Bolt", "The Duchess",
            "Splash", "Golden Beak", "Mr. Quack", "Skates", "Storm", "Jelly", "Sweetie", "The Admiral", "Patrick", "Coco Loco", "Pirate",
            "Cloud", "Rocket", "Nugget", "Cookie"]

ES = {
    "block.casino.claw_machine": "Máquina de garra",
    "block.casino.coin_pusher": "Empuja-monedas",
    "block.casino.duck_race": "Carrera de patos",
    "casino.records.game_12": "Garra",
    "casino.records.game_13": "Empuja-monedas",
    "casino.records.game_15": "Patos",
    "casino.arcade.no_coins": "Te faltan monedas arcade (necesitas %s). Se cambian en la caja.",
    "casino.arcade.one_coin": "1 MONEDA",
    "casino.arcade.plus_tickets": "+%s BOLETOS",
    # garra
    "casino.claw.busy": "La garra está ocupada: está jugando %s.",
    "casino.claw.empty": "La máquina se está rellenando. Espera un momento.",
    "casino.claw.special_info": "Premio especial: %s%s",
    "casino.claw.special_set": "Nuevo premio especial: %s%s",
    "casino.claw.slipped": "¡Uy! Se resbaló el premio...",
    "casino.claw.won": "¡Ganaste %s boletos (%s)!",
    "casino.claw.nothing": "La garra no agarró nada. ¡Otra vez!",
    "casino.claw.won_special": "¡PREMIO ESPECIAL!",
    "casino.claw.won_gold": "¡CÁPSULA DORADA!",
    "casino.claw.kind.0": "cápsula chica",
    "casino.claw.kind.1": "osito de peluche",
    "casino.claw.kind.2": "conejito de peluche",
    "casino.claw.kind.3": "cápsula dorada",
    "casino.claw.kind.4": "premio especial",
    "casino.claw.title": "MÁQUINA DE GARRA",
    "casino.claw.keys": "Ratón (o WASD): mover la palanca",
    "casino.claw.keys2": "Clic (o ESPACIO): apretar el botón",
    "casino.claw.state_down": "Bajando...",
    "casino.claw.state_grab": "Cerrando la garra...",
    "casino.claw.state_holding": "¡Lo agarró! Ya casi...",
    "casino.claw.state_empty": "Nada esta vez...",
    "casino.claw.state_win": "¡PREMIO!",
    "casino.claw.state_again": "Haz clic en la máquina para jugar otra vez",
    "casino.claw.state_wait": "Esperando...",
    "casino.claw.marquee": "★ GARRA ★",
    # empuja-monedas
    "casino.pusher.tray": "Había %s monedas en la charola: ¡son tuyas!",
    "casino.pusher.capsule": "¡Cayó una cápsula! +%s boletos",
    "casino.pusher.won": "Monedas ganadas: +%s",
    "casino.pusher.tray_sign": "En la charola: %s monedas",
    "casino.claw.screen_luck": "¡SUERTE!",
    "casino.claw.screen_got": "¡LO TIENES!",
    "casino.claw.screen_miss": "NADA...",
    "casino.claw.screen_idle": "¡ATRÁPALO!",
    "casino.claw.screen_last": "Último premio: %s",
    "casino.claw.window": "PREMIOS",
    "casino.pusher.slot": "MONEDA",
    "casino.claw.window_win": "¡PREMIO!",
    "casino.ducks.leading": "¡Adelante: %s!",
    "casino.ducks.go": "¡YA!",
    "casino.pusher.jackpot": "¡JACKPOT!",
    "casino.pusher.rain": "¡LLUEVEN %s!",
    "casino.pusher.lcd_capsule": "¡CÁPSULA!",
    "casino.pusher.almost": "¡CASI!",
    "casino.pusher.lcd_hint": "Atínale a la copa del centro",
    "casino.pusher.lcd_won": "+%s MONEDAS",
    "casino.ducks.board_bets": "%s mon.",
    "casino.ducks.press_hint": "Botón = 1 moneda · agachado = 5",
    "casino.pusher.marquee": "EMPUJA-MONEDAS",
    # carrera de patos
    "casino.ducks.closed": "Ya cerraron las apuestas de esta carrera.",
    "casino.ducks.max": "Lo más por carrera son %s monedas.",
    "casino.ducks.bet_ok": "Apostaste %s mon. a %s (x%s).",
    "casino.ducks.won": "¡Ganó %2$s! Te llevas %1$s boletos.",
    "casino.ducks.lost": "Ganó %s. ¡Suerte en la próxima!",
    "casino.ducks.coins": "%s mon.",
    "casino.ducks.bet": "APOSTAR",
    "casino.ducks.title": "CARRERA DE PATOS",
    "casino.ducks.time_left": "Apuestas abiertas: quedan %s s",
    "casino.ducks.racing": "¡Están corriendo!",
    "casino.ducks.winner_is": "Ganó %s",
    "casino.ducks.mine": "tú: %s",
    "casino.ducks.total": "Tu apuesta: %s/%s mon.",
    "casino.ducks.would_pay": "Si gana: %s boletos",
    "casino.ducks.pick": "Elige un pato",
    "casino.ducks.marquee": "CARRERA DE PATOS",
    "casino.ducks.sign_bet": "APUESTAS %s s",
    "casino.ducks.sign_race": "¡ARRANCAN!",
    "casino.ducks.sign_win": "¡GANA EL %s!",
    "casino.ducks.waiting": "Aprieta el botón de tu pato para apostar",
    # canasta
    "block.casino.hoop_machine": "Canasta de básquet",
    "casino.records.game_16": "Canasta",
    "casino.hoop.busy": "La canasta está ocupada: está jugando %s.",
    "casino.hoop.result": "¡Se acabó! %s puntos (%s de %s canastas): ganaste %s boletos.",
    "casino.hoop.new_record": "¡NUEVO RÉCORD! %s PUNTOS",
    "casino.hoop.title": "CANASTA",
    "casino.hoop.score": "Puntos: %s",
    "casino.hoop.made": "Canastas: %s/%s",
    "casino.hoop.final": "Hiciste %s puntos: %s boletos",
    "casino.hoop.wait": "Echa una moneda para jugar",
    "casino.hoop.go": "¡YA!",
    "casino.hoop.final_stretch": "¡ÚLTIMOS 10 SEGUNDOS!",
    "casino.hoop.final_stretch2": "Cada canasta vale 3 y el aro se mueve",
    "casino.hoop.record_chat": "¡Nuevo récord de la máquina: %s puntos!",
    "casino.hoop.time_up": "¡TIEMPO!",
    "casino.hoop.on_fire": "¡EN LLAMAS! x%s",
    "casino.hoop.power": "FUERZA",
    "casino.hoop.keys": "Ratón: apuntar · Mantén clic: fuerza · Suelta: ¡tira!",
    "casino.hoop.reload": "Agarrando otro balón...",
    "casino.hoop.board_score": "PUNTOS",
    "casino.hoop.board_time": "TIEMPO",
    "casino.hoop.board_three": "¡CANASTAS DE 3!",
    "casino.hoop.board_final": "FINAL · %s",
    "casino.hoop.board_idle": "¡ENCESTA!",
    "casino.hoop.board_record": "RÉCORD %s · %s",
    "casino.hoop.marquee": "CANASTA",
}

EN = {
    "block.casino.claw_machine": "Claw Machine",
    "block.casino.coin_pusher": "Coin Pusher",
    "block.casino.duck_race": "Duck Race",
    "casino.records.game_12": "Claw",
    "casino.records.game_13": "Coin pusher",
    "casino.records.game_15": "Ducks",
    "casino.arcade.no_coins": "Not enough arcade coins (you need %s). Exchange them at the cashier.",
    "casino.arcade.one_coin": "1 COIN",
    "casino.arcade.plus_tickets": "+%s TICKETS",
    "casino.claw.busy": "The claw is busy: %s is playing.",
    "casino.claw.empty": "The machine is being refilled. Wait a moment.",
    "casino.claw.special_info": "Special prize: %s%s",
    "casino.claw.special_set": "New special prize: %s%s",
    "casino.claw.slipped": "Oops! The prize slipped...",
    "casino.claw.won": "You won %s tickets (%s)!",
    "casino.claw.nothing": "The claw didn't grab anything. Try again!",
    "casino.claw.won_special": "SPECIAL PRIZE!",
    "casino.claw.won_gold": "GOLDEN CAPSULE!",
    "casino.claw.kind.0": "small capsule",
    "casino.claw.kind.1": "teddy bear",
    "casino.claw.kind.2": "plush bunny",
    "casino.claw.kind.3": "golden capsule",
    "casino.claw.kind.4": "special prize",
    "casino.claw.title": "CLAW MACHINE",
    "casino.claw.keys": "Mouse (or WASD): move the joystick",
    "casino.claw.keys2": "Click (or SPACE): press the button",
    "casino.claw.state_down": "Going down...",
    "casino.claw.state_grab": "Closing the claw...",
    "casino.claw.state_holding": "Got it! Almost there...",
    "casino.claw.state_empty": "Nothing this time...",
    "casino.claw.state_win": "PRIZE!",
    "casino.claw.state_again": "Click the machine to play again",
    "casino.claw.state_wait": "Waiting...",
    "casino.claw.marquee": "★ CLAW ★",
    "casino.pusher.tray": "There were %s coins in the tray: they're yours!",
    "casino.pusher.capsule": "A capsule fell! +%s tickets",
    "casino.pusher.won": "Coins won: +%s",
    "casino.pusher.tray_sign": "In the tray: %s coins",
    "casino.claw.screen_luck": "GOOD LUCK!",
    "casino.claw.screen_got": "GOT IT!",
    "casino.claw.screen_miss": "NOTHING...",
    "casino.claw.screen_idle": "GRAB IT!",
    "casino.claw.screen_last": "Last prize: %s",
    "casino.claw.window": "PRIZES",
    "casino.pusher.slot": "COIN",
    "casino.claw.window_win": "PRIZE!",
    "casino.ducks.leading": "In the lead: %s!",
    "casino.ducks.go": "GO!",
    "casino.pusher.jackpot": "JACKPOT!",
    "casino.pusher.rain": "%s RAIN DOWN!",
    "casino.pusher.lcd_capsule": "CAPSULE!",
    "casino.pusher.almost": "SO CLOSE!",
    "casino.pusher.lcd_hint": "Hit the cup in the middle",
    "casino.pusher.lcd_won": "+%s COINS",
    "casino.ducks.board_bets": "%s coin",
    "casino.ducks.press_hint": "Button = 1 coin · sneaking = 5",
    "casino.pusher.marquee": "COIN PUSHER",
    "casino.ducks.closed": "Bets for this race are closed.",
    "casino.ducks.max": "The most per race is %s coins.",
    "casino.ducks.bet_ok": "You bet %s coin(s) on %s (x%s).",
    "casino.ducks.won": "%2$s won! You get %1$s tickets.",
    "casino.ducks.lost": "%s won. Good luck next time!",
    "casino.ducks.coins": "%s coin",
    "casino.ducks.bet": "BET",
    "casino.ducks.title": "DUCK RACE",
    "casino.ducks.time_left": "Bets open: %s s left",
    "casino.ducks.racing": "They're racing!",
    "casino.ducks.winner_is": "%s won",
    "casino.ducks.mine": "you: %s",
    "casino.ducks.total": "Your bet: %s/%s coins",
    "casino.ducks.would_pay": "If it wins: %s tickets",
    "casino.ducks.pick": "Pick a duck",
    "casino.ducks.marquee": "DUCK RACE",
    "casino.ducks.sign_bet": "BETS %s s",
    "casino.ducks.sign_race": "THEY'RE OFF!",
    "casino.ducks.sign_win": "No. %s WINS!",
    "casino.ducks.waiting": "Press your duck's button to bet",
    "block.casino.hoop_machine": "Basketball Hoops",
    "casino.records.game_16": "Hoops",
    "casino.hoop.busy": "The hoops machine is busy: %s is playing.",
    "casino.hoop.result": "Game over! %s points (%s of %s baskets): you won %s tickets.",
    "casino.hoop.new_record": "NEW RECORD! %s POINTS",
    "casino.hoop.title": "HOOPS",
    "casino.hoop.score": "Points: %s",
    "casino.hoop.made": "Baskets: %s/%s",
    "casino.hoop.final": "You scored %s points: %s tickets",
    "casino.hoop.wait": "Insert a coin to play",
    "casino.hoop.go": "GO!",
    "casino.hoop.final_stretch": "LAST 10 SECONDS!",
    "casino.hoop.final_stretch2": "Every basket is worth 3 and the hoop moves",
    "casino.hoop.record_chat": "New machine record: %s points!",
    "casino.hoop.time_up": "TIME!",
    "casino.hoop.on_fire": "ON FIRE! x%s",
    "casino.hoop.power": "POWER",
    "casino.hoop.keys": "Mouse: aim · Hold click: power · Release: shoot!",
    "casino.hoop.reload": "Grabbing another ball...",
    "casino.hoop.board_score": "POINTS",
    "casino.hoop.board_time": "TIME",
    "casino.hoop.board_three": "3-POINT BASKETS!",
    "casino.hoop.board_final": "FINAL · %s",
    "casino.hoop.board_idle": "SHOOT!",
    "casino.hoop.board_record": "RECORD %s · %s",
    "casino.hoop.marquee": "HOOPS",
}

for i, (es, en) in enumerate(zip(DUCKS_ES, DUCKS_EN)):
    ES[f"casino.ducks.name.{i}"] = es
    EN[f"casino.ducks.name.{i}"] = en


GONE = ("casino.pachinko.", "block.casino.pachinko")


def merge(code, extra):
    p = os.path.join(L, code + ".json")
    with open(p, encoding="utf-8") as fh:
        d = json.load(fh)
    d = {k: v for k, v in d.items() if not k.startswith(GONE)}
    d.update(extra)
    with open(p, "w", encoding="utf-8") as fh:
        json.dump(d, fh, indent=2, ensure_ascii=False)
        fh.write("\n")


if __name__ == "__main__":
    assert set(ES) == set(EN), set(ES) ^ set(EN)
    merge("es_es", ES)
    merge("en_us", EN)
    # quitar lo del pachinko (ya no existe) de todos los idiomas
    for f in sorted(os.listdir(L)):
        if f.endswith(".json") and f not in ("es_es.json", "en_us.json"):
            merge(f[:-5], {})
    print(f"textos de la sala recreativa listos ({len(ES)} claves)")
