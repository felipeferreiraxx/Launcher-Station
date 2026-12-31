# Station 3.0.2 • Entrada de perfil

O piloto tem identificador `app.launcherstation.mobile.pilot3.r2`, código 32 e assinatura de laboratório. Instale em paralelo à 3.0.1 e abra **Station 3.0.2**. Os perfis, jogos importados e ajustes locais da outra instalação permanecem separados. A edição anterior pode ficar instalada.

## Comportamento

Ao confirmar um perfil, o avatar se desloca até o centro. Um arco luminoso acompanha o efeito de entrada. O nome e “Entrando…” aparecem, o perfil recebe uma marca de confirmação e o retrato vai para o botão real da barra superior. A duração de referência é 1.480 ms com a escala de animação do Android em 1×. O áudio respeita a preferência de silêncio e o volume do perfil.

- O seletor e o editor fornecem a posição de origem em coordenadas proporcionais. No convidado e na entrada automática, o retrato aparece ao centro.
- O perfil protegido só entra após a autorização. Nenhum dado de autenticação é usado para desenhar o efeito.
- O layout do menu fica pronto sob o seletor. A animação inicia após o primeiro desenho da transição. As confirmações repetidas são consumidas até a devolução do foco.
- Voltar ou Esc conclui a transição. Cancelar a troca de usuário retorna ao menu sem simular um login. Colocar o app em segundo plano também encerra o efeito.
- Para entrar diretamente, habilite **Reduzir animações**. O modo econômico e o bloqueio de animações do Android também suprimem o movimento.

A lógica de posição está em `ArrivalMotion`. A classe `ProfileArrival` desenha o retrato, o texto e os efeitos em Canvas. `MainActivity` controla o ciclo de vida e a entrada. `StationHome` fornece a posição da foto e devolve o foco ao carrossel.

## Arquivos de teste

| Item | Valor |
| --- | --- |
| Código do cliente | [1585f55a](https://github.com/felipeferreiraxx/Launcher-Station/commit/1585f55a9fbf1bd64e343b30b3dcbaf96a4abad1) |
| Geração e emuladores | [Rodada 52880469854](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52880469854) |
| Análise do Android | [Lint e regras](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52880469938) com zero erros e 189 avisos |
| APK do piloto | 39.676.949 bytes |
| SHA-256 do APK | `8e7bad219a76fbfb681a8743e97e395274dc1b8869b0f1190a2c57db99a059bf` |
| SHA-256 do certificado | `f057957783336a95b6de64d045aa1b7edb49982a754acf6065c8f1eca9a4c53b` |

## Procedimento

Execute `bash checks/check.sh` para os testes da JVM, que incluem 72.072 amostras de posição, escala e opacidade da animação. Essas amostras são calculadas. Use o ambiente Android descrito em [STATION-3.md](STATION-3.md) para gerar o piloto e os dois pacotes de instrumentação.

```sh
bash checks/build3.sh
PREBUILT=yes SESSION=login bash checks/avd.sh 29
```

Use máquinas descartáveis separadas e os mesmos arquivos de `packages` para as APIs 29, 30, 31, 33, 34, 35 e 36. Nas últimas quatro, use também `CALM_BOOT=yes`. Para validar os sete diretórios de evidências originais extraídos, use `python3 checks/verify_login.py resultados packages/Station-3.0.2.apk`. A execução de perfil é independente da matriz de carga da versão anterior.

### Primeira rodada

Na [primeira compilação](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52879350966), as entradas por toque, controle e teclado passaram nas sete APIs. O teste instrumentado encerrou o processo logo após habilitar a preferência de entrada automática com gravação assíncrona. Seis ambientes falharam na verificação posterior à reabertura. Na API 35, a ferramenta também relatou uma árvore de acessibilidade indisponível. Só a API 33 completou toda a sequência. A gravação do Android 10 apresentou saltos durante a primeira montagem do menu.

O teste revisado aguarda a persistência fora da interface antes de encerrar a instrumentação, confere a opção no arquivo de preferências e exige o perfil esperado ao reabrir o app. A leitura da árvore de acessibilidade descarta o arquivo antigo antes de uma nova tentativa. O cliente prepara a fileira atrás do seletor e inicia o relógio da animação após o primeiro desenho.

### Rodada de entrega

Em 30 de dezembro de 2026, o mesmo APK assinado passou em sete emuladores x86_64. As 21 entradas no piloto foram três por versão, por toque, teclado e controle. Em cada emulador, o roteiro confirmou a presença do seletor antes da ação e a identidade do perfil no menu de jogos depois. Os eventos de controle são virtuais. O aplicativo auxiliar de laboratório fica fora do APK do piloto.

| Android | API | Resolução | Piloto e laboratório |
| --- | --- | --- | --- |
| 10 | 29 | 1280 × 720 | Passaram |
| 11 | 30 | 1920 × 1080 | Passaram |
| 12 | 31 | 2400 × 1080 | Passaram |
| 13 | 33 | 2560 × 1440 | Passaram |
| 14 | 34 | 1920 × 1200 | Passaram |
| 15 | 35 | 3840 × 2160 | Passaram |
| 16 | 36 | 2400 × 1080 | Passaram |

O cliente instrumentado com a mesma interface verificou confirmações rápidas, toques adicionais, retorno do foco, Esc, redução de movimento, cancelamento, troca de perfil, PIN incorreto e correto, isolamento e limpeza do convidado. Depois, o roteiro comprovou a preferência em disco e o retorno direto ao perfil Luna após encerramento e abertura a frio. Os registros de eventos não acusaram travamento ou encerramento inesperado da Station nessa bateria.

**Vídeos.** A prévia Entrada foi montada com 89 capturas de tela nativas do laboratório, posicionando a animação quadro a quadro em um Android 10. A edição reproduz a duração programada, com pausa no seletor e no menu e efeitos de confirmação e entrada do APK sincronizados. A gravação Emulador traz o APK assinado na velocidade real, com os tempos originais da tela e a saída de áudio do emulador sincronizada. O print Login vem do piloto no Android 11.

**Limites.** A captura direta do Android 10 tem 62 quadros em 8,52 segundos e saltos visíveis. A amostragem da prévia a 60 quadros por segundo não mede a fluidez do aparelho. O teste não incluiu S20 FE físico, DeX, controle Bluetooth ou USB real. O ensaio longo e a carga da 3.0.1 ficam registrados separadamente em [VALIDACAO-3.md](VALIDACAO-3.md).
