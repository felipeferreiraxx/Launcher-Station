# Station 3.0.8 • BT3

Piloto de PS2 no pacote separado `app.launcherstation.mobile.pilot3.r8.bt3`. A assinatura de laboratório é descartável. Não desinstale versões anteriores. A variante não inclui discos ou firmware e mantém o PSP em modo solo.

Em Adicionar jogo, use Tenkaichi 3 • importar ISO de PS2. A cópia privada do perfil precisa de espaço para a ISO mais 64 MiB. Imagens USA e PAL são identificadas por SYSTEM.CNF, tamanho e identificação SHA-1 da revisão. Essa comparação com os registros [USA](https://titlescreen.org/release/rzfxt7zv/dragon-ball-z-budokai-tenkaichi-3) e [PAL](https://titlescreen.org/release/rcc8csy7/dragon-ball-z-budokai-tenkaichi-3) detecta divergências, sem garantir ausência de malware. Modificações e traduções com conteúdo diferente serão recusadas.

Conecte os dois controles antes de abrir o jogo. Confira os IDs ao lado de J1 e J2, ajuste em Botões ou Trocar lados e escolha Jogar em dupla. No jogo, selecione Duel → 1P VS 2P → Single Battle. Em aparelhos com Vulkan, o menu oferece opção de desativar esse renderizador. [Compatibilidade do Play!](https://github.com/jpd002/Play-Compatibility/issues/135).

## Reprodução

Base ba07000 de codex/station-308-dupla. Execute `bash checks/check.sh`. Para o teste nativo use `ASAN_OPTIONS=detect_leaks=0 bash checks/test-play-ports.sh /caminho/Play-` com Play! 8de4a71f5215ef38e357ac77a07948eb3424448f e seu submódulo deps/Framework. Compilação com `gradle -Ppilot3 -Pbt3Pilot :app:assembleRelease` após preparar pair308 nas duas arquiteturas com checks/play308.sh. Confira com `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot --bt3`. O verificador desta variante exige os hashes da compilação original de libPlay.so em ambas as arquiteturas.

Na JVM passaram 20 mil cenários gerados de entrada e 10 mil de associação dos controles. No Linux, o teste do PH_Generic modificado comparou 800 mil valores em 20 mil amostras simultâneas com ASan e UBSan. A primeira execução foi interrompida por incompatibilidade do LeakSanitizer com o ambiente. A repetição desativou somente a análise de vazamentos. Sem ISO comercial nem teste físico. Falta validar a partida no aparelho, incluindo segundo controle nas telas de seleção, reconexão, áudio e desempenho.
