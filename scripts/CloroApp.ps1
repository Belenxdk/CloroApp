[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidateSet('Configurar','Requisitos','Bases','Iniciar','Detener','Pruebas','Cobertura','Compilar','Firma','Verificar','Evidencias')]
    [string] $Accion,
    [ValidateSet('H2','MySQL')] [string] $Base = 'H2',
    [string] $Destino,
    [ValidateRange(1,65535)] [int] $PuertoControl = $(if ($env:CLORO_CONTROL_PORT) { $env:CLORO_CONTROL_PORT } else { 8082 }),
    [ValidateRange(1,65535)] [int] $PuertoIdentity = $(if ($env:CLORO_IDENTITY_PORT) { $env:CLORO_IDENTITY_PORT } else { 8081 }),
    [switch] $ClaveLocal,
    [switch] $HttpAcademico
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
$windowsHost = [Environment]::OSVersion.Platform -eq [PlatformID]::Win32NT
$gradle = if ($windowsHost) { '.\gradlew.bat' } else { './gradlew' }
$python = if ($windowsHost) { 'py' } else { 'python3' }
if (!$Destino) { $Destino = Join-Path $raiz 'build/entrega' }
$estado = Join-Path $raiz 'build/servicios'
$maven = 'mvn'
if (!(Get-Command mvn -ErrorAction SilentlyContinue) -and $windowsHost) {
    $instalado = Get-ChildItem "$HOME/.m2/wrapper/dists" -Filter mvn.cmd -File -Recurse -ErrorAction SilentlyContinue |
        Where-Object FullName -Match 'apache-maven-3[.]9[.]' |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($instalado) { $maven = $instalado.FullName }
}
if ($windowsHost -and !(Get-Command py -ErrorAction SilentlyContinue)) { $python = 'python' }

function Comprobar-Java {
    if (!(Get-Command javac -ErrorAction SilentlyContinue) -or !(Get-Command java -ErrorAction SilentlyContinue)) {
        throw 'Instala JDK 21 y agrega su directorio bin a PATH.'
    }
    $version = & javac -version
    if ($LASTEXITCODE -ne 0 -or $version -notmatch '^javac 21(\.|$)') { throw "Se necesita JDK 21. Encontrado $version." }
    if ($windowsHost -and $env:JAVA_HOME -and !(Test-Path "$env:JAVA_HOME/bin/javac.exe")) { throw 'Corrige JAVA_HOME.' }
}

function Comprobar-Puertos {
    if ($PuertoIdentity -eq $PuertoControl) { throw 'Usa puertos distintos para Identity y Control.' }
    $activos = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    $ocupados = @($activos.Port | Where-Object { $_ -in $PuertoIdentity,$PuertoControl } | Sort-Object -Unique)
    if ($ocupados.Count) { throw "Puertos ocupados ($ocupados). Cambia -PuertoIdentity y -PuertoControl o CLORO_IDENTITY_PORT y CLORO_CONTROL_PORT." }
}

function Comprobar-Bases {
    if ($Base -eq 'MySQL') {
        foreach ($port in 3307,3308) {
            $socket = [Net.Sockets.TcpClient]::new()
            try { $socket.Connect('127.0.0.1', $port) }
            catch { throw "MySQL no responde en $port. Ejecuta Bases -Base MySQL y revisa Docker." }
            finally { $socket.Dispose() }
        }
        if (!$env:CLORO_IDENTITY_DB_PASSWORD -or !$env:CLORO_CONTROL_DB_PASSWORD) {
            throw 'Define CLORO_IDENTITY_DB_PASSWORD y CLORO_CONTROL_DB_PASSWORD para las dos bases.'
        }
    } else { New-Item -ItemType Directory -Path 'data' -Force | Out-Null }
}

