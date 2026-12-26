cd /home/claude/faro; python3 plano.py && python3 ver.py
./ver 900 1150 30 190 330 100 128 100 46 1.ppm
./ver 1000 700 128 134 176 100 158 110 70 2.ppm
./ver 1000 700 30 96 205 100 100 100 62 3.ppm
./ver 1000 700 175 222 170 100 205 100 60 4.ppm
python3 - <<'P'
import cv2,numpy as np
a=[cv2.imread(f"{i}.ppm") for i in (1,2,3,4)]
r=np.vstack([a[1],a[2]]);r2=cv2.resize(a[0],(int(900*1400/1150),1400));cv2.imwrite("todo.png",np.hstack([r2,r]));cv2.imwrite("alto.png",a[3])
P
