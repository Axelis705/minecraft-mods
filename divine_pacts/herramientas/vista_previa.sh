#!/bin/bash
# vista previa: cada dios en fila (nivel 1, 2, 3 de frente y 3 de espalda)
cd "$(dirname "$0")" && rm -rf /tmp/mq && MANIQUI=/tmp/mq python3 marcas.py >/dev/null || exit 1
cd /tmp/mq
for d in "$@"; do
  for n in 1 2 3; do R=/tmp/mq W=230 H=310 ESC=96 /home/claude/visor.sh ${d}_$n /tmp/mq/${d}_$n.png /tmp/mq/v_${d}_$n.png "idle@0@24" >/dev/null 2>&1; done
  R=/tmp/mq W=230 H=310 ESC=96 /home/claude/visor.sh ${d}_3 /tmp/mq/${d}_3.png /tmp/mq/v_${d}_4.png "idle@0@204" >/dev/null 2>&1
done
python3 - "$@" <<'PY'
import sys
from PIL import Image
ds=sys.argv[1:]
o=Image.new('RGB',(230*4,310*len(ds)))
for r,d in enumerate(ds):
    for c in range(4):
        o.paste(Image.open('/tmp/mq/v_%s_%d.png'%(d,c+1)).convert('RGB').crop((0,0,230,310)),(c*230,r*310))
o.save('/tmp/mq/hoja.png')
PY
