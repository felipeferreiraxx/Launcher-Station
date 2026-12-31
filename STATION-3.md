# Station 3.0 para Android

Trabalhe na branch `feature/station-launcher-3.0`. O projeto mantém o cliente e os testes públicos separados dos serviços e das cópias privadas. A versão usa Java e componentes nativos do Android. A tela abre na horizontal. O piloto instala em paralelo ao cliente com identificador original.

## Onde alterar cada função

| Função | Implementação | Como conferir |
| --- | --- | --- |
| Abertura e escolha de usuário | StationIntro, UserScreen, ProfileKeys, ProfileArrival, ArrivalArt, ArrivalMotion | Pular abertura, editar avatar, digitar com controle, confirmar e cancelar |
| Dados do perfil | Players, ProfileAccess, LocalFriends, Friends | Trocar usuário, confirmar PIN, entrar como convidado e sair. O ID permanente mantém os arquivos separados mesmo se a posição mudar |
| Carrossel | StationHome, RailView, RailDrag | Arrastar, inverter, soltar, cancelar e tocar durante uma transição. O deslocamento fracionário atualiza a escala sem reconstruir o menu a cada movimento |
| Catálogo e organização | LibraryRules, StationHome, ConsoleMenu | Conferir as sete categorias, fixar um jogo e mover para uma pasta |
| Música e efeitos | Soundscape, MainActivity, GameLauncher, StationIntro | Mudar o volume, silenciar, abrir um jogo, retornar e desligar as animações |
| Controles na tela | StationPad, Ps2Player, ReturnToStation.inc | Tocar, arrastar, combinar botões, ocultar e reabrir pelo ícone de olho |
| Controle, teclado e mouse | AccessoryPanel, AccessoryInput, ControlPrefs, PadMapping | Calibrar, trocar os botões, testar atalhos, navegar e voltar |
| Atividade e sistema | Journal, Hub, LivingRoom | Abrir as doze seções e verificar se os dados pertencem ao perfil ativo |
| Importações e downloads | StationCatalog, PspStore, GameImports, PrivateDisc | Retomar transferência parcial, rejeitar conteúdo corrompido e conferir a fila |

O PIN é local. A autenticação usa sal individual e uma derivação de chave executada fora da interface. A restrição de jogos vale para o perfil protegido. A Station não controla a abertura de apps por outros meios. A música pausa quando o launcher perde o primeiro plano. A qualidade econômica e o modo de economia do aparelho reduzem o uso de animações. O sistema pode ignorar uma preferência de frequência.

## Catálogo Android

