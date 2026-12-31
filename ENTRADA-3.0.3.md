# Station 3.0.3 • Entrada de perfil

O APK de teste para Android 8 ou superior tem código 33, identificador `app.launcherstation.mobile.pilot3.r3` e assinatura de laboratório. Abra **Station 3.0.3**. A instalação mantém a 3.0.2 e os dados de cada uma em áreas separadas.

[Cliente compilado](https://github.com/felipeferreiraxx/Launcher-Station/commit/6ebdf4f397e56bb3695c34d4c64f91220856b5df) · [Compilação e emuladores](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52889303962) · [Testes adicionais](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52889847682) · [Verificação Android](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52889304004)

O SHA-256 do APK compartilhado com todos os emuladores é `0e65f3593522ba02cc16197e3afb28fee397d44ddd34caea1d263636c7555079`. O pacote de referência 3.0.2 tem SHA-256 `8e7bad219a76fbfb681a8743e97e395274dc1b8869b0f1190a2c57db99a059bf`.

## O que mudou

- A entrada preserva os 1.480 ms previstos, o avatar do perfil e o trajeto até o botão do menu. O relógio inicia depois que o primeiro quadro é enviado à superfície quando a plataforma oferece essa sincronização. Há uma alternativa para telas sem aceleração e versões antigas do sistema.
- O menu do perfil ativo sem PIN pode ser desenhado antes do toque, sob o seletor opaco. Nesse período fica fora do foco e da árvore de acessibilidade. A camada temporária é limitada a 2,6 milhões de pixels. Os dados de um perfil bloqueado continuam protegidos pelo fluxo de autorização.
- O seletor interrompe as partículas ao confirmar. O desenho reaproveita o avatar circular e a textura de luz. Quando o fundo da entrada ocupa toda a tela, o menu para de ser composto. As notificações de pacotes aguardam o fim da entrada se a biblioteca já foi carregada.
- A saída da animação restaura o foco, o acesso ao menu e o botão de perfil. A instrumentação verifica essa restauração junto com a interrupção pelo botão de voltar e o modo de movimento reduzido.

## Funcionamento

O piloto assinado completou 21 entradas no Android 10, 11, 12, 13, 14, 15 e 16. Em cada versão, o Android injetou toque no avatar, comandos repetidos de controle e Enter pelo teclado. As telas antes e depois confirmam o perfil e o menu. As resoluções incluem 1280 × 720, 1920 × 1080, 2400 × 1080, 2560 × 1440, 1920 × 1200 e 3840 × 2160.

O cliente instrumentado separado testou confirmação única, interrupção, movimento reduzido, cancelamento, troca de perfil, PIN incorreto e correto, convidado, isolamento dos dados e entrada automática. Os logs dessas sessões foram conferidos em busca de encerramento inesperado e falta de resposta da Station. A bateria local de regras incluiu 72.072 amostras matemáticas da animação. Os testes físicos do Galaxy S20 FE, DeX e acessórios continuam pendentes.

## Tempo entre quadros

Cada linha compara 3.0.2 → 3.0.3 no mesmo emulador. Para reduzir a influência da primeira execução, a ordem foi A/B, B/A e A/B. A escala do Android ficou em 1×. A tabela usa as medianas das três entradas por versão **sem gravador**. No total foram 48 entradas sem gravação e mais 24 para medir a captura, com o mesmo toque no centro do avatar.

| Android, tela e renderizador | Quadros concluídos | Maior intervalo em ms | Percentil 95 em ms | Intervalos acima de 100 ms |
| --- | ---: | ---: | ---: | ---: |
| 10 • 1280 × 720 • Mesa | 74 → 85 | 105,25 → 38,24 | 29,70 → 21,17 | 1 → 0 |
| 10 • 960 × 540 • Mesa | 82 → 87 | 85,65 → 36,79 | 19,39 → 18,29 | 0 → 0 |
| 10 • 768 × 432 • Mesa | 84 → 87 | 69,38 → 35,55 | 17,88 → 19,48 | 0 → 0 |
| 10 • 1280 × 720 • SwiftShader | 25 → 60 | 456,42 → 95,17 | 203,61 → 63,81 | 3 → 0 |
| 11 • 960 × 540 • Mesa | 76 → 83 | 80,25 → 52,26 | 42,50 → 31,27 | 0 → 0 |
| 11 • 960 × 540 • SWANGLE | 55 → 72 | 68,44 → 43,19 | 53,68 → 32,06 | 0 → 0 |
| 11 • 768 × 432 • SWANGLE | 77 → 88 | 51,39 → 28,93 | 36,63 → 21,52 | 0 → 0 |
| 14 • 960 × 540 • SWANGLE | 36 → 46 | 82,01 → 48,06 | 69,23 → 39,08 | 0 → 0 |

O teste limpa `gfxinfo` depois de estabilizar o seletor. A janela começa no primeiro `IntendedVsync` observado e dura 1.480 ms. A contagem usa os instantes distintos de `FrameCompleted`. O cálculo dos intervalos inclui a espera inicial e a borda final da janela. A métrica inclui a resposta visual ao toque e pode deixar de fora o fim de uma animação iniciada com atraso. Os números representam o trabalho concluído pelo Android. A apresentação no painel físico depende do aparelho.

Nas 24 entradas sem gravação de cada versão, a versão 3.0.2 teve 27 intervalos acima de 100 ms, distribuídos por dez entradas. Na 3.0.3 houve apenas um. O único intervalo da 3.0.3 acima desse limite foi de 111,95 ms na primeira passagem pelo Android 10 com SwiftShader a 720p. A mediana do maior intervalo diminuiu em todos os oito cenários. O percentil 95 subiu de 17,88 para 19,48 ms no Mesa a 432p. Com gravação, três das 16 capturas da 3.0.3 tiveram pelo menos um intervalo acima de 100 ms. Houve quatro intervalos assim e o maior atingiu 142,80 ms. A fluidez ainda varia com o renderizador e a carga do gravador.

## Vídeo em tempo real

O arquivo `Station-3.0.3-Tempo-Real.mp4` veio de `prova-29-benchMesa/emulator-5580/r3-host.webm`. A captura do emulador Android 10 com Mesa usou o APK acima, toque por ADB, som do sistema e resolução horizontal de 960 × 540. O log do aplicativo registrou 88 desenhos em 1,497 s durante a transição. O vídeo completo tem 4,411 s e conserva os 269 quadros de origem. A comparação dos tempos de apresentação de todos os quadros encontrou diferença máxima de 0 ms. A conversão apenas corrigiu a orientação da tela, codificou o MP4 e aumentou o volume em 20 dB. Não foram usados quadros interpolados, animação pausada, cortes ou mudança de velocidade.

## Tentativas e reprodução

Na [primeira compilação](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52888287453), o menu ainda tinha um custo alto no primeiro quadro. O primeiro Enter da 3.0.2 no Android 11 também ficou no seletor. A [repetição por toque](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52888873468) isolou essa variável. Somente o APK final acompanha esta entrega. Na bateria final, uma inicialização do Android 10 em 720p falhou por falta de memória em `system_server` antes da instalação. A tabela usa a repetição independente da execução 52889847682 para esse cenário.

Para conferir os resultados, extraia as duas coleções de testes na mesma pasta. Com Python 3.9 ou superior, execute da raiz do cliente os comandos abaixo. Os verificadores também aceitam as pastas extraídas dos artefatos do GitHub com os nomes `prova-API-sessão`. Use somente uma pasta para cada cenário.

```sh
bash checks/check.sh
python3 checks/verify_login.py resultados Station-3.0.3.apk
python3 checks/verify_motion.py resultados Station-3.0.3.apk
```

Para repetir em novos AVDs, consulte [o guia da versão](STATION-3.md). A reprodução precisa dos dois APKs e do pacote de laboratório da mesma rodada. Quando expirar a referência do GitHub Actions, forneça a cópia arquivada em `previous/Station-3.0.2.apk`. O script confere o SHA-256 do arquivo antes da instalação.
