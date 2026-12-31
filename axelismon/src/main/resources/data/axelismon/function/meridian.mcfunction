# La isla: lugares, nombres y cúpulas. Se usa una vez: /function axelismon:meridian
# Los nombres se cambian con: /lugar nombre zona2 Ciudad Pétalo
lugar crear zona1 -130 -60 790 130 310 1050 0 false
lugar crear zona2 -805 -60 545 -545 310 805 0 false
lugar crear zona3 -1130 -60 -130 -870 310 130 0 false
lugar crear zona4 -830 -60 -810 -570 310 -550 0 false
lugar crear zona5 -130 -60 -1075 130 310 -815 0 false
lugar crear zona6 550 -60 -820 810 310 -560 0 false
lugar crear zona7 867 -60 -105 1127 310 155 0 false
lugar crear zona8 540 -60 537 800 310 797 0 false
lugar crear zona9 -130 -60 -130 130 310 130 0 false
lugar crear mercado -234 60 440 -94 200 580 0 false
lugar crear Santuario_de_la_Lluvia -413 95 273 -377 137 309 0 true
lugar crear Santuario_del_Sol -410 105 -372 -374 147 -336 0 true
lugar crear Santuario_de_la_Luna 348 109 -392 384 151 -356 0 true
lugar crear Santuario_del_Vendaval 371 106 323 407 148 359 0 true
# Cada zona se abre solo con la medalla anterior. Los gimnasios abren uno cada día: el 1 el día 1, el 2 el día 2...
# Cúpulas: solo tapan las ciudades (la nieve, el desierto, los volcanes y los caminos quedan libres). x z, x z, día, medalla que piden, altura del suelo
cupula crear gimnasio1 -54 778 54 884 1 0 69
cupula crear zona2 -840 508 -508 840 1 1 88
cupula crear zona3 -1162 -234 -806 206 1 2 108
cupula crear mercado -272 402 -54 618 1 2 93
cupula crear zona4 -932 -820 -496 -500 1 3 80
cupula crear zona5 -166 -1112 166 -780 1 4 123
cupula crear zona6 512 -852 844 -520 1 5 94
cupula crear zona7 830 -140 1166 192 1 6 72
cupula crear zona8 502 504 836 836 1 7 88
cupula crear zona9 -166 -166 166 166 1 8 138
cupula crear gimnasio2 -727 529 -623 631 2 0 88
cupula crear gimnasio3 -912 66 -806 162 3 0 108
cupula crear gimnasio4 -794 -796 -708 -706 4 0 80
cupula crear gimnasio5 -52 -1091 52 -989 5 0 123
cupula crear gimnasio6 626 -832 730 -730 6 0 94
cupula crear gimnasio7 945 -120 1049 -18 7 0 72
cupula crear gimnasio8 617 523 721 625 8 0 88
cupula crear gimnasio9 -52 -146 52 -40 9 0 138
lugar nombre zona1 Pueblo Raíz
lugar nombre zona2 Ciudad Pétalo
lugar nombre zona3 Pueblo Cobre
lugar nombre zona4 Bahía Azul
lugar nombre zona5 Ciudad Nevada
lugar nombre zona6 Bosque Sombrío
lugar nombre zona7 Puerto Volcán
lugar nombre zona8 Pradera Alta
lugar nombre zona9 Ciudad Corona
lugar nombre mercado Centro Comercial
carteles quitar
# Rafa y sus ayudantes, cada uno en su piso (se mueven con /lider poner rafa, parado donde lo quieras)
lider poner beto 0.5 69 862.5 0
lider poner rocio 0.5 81 832.5 0
lider poner rafa 0.5 93 813.5 0