A seleção brasileira de 29 de dezembro de 2026 usa as listas de [jogos gratuitos](https://www.appbrain.com/stats/google-play-rankings/top_free/game/br) e de [maior receita](https://www.appbrain.com/stats/google-play-rankings/top_grossing/game/br) do AppBrain. O recorte é estático. A segunda seleção é editorial. Os nomes direcionam à loja do distribuidor. As artes de gênero são ilustrações originais. Os preços, tamanhos e a disponibilidade variam por aparelho.

| Jogo | Gênero | Grupo |
| --- | --- | --- |
| [Projeto Grau 2](https://play.google.com/store/apps/details?id=com.InsanityGroup.ProjetoGrau2) | Motos | Em alta |
| [Roblox](https://play.google.com/store/apps/details?id=com.roblox.client) | Criação | Em alta |
| [Free Fire](https://play.google.com/store/apps/details?id=com.dts.freefireth) | Battle royale | Em alta |
| [Brawl Stars](https://play.google.com/store/apps/details?id=com.supercell.brawlstars) | Arena | Em alta |
| [eFootball](https://play.google.com/store/apps/details?id=jp.konami.pesam) | Futebol | Em alta |
| [Paper.io 2](https://play.google.com/store/apps/details?id=io.voodoo.paper2) | Casual | Em alta |
| [Asphalt Legends](https://play.google.com/store/apps/details?id=com.gameloft.android.ANMP.GloftA9HM) | Corrida | Seleção |
| [Call of Duty Mobile](https://play.google.com/store/apps/details?id=com.activision.callofduty.shooter) | Ação | Seleção |
| [Genshin Impact](https://play.google.com/store/apps/details?id=com.miHoYo.GenshinImpact) | Aventura | Seleção |
| [Honkai Star Rail](https://play.google.com/store/apps/details?id=com.HoYoverse.hkrpgoversea) | RPG | Seleção |
| [Granny](https://play.google.com/store/apps/details?id=com.dvloper.granny) | Terror | Seleção |
| [Descenders](https://play.google.com/store/apps/details?id=com.noodlecake.descenders) | Esportes | Seleção |
| [Grimvalor](https://play.google.com/store/apps/details?id=com.direlight.grimvalor) | RPG de ação | Seleção |
| [Beach Buggy Racing](https://play.google.com/store/apps/details?id=com.vectorunit.purple.googleplay) | Corrida | Seleção |
| [PUBG Mobile](https://play.google.com/store/apps/details?id=com.tencent.ig) | Battle royale | Seleção |
| [Hay Day](https://play.google.com/store/apps/details?id=com.supercell.hayday) | Simulação | Seleção |

Os 16 links anteriores de Android permanecem nas categorias de origem e de software livre. Jogos de console não acompanham a instalação. O teste de ida e volta usa o **Station Lab**, uma atividade separada criada para esse fim. A instalação de um jogo comercial, sua compatibilidade e a restauração da partida dependem de fatores externos ao launcher.

## Produzir e testar

Use JDK 17, Gradle 8.13, SDK Android 36 e Build Tools 35.0.0. Siga os requisitos do [README](README.md) para preparar os motores e suas licenças.

```sh
bash checks/check.sh
bash checks/build3.sh
gradle :app:lintDebug
python3 checks/verify_apk.py packages/Station-3.0.4.apk --pilot
```

A construção prepara o cliente de laboratório e sua instrumentação em `packages/lab.tar`. Também gera `packages/Station-3.0.4.apk` sem depuração e o arquivo de hashes. O campo `stationOrigin` do laboratório aponta para o host reservado de dados sintéticos. O piloto mantém a configuração comum sem servidor de produção. O processo usa a chave de desenvolvimento do ambiente para o teste. Guarde chaves e dados pessoais fora do Git.

Para medir a entrada, use o marcador `motion ` seguido de um identificador novo. Essa rodada inclui o login nas sete APIs e a comparação de desempenho na mesma instância de Android. O comparativo exige acesso ao APK 3.0.2 da rodada anterior pelo tempo de retenção do artefato.

Para uma rodada focada na animação, comece a linha de `checks/candidato-3.txt` com `login ` e acrescente um identificador novo. Veja [o procedimento de entrada](ENTRADA-3.0.3.md).

Para uma rodada completa, escreva um identificador novo sem os prefixos `login ` e `motion ` em `checks/candidato-3.txt` e envie o commit na branch 3.0 do cliente. O fluxo monta os dois pacotes uma vez e distribui os mesmos arquivos aos emuladores. Cada instância instala o piloto, confere o pacote, abre a interface e registra a tela. A instrumentação executa a bateria longa no cliente de laboratório com o mesmo código da interface. Os ensaios de estabilidade e de vídeo têm instâncias próprias.

Para conferir as evidências baixadas, extraia cada arquivo de resultados em uma subpasta diferente e execute o comando abaixo com o APK da mesma rodada.

```sh
python3 checks/evidence3.py resultados packages/Station-3.0.4.apk
```

O verificador exige as sete APIs, a mesma assinatura de arquivo SHA-256 do piloto, dimensões das imagens, passagem pelas funções, ausência de falhas registradas do app e duração do ensaio. As contagens de dispositivos são independentes dos cenários de regras do computador. Os passos de teclado e controle são eventos injetados na atividade. Cada sequência de toque direta passa pela própria vista do carrossel. Há também uma bateria menor de gestos injetados pelo sistema Android.
