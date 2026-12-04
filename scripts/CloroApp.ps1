[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidateSet('Configurar','Requisitos','Bases','Iniciar','Detener','Pruebas','Cobertura','Compilar','Firma','Verificar','Evidencias')]
    [string] $Accion,
    [ValidateSet('H2','MySQL')] [string] $Base = 'H2',
    [string] $Destino,
    [ValidateRange(1,65535)] [int] $PuertoControl = 8082,
    [switch] $HttpAcademico
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
$windowsHost = [Environment]::OSVersion.Platform -eq [PlatformID]::Win32NT
$gradle = if ($windowsHost) { '.\gradlew.bat' } else { './gradlew' }
$python = if ($windowsHost) { 'py' } else { 'python3' }
if (!$Destino) { $Destino = Join-Path $raiz 'build/entrega' }
$estado = Join-Path $raiz 'build/servicios'

function Ejecutar([string] $programa, [string[]] $argumentos) {
    & $programa @argumentos
    if ($LASTEXITCODE -ne 0) { throw "$programa devolvió código $LASTEXITCODE." }
}

function Usar-Sdk {
    if (!$env:ANDROID_HOME -and $windowsHost) {
        $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
    }
    if (!$env:ANDROID_HOME -or !(Test-Path $env:ANDROID_HOME)) { throw 'Define ANDROID_HOME con la ruta del SDK.' }
}

function Proceso-Registrado([string] $archivo) {
    if (!(Test-Path $archivo)) { return }
    $registro = Get-Content $archivo | ConvertFrom-Json
    $proceso = Get-Process -Id $registro.id -ErrorAction SilentlyContinue
    if ($proceso -and $proceso.StartTime.ToUniversalTime().Ticks -eq $registro.started) { $proceso }
}

function Iniciar-Servicio([string] $nombre, [int] $puerto, [int] $dbPort, [string] $password) {
    $pidFile = Join-Path $estado "$nombre.pid"
    if (Proceso-Registrado $pidFile) { throw "$nombre ya está iniciado por el script." }
    $puertoOcupado = $false
    $cliente = [System.Net.Sockets.TcpClient]::new()
    try {
        $cliente.Connect([System.Net.IPAddress]::Loopback, $puerto)
        $puertoOcupado = $true
    } catch [System.Net.Sockets.SocketException] {
    } finally { $cliente.Dispose() }
    if ($puertoOcupado) { throw "El puerto $puerto está en uso." }
    $env:SERVER_PORT = "$puerto"
    if ($Base -eq 'MySQL') {
        if (!$password) { throw "Falta la contraseña para $nombre." }
        $env:DB_URL = "jdbc:mysql://127.0.0.1:$dbPort/${nombre}?allowPublicKeyRetrieval=true&sslMode=DISABLED"
        $env:DB_USER = 'cloro'
        $env:DB_PASSWORD = $password
    } else {
        $env:DB_URL = "jdbc:h2:file:./data/$nombre;MODE=MySQL"
        $env:DB_USER = 'sa'
        $env:DB_PASSWORD = ''
    }
    $jar = "backend/$nombre/target/$nombre-2.2.0.jar"
    $proceso = Start-Process -FilePath 'java' -ArgumentList @('-jar', $jar) -WorkingDirectory $raiz -PassThru `
        -RedirectStandardOutput (Join-Path $estado "$nombre.log") `
        -RedirectStandardError (Join-Path $estado "$nombre.err")
    @{ id = $proceso.Id; started = $proceso.StartTime.ToUniversalTime().Ticks } |
        ConvertTo-Json | Set-Content $pidFile
    for ($i = 0; $i -lt 120; $i++) {
        if ($proceso.HasExited) { throw "$nombre finalizó. Revisa $estado/$nombre.log." }
        try {
            Invoke-RestMethod "http://127.0.0.1:$puerto/v3/api-docs" -TimeoutSec 2 | Out-Null
            return
        } catch { Start-Sleep -Milliseconds 500 }
    }
    throw "$nombre no respondió a OpenAPI. Revisa sus registros."
}

