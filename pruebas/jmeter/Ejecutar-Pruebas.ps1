# ==============================================================================
# Pruebas de la API de Rupi con Apache JMeter (funcionales CP-01 a CP-23 y carga)
# ==============================================================================
# Compatible con Windows PowerShell 5.1 y PowerShell 7+.
# Requiere la API de Spring Boot corriendo (por defecto http://localhost:8081) y Apache JMeter 5.6.3.
#
#   ./pruebas/jmeter/Ejecutar-Pruebas.ps1
#   ./pruebas/jmeter/Ejecutar-Pruebas.ps1 -Usuarios 5 -Vueltas 50 -MaxMs 1500
#   ./pruebas/jmeter/Ejecutar-Pruebas.ps1 -JMeter 'C:\apache-jmeter-5.6.3\bin\jmeter.bat'

param(
    [string]$ApiHost = 'localhost',
    [int]$Puerto = 8081,
    [string]$Origen = 'http://localhost:5173',
    [string]$Usuario = 'estudiante.demo',
    [string]$Clave = '123456',
    [int]$Usuarios = 5,
    [int]$Rampa = 5,
    [int]$Vueltas = 20,
    [int]$MaxMs = 2000,
    [string]$JMeter = ''
)

$ErrorActionPreference = 'Stop'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path

function Find-JMeter {
    if ($JMeter -ne '') { return $JMeter }
    # En Windows se usa jmeter.bat; en Linux o macOS (PowerShell 7) el script bin/jmeter.
    $enWindows = ($env:OS -eq 'Windows_NT')
    $nombre = if ($enWindows) { 'jmeter.bat' } else { 'jmeter' }
    $carpetas = @()
    if ($env:JMETER_HOME) { $carpetas += $env:JMETER_HOME }
    $carpetas += (Join-Path $HOME 'apache-jmeter-5.6.3')
    if ($enWindows) { $carpetas += 'C:\apache-jmeter-5.6.3' }
    foreach ($carpeta in $carpetas) {
        $candidato = Join-Path (Join-Path $carpeta 'bin') $nombre
        if (Test-Path $candidato) { return $candidato }
    }
    $cmd = Get-Command $nombre -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw 'No se encontro JMeter. Instala Apache JMeter 5.6.3 y define JMETER_HOME o usa -JMeter <ruta a jmeter.bat>.'
}

$cuentas = Import-Csv (Join-Path $dir 'usuarios.csv')
if ($Usuarios -gt @($cuentas).Count) {
    throw "Hay $(@($cuentas).Count) cuentas en usuarios.csv y pediste $Usuarios usuarios virtuales. Rupi permite una sola sesion por cuenta: agrega cuentas al CSV o baja -Usuarios."
}

try {
    Invoke-WebRequest -Uri "http://${ApiHost}:${Puerto}/api/v1/auth/options" -UseBasicParsing -TimeoutSec 5 | Out-Null
} catch {
    if (-not $_.Exception.Response) { throw "La API no responde en http://${ApiHost}:${Puerto}. Inicia Rupi antes de las pruebas." }
}

$jmeterExe = Find-JMeter
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$out = Join-Path $dir (Join-Path 'resultados' $stamp)
New-Item -ItemType Directory -Force -Path $out | Out-Null

Write-Host "JMeter: $jmeterExe"
Write-Host "Resultados: $out"
& $jmeterExe -n -t (Join-Path $dir 'rupi-api.jmx') `
    -l (Join-Path $out 'resultados.jtl') -j (Join-Path $out 'jmeter.log') `
    -e -o (Join-Path $out 'reporte-html') `
    "-Jhost=$ApiHost" "-Jport=$Puerto" "-Jorigin=$Origen" "-Jusuario=$Usuario" "-Jclave=$Clave" `
    "-Jusuarios=$Usuarios" "-Jrampa=$Rampa" "-Jvueltas=$Vueltas" "-Jmaxms=$MaxMs"
if ($LASTEXITCODE -ne 0) { throw "JMeter termino con codigo $LASTEXITCODE. Revisa $(Join-Path $out 'jmeter.log')" }

$filas = Import-Csv (Join-Path $out 'resultados.jtl')
$funcionales = @($filas | Where-Object { $_.label -like 'CP-*' })
$carga = @($filas | Where-Object { $_.label -like 'CARGA*' })

Write-Host ''
Write-Host '=== Pruebas funcionales ==='
foreach ($fila in $funcionales) {
    if ($fila.success -eq 'true') {
        Write-Host " [PASS] $($fila.label)" -ForegroundColor Green
    } else {
        Write-Host " [FAIL] $($fila.label) - HTTP $($fila.responseCode): $($fila.failureMessage)" -ForegroundColor Red
    }
}

Write-Host ''
Write-Host '=== Prueba de carga ==='
$fallosCarga = 0
foreach ($grupo in ($carga | Group-Object label)) {
    $tiempos = @($grupo.Group | ForEach-Object { [int]$_.elapsed } | Sort-Object)
    $errores = @($grupo.Group | Where-Object { $_.success -ne 'true' }).Count
    $fallosCarga += $errores
    $promedio = [math]::Round(($tiempos | Measure-Object -Average).Average)
    $p90 = $tiempos[[math]::Max(0, [math]::Ceiling($tiempos.Count * 0.9) - 1)]
    Write-Host (' {0,-30} peticiones={1,4} errores={2} promedio={3} ms p90={4} ms max={5} ms' -f $grupo.Name, $tiempos.Count, $errores, $promedio, $p90, $tiempos[-1])
}

$fallosFuncionales = @($funcionales | Where-Object { $_.success -ne 'true' }).Count
$aprobadas = $funcionales.Count - $fallosFuncionales
Write-Host ''
Write-Host "Funcionales: $aprobadas de $($funcionales.Count) aprobadas. Carga: $($carga.Count) peticiones, $fallosCarga con error."
Write-Host "Reporte HTML: $(Join-Path (Join-Path $out 'reporte-html') 'index.html')"
if ($fallosFuncionales -gt 0 -or $fallosCarga -gt 0) { exit 1 }
