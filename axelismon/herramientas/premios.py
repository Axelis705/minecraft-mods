#!/usr/bin/env python3
"""Lo que dan las cajas (data/axelismon/cajas.json): premios sueltos y grupos ("te toca uno de estos"). Y dónde están las cajas."""
import json, os
F = os.path.join(os.path.dirname(__file__), '../src/main/resources/data/axelismon/cajas.json')
C = lambda s: ['cobblemon:' + x for x in s.split()]
P = lambda s: ['pokemon:' + x for x in s.split()]
G = {
    # iniciales de todas las regiones y crías muy queridas
    'pokemon_comun': P('eevee pikachu bulbasaur charmander squirtle chikorita cyndaquil totodile treecko torchic mudkip turtwig chimchar piplup snivy tepig oshawott '
                       'chespin fennekin froakie rowlet litten popplio grookey scorbunny sobble sprigatito fuecoco quaxly togepi abra gastly machop geodude magnemite '
                       'growlithe vulpix ponyta ralts shinx rockruff litwick fletchling swablu trapinch houndour cubone minccino wooloo yamper tinkatink fidough'),
    # los que de grandes son de los más fuertes, y rarezas
    'pokemon_rara': P('riolu larvitar dratini bagon beldum gible deino goomy jangmoo dreepy larvesta zorua honedge porygon scyther onix lapras snorlax absol rotom '
                      'mimikyu aerodactyl kangaskhan pinsir heracross tauros skarmory sneasel misdreavus murkrow gligar feebas lunatone solrock mawile sableye spiritomb '
                      'axew drilbur scraggy golett pawniard noibat salandit toxel hatenna impidimp charcadet varoom'),
    # todos de color especial
    'pokemon_epica': P('dragonair pupitar shelgon metang gabite zweilous sliggoo hakamoo drakloak charmeleon wartortle ivysaur haunter kadabra machoke kirlia lairon '
                       'vibrava electabuzz magmar scyther gyarados arcanine ninetales rapidash milotic lucario zoroark absol lapras snorlax houndoom umbreon espeon sylveon '
                       'gardevoir volcarona chandelure aegislash corviknight mimikyu tyranitar'),
    # los más famosos, ya evolucionados
    'pokemon_evento': P('ditto pikachu vaporeon jolteon flareon espeon umbreon leafeon glaceon sylveon lucario gengar gardevoir gallade arcanine ninetales gyarados milotic '
                        'lapras snorlax absol zoroark mimikyu chandelure luxray scizor aerodactyl togekiss dragonair altaria charizard blastoise venusaur'),
    # solo para la caja legendaria
    'pokemon_legendaria': P('articuno zapdos moltres mewtwo mew lugia hooh regirock regice registeel latias latios rayquaza regigigas xerneas eternatus zarude regieleki regidrago'),
    'balls': C('net_ball nest_ball dive_ball heal_ball repeat_ball timer_ball dusk_ball quick_ball luxury_ball friend_ball lure_ball level_ball heavy_ball fast_ball love_ball moon_ball'),
    'balls_coleccion': C('cherish_ball dream_ball safari_ball sport_ball park_ball beast_ball ancient_poke_ball ancient_great_ball ancient_ultra_ball ancient_feather_ball '
                         'ancient_wing_ball ancient_jet_ball ancient_heavy_ball ancient_leaden_ball ancient_gigaton_ball'),
    'bayas': C('oran_berry cheri_berry chesto_berry pecha_berry rawst_berry aspear_berry persim_berry leppa_berry'),
    'bayas_buenas': C('sitrus_berry lum_berry leppa_berry'),
    'bayas_batalla': C('liechi_berry ganlon_berry salac_berry petaya_berry apicot_berry lansat_berry starf_berry micle_berry custap_berry'),
    'curas': C('antidote burn_heal paralyze_heal awakening ice_heal'),
    'vitaminas': C('hp_up protein iron calcium zinc carbos'),
    'piedras': C('fire_stone water_stone thunder_stone leaf_stone ice_stone sun_stone moon_stone dawn_stone dusk_stone shiny_stone'),
    'evolucion': C('link_cable metal_coat kings_rock dragon_scale upgrade dubious_disc protector electirizer magmarizer reaper_cloth prism_scale razor_claw razor_fang deep_sea_tooth deep_sea_scale'),
    'mentas': C('adamant_mint modest_mint jolly_mint timid_mint bold_mint calm_mint careful_mint impish_mint brave_mint quiet_mint'),
    # accesorios: de los que ayudan un poco a los que cambian una batalla
    'accesorio_1': C('charcoal_stick mystic_water miracle_seed magnet never_melt_ice black_belt poison_barb soft_sand sharp_beak twisted_spoon silver_powder hard_stone '
                     'spell_tag dragon_fang black_glasses silk_scarf fairy_feather'),
    'accesorio_2': C('muscle_band wise_glasses scope_lens quick_claw shell_bell focus_band bright_powder exp_share soothe_bell wide_lens black_sludge light_clay eviolite'),
    'accesorio_3': C('leftovers life_orb choice_band choice_specs choice_scarf focus_sash assault_vest rocky_helmet heavy_duty_boots weakness_policy loaded_dice expert_belt covert_cloak punching_glove'),
}
def o(peso, que, n=1, nombre=''):
    r = {'objeto': 'cobblemon:' + que if ':' not in que else que, 'cantidad': n, 'peso': peso}
    if que.startswith('exp_candy'):
        nombre = 'Caramelo Exp. ' + que.split('_')[-1].upper()
    return {**r, 'nombre': nombre} if nombre else r
