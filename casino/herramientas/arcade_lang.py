#!/usr/bin/env python3
"""Textos de la sala recreativa (casino Divertido), primera tanda: garra, empuja-monedas, pachinko y carrera de patos.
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
    "block.casino.pachinko": "Pachinko",
    "block.casino.duck_race": "Carrera de patos",
    "casino.records.game_12": "Garra",
    "casino.records.game_13": "Empuja-monedas",
    "casino.records.game_14": "Pachinko",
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
    "casino.claw.kind.1": "cápsula mediana",
    "casino.claw.kind.2": "cápsula grande",
    "casino.claw.kind.3": "cápsula dorada",
    "casino.claw.kind.4": "premio especial",
    "casino.claw.title": "MÁQUINA DE GARRA",
    "casino.claw.keys": "WASD o flechas: mover",
    "casino.claw.keys2": "ESPACIO: bajar la garra",
    "casino.claw.state_down": "Bajando...",
    "casino.claw.state_grab": "Cerrando la garra...",
    "casino.claw.state_holding": "¡Lo agarró! Ya casi...",
    "casino.claw.state_empty": "Nada esta vez...",
    "casino.claw.state_win": "¡PREMIO!",
    "casino.claw.state_again": "Haz clic en la máquina para jugar otra vez",
    "casino.claw.state_wait": "Esperando...",
    "casino.claw.marquee": "★ GARRA ★",
    # empuja-monedas
    "casino.pusher.tray": "Había %s boletos en la charola: ¡son tuyos!",
    "casino.pusher.capsule": "¡Cayó una cápsula! +%s boletos",
    "casino.pusher.won": "+%s boletos",
    "casino.pusher.tray_sign": "En la charola: %s boletos",
    "casino.pusher.marquee": "EMPUJA-MONEDAS",
    # pachinko
    "casino.pachinko.busy": "Está jugando %s.",
    "casino.pachinko.fever_title": "¡FIEBRE!",
    "casino.pachinko.fever": "¡Tres iguales! +%s boletos y las tulipas se abren las próximas %s bolitas.",
    "casino.pachinko.buy": "+%s bolitas (%s mon.)",
    "casino.pachinko.title": "PACHINKO",
    "casino.pachinko.balls": "Bolitas: %s",
    "casino.pachinko.power": "Fuerza: %s %%",
    "casino.pachinko.fire": "LANZAR (mantén)",
    "casino.pachinko.fever_left": "¡FIEBRE! Quedan %s",
    "casino.pachinko.hint": "Mantén ESPACIO para lanzar. Rueda del ratón o A/D: fuerza. La bolsa del centro gira la pantalla: tres iguales = ¡FIEBRE!",
    "casino.pachinko.reach": "¡CASI!",
    "casino.pachinko.fever_sign": "FIEBRE ×%s",
    "casino.pachinko.marquee": "PACHINKO",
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
    "casino.ducks.waiting": "Haz clic en la máquina para apostar",
}

EN = {
    "block.casino.claw_machine": "Claw Machine",
    "block.casino.coin_pusher": "Coin Pusher",
    "block.casino.pachinko": "Pachinko",
    "block.casino.duck_race": "Duck Race",
    "casino.records.game_12": "Claw",
    "casino.records.game_13": "Coin pusher",
    "casino.records.game_14": "Pachinko",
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
    "casino.claw.kind.1": "medium capsule",
    "casino.claw.kind.2": "big capsule",
    "casino.claw.kind.3": "golden capsule",
    "casino.claw.kind.4": "special prize",
    "casino.claw.title": "CLAW MACHINE",
    "casino.claw.keys": "WASD or arrows: move",
    "casino.claw.keys2": "SPACE: drop the claw",
    "casino.claw.state_down": "Going down...",
    "casino.claw.state_grab": "Closing the claw...",
    "casino.claw.state_holding": "Got it! Almost there...",
    "casino.claw.state_empty": "Nothing this time...",
    "casino.claw.state_win": "PRIZE!",
    "casino.claw.state_again": "Click the machine to play again",
    "casino.claw.state_wait": "Waiting...",
    "casino.claw.marquee": "★ CLAW ★",
    "casino.pusher.tray": "There were %s tickets in the tray: they're yours!",
    "casino.pusher.capsule": "A capsule fell! +%s tickets",
    "casino.pusher.won": "+%s tickets",
    "casino.pusher.tray_sign": "In the tray: %s tickets",
    "casino.pusher.marquee": "COIN PUSHER",
    "casino.pachinko.busy": "%s is playing.",
    "casino.pachinko.fever_title": "FEVER!",
    "casino.pachinko.fever": "Three of a kind! +%s tickets and the tulips open for the next %s balls.",
    "casino.pachinko.buy": "+%s balls (%s coin)",
    "casino.pachinko.title": "PACHINKO",
    "casino.pachinko.balls": "Balls: %s",
    "casino.pachinko.power": "Power: %s %%",
    "casino.pachinko.fire": "LAUNCH (hold)",
    "casino.pachinko.fever_left": "FEVER! %s left",
    "casino.pachinko.hint": "Hold SPACE to launch. Mouse wheel or A/D: power. The center pocket spins the screen: three of a kind = FEVER!",
    "casino.pachinko.reach": "REACH!",
    "casino.pachinko.fever_sign": "FEVER ×%s",
    "casino.pachinko.marquee": "PACHINKO",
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
    "casino.ducks.waiting": "Click the machine to bet",
}

for i, (es, en) in enumerate(zip(DUCKS_ES, DUCKS_EN)):
    ES[f"casino.ducks.name.{i}"] = es
    EN[f"casino.ducks.name.{i}"] = en


def merge(code, extra):
    p = os.path.join(L, code + ".json")
    with open(p, encoding="utf-8") as fh:
        d = json.load(fh)
    d.update(extra)
    with open(p, "w", encoding="utf-8") as fh:
        json.dump(d, fh, indent=2, ensure_ascii=False)
        fh.write("\n")


if __name__ == "__main__":
    assert set(ES) == set(EN), set(ES) ^ set(EN)
    merge("es_es", ES)
    merge("en_us", EN)
    print(f"textos de la sala recreativa listos ({len(ES)} claves)")
