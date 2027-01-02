# Station 3.0.9 • Tenkaichi 3

Piloto de desempenho na branch `codex/station-309-desempenho`, derivada da revisão `da3fc9b`. Tem o pacote `app.launcherstation.mobile.pilot3.r9.bt3`, código 39 e assinatura de teste gerada no executor descartável. Instale ao lado da 3.0.8. Não remova a versão anterior. Instalações separadas não compartilham jogos, ajustes ou progresso. O piloto não inclui jogos nem BIOS. O modo local de dois controles é de PS2. O PSP segue em modo individual neste pacote.

## Como testar

1. Use uma cópia própria disponível no aparelho em **Adicionar jogo → Tenkaichi 3 • importar ISO de PS2** ou baixe novamente pelo catálogo disponível no perfil. A nova instalação não tem acesso à pasta privada anterior.
2. Selecione o jogo. Com **Mostrar desempenho** ligado, entre em **Jogar solo**. No Moto G34, a primeira seleção automática é **Leve** com OpenGL. A preferência que você escolher fica gravada por jogo.
3. Observe a abertura, o menu e pelo menos uma luta. Anote o valor aproximado em **Hz emulados**, a regularidade do áudio e em qual ponto houve pausas. O número conta atualizações do relógio de vídeo do PS2, inclusive quadros repetidos. Não é uma contagem de imagens distintas ou uma medição de fluidez da tela do celular.
4. Se estiver lento, saia e teste **Mais leve**. Se persistir, compare **Usar Vulkan** na mesma cena quando o aparelho oferecer a opção. Volte para **Original** se os tempos do jogo ou os efeitos mudarem. Faça também um ciclo de sair e voltar e uma partida em dupla com os dois controles físicos.

| Perfil | Frequência emulada do EE | Limite de saída em 4:3 | Leitura de memória gráfica |
| --- | ---: | --- | --- |
| Original | 100% | Retângulo disponível | Ligada |
| Leve | 75% | 640 × 480 | Ligada |
| Mais leve | 60% | 480 × 360 | Desligada somente com Vulkan |

Os limites se referem ao buffer de saída solicitado ao Android. Não reduzem todas as operações gráficas internas do Play! nem mudam a taxa de atualização do painel. O custo de CPU e de GPU varia conforme a cena. O perfil ativo diminui a quantidade de ciclos do Emotion Engine por intervalo de vídeo, o que pode alterar o ritmo interno do jogo. A frequência física do telefone não é alterada.

## Implementação

- O patch em `checks/play309.py` aplica a escala nativa do Play! na reinicialização da máquina, inclusive no carregamento de um novo executável pelo disco. O cliente lê a escala de volta antes de iniciar. O controle de velocidade continua ativo.
- `Ps2Player` usa uma fila dedicada para abrir o disco, inicializar vídeo, pausar, retomar e liberar os recursos. Ao ficar 15 s sem avanço do contador na tela de jogo, a interface oferece esperar ou sair. Apenas a opção explícita de saída travada pode encerrar o processo privado de PS2 se a liberação não terminar. Progresso não salvo pode se perder.
- O catálogo pausa o trabalho de transferência enquanto o PS2 está em primeiro plano. Em arquivos com pelo menos 64 MiB restantes e com memória disponível, `RangeTransfer` tenta dois intervalos de 4 ou 8 MiB em paralelo. Escreve em ordem, confere o tamanho e o intervalo HTTP e mantém um prefixo contínuo para retomada. Caso o servidor não aceite, volta a uma conexão. Não desabilita TLS.
- O fluxo do catálogo confere SHA-256 e a revisão do disco reconhecido no próprio fluxo de escrita. Ao retomar, relê somente o prefixo já salvo para recompor os resumos. O teste local de protocolo não mede a taxa real da VPS ou da operadora.

## Evidências e limites

