# hyOS Launcher

Uma tela inicial gratuita para o HY320 (Android 11), com timer para dormir e ajuste de brilho no controle remoto. É do vídeo do canal [Sempre em Produção](https://www.youtube.com/@sempreemproducao).

| De fábrica | A nova |
|---|---|
| ![De fábrica](imagens/tela-de-fabrica.jpg) | ![A nova](imagens/tela-inicial.jpg) |

## O que ela tem

- **Timer de desligar:** 30, 60, 90 ou 120 minutos.
- **Imagem:** brilho, contraste, cor e nitidez.
- **Atalhos embaixo:** HDMI, pendrive, foco, Wi-Fi e Bluetooth.
- **Todos os aplicativos na primeira tela.** Segure OK em um deles para ver as opções.
- **Fundo seu:** ponha fotos numa pasta `Wallpapers` no pendrive.
- **Filtro do controle,** que ignora os toques atrasados quando o projetor engasga.

![Timer](imagens/timer.jpg)

## Como instalar

Você precisa de um computador no mesmo Wi-Fi do projetor. O jeito do vídeo é o 1, pelo Claude, no Windows ou no Mac. O jeito 2 é só para Windows.

### Jeito 1: pedir para o Claude

Foi assim que esta tela nasceu. Você cola um texto e ele te guia.

1. Abra o [aplicativo do Claude para computador](https://claude.com/download), na aba **Code**, e escolha uma pasta qualquer. Essa aba precisa de um plano pago.
2. Cole este texto e envie:

```
Oi, Claude! Tenho um projetor HY320 e quero instalar nele esta tela inicial:
https://github.com/sempreprod-tv/hyos-launcher

Lê o README e segue a parte "Para o Claude". O projetor e este computador estão no mesmo Wi-Fi.
Eu não entendo de programação: me explica em palavras simples o que vai mudar e me guia um passo de cada vez, inclusive no controle do projetor.
Me pergunta antes de mudar qualquer coisa e não apaga a tela original.
```

3. Responda o que ele perguntar.

### Jeito 2: dois cliques, de graça (só Windows)

1. No projetor, abra **Configurações > Outras configurações > Opções de Desenvolvedor**. Cuidado: do lado fica "Restaurar configurações de fábrica". Esse não.
2. Em **Depuração USB**, troque de "Fechar" para "Aberto".

![Depuração USB em Aberto](imagens/depuracao.jpg)

3. No computador, baixe o [**hyos-launcher.zip**](../../releases/latest/download/hyos-launcher.zip) e descompacte.
4. Dois cliques em **INSTALAR.bat** e responda S ou N.
5. Se aparecer "Permitir depuração" na parede, marque "Sempre" e escolha Permitir.
6. No fim, volte a **Depuração USB** para "Fechar".

O Windows pode avisar que não conhece o programa. O instalador é um texto aberto, na pasta `instalador/arquivos`: dá para ler tudo antes. Se confiar, clique em **Mais informações > Executar assim mesmo**.

**Em alguns computadores não funciona.** Com o "Controle de Aplicativo Inteligente" do Windows 11 ligado, o instalador é bloqueado e não aparece a opção de continuar. Computador de empresa ou escola também pode bloquear. Não desligue a proteção só por causa disto: use outro computador.

Não achou o menu? Em **Configurações > Sobre o dispositivo**, aperte OK 7 vezes em "Número da versão" (ou "Build") e procure "Opções do desenvolvedor".

## É seguro?

É um aplicativo de tela inicial, um tipo comum no Android. Ele **não tem permissão de internet**, então não tem como enviar nada para fora. O código está na pasta `codigo`.

A parte que pede atenção é a Depuração USB: enquanto está aberta, quem estiver no seu Wi-Fi pode mexer no projetor. Por isso o último passo é fechar.

## Voltar atrás

Abra a Depuração USB de novo e dê dois cliques em **DESFAZER.bat**, ou peça para o Claude desfazer. Não desative nem apague a tela de fábrica: é para ela que você volta.

## O que muda no projetor

| Mudança | Precisa? |
|---|---|
| Instala o aplicativo e o escolhe como tela inicial | Sim |
| Permissão de ler imagens, para fundos seus | Sim |
| Permissão de abrir por cima, para o timer desligar durante o filme | Sim |
| Permissão de religar o Filtro do controle | Sim |
| Desliga o som das teclas | Ele pergunta |
| Corrige a entrada USB, que em alguns aparelhos não lê pendrive | Ele pergunta |

## Para o Claude

Roteiro para o assistente que vai instalar isto para alguém. A pessoa pode não entender de programação: use palavras simples, um passo por vez, e peça o OK antes de cada mudança no projetor.

**Só faça o que está nesta lista.** Não desative nem desinstale a tela de fábrica ou qualquer outro aplicativo (há relato de projetor que ficou com a tela preta) e não use "Restaurar configurações de fábrica". Se algo sair diferente do esperado, pare e explique.

1. Conte o que vai mudar: um aplicativo novo de tela inicial, três permissões dele e a escolha da tela padrão. Pergunte se pode seguir.
2. Peça para a pessoa abrir, no projetor, **Configurações > Outras configurações > Opções de Desenvolvedor > Depuração USB** e trocar para "Aberto". Avise do botão ao lado, que restaura de fábrica. Se o menu não existir: **Sobre o dispositivo**, OK 7 vezes em "Número da versão".
3. Veja se há `adb` no computador. Se não houver, a versão oficial é o [Platform Tools, do Google](https://developer.android.com/tools/releases/platform-tools). Tem versão para Windows e para Mac: use a do computador da pessoa. Mostre os termos e só baixe com o OK dela.
4. Baixe este projeto. O aplicativo pronto é `instalador/arquivos/tela-nova.apk`.
5. Conecte com `adb connect IP:5555`. O IP aparece em **Configurações > Rede**; a função `Acha-Projetor`, em `instalador/arquivos/instalar.ps1`, mostra como procurar na rede (é um script de Windows; no Mac, use o IP da tela). No Mac pode aparecer um pedido de acesso à rede local: a pessoa precisa permitir. Na parede aparece um aviso: a pessoa marca "Sempre" e permite.
6. Confira o aparelho. O esperado é `HY320` e `30`. Se for outro, diga que não foi testado e pergunte se ela quer parar.

```
adb -s IP:5555 shell getprop ro.product.model
adb -s IP:5555 shell getprop ro.build.version.sdk
```

7. Anote a tela atual, para poder voltar. A última linha da resposta é a tela. Grave em `instalador/arquivos/valores-de-antes.txt`, no formato `tela=pacote/atividade`. Tem que ser antes de instalar. Se a resposta começar com `android/`, não grave: o desfazer usa a tela de fábrica.

```
adb -s IP:5555 shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN
```

8. Com o OK da pessoa, instale e escolha a tela nova:

```
adb -s IP:5555 install -r tela-nova.apk
adb -s IP:5555 shell pm grant tv.sempreprod.launcher android.permission.READ_EXTERNAL_STORAGE
adb -s IP:5555 shell pm grant tv.sempreprod.launcher android.permission.WRITE_SECURE_SETTINGS
adb -s IP:5555 shell appops set tv.sempreprod.launcher SYSTEM_ALERT_WINDOW allow
adb -s IP:5555 shell cmd package set-home-activity tv.sempreprod.launcher/dev.hy320.launcher.MainActivity
adb -s IP:5555 shell input keyevent KEYCODE_HOME
```

9. Peça para a pessoa olhar a parede e testar o controle, o timer e um aplicativo.
10. Peça para ela voltar a Depuração USB para "Fechar" e confirme que `adb connect` não responde mais. Explique como desfazer: escolher de volta a tela anotada no passo 7, com `cmd package set-home-activity`, e depois `adb uninstall tv.sempreprod.launcher`.

## Avisos

Testado num HY320 com Android 11, instalando pelo Windows. No Mac ainda não testamos. Não testamos no HY300 nem no HY320 Mini. Projeto independente, sem ligação com o fabricante do projetor nem com o HyperOS da Xiaomi. Use por sua conta e risco.

## Créditos

Feito a partir do [HY320 Launcher](https://github.com/ClaudioSeguraCorreia/hy320-launcher), de Claudio Segura, licença [MIT](LICENSE). Mudamos o visual, a barra de atalhos, o timer, o ajuste de imagem e o instalador.
