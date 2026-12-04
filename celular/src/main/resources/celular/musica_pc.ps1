# Celular (mod de Minecraft de Axelis): lee lo que suena en esta PC (Spotify u otro reproductor) con los controles multimedia
# de Windows y lo escribe como una linea JSON cada vez que cambia. Lee ordenes de un archivo (pausa, siguiente, anterior, ir a).
# No usa internet ni cuentas. Se cierra solo cuando se cierra Minecraft.
param([int]$Padre = 0, [string]$Dir = ".")

$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false) } catch {}
$log = Join-Path $Dir 'musica_pc.log'
$ordenes = Join-Path $Dir 'musica_pc_orden.txt'
$portada = Join-Path $Dir 'musica_pc_portada.img'

function Log([string]$m) {
    try { Add-Content -LiteralPath $log -Value ((Get-Date -Format 'HH:mm:ss') + ' ' + $m) -Encoding UTF8 } catch {}
}

function Salida($o) {
    try {
        [Console]::Out.WriteLine(($o | ConvertTo-Json -Compress))
        [Console]::Out.Flush()
    } catch {
        exit 0   # Minecraft ya no escucha
    }
}

try {
    Add-Type -AssemblyName System.Runtime.WindowsRuntime
    $script:asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
        $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
    })[0]
    $null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
    $null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
    $null = [Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
    $null = [Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType = WindowsRuntime]
    # PowerShell no encuentra AsStreamForRead si se llama directo con un objeto de Windows: se llama por reflexion (como AsTask)
    $script:asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object {
        $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1
    } | Select-Object -First 1
    $T_MGR = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
    $T_PROPS = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
    $T_STREAM = [Windows.Storage.Streams.IRandomAccessStreamWithContentType]
} catch {
    Log ("no se pudo cargar: " + $_)
    Salida ([ordered]@{ ok = 0; error = "winrt" })
    exit 0
}

function Esperar($op, [Type]$t) {
    $task = $script:asTask.MakeGenericMethod($t).Invoke($null, @($op))
    if (-not $task.Wait(5000)) { throw 'tardo demasiado' }
    return $task.Result
}

function GuardarPortada($ref) {
    $st = Esperar ($ref.OpenReadAsync()) $T_STREAM
    try {
        $net = $script:asStream.Invoke($null, @($st))
        $ms = New-Object System.IO.MemoryStream
        $net.CopyTo($ms)
        $net.Dispose()
        [IO.File]::WriteAllBytes($portada, $ms.ToArray())
        return
    } catch {
        Log ("portada (stream): " + $_)
    }
    # otra forma: leer los bytes con DataReader
    $size = [uint32]$st.Size
    $dr = [Windows.Storage.Streams.DataReader]::new($st.GetInputStreamAt(0))
    $n = Esperar ($dr.LoadAsync($size)) ([uint32])
    $bytes = New-Object byte[] $n
    $dr.ReadBytes($bytes)
    [IO.File]::WriteAllBytes($portada, $bytes)
}

function Mandar($op) {
    # las ordenes devuelven IAsyncOperation<bool>; no hace falta esperar el resultado
    try { $null = Esperar $op ([bool]) } catch { Log ("orden: " + $_) }
}

try {
    $mgr = Esperar ($T_MGR::RequestAsync()) $T_MGR
} catch {
    Log ("sin controles multimedia: " + $_)
    Salida ([ordered]@{ ok = 0; error = "manager" })
    exit 0
}

function Elegir {
    # Spotify primero; si no esta, lo que Windows dice que suena ahora
    try {
        foreach ($s in $mgr.GetSessions()) {
            if ($s.SourceAppUserModelId -match 'Spotify') { return $s }
        }
    } catch {}
    return $mgr.GetCurrentSession()
}

# la ultima orden que ya estaba (de otra vez) no se repite
$ultimaOrden = ''
if (Test-Path -LiteralPath $ordenes) {
    try { $ultimaOrden = ([IO.File]::ReadAllText($ordenes)).Trim().Split(' ')[0] } catch {}
}

$ultimaClave = '*'
$nPortada = 0
$ultimo = ''
$ultimoEn = [DateTime]::MinValue
$vuelta = 0
Log 'listo'

while ($true) {
    $vuelta++
    if ($Padre -gt 0 -and ($vuelta % 10) -eq 0) {
        if (-not (Get-Process -Id $Padre -ErrorAction SilentlyContinue)) { exit 0 }
    }
    try {
        $s = Elegir
        # ordenes de Minecraft: "<numero> <orden> [ms]"
        if (Test-Path -LiteralPath $ordenes) {
            $txt = ''
            try { $txt = ([IO.File]::ReadAllText($ordenes)).Trim() } catch {}
            $partes = $txt.Split(' ')
            if ($partes.Length -ge 2 -and $partes[0] -ne $ultimaOrden) {
                $ultimaOrden = $partes[0]
                if ($null -ne $s) {
                    switch ($partes[1]) {
                        'pausa' { Mandar ($s.TryTogglePlayPauseAsync()) }
                        'siguiente' { Mandar ($s.TrySkipNextAsync()) }
                        'anterior' { Mandar ($s.TrySkipPreviousAsync()) }
                        'ir' { if ($partes.Length -ge 3) { Mandar ($s.TryChangePlaybackPositionAsync([long]$partes[2] * 10000)) } }
                    }
                }
            }
        }
        if ($null -eq $s) {
            $o = [ordered]@{ ok = 1; has = 0 }
        } else {
            $p = Esperar ($s.TryGetMediaPropertiesAsync()) $T_PROPS
            $tl = $s.GetTimelineProperties()
            $pb = $s.GetPlaybackInfo()
            $clave = [string]$s.SourceAppUserModelId + '|' + [string]$p.Title + '|' + [string]$p.Artist
            if ($clave -ne $ultimaClave) {
                $ultimaClave = $clave
                $nPortada++
                try {
                    if (Test-Path -LiteralPath $portada) {
                        Remove-Item -LiteralPath $portada -ErrorAction SilentlyContinue
                    }
                    if ($null -ne $p.Thumbnail) {
                        GuardarPortada $p.Thumbnail
                    }
                } catch {
                    Log ("portada: " + $_)
                }
            }
            $o = [ordered]@{
                ok = 1; has = 1
                app = [string]$s.SourceAppUserModelId
                title = [string]$p.Title
                artist = [string]$p.Artist
                album = [string]$p.AlbumTitle
                status = [int]$pb.PlaybackStatus
                pos = [long]$tl.Position.TotalMilliseconds
                dur = [long]($tl.EndTime.TotalMilliseconds - $tl.StartTime.TotalMilliseconds)
                upd = [long]$tl.LastUpdatedTime.ToUnixTimeMilliseconds()
                cover = $nPortada
            }
        }
        $json = ($o | ConvertTo-Json -Compress)
        $ahora = [DateTime]::UtcNow
        if ($json -ne $ultimo -or ($ahora - $ultimoEn).TotalSeconds -ge 2) {
            $ultimo = $json
            $ultimoEn = $ahora
            try {
                [Console]::Out.WriteLine($json)
                [Console]::Out.Flush()
            } catch {
                exit 0
            }
        }
    } catch {
        Log ("vuelta: " + $_)
        Salida ([ordered]@{ ok = 1; has = 0; error = "leer" })
        Start-Sleep -Seconds 2
    }
    Start-Sleep -Milliseconds 400
}
