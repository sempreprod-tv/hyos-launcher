# Volta o projetor para a tela que ele usava antes. Use pelo DESFAZER.bat. Ligue antes a Depuração USB.
param([switch]$SoTestar)

$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'
$Aqui = Split-Path -Parent $MyInvocation.MyCommand.Path
$Pacote = 'tv.sempreprod.launcher'
$Tela = "$Pacote/dev.hy320.launcher.MainActivity"
$Anotado = Join-Path $Aqui 'valores-de-antes.txt'

function Diz($t, $cor = 'White') { Write-Host $t -ForegroundColor $cor }
function Sim($pergunta) { return (Read-Host "$pergunta (S = sim, N = não)") -match '^\s*[sSyY]' }
function Para($t) { Diz "`n$t" 'Red'; [void](Read-Host "`nAperte Enter para fechar"); exit 3 }
function No([string]$comando) { return ((& $script:Adb -s $script:Alvo shell -n $comando 2>$null) | Out-String).Trim() }
function Muda([string]$comando) { if ($SoTestar) { Diz "   [teste] $comando" 'DarkGray' } else { [void](No $comando) } }

# 1. Programa do Google que conversa com o projetor (ADB)
function Acha-Adb {
    $junto = Join-Path $Aqui 'platform-tools\adb.exe'
    if (Test-Path $junto) { return $junto }
    $pc = Get-Command adb.exe -ErrorAction SilentlyContinue
    if ($pc) { return $pc.Source }
    Diz 'Falta um programa gratuito do Google, o Platform Tools (uns 8 MB).'
    Diz 'Termos de uso: https://developer.android.com/studio/terms' 'DarkGray'
    if (-not (Sim 'Você aceita os termos e quer baixar agora, direto do Google?')) { Para 'Sem ele não dá para continuar. Nada foi mudado.' }
    $zip = Join-Path $Aqui 'platform-tools.zip'
    try {
        [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
        Invoke-WebRequest 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip -UseBasicParsing -ErrorAction Stop
        Expand-Archive $zip -DestinationPath $Aqui -Force -ErrorAction Stop
        Remove-Item $zip -Confirm:$false
    } catch { Para 'Não consegui baixar. Confira a internet e tente de novo. Nada foi mudado.' }
    return $junto
}

# 2. Procura o projetor na rede de casa: quem atende na porta da depuração
function Acha-Projetor {
    $achados = @()
    $meus = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -match '^(192\.168|10|172\.(1[6-9]|2\d|3[01]))\.' -and $_.AddressState -eq 'Preferred' }
    foreach ($meu in $meus) {
        $base = $meu.IPAddress -replace '\.\d+$', ''
        $tentativas = foreach ($n in 1..254) {
            $c = New-Object Net.Sockets.TcpClient
            [pscustomobject]@{ Ip = "$base.$n"; C = $c; T = $c.ConnectAsync("$base.$n", 5555) }
        }
        Start-Sleep -Milliseconds 1800
        foreach ($t in $tentativas) {
            if ($t.T.Status -eq 'RanToCompletion' -and $t.C.Connected) { $achados += $t.Ip }
            $t.C.Close()
        }
    }
    return @($achados | Select-Object -Unique)
}

