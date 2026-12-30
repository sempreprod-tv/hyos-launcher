@echo off
chcp 65001 >nul
title hyOS Launcher
if exist "%~dp0arquivos\instalar.ps1" goto segue
echo.
echo  Falta descompactar o arquivo que voce baixou.
echo  Feche esta janela, clique com o botao direito no zip e escolha Extrair tudo.
echo  Depois abra a pasta nova e de dois cliques em INSTALAR.bat.
echo.
pause
exit /b 1
:segue
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0arquivos\instalar.ps1" %*
if %errorlevel% equ 0 exit /b 0
if %errorlevel% equ 3 exit /b 3
echo.
echo  O programa parou antes da hora. Tire uma foto desta janela e mande nos comentarios.
echo  Se este computador e da empresa ou da escola, ele pode bloquear instaladores.
pause
exit /b 1
