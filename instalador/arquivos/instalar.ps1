# Instala a tela nova no projetor HY320. Use pelo INSTALAR.bat, com dois cliques.
# -SoTestar: faz tudo, menos mudar alguma coisa no projetor.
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

function Anota([string]$chave, [string]$valor) {
    if ($SoTestar) { return }
    if ((Test-Path $Anotado) -and (Select-String -Path $Anotado -SimpleMatch "$chave=" -Quiet)) { return }
    Add-Content -Path $Anotado -Value "$chave=$valor" -Encoding UTF8
}

Diz "`n  hyOS LAUNCHER, A TELA NOVA DO PROJETOR HY320" 'Cyan'
Diz '  Gratuita, e dá para voltar atrás com o DESFAZER.bat.' 'Cyan'
$script:Adb = Acha-Adb
Conecta

if ((No 'getprop ro.build.version.sdk') -ne '30') {
    Diz 'Este programa foi testado só no HY320 com Android 11. O seu é diferente.' 'Yellow'
    if (-not (Sim 'Quer tentar mesmo assim?')) { Para 'Saí sem mudar nada.' }
}
if (-not (Sim "`nPosso instalar a tela nova neste projetor?")) { Para 'Tudo bem. Nada foi mudado.' }

# A tela de agora é anotada ANTES de instalar: depois, o Android esquece qual era e
# responde "android/...", a janela de escolher aplicativo, que não serve para voltar
$antes = ((No 'cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN') -split "`n")[-1].Trim()
if ($antes -match '/' -and $antes -notmatch '^android/' -and $antes -notmatch [regex]::Escape($Pacote)) { Anota 'tela' $antes }

Diz "`n1 de 3: instalando..."
$apk = Join-Path $Aqui 'tela-nova.apk'
if (-not (Test-Path $apk)) { Para 'Falta o arquivo tela-nova.apk. Descompacte o zip inteiro e tente de novo.' }
if ($SoTestar) { Diz '   [teste] install tela-nova.apk' 'DarkGray' } else {
    $saida = (& $script:Adb -s $script:Alvo install -r $apk 2>&1) | Out-String
    if ($saida -notmatch 'Success') { Para "O projetor recusou a instalação. A tela antiga continua lá.`n$saida" }
}
Muda "pm grant $Pacote android.permission.READ_EXTERNAL_STORAGE"
Muda "pm grant $Pacote android.permission.WRITE_SECURE_SETTINGS"
Muda "appops set $Pacote SYSTEM_ALERT_WINDOW allow"

Diz '2 de 3: escolhendo como tela inicial...'
Muda "cmd package set-home-activity $Tela"

Diz '3 de 3: dois ajustes que ajudam o HY320.'
$reiniciar = $false
$som = No 'settings get system sound_effects_enabled'
if ($som -ne '0' -and (Sim 'Desligar o barulhinho das teclas? Deixa o controle mais leve')) {
    Anota 'som' $som; Muda 'settings put system sound_effects_enabled 0'
}
if ((No 'getprop persist.sys.usb0device') -eq '1' -and (Sim 'Corrigir a entrada USB, para o pendrive funcionar?')) {
    Anota 'usb' '1'; Muda 'setprop persist.sys.usb0device 0'; $reiniciar = $true
}
Muda 'input keyevent KEYCODE_HOME'

Diz "`nPRONTO! Olhe para a parede." 'Green'
Diz 'A tela antiga continua no projetor, sem uso. Não desative nem apague ela.'
if ($reiniciar -and (Sim 'O pendrive só funciona depois de reiniciar. Reiniciar agora?')) { Muda 'reboot' }
Diz "`nÚLTIMO PASSO: no projetor, volte nas Opções de Desenvolvedor e troque a Depuração USB para 'Fechar'." 'Yellow'
Diz 'Guarde esta pasta: o DESFAZER.bat usa o que foi anotado aqui.'
[void](Read-Host "`nAperte Enter para fechar")
