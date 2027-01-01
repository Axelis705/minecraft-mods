#!/bin/bash
# hojas.sh clip giro t1 t2 ... -> /tmp/h_clip.png
c=$1; g=$2; shift 2; a=(); for t in "$@"; do a+=("$c@$t@$g"); done
python3 "$(dirname "$0")/verm.py" /tmp/h_$c.png "${a[@]}" --ancho ${ANCHO:-300} --zoom ${ZOOM:-0.85} --col ${COL:-6} --fase ${FASE:-2} --centro ${CENTRO:-2.4}
