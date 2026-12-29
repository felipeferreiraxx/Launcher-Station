# Medição de desempenho

Os resultados da versão de teste estão em [VALIDACAO-3.md](VALIDACAO-3.md). Para o piloto atual, use `app.launcherstation.mobile.pilot3.r1` no lugar do identificador de desenvolvimento nos comandos abaixo.

Use a mesma revisão, animações do sistema, resolução, energia, temperatura inicial e tamanho de biblioteca nas comparações. Registre modelo, versão do Android, modo de tela e frequência de atualização. Guarde separados os dados de emulador e hardware.

1. No dispositivo de laboratório, meça dez aberturas a frio e dez retornos. Registre mediana, percentil 95 e erros.
2. Percorra a fileira em ambos os sentidos, abra configurações e biblioteca e troque de perfil. Repita com efeitos econômicos e máximos.
3. Em Central → Sistema, use Medir a interface. O resultado é uma amostra de cinco segundos do ritmo das animações. O teste de processamento gera 256 KiB e sincroniza 4 MiB em arquivo temporário.
4. Use os comandos abaixo antes e depois do ensaio. Observe o processo principal e os processos dos motores separadamente.

```sh
adb shell dumpsys gfxinfo app.launcherstation.mobile reset
adb shell dumpsys gfxinfo app.launcherstation.mobile framestats
adb shell dumpsys meminfo app.launcherstation.mobile
adb shell dumpsys thermalservice
```

Registre variação de memória após aquecimento, quadros atrasados, tempo de entrada, carga e temperatura. O teste prolongado de navegação mede estabilidade do foco. Ele não mede FPS de jogos externos ou consumo do S20 FE. Não há uma medição física publicada nesta revisão.