d = lambda peso, n: {'dinero': n, 'peso': peso}
g = lambda peso, grupo, nombre, n=1: {'grupo': grupo, 'nombre': nombre, 'cantidad': n, 'peso': peso}
k = lambda peso, grupo, con, nombre='Pokémon sorpresa': {'grupo': grupo, 'pokemon': con, 'nombre': nombre, 'peso': peso}
A1, A2, A3 = ('accesorio_1', 'Accesorio sencillo'), ('accesorio_2', 'Accesorio bueno'), ('accesorio_3', 'Accesorio potente')
BALLS, COL = ('balls', 'Poké Ball especial'), ('balls_coleccion', 'Poké Ball de colección')
T = {
    'legendaria': {'legendario': [k(100, 'pokemon_legendaria', 'level=70', 'Pokémon legendario')]},
    'comun': {
        'comun': [o(16, 'poke_ball', 5), o(12, 'potion', 3), d(12, 100), g(10, 'bayas', 'Bayas', 4), g(7, 'curas', 'Medicina', 2), o(6, 'premier_ball', 3)],
        'raro': [o(7, 'exp_candy_xs', 3), d(6, 300), o(6, 'great_ball', 3), o(4, 'super_potion', 2), g(4, *BALLS, 2), g(3, *A1)],
        'epico': [o(2, 'axelismon:llave_rara'), o(1.5, 'revive'), o(1.3, 'rare_candy'), g(1, 'piedras', 'Piedra evolutiva'), g(0.7, *A2)],
        'legendario': [k(0.4, 'pokemon_comun', 'level=5'), g(0.1, *A3)]},
    'rara': {
        'comun': [o(15, 'great_ball', 5), o(12, 'super_potion', 3), d(12, 300), o(8, 'full_heal', 3), g(7, 'bayas_buenas', 'Bayas buenas', 3), g(6, *BALLS, 3)],
        'raro': [o(7, 'exp_candy_s', 3), d(6, 800), o(6, 'ultra_ball', 3), g(5, 'piedras', 'Piedra evolutiva'), g(4, *A1), g(3, 'vitaminas', 'Vitaminas', 2)],
        'epico': [o(2.5, 'rare_candy', 2), o(2, 'axelismon:llave_epica'), g(2, 'evolucion', 'Objeto para evolucionar'), g(1.5, *A2), g(0.5, 'mentas', 'Menta')],
        'legendario': [k(0.4, 'pokemon_rara', 'level=20'), g(0.1, *A3)]},
    'epica': {
        'comun': [o(15, 'ultra_ball', 5), o(13, 'hyper_potion', 3), d(12, 800), o(10, 'revive', 2), g(7, *BALLS, 5), g(5, 'vitaminas', 'Vitaminas', 3)],
        'raro': [o(7, 'exp_candy_l', 2), d(6, 2000), o(4, 'max_revive'), o(4, 'full_restore', 2), g(4, *A2), g(2, 'mentas', 'Menta'), g(2, 'evolucion', 'Objeto para evolucionar')],
        'epico': [o(2.5, 'rare_candy', 4), g(2.5, *A3), o(1.5, 'ability_capsule'), o(1, 'lucky_egg'), o(0.5, 'ability_patch')],
        'legendario': [k(0.7, 'pokemon_epica', 'level=40 shiny=yes', 'Pokémon brillante'), o(0.3, 'master_ball')]},
    'evento': {
        'comun': [d(16, 1000), o(14, 'premier_ball', 8), o(12, 'exp_candy_m', 3), g(10, *BALLS, 4), g(8, 'bayas_batalla', 'Bayas de batalla', 2)],
        'raro': [d(8, 2500), o(7, 'rare_candy', 3), g(7, *COL, 3), g(5, *A2), g(5, 'piedras', 'Piedra evolutiva', 2)],
        'epico': [g(2.5, *A3), o(1.5, 'ability_patch'), o(1, 'axelismon:llave_epica'), o(1, 'lucky_egg')],
        'legendario': [k(1.7, 'pokemon_evento', 'level=30'), o(0.3, 'master_ball')]},
}
# en círculo, en la plaza del centro comercial (ver mercado/mercado.py)
L = lambda t, x, y, z, m, g: {'tipo': t, 'zona': 0, 'x': x, 'y': y, 'z': z, 'mira': m, 'girada': g}
LUGARES = [L('legendaria', -164, 94, 510, 'south', False), L('comun', -174, 94, 500, 'east', True), L('rara', -154, 94, 500, 'south', True),
           L('epica', -154, 94, 520, 'west', True), L('evento', -174, 94, 520, 'north', True)]
VIEJOS = [[-16, 69, 1007], [-18, 69, 1007], [-749, 88, 681], [-1117, 96, 43], [-629, 80, -648], [-74, 124, -940], [606, 95, -681], [923, 73, 30], [596, 89, 672], [-74, 139, 5]]
if __name__ == '__main__':
    j = json.load(open(F))
    j = {'cajas': j['cajas'], 'grupos': G, 'lugares': LUGARES, 'viejos': VIEJOS}
    j['cajas'].setdefault('legendaria', {'nombre': 'Caja Legendaria', 'color': '3DF0D0', 'premios': []})
    for c, q in T.items():
        j['cajas'][c]['premios'] = [{**x, 'rareza': r} for r, l in q.items() for x in l]
        print(c, len(j['cajas'][c]['premios']), {r: round(sum(x['peso'] for x in l), 2) for r, l in q.items()})
        assert abs(sum(x['peso'] for l in q.values() for x in l) - 100) < 1e-6
    json.dump(j, open(F, 'w'), ensure_ascii=False, indent=1)
    print({a: len(b) for a, b in G.items()})