- [Motor, b8663ca](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53293006437) • Play! 0.72 em `8de4a71f5215ef38e357ac77a07948eb3424448f`. Os dois binários Android, ARM64 e x86_64, foram compilados. Cada executor repetiu o mesmo ensaio C++ no host Linux com 20.000 amostras e 800.000 comparações sintéticas das portas.
- [Android, 9bf08a0](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53294106401) • Compilação de teste e lint com 0 erros e 202 avisos. Há alertas de texto, armazenamento e da referência temporária da sessão de PS2. Foram 140.220 verificações de perfis e transferência, incluindo geometria, offsets acima de 2 GiB, dados retomados, recusa de intervalos, integridade e falha de TLS. Os tamanhos grandes foram simulados.
- [Primeiro ensaio, 5599467](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53293503276) • No Android 13 o relógio avançou e a tela inicial voltou, mas o teste terminou antes de confirmar a liberação do motor. A nova instrumentação aguarda antes de finalizar, preserva a exigência de encerramento e registra cada etapa.
- [Seis sessões e pacote assinado, 9bf08a0](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53294106411) • APIs 33 e 34, AVD x86_64, 720 × 1600, 280 dpi, 3072 MiB, OpenGL via swangle. Em cada versão passaram a configuração nativa, o menu, a reconexão e 256 pares de botões simulados. Em cada um dos três perfis, a sonda R5900 registrou avanço do contador, volta à Station e encerramento da sessão. Sem evento de travamento do processo. O teste usa uma imagem sintética com laço de inteiros e não avalia uma cena 3D.
- [Retorno pela biblioteca, 07b3bf3](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53294414710) • Quatro partidas sintéticas em sequência no mesmo processo de PS2, pela entrada da biblioteca, seletor de desempenho e botão **Jogar solo**. O Android 14 registrou as quatro saídas de 640 × 480, 480 × 360, 960 × 720 e 640 × 480 e quatro encerramentos. Alterações restritas ao laboratório desde a geração do APK.
- [Instalação e duas aberturas, 83923da](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53294807267) • O APK assinado da execução 53294106411 foi baixado do artefato, conferido por SHA-256, verificado novamente e instalado no Android 14 em modo avião. A atividade principal iniciou a frio e voltou do segundo plano sem ANR ou crash. O Android registrou 1295 ms e 510 ms, respectivamente, no AVD. Estes tempos são do launcher.
- A sonda e os dados de teste ficam fora do APK. Antes da entrega foram verificados certificado de teste, alinhamento, permissões, versão, motores das duas arquiteturas, recursos e ausência das extensões de discos. Apenas a permissão de internet é solicitada.
- Não houve medição em um Moto G34, em Vulkan, com controles físicos, sob carga térmica ou em execução do jogo comercial. A estabilidade do menu do jogo e a taxa real de download ainda exigem teste físico.

### Identificação do piloto

| Item | Valor |
| --- | --- |
| Revisão do cliente | `9bf08a037ae0686e0b948463e72cbe9847ae39e3` |
| Arquivo de teste | `Station-3.0.9-BT3.apk`, 39.660.693 bytes |
| SHA-256 do APK | `c295602a4c266b9bbb12080df267ede3ed14fca4b04d366f14fc4c323e82ca1b` |
| SHA-256 do certificado de teste | `e0867e086e73cf47d2742d8a6cf8790647fce0991e831f6730bfc3b7ce254f7f` |

## Como reproduzir

1. Use o fluxo `motor309.yml` para as duas arquiteturas. Se os binários temporários expiraram, gere novamente, revise os hashes e aponte os fluxos de teste para a nova execução. Valide primeiro o código e as entradas do build se os hashes mudarem. Não substitua o motor pelo da 3.0.8.
2. Num executor descartável com Android SDK, Java 17 e Gradle 8.13, coloque os binários validados em `pair308/<abi>/libPlay.so`. Rode `bash checks/check.sh`, `python3 checks/probe309.py` com xorriso e `SESSION=bt3 bash checks/avd.sh 33`. Repita na API 34. Para reabrir a partir da biblioteca, use `REPEAT_PS2=yes SESSION=bt3 bash checks/avd.sh 34`. Nenhum teste exige disco comercial, login ou acesso ao servidor de jogos.
3. O pacote de teste usa `gradle -Ppilot3 -Pbt3Pilot :app:assembleRelease` seguido de `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot --bt3`. O artefato do GitHub expira em um dia. A chave efêmera do executor não atualiza uma versão já instalada. Não peça que o usuário remova uma instalação com dados.
