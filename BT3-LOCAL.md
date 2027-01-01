# Station 3.0.8 • Dois controles no PS2

O piloto integrado usa o pacote `app.launcherstation.mobile.pilot3.r8` na branch `codex/station-308-dupla`. Preserve as instalações anteriores e seus dados. Não há migração automática. Este pacote inclui os motores de PSP e PS2 para ARM64 e x86_64. Não inclui jogos.

1. Em **Adicionar jogo**, escolha **Tenkaichi 3 • importar ISO de PS2**. Use a cópia original USA (SLUS-21678) ou PAL (SLES-54945). A identificação confere o executável, o tamanho e a revisão do disco. Os registros estão indicados abaixo.
2. Conecte dois controles reconhecidos pelo Android, abra o jogo e escolha **Testar controles**. Aperte comandos diferentes simultaneamente. Confira os lados, remova J2 e reconecte. Se preciso, use **Trocar lados** ou configure os botões de cada jogador.
3. Selecione **Concluir teste** e **Jogar em dupla**. Dentro do jogo, siga **Duel → 1P VS 2P → Single Battle**. Prefira Vulkan em aparelhos compatíveis.

## Verificação da revisão 5cdbdba75d58

Com os motores preparados, execute `bash checks/check.sh`, `gradle -Ppilot3 :app:assembleRelease` e `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot`. Passaram os 10 mil cenários gerados de associação de controles e os 20 mil casos sintéticos de entrada, além da verificação de metadados, tamanho inválido e cancelamento. A compilação e a verificação do APK passaram. O lint informou 198 avisos e nenhum erro.

No laboratório com KVM, execute `SESSION=bt3 bash checks/avd.sh 29` e repita com API 33. A instrumentação usa uma entrada de teste no menu e chamadas ao Play! com eventos gerados. A gravação mostra a interface de diagnóstico do Station. A revisão foi compilada em modo de teste para a instrumentação e separadamente em release para a instalação.

| Ambiente de teste | Resultado |
| --- | --- |
| Android 13, API 33, uinput, 1280 × 720 | A revisão 5cdbdba75d58 passou nas 256 combinações de botões, nas entradas simultâneas e na reconexão de J2. Gravação de 21,94 s. |
| Android 10, API 29, HID, 1280 × 720 | A primeira tentativa passou nos comandos e excedeu o prazo na remoção de J2. A revisão 965027c4242f ajustou apenas o laboratório. As 256 combinações e a reconexão passaram. Gravação de 26,43 s. |

No Android 10, o sistema atribuiu o Station Pad 1 a J2. O roteiro inicial desconectava sempre o Pad 2. Agora o teste consulta o identificador do produto atribuído à porta 2 em vez de presumir a ordem da conexão. O J1 manteve o ID 15. O J2 passou de 16 para 17, preservando o mesmo produto. Ambos os testes registraram `PAIR_INPUT_PASS`, `PAIR_RECONNECT_PASS` e `STATION_BT3_PASS`.

As duas execuções usaram controles simulados em emuladores Android x86_64. Ainda é preciso testar em ARM64 com controles físicos e uma cópia original do disco, incluindo a seleção de lutadores, reconexão durante uma partida, áudio e desempenho. O vídeo do diagnóstico não comprova execução do jogo. Não publique discos nem dados do perfil.

## Histórico do piloto exclusivo BT3

Piloto de PS2 no pacote separado `app.launcherstation.mobile.pilot3.r8.bt3`. A assinatura de laboratório é descartável. Não desinstale versões anteriores. A variante não inclui discos ou firmware e mantém o PSP em modo solo.

Em Adicionar jogo, use Tenkaichi 3 • importar ISO de PS2. A cópia privada do perfil precisa de espaço para a ISO mais 64 MiB. Imagens USA e PAL são identificadas por SYSTEM.CNF, tamanho e identificação SHA-1 da revisão. Essa comparação com os registros [USA](https://titlescreen.org/release/rzfxt7zv/dragon-ball-z-budokai-tenkaichi-3) e [PAL](https://titlescreen.org/release/rcc8csy7/dragon-ball-z-budokai-tenkaichi-3) detecta divergências, sem garantir ausência de malware. Modificações e traduções com conteúdo diferente serão recusadas.

Conecte os dois controles antes de abrir o jogo. Confira os IDs ao lado de J1 e J2, ajuste em Botões ou Trocar lados e escolha Jogar em dupla. No jogo, selecione Duel → 1P VS 2P → Single Battle. Em aparelhos com Vulkan, o menu oferece opção de desativar esse renderizador. [Compatibilidade do Play!](https://github.com/jpd002/Play-Compatibility/issues/135).

## Reprodução

Base ba07000 de codex/station-308-dupla. Execute `bash checks/check.sh`. Para o teste nativo use `ASAN_OPTIONS=detect_leaks=0 bash checks/test-play-ports.sh /caminho/Play-` com Play! 8de4a71f5215ef38e357ac77a07948eb3424448f e seu submódulo deps/Framework. Compilação com `gradle -Ppilot3 -Pbt3Pilot :app:assembleRelease` após preparar pair308 nas duas arquiteturas com checks/play308.sh. Confira com `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot --bt3`. O verificador desta variante exige os hashes da compilação original de libPlay.so em ambas as arquiteturas.

Na JVM passaram 20 mil cenários gerados de entrada e 10 mil de associação dos controles. No Linux, o teste do PH_Generic modificado comparou 800 mil valores em 20 mil amostras simultâneas com ASan e UBSan. A primeira execução foi interrompida por incompatibilidade do LeakSanitizer com o ambiente. A repetição desativou somente a análise de vazamentos. Sem ISO comercial nem teste físico. Falta validar a partida no aparelho, incluindo segundo controle nas telas de seleção, reconexão, áudio e desempenho.
