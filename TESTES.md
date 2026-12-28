# Validação do cliente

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
PRESSES=5000 TYPING=1500 MATRIX=yes SOAK=0 bash checks/avd.sh 29
PRESSES=5000 TYPING=1500 MATRIX=yes SOAK=7200 bash checks/avd.sh 30
```

O roteiro instala uma aplicação de teste que se identifica como jogo e volta ao launcher após 1,5 segundo. Nunca distribua a aplicação de teste. O APK de laboratório usa catalog.invalid e a instrumentação fornece respostas sintéticas, sem contato com um servidor público. Testa transferência parcial, fila, recusa de conteúdo alterado, registro e remoção. O teste não executa a imagem sintética.

Um comando é um par de eventos pressionar e soltar enviado à Activity. A instrumentação verifica o foco e o conteúdo nos fluxos de interface. Ela não simula o rádio Bluetooth e os eventos podem ser agrupados no mesmo quadro. As interações de interface são contabilizadas separadamente dos 64.120 passos de regras em ART por execução. A matriz do editor percorre 152 combinações de comprimento e posição, com duas operações cada.

As capturas e os registros ficam em app/build/reports/station. Confira a resolução, o código final, os erros e a revisão. Uma matriz em andamento, um emulador interrompido e um teste de infraestrutura que falhou não entram como aprovação. Um fluxo com duas horas só passa após conclusão.

## Testes físicos ainda necessários

- No S20 FE, testar instalação paralela limpa e preservação da versão anterior. Entrar, criar, editar e trocar perfil, incluindo acentos e cancelamento.
- Exercitar direcional, analógicos, botões, gatilhos, desconexão e reconexão por Bluetooth e USB direto e por hub. Repetir com mouse e teclado.
- Testar DeX, HDMI, tela interna, chamada recebida, bloqueio, bateria baixa, pressão de memória e mudança de tela com downloads pendentes.
- Testar jogos nativos e cópias próprias autorizadas. Conferir inicialização, áudio, progresso, encerramento e retorno ao cartão. Separar resultado por modelo e jogo.

## Diagnóstico local de PSP

Em emulador limpo com as duas compilações debug instaladas, defina ANDROID_SERIAL e execute bash checks/pad.sh seguido do caminho da imagem de diagnóstico do kit 0.19. O script confere o hash antes de copiar. Observe a imagem na tela e envie o comando Voltar enquanto a instrumentação aguarda. Confira a linha de retorno e o resultado final. O script está restrito ao emulador.

## Renderização dos dispositivos virtuais

Nas APIs 34, 35 e 36 o processo do emulador apresentou falha de segmentação com o renderizador inicial. As mesmas dimensões e o mesmo cliente passaram com o backend swangle. Este é o padrão do laboratório para esses três casos. Nos demais níveis o padrão é swiftshader. A alteração é exclusiva das máquinas de teste.
