# Validação do cliente

A [validação da 3.0.13](ATUALIZACOES-313.md) cobre a migração com o APK de distribuição 3.0.12, registros por perfil, recuperação sem rede, saída gráfica direta, ensaios sintéticos de leitura e um Duelo com a edição americana instalada. A luta respondeu aos comandos no emulador e continuou lenta. A validação de desempenho no G34 físico está pendente.

O [laboratório da 3.0.12](PARTES-312.md) separa a simulação do leitor, as respostas HTTP de produção sem baixar mídia, a execução do PS2 em Android 14 e 15 com disco de teste e a instalação sobre a versão anterior.

O [teste de transferência entre a 3.0.9 e a 3.0.11](checks/migration/README.md) separa a recusa no Android convencional da cópia sintética no emulador com acesso administrativo.

Na [Station 3.0.11](ASSINATURA-311.md), verifique a impressão digital do certificado e o aumento de versão. A prova em Android 14 usa instalação sobre uma compilação de laboratório, modo avião, biblioteca sintética, arquivo esparso e duas aberturas. É independente da verificação de coexistência com a 3.0.9.

Os [testes da 3.0.10](DOWNLOADS-310.md) cobrem HTTP parcial, tela desligada, notificação, registro e integridade, recuperação do PS2 e coexistência com a instalação anterior. Use as execuções associadas ao código testado. Não deduza que um teste de relógio emulado comprova o desempenho da luta no celular.

Os [testes da 3.0.9](DESEMPENHO-309.md) separam verificações de modelo, compilação ARM64, instrumentação x86_64 e os itens que ainda exigem aparelho físico.

## Laboratório 3.0

Veja [3.0.7](FOTOS-307.md) para os resultados de conexão e desconexão do controle, reabertura de jogos e fotos da biblioteca.

Para [3.0.6](BIBLIOTECA-306.md), use `bash checks/check.sh` e, com Android SDK, Gradle 8.13 e KVM, `SESSION=online306 bash checks/avd.sh 29` e repita com API 33. Exija STATION_ONLINE_PASS e STATION_REOPEN_PASS. Confira visualmente os três quadros do PSP e a busca. A revisão do piloto e as limitações estão na nota vinculada.

Na [3.0.4](CONTROLES-3.0.4.md), inicie o marcador com `controls ` e um identificador novo. O job instala o piloto, confirma que chegou ao menu e exercita a View da mesma revisão na variante de laboratório. Confira `STATION_CONTROLS_PASS`, a soma do APK e as três imagens em cada conjunto de evidências. O teste de toque usa eventos sintéticos e não depende de imagens de disco.

A rodada [3.0.3](ENTRADA-3.0.3.md) usa o marcador `motion ` para incluir a matriz de login e a medição de quadros. O prefixo `login ` seleciona apenas os sete ensaios funcionais. O fluxo completo usa um identificador novo sem esses prefixos. Todos os emuladores de uma rodada usam os mesmos pacotes de `checks/build3.sh`. Preserve as [evidências da 3.0.2](ENTRADA-3.0.2.md) e o piloto anterior. Os dois aplicativos usam áreas de dados independentes.

O fluxo completo de candidato está em `.github/workflows/candidato3.yml`. Veja [STATION-3.md](STATION-3.md) para as diferenças entre o APK piloto, o cliente instrumentado e o aplicativo sintético. O registro de evidências usa `checks/evidence3.py`. Os testes suplementares e a conferência do pacote completo estão descritos em [VALIDACAO-3.md](VALIDACAO-3.md).

## Preparar

Use JDK 17, Gradle 8.13, Android SDK com plataforma 36, Build Tools 35.0.0, Python 3 e as dependências de preparo dos motores do README. Defina ANDROID_HOME. A compilação comum não contém jogos, conta de jogador ou servidor configurado.

```sh
bash checks/check.sh
gradle :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
python3 checks/verify_apk.py app/build/outputs/apk/debug/app-debug.apk
```