function Conecta {
    Diz "`nProcurando o projetor na sua rede..."
    $ip = $null
    foreach ($candidato in (Acha-Projetor)) {
        $script:Alvo = "${candidato}:5555"
        [void](& $script:Adb connect $script:Alvo 2>&1)
        Diz 'Achei um aparelho. Se aparecer "Permitir depuração" na parede, marque "Sempre" e escolha Permitir.' 'Yellow'
        if (Espera) {
            $modelo = No 'getprop ro.product.model'
            if ($modelo -match 'HY3') { $ip = $candidato; break }
            if (Sim "O aparelho se chama '$modelo'. É o seu projetor?") { $ip = $candidato; break }
        }
        [void](& $script:Adb disconnect $script:Alvo 2>&1)
    }
    if (-not $ip) {
        Diz 'Não achei sozinho. Confira se o computador e o projetor estão no mesmo Wi-Fi e se a Depuração USB está ligada.' 'Yellow'
        $ip = (Read-Host 'Digite o IP do projetor (Configurações > Rede > sua rede), ou só Enter para sair').Trim()
        if ($ip -notmatch '^\d{1,3}(\.\d{1,3}){3}$') { Para 'Saí sem mudar nada.' }
        $script:Alvo = "${ip}:5555"
        [void](& $script:Adb connect $script:Alvo 2>&1)
        if (-not (Espera)) { Para 'Não consegui falar com o projetor. Nada foi mudado.' }
    }
    Diz "Conectado: $(No 'getprop ro.product.model'), Android $(No 'getprop ro.build.version.release')" 'Green'
}
function Espera {
    foreach ($i in 1..40) {
        if (((& $script:Adb -s $script:Alvo get-state 2>$null) | Out-String).Trim() -eq 'device') { return $true }
        Start-Sleep -Seconds 1
    }
    return $false
}

Diz "`n  VOLTAR PARA A TELA ANTIGA DO HY320" 'Cyan'
$script:Adb = Acha-Adb
Conecta
$DeFabrica = 'com.htc.htclauncherhighenglishd08/com.htc.activity.HomeActivity'
$valor = @{ tela = $DeFabrica }
if (Test-Path $Anotado) { foreach ($l in Get-Content $Anotado -Encoding UTF8) { if ($l -match '^(\w+)=(.+)$') { $valor[$Matches[1]] = $Matches[2].Trim() } } }
# Anotação que não serve (a janela de escolher aplicativo, ou uma tela já apagada): vai para a de fábrica
if ($valor.tela -match '^android/' -or (No "pm path $($valor.tela -replace '/.*$', '')") -notmatch 'package:') { $valor.tela = $DeFabrica }
$dono = $valor.tela -replace '/.*$', ''
if ((No "pm path $dono") -notmatch 'package:') { Para "Não achei a tela antiga ($dono) neste projetor. Parei para você não ficar sem nenhuma. Nada foi mudado." }
if (-not (Sim "`nPosso remover a tela nova e voltar para a antiga?")) { Para 'Tudo bem. Nada foi mudado.' }

# A antiga volta a valer e é conferida ANTES de a nova sair
Muda "pm enable $dono"
Muda "cmd package set-home-activity $($valor.tela)"
if (-not $SoTestar -and (No 'cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN') -notmatch [regex]::Escape($dono)) {
    Para 'A tela antiga não voltou a ser a principal, então deixei a nova no lugar.'
}
$filtro = "$Pacote/dev.hy320.launcher.KeyFilterService"
$ligados = No 'settings get secure enabled_accessibility_services'
if ($ligados -match [regex]::Escape($filtro)) {
    $resto = (($ligados -split ':') | Where-Object { $_ -and $_ -ne $filtro }) -join ':'
    if ($resto) { Muda "settings put secure enabled_accessibility_services $resto" }
    else { Muda 'settings delete secure enabled_accessibility_services'; Muda 'settings put secure accessibility_enabled 0' }
}
if ($SoTestar) { Diz "   [teste] uninstall $Pacote" 'DarkGray' } else { [void](& $script:Adb -s $script:Alvo uninstall $Pacote 2>&1) }
if ($valor.som) { Muda "settings put system sound_effects_enabled $($valor.som)" }
if ($valor.usb -and (Sim 'Voltar também a entrada USB ao modo de fábrica? O pendrive pode parar de funcionar')) { Muda 'setprop persist.sys.usb0device 1' }
Muda 'input keyevent KEYCODE_HOME'
if ($SoTestar) { Diz "`nTeste terminado. Nada foi mudado." 'Green'; exit 0 }
Diz "`nPronto, voltou como era. Desligue a Depuração USB no projetor." 'Green'
[void](Read-Host "`nAperte Enter para fechar")
