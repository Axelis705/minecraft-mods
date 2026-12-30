"""Manda comandos al servidor de prueba por RCON (como la consola) y espera a que arranque."""
import socket, struct, sys, time

def paquete(i, t, cuerpo):
    datos = struct.pack('<ii', i, t) + cuerpo.encode('utf-8') + b'\x00\x00'
    return struct.pack('<i', len(datos)) + datos

def leer(s):
    n = struct.unpack('<i', s.recv(4))[0]
    datos = b''
    while len(datos) < n:
        datos += s.recv(n - len(datos))
    return datos[8:-2].decode('utf-8', 'replace')

for intento in range(300):
    try:
        s = socket.create_connection(('127.0.0.1', 25575), timeout=10)
        break
    except OSError:
        time.sleep(2)
else:
    print('RCON: el servidor no arrancó'); sys.exit(1)
s.sendall(paquete(1, 3, 'prueba')); leer(s)
for c in sys.argv[1:]:
    s.sendall(paquete(2, 2, c))
    try:
        print('> ' + c + '\n' + leer(s))
    except Exception as e:
        print('> ' + c + ' (sin respuesta: ' + str(e) + ')')