Para verificar atualização, acrescente --previous seguido do APK anterior. A verificação deve recusar uma variante com pacote ou assinatura diferente. Teste também os perfis, dados importados e preferências após atualizar uma instalação de laboratório.

## Dispositivo virtual

Em uma máquina Linux descartável com KVM, SDK, avdmanager, adb e acesso aos pacotes, execute um nível de API por ambiente. A matriz cobre 29, 30, 31, 33, 34, 35 e 36.

```sh
bash checks/build3.sh
PREBUILT=yes PRESSES=7400 TYPING=1500 MATRIX=yes STRESS=yes bash checks/avd.sh 29
PREBUILT=yes SESSION=longrun bash checks/avd.sh 30
```

A primeira linha gera o conjunto de pacotes. Execute as linhas de emulador em máquinas diferentes com os mesmos arquivos de `packages`. Para as APIs 33 a 36, use também `CALM_BOOT=yes`. Os fluxos de repetição da rodada 3.0.1 apontam para a execução 52607414774. Após o prazo de sete dias dos artefatos, gere uma nova rodada e troque o campo `run-id` pelo novo identificador se quiser repetir via GitHub Actions. Uma nova compilação terá outra assinatura de laboratório. Para conferir a edição entregue sem recompilar, consulte [o relatório](VALIDACAO-3.md).

O roteiro instala uma aplicação de teste que se identifica como jogo e volta ao launcher após 1,5 segundo. Nunca distribua a aplicação de teste. O APK de laboratório usa catalog.invalid e a instrumentação fornece respostas sintéticas, sem contato com um servidor público. Testa transferência parcial, fila, recusa de conteúdo alterado, registro e remoção. O teste não executa a imagem sintética.

Um comando é um par de eventos pressionar e soltar enviado à Activity. A instrumentação verifica o foco e o conteúdo nos fluxos de interface. Ela não simula o rádio Bluetooth e os eventos podem ser agrupados no mesmo quadro. As interações de interface são contabilizadas separadamente dos 114.100 passos de regras em ART por execução. A matriz do editor percorre 152 combinações de comprimento e posição, com duas operações cada.

As capturas e os registros ficam em app/build/reports/station. Confira a resolução, o código final, os erros e a revisão. Uma matriz em andamento, um emulador interrompido e um teste de infraestrutura que falhou não entram como aprovação. Um fluxo com duas horas só passa após conclusão.

## Testes físicos ainda necessários

- No S20 FE, testar instalação paralela limpa e preservação da versão anterior. Entrar, criar, editar e trocar perfil, incluindo acentos e cancelamento.
- Exercitar direcional, analógicos, botões, gatilhos, desconexão e reconexão por Bluetooth e USB direto e por hub. Repetir com mouse e teclado.
- Testar DeX, HDMI, tela interna, chamada recebida, bloqueio, bateria baixa, pressão de memória e mudança de tela com downloads pendentes.
- Testar jogos nativos e cópias próprias autorizadas. Conferir inicialização, áudio, progresso, encerramento e retorno ao cartão. Separar resultado por modelo e jogo.

## Diagnóstico local de PSP

Em emulador limpo com as duas compilações debug instaladas, defina ANDROID_SERIAL e execute bash checks/pad.sh seguido do caminho da imagem de diagnóstico do kit 0.19. O script confere o hash antes de copiar. Observe a imagem na tela e envie o comando Voltar enquanto a instrumentação aguarda. Confira a linha de retorno e o resultado final. O script está restrito ao emulador.

## Renderização dos dispositivos virtuais

Nos ensaios anteriores com as APIs 34, 35 e 36 o processo do emulador apresentou falha de segmentação com o renderizador inicial. As mesmas dimensões e o mesmo cliente passaram com o backend swangle. Na 3.0.1, as APIs 33 a 36 usam swangle. As APIs 29 a 31 usam swiftshader. A alteração é exclusiva das máquinas de teste.

## Arrasto na fileira inicial • 29/12/2026