function Ejecutar([string] $programa, [string[]] $argumentos) {
    if (!(Get-Command $programa -ErrorAction SilentlyContinue)) {
        throw "Falta $programa. Revisa PATH, Maven 3.9+, gradlew.bat o las herramientas del SDK."
    }
    # PowerShell 5 convierte avisos de stderr en errores si se redirige la salida.
    $ErrorActionPreference = 'Continue'
    & $programa @argumentos
    $ErrorActionPreference = 'Stop'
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
    # Mantener el ejecutable en uso separado de target permite repetir mvn verify en Windows.
    $jar = "build/servicios/$nombre.jar"
    Copy-Item -LiteralPath "backend/$nombre/target/$nombre-2.2.0.jar" -Destination $jar
    $opciones = @{}
    if ($windowsHost) { $opciones.WindowStyle = 'Hidden' }
    $proceso = Start-Process @opciones -FilePath 'java' -ArgumentList @('-jar', $jar) -WorkingDirectory $raiz -PassThru `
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
    if ($Accion -in 'Requisitos','Iniciar','Pruebas','Compilar','Firma','Cobertura') { Comprobar-Java }
    switch ($Accion) {
        'Configurar' {
            Usar-Sdk
            $sdkmanager = Join-Path $env:ANDROID_HOME ('cmdline-tools/latest/bin/sdkmanager' + $(if ($windowsHost) { '.bat' }))
            Ejecutar $sdkmanager @('platforms;android-36','build-tools;36.0.0','platform-tools')
        }
        'Requisitos' {
            Ejecutar 'java' @('-version')
            Ejecutar 'javac' @('-version')
            Ejecutar $maven @('-version')
            Ejecutar $gradle @('--version')
            Usar-Sdk
            if (!(Test-Path (Join-Path $env:ANDROID_HOME 'platforms/android-36/android.jar'))) {
                throw 'Instala la plataforma Android 36.'
            }
            if (!(Test-Path './gradle/wrapper/gradle-wrapper.jar')) { throw 'Falta gradle-wrapper.jar.' }
            if (!(Test-Path "$env:ANDROID_HOME/build-tools/36.0.0")) { throw 'Instala Build Tools 36.0.0.' }
            Ejecutar "$env:ANDROID_HOME/platform-tools/adb" @('devices')
            Ejecutar $python @('--version')
            Comprobar-Puertos
            if ($Base -eq 'MySQL') { Ejecutar 'docker' @('compose','version') }
        }
        'Bases' {
            if ($Base -eq 'MySQL') {
                Ejecutar 'docker' @('compose','-f','backend/compose.yaml','up','-d','--wait')
            } else { New-Item -ItemType Directory -Path 'data' -Force | Out-Null }
        }
        'Iniciar' {
            Comprobar-Puertos
            Comprobar-Bases
            if (!$env:CLORO_ADMIN_PASSWORD) { Write-Warning 'Sin CLORO_ADMIN_PASSWORD no se creará el administrador inicial.' }
            if (!$env:CLORO_DEMO_PASSWORD -or $env:CLORO_SEED -ne 'true') { Write-Warning 'Semillas de laboratorio incompletas. En bases nuevas faltarán cuentas o puntos.' }
            Ejecutar $maven @('-B','-f','backend/pom.xml','package')
            New-Item -ItemType Directory -Path $estado -Force | Out-Null
            $inicio = Get-Date
            $anterior = @{}
            foreach ($nombre in 'DB_URL','DB_USER','DB_PASSWORD','SERVER_PORT','IDENTITY_URL') {
                $anterior[$nombre] = [Environment]::GetEnvironmentVariable($nombre, 'Process')
            }
            try {
                $env:IDENTITY_URL = "http://127.0.0.1:$PuertoIdentity"
                Iniciar-Servicio 'identity' $PuertoIdentity 3307 $env:CLORO_IDENTITY_DB_PASSWORD
                Iniciar-Servicio 'control' $PuertoControl 3308 $env:CLORO_CONTROL_DB_PASSWORD
                Write-Host "Identity $env:IDENTITY_URL y Control http://127.0.0.1:$PuertoControl activos."
            } catch {
                foreach ($nombre in 'control','identity') {
                    $p = Proceso-Registrado (Join-Path $estado "$nombre.pid")
                    if ($p -and $p.StartTime -ge $inicio) { Stop-Process -Id $p.Id }
                }
                throw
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
            Ejecutar $maven @('-B','-f','backend/pom.xml','test')
            Ejecutar $gradle @(':app:testDebugUnitTest')
        }
        'Cobertura' { Ejecutar $gradle @(':app:createDebugUnitTestCoverageReport') }
        'Compilar' { Ejecutar $gradle @(':app:assembleDebug') }
        'Firma' {
            Usar-Sdk
            $firmaAnterior = @{}
            if ($ClaveLocal) {
                foreach ($var in 'CLORO_KEYSTORE','CLORO_STORE_PASSWORD','CLORO_KEY_ALIAS','CLORO_KEY_PASSWORD') {
                    $firmaAnterior[$var] = [Environment]::GetEnvironmentVariable($var, 'Process')
                }
            }
            try {
                if ($ClaveLocal) { . (Join-Path $PSScriptRoot 'ClaveAcademica.ps1') }
                foreach ($variable in 'CLORO_KEYSTORE','CLORO_STORE_PASSWORD','CLORO_KEY_PASSWORD') {
                    if (![Environment]::GetEnvironmentVariable($variable)) { throw "Define $variable." }
                }
                if (!(Test-Path -LiteralPath $env:CLORO_KEYSTORE -PathType Leaf)) { throw 'No se encontró el JKS.' }
                $argumentos = @('--no-configuration-cache',':app:assembleRelease')
                if ($HttpAcademico) { $argumentos += '-PcloroAcademicHttp=true' }
                Ejecutar $gradle $argumentos
                $apk = 'app/build/outputs/apk/release/app-release.apk'
                $signer = Join-Path $env:ANDROID_HOME ('build-tools/36.0.0/apksigner' + $(if ($windowsHost) { '.bat' }))
                Ejecutar $signer @('verify','--verbose','--print-certs',$apk)
                $align = Join-Path $env:ANDROID_HOME ('build-tools/36.0.0/zipalign' + $(if ($windowsHost) { '.exe' }))
                Ejecutar $align @('-c','-v','4',$apk) | Select-Object -Last 1
                New-Item -ItemType Directory -Force -Path $Destino | Out-Null
                $nombreApk = if ($HttpAcademico) { 'CloroApp-2.2-academica.apk' } else { 'CloroApp-2.2.apk' }
                $entrega = Join-Path $Destino $nombreApk
                Copy-Item -LiteralPath $apk -Destination $entrega
                Get-FileHash -LiteralPath $entrega -Algorithm SHA256
            } finally {
                foreach ($var in $firmaAnterior.Keys) {
                    [Environment]::SetEnvironmentVariable($var, $firmaAnterior[$var], 'Process')
                }
            }
        }
        'Verificar' { Ejecutar $python @('scripts/verificar_api.py', '--identity', "http://127.0.0.1:$PuertoIdentity", '--control', "http://127.0.0.1:$PuertoControl") }
        'Evidencias' {
            $informes = 'app/build/test-results/testDebugUnitTest'
            if (Test-Path $informes) {
                New-Item -ItemType Directory -Path (Join-Path $Destino 'junit-android') -Force | Out-Null
                Get-ChildItem $informes -Filter 'TEST-*.xml' | Copy-Item -Destination (Join-Path $Destino 'junit-android')
            }
            New-Item -ItemType Directory -Path $Destino -Force | Out-Null
            Ejecutar $python @('scripts/verificar_api.py', '--identity', "http://127.0.0.1:$PuertoIdentity", '--control', "http://127.0.0.1:$PuertoControl", '--output', (Join-Path $Destino 'api.txt'))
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
