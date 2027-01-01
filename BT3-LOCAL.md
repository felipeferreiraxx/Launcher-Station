# Station 3.0.8 • BT3

Piloto de PS2 no pacote separado `app.launcherstation.mobile.pilot3.r8.bt3`. A assinatura de laboratório é descartável. Não desinstale versões anteriores. A variante não inclui discos ou firmware e mantém o PSP em modo solo.

Em Adicionar jogo, use Tenkaichi 3 • importar ISO de PS2. A cópia privada do perfil precisa de espaço para a ISO mais 64 MiB. Imagens USA e PAL são identificadas por SYSTEM.CNF, tamanho e identificação SHA-1 da revisão. Essa comparação com os registros [USA](https://titlescreen.org/release/rzfxt7zv/dragon-ball-z-budokai-tenkaichi-3) e [PAL](https://titlescreen.org/release/rcc8csy7/dragon-ball-z-budokai-tenkaichi-3) detecta divergências, sem garantir ausência de malware. Modificações e traduções com conteúdo diferente serão recusadas.

Conecte os dois controles antes de abrir o jogo. Confira os IDs ao lado de J1 e J2, ajuste em Botões ou Trocar lados e escolha Jogar em dupla. No jogo, selecione Duel → 1P VS 2P → Single Battle. Em aparelhos com Vulkan, o menu oferece opção de desativar esse renderizador. [Compatibilidade do Play!](https://github.com/jpd002/Play-Compatibility/issues/135).

## Reprodução

Base ba07000 de codex/station-308-dupla. Execute `bash checks/check.sh`. Para o teste nativo use `ASAN_OPTIONS=detect_leaks=0 bash checks/test-play-ports.sh /caminho/Play-` com Play! 8de4a71f5215ef38e357ac77a07948eb3424448f e seu submódulo deps/Framework. Compilação com `gradle -Ppilot3 -Pbt3Pilot :app:assembleRelease` após preparar pair308 nas duas arquiteturas com checks/play308.sh. Confira com `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot --bt3`. O verificador desta variante exige os hashes da compilação original de libPlay.so em ambas as arquiteturas.

Na JVM passaram 20 mil cenários gerados de entrada e 10 mil de associação dos controles. No Linux, o teste do PH_Generic modificado comparou 800 mil valores em 20 mil amostras simultâneas com ASan e UBSan. A primeira execução foi interrompida por incompatibilidade do LeakSanitizer com o ambiente. A repetição desativou somente a análise de vazamentos. Sem ISO comercial nem teste físico. Falta validar a partida no aparelho, incluindo segundo controle nas telas de seleção, reconexão, áudio e desempenho.

## Evidência do piloto de 1º de janeiro de 2027

- Cliente 86b697e4cb07b8f960af2fac7ed984f63714700b. Verificação de desenvolvimento [53166861512](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53166861512) concluída. Lint com 0 erros e 196 avisos. Os testes adicionais da revisão 6fa00c85bf067b67afc44c2c25c8eb165a7edc5d não mudam o código de produção.
- Piloto separado Station-3.0.8-BT3.apk de 39.650.389 bytes. SHA-256 `4879b5a2557dac6fcf1213f9aba6f7f13d9b3839a517ae284d23a33db92588ed`. Assinatura v2, alinhamento, CRC, hashes das duas bibliotecas Play! e manifesto verificados. A única permissão declarada é INTERNET.
- ClamAV 1.4.6 com main 63, daily 28228, bytecode 339. Zero detecções no APK. Nenhuma ISO foi examinada. A varredura não é garantia de segurança.
- O ensaio opcional checks/Bt3DiscTest.java usou duas imagens esparsas sem jogo. Cada uma possuía tamanho e BOOT2 da edição indicada. O importador reconheceu os códigos e recusou as duas após ler todos os 3.020.816.384 e 3.199.631.360 bytes. Para repetir, compile essa classe com Ps2Disc e Tenkaichi e execute em uma pasta temporária com suporte a arquivos esparsos.
- A primeira tentativa no Android 13 parou antes do boot por falta de espaço para a partição de dados do emulador. Na segunda tentativa o fluxo reservou espaço adicional no executor descartável.
- Android 13, API 33 x86_64, cliente de laboratório 6fa00c8 com Play! de duas portas. STATION_BT3_PASS em 1º de janeiro de 2027. O teste carregou a JNI e a VM, exercitou menu, retorno do editor de cada jogador e reconexão simulada. Foram enviados 256 pares de comandos sintéticos ao manipulador de eventos da atividade e conferidos os estados independentes. Sem partida, controles físicos ou medição de FPS. Para reproduzir, prepare pair308 e execute SESSION=bt3 bash checks/avd.sh 33 em Linux com KVM e SDK Android.