Push-Location $raiz
try {
    switch ($Accion) {
        'Configurar' {
            Usar-Sdk
            $sdkmanager = Join-Path $env:ANDROID_HOME ('cmdline-tools/latest/bin/sdkmanager' + $(if ($windowsHost) { '.bat' }))
            Ejecutar $sdkmanager @('platforms;android-36','build-tools;36.0.0','platform-tools')
        }
        'Requisitos' {
            Ejecutar 'java' @('-version')
            Ejecutar 'javac' @('-version')
            Ejecutar 'mvn' @('-version')
            Ejecutar $gradle @('--version')
            Usar-Sdk
            if (!(Test-Path (Join-Path $env:ANDROID_HOME 'platforms/android-36/android.jar'))) {
                throw 'Instala la plataforma Android 36.'
            }
            if ($Base -eq 'MySQL') { Ejecutar 'docker' @('compose','version') }
        }
        'Bases' {
            if ($Base -eq 'MySQL') {
                Ejecutar 'docker' @('compose','-f','backend/compose.yaml','up','-d','--wait')
            } else { New-Item -ItemType Directory -Path 'data' -Force | Out-Null }
        }
        'Iniciar' {
            Ejecutar 'mvn' @('-B','-f','backend/pom.xml','package')
            New-Item -ItemType Directory -Path $estado -Force | Out-Null
            $anterior = @{}
            foreach ($nombre in 'DB_URL','DB_USER','DB_PASSWORD','SERVER_PORT') {
                $anterior[$nombre] = [Environment]::GetEnvironmentVariable($nombre, 'Process')
            }
            try {
                Iniciar-Servicio 'identity' 8081 3307 $env:CLORO_IDENTITY_DB_PASSWORD
                Iniciar-Servicio 'control' $PuertoControl 3308 $env:CLORO_CONTROL_DB_PASSWORD
            } finally {
                foreach ($nombre in $anterior.Keys) {
                    [Environment]::SetEnvironmentVariable($nombre, $anterior[$nombre], 'Process')
                }
            }
        }
        'Detener' {
            foreach ($nombre in 'control','identity') {
                $archivo = Join-Path $estado "$nombre.pid"
                $proceso = Proceso-Registrado $archivo
                if ($proceso) {
                    Stop-Process -Id $proceso.Id
                    Wait-Process -InputObject $proceso -Timeout 15
                }
                if (Test-Path $archivo) { Remove-Item -LiteralPath $archivo }
            }
            if ($Base -eq 'MySQL') { Ejecutar 'docker' @('compose','-f','backend/compose.yaml','stop') }
        }
        'Pruebas' {
            Ejecutar 'mvn' @('-B','-f','backend/pom.xml','test')
            Ejecutar $gradle @(':app:testDebugUnitTest')
        }
        'Cobertura' { Ejecutar $gradle @(':app:createDebugUnitTestCoverageReport') }
        'Compilar' { Ejecutar $gradle @(':app:assembleDebug') }
        'Firma' {
            Usar-Sdk
            foreach ($variable in 'CLORO_KEYSTORE','CLORO_STORE_PASSWORD','CLORO_KEY_PASSWORD') {
                if (![Environment]::GetEnvironmentVariable($variable)) { throw "Define $variable." }
            }
            $argumentos = @(':app:assembleRelease')
            if ($HttpAcademico) { $argumentos += '-PcloroAcademicHttp=true' }
            Ejecutar $gradle $argumentos
            $apk = 'app/build/outputs/apk/release/app-release.apk'
            $signer = Join-Path $env:ANDROID_HOME ('build-tools/36.0.0/apksigner' + $(if ($windowsHost) { '.bat' }))
            Ejecutar $signer @('verify','--verbose','--print-certs',$apk)
            New-Item -ItemType Directory -Force -Path $Destino | Out-Null
            Copy-Item -LiteralPath $apk -Destination (Join-Path $Destino 'CloroApp-2.2.apk')
        }
        'Verificar' { Ejecutar $python @('scripts/verificar_api.py', '--control', "http://127.0.0.1:$PuertoControl") }
        'Evidencias' {
            $informes = 'app/build/test-results/testDebugUnitTest'
            if (Test-Path $informes) {
                New-Item -ItemType Directory -Path (Join-Path $Destino 'junit-android') -Force | Out-Null
                Get-ChildItem $informes -Filter 'TEST-*.xml' | Copy-Item -Destination (Join-Path $Destino 'junit-android')
            }
            New-Item -ItemType Directory -Path $Destino -Force | Out-Null
            Ejecutar $python @('scripts/verificar_api.py', '--control', "http://127.0.0.1:$PuertoControl", '--output', (Join-Path $Destino 'api.txt'))
            $cobertura = 'app/build/reports/coverage/test/debug/report.xml'
            if (Test-Path $cobertura) {
                Ejecutar $python @('scripts/resumir_cobertura.py', $cobertura) |
                    Out-File (Join-Path $Destino 'cobertura.txt')
            }
            & git status --short --branch | Out-File (Join-Path $Destino 'git-status.txt')
            & git log --all --format='%h %ad %an %s' --date=short | Out-File (Join-Path $Destino 'git-log.txt')
        }
    }
} finally { Pop-Location }