A versão 0.19 e a base 4c72ac8 decidiam o destino pela distância entre toque e soltura. Arrastos curtos podiam voltar sem transição e o encaixe anterior podia continuar durante o próximo gesto. RailView agora controla o deslocamento e cancela o encaixe ao tocar. RailDrag projeta a velocidade por 85 ms com limite de 1,5 intervalo e impede que a seleção passe das extremidades. O modo de movimento reduzido elimina a projeção e a animação de encaixe.

- Rode bash checks/check.sh. Em OpenJDK 21 com alvo 17, a semente 20261229 passou em 25.000 trajetórias geradas, com 1.828.342 verificações. A suíte anterior também passou. Esses resultados medem a lógica, sem dados de FPS.
- StationLab injeta eventos de toque na Activity e verifica seleção, indicador e repouso. Os testes de teclado, controle e mouse continuam separados. Consulte a execução de Android Lab do commit para os resultados dos emuladores.
- No S20 FE, alterne entre arrasto lento e rápido, inverta a direção, toque durante o encaixe, cancele e tente usar dois dedos. Teste as pontas da lista, o toque para abrir e o toque prolongado. Confirme a fluidez com a tela interna e o DeX separadamente. O APK 0.19 existente permanece inalterado.

### Repetição dos gestos

A primeira execução de 1ab7945 falhou nas APIs 29 a 31 com envio direto de eventos à Activity imediatamente após fechar o editor. Houve divergência de seleção e um toque inicial sem resposta. A instrumentação agora aguarda o fim da animação de entrada e da disposição dos cartões. Em seguida, envia os movimentos pelo sistema de entrada do Android, em coordenadas de tela, com intervalos entre eventos. Verifica o cartão imediatamente após soltar e novamente após a animação. Cada gesto registra a posição inicial, o destino esperado, o espaçamento e o deslocamento final.

Os testes de JVM em checks/robolectric exercitam os modos padrão e TV, com movimento normal e reduzido. Incluem pausas, inversão, dois dedos, limites, toques curtos e novo toque durante a desaceleração. As bibliotecas têm zero ou 18 jogos sintéticos. Para executar com Gradle 8.13 a partir da raiz, use o comando abaixo. O script de inicialização configura as dependências apenas nessa execução.

```sh
gradle -I checks/robolectric/touch.gradle :app:testDebugUnitTest --tests 'app.launcherstation.mobile.TouchRailTest'
```

A execução local via JUnitCore 4.13.2 e Robolectric 4.14.1 usa as APIs 29, 32, 33, 34 e 35. Os testes de JVM e os testes instrumentados nos emuladores são contagens distintas.

### Atualizações da biblioteca durante um gesto

Em a4b8107 o rastreamento das APIs 29, 30 e 31 registrou a remoção da fileira durante o teste e o retorno ao cartão de jogo. A aplicação de uma leitura da biblioteca agora aguarda a soltura e o encaixe. A lista de jogos e os cartões são atualizados juntos. Uma notificação de outro aplicativo que deixa os jogos visíveis inalterados não deve recriar a fileira.

No teste instrumentado, a mudança de direção também solicita uma leitura de pacotes durante o gesto. Em TouchRailTest.packageRefreshDuringDrag, um jogo novo chega com o dedo apoiado. O teste confere se o cartão Biblioteca continua selecionado mesmo quando seu índice muda, se a próxima leitura idêntica preserva a instância da capa e se uma resposta antiga é descartada.

Na revisão b3d6e04, a API 31 completou o deslocamento de 147 para 294 pixels. A leitura adiada da biblioteca reconstruiu a fileira após a soltura e a seleção voltou ao índice 2. Leituras completas agora também preservam o atalho selecionado. Uma importação com destino explícito continua selecionando o novo jogo. O teste instrumentado solicita uma leitura completa no arrasto de dois cartões. Os testes de JVM conferem os dois destinos após a leitura.

Na mesma rodada, o processo do emulador da API 33 encerrou com falha de segmentação no host. O padrão dessa imagem agora usa ANGLE (swangle), como nas APIs 34 a 36, mantendo a resolução e as mesmas verificações.
