# Station 3.0.1 para Android

Em 29 de dezembro de 2026, a mesma compilação de teste abriu nos sete emuladores Android 10 a 16. A instalação paralela com a 2.0 Touch Teste passou em outro Android 10. A rolagem ainda apresentou quadros atrasados com renderização por software. Esta versão serve para teste local. Não há certificação de taxa de quadros, equivalência ao PS5 ou compatibilidade de um jogo específico.

## Qual APK instalar

Use `Station-3.0.1.apk`, com 39.673.221 bytes. O nome na gaveta de aplicativos é **Station 3.0.1**. A revisão usa código 31, assinatura de laboratório e pacote `app.launcherstation.mobile.pilot3.r1`. O alvo é Android 8 ou posterior, ARM64 ou x86_64. Os testes aqui foram em x86_64. Preserve a instalação anterior e seus arquivos. O piloto começa com perfis próprios.

| Conferência | Resultado |
| --- | --- |
| SHA-256 do APK | `0e85e9fc839d2dcbf6d599c3e805d97458bbe0fc7b491d56872ba007549d189a` |
| SHA-256 do certificado | `8c73d578b26cadfb45fa30cd4fc27a78522377ecf3137616ac628bfab74b8b9f` |
| Origem do código do aplicativo | [d8df78e2](https://github.com/felipeferreiraxx/Launcher-Station/commit/d8df78e2bcfe05eed63297d60a63904349f7155d) |
| Compilação e verificações | [APK da matriz](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52607414774) e [build de depuração com lint](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52613258786) |

O pacote passou por conferência de assinatura, alinhamento, permissões, recursos de áudio e imagem, bibliotecas nativas e licenças incluídas. Não acompanha chave privada. A autenticação do usuário e as mensagens entre perfis são locais. As sugestões de jogos Android abrem as páginas oficiais. A compra, a instalação pela loja e a compatibilidade dos jogos comerciais não foram avaliadas no laboratório.

## O que rodou no Android

O laboratório instalou o piloto assinado e o cliente instrumentado em paralelo. No piloto, verificou o hash, abriu a interface e capturou o perfil e o início. O cliente instrumentado usa o mesmo código da interface com um endereço reservado para o catálogo sintético. Ele executou a carga longa, a verificação de foco e as transações de teste. **Station Lab** é o aplicativo auxiliar que abre e retorna. Ele não faz parte da instalação do jogador.

| Android | API | Área de teste horizontal | Memória virtual | Bateria do cliente | Aberturas com retorno |
| --- | --- | --- | --- | --- | --- |
| 10 | 29 | 1280 × 720 | 2 GiB | Passou | 143 |
| 11 | 30 | 1920 × 1080 | 3 GiB | Passou | 143 |
| 12 | 31 | 2400 × 1080 | 4 GiB | Passou | 143 |
| 13 | 33 | 2560 × 1440 | 6 GiB | Passou | 143 |
| 14 | 34 | 1920 × 1200 | 4 GiB | Passou | 143 |
| 15 | 35 | 3840 × 2160 | 6 GiB | Passou | 143 |
| 16 | 36 | 2400 × 1080 | 4 GiB | Passou | 143 |

Nas APIs 33 a 36 o emulador iniciou em resolução menor. O roteiro ajustou a resolução antes do teste e conferiu as dimensões das imagens. As contagens seguintes incluem uma execução aprovada de cada linha.

- **Carrossel** — 31.080 pares de pressionar e soltar do controle e 20.720 do teclado enviados à atividade. Mais 10.570 eventos de roda de mouse.
- **Toque** — 10.500 sequências enviadas diretamente à vista, com movimento reduzido durante a carga. Outros 84 gestos passaram pelo despachante do Android com verificação do destino. Incluem arrastos curtos, duplos, reversão, desvio vertical e cancelamento.
- **Perfis** — 1.050 cenários de armazenamento. A interface também abriu o editor, cancelou a alteração, validou PIN correto e incorreto, aplicou restrições e confirmou o isolamento e a saída do convidado.
- **Biblioteca** — 1.001 aberturas com retorno do auxiliar. O laboratório conferiu filtros, pastas, detecção, início, retorno ao cartão, retomada de transferência parcial, fila, rejeição de arquivo alterado, registro e remoção de dados sintéticos.
- **Regras** — 107.100 transições de carrossel no runtime Android por versão. À parte, no computador, 100.000 trajetórias geradas com 7.294.594 verificações. O [Robolectric](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52608500583) passou em 15 testes sobre cinco APIs, incluindo 1.860 gestos nas bibliotecas vazia e com 18 jogos e a atualização do acervo durante o toque.

## Estabilidade no Android 11

O [ensaio no Android 11](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52607414774/job/162789510011) passou. Entre o primeiro registro da instrumentação e o resultado final decorreram 2 horas e 10 segundos. Foram 4.152 ciclos de navegação verificados e 34 aberturas com retorno do Station Lab, além das 1.001 da matriz. Não foi registrado encerramento inesperado ou ANR da Station nesse ensaio.

O teste verificou o foco a cada ciclo, acionou o auxiliar a cada 120 ciclos e anotou o uso do heap Java a cada 60. As 69 amostras ficaram entre 2.925 e 11.344 KiB. Isso não mede toda a memória do processo ou dos motores nativos.

## Entrada, áudio e tela adicional no piloto assinado

- [Perfis sem rede](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52608904279) em Android 10, 11 e 14. A primeira rodada com espera fixa falhou no primeiro comando central do Android 10. A repetição registrou a página e o avatar em foco antes de testar o centro do direcional, Enter, botão A e centro enviado como direcional. Os quatro comandos abriram o início de primeira com o seletor visível. Durante a abertura, o botão apenas pulou a animação. O roteiro também tocou no avatar, deslizou, abriu a loja e conferiu acessórios e retorno.
- [Diagnóstico de acessórios](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52613258578) em Android 10 e 14. O painel mostrou A, R2, conversão de BUTTON_1, direita, esquerda, Q, Z, espaço e as coordenadas do mouse. Ao alternar de toque para direcional, a primeira seta mudou o modo de entrada do Android e o painel manteve o texto anterior. As seguintes apareceram. O primeiro teste de mouse clicou em Encerrar em uma resolução. O roteiro passou a usar a área de leitura da interface e conferiu as coordenadas recebidas.
- **Tela adicional** — conexão e retirada de uma tela virtual de 1280 × 720, navegação, aviso de pouca memória e retomada da tarefa. Não houve aparelho Samsung DeX, HDMI ou hub físico.
- [Som no Android 10](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52610771220). A saída estéreo de 44,1 kHz continha áudio no menu. O mesmo reprodutor passou de ativo a pausado e voltou a ativo. Durante 3,06 segundos em segundo plano, o emulador suspendeu a escrita de amostras. A primeira verificação esperava amostras silenciosas. A nova exige também o estado pausado do reprodutor. Os 13 efeitos foram conferidos no pacote. A mixagem em alto-falante e Bluetooth precisa de um aparelho.
- **Compatibilidade de instalação** — em outro Android 10 sem aceleração de CPU, a versão 2.0.0-touch.2 abriu antes e depois do piloto. O APK anterior manteve o hash, o identificador de usuário e as datas do pacote. Os dois aplicativos receberam identificadores Android distintos. Nessa máquina, o comando de captura do Android devolveu uma imagem preta no início. A captura direta da tela virtual e a árvore de acessibilidade mostraram o menu. A imagem direta mantém a orientação física do painel virtual.
- **Motor PSP** — o cliente de laboratório em Android 10 abriu a imagem de diagnóstico Station Pad. A tela indicou ISO ativa. O teste conferiu o retorno, o cartão selecionado e a remoção do diagnóstico. O motor de PS2 foi verificado no pacote e por regras. Não houve partida comercial de PS2 ou PSP. Os emuladores locais também registraram demora de serviços do próprio sistema durante a inicialização.

## Fluidez e tempo de abertura

O [teste de desempenho](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52610574172) usou o APK assinado. Foram dez aberturas a frio e dez retomadas em cada versão. A primeira tabela usa `TotalTime` do Android, que não inclui a espera pela escolha de perfil. A segunda usa dez arrastos alternados por ajuste da interface, sempre no mesmo emulador de cada linha. P50 é a mediana. P95 é o valor sob o qual ficaram 95% das amostras, estimado pela posição no conjunto.

| Android | Abertura P50 / P95 | Retomada P50 / P95 |
| --- | --- | --- |
| 10 | 705,5 / 1.602 ms | 10 / 60 ms |
| 11 | 1.370,5 / 2.208 ms | 710,5 / 953 ms |

| Android | Equilibrada P50 / P95 | Máxima | Econômica | Econômica com movimento reduzido |
| --- | --- | --- | --- | --- |
| 10 | 48 / 77 ms | 57 / 77 ms | 46 / 65 ms | 44 / 61 ms |
| 11 | 85 / 150 ms | 117 / 150 ms | 93 / 129 ms | 97 / 150 ms |

O Android marcou de 99,45% a 100% dos quadros como atrasados nesse ensaio com renderização por software. A opção Econômica teve P95 menor que a Equilibrada nos dois ambientes. Reduzir movimentos não melhorou todas as medições. O teste de correção do gesto passou. A fluidez em GPU real e em 60, 90, 120 ou 144 Hz continua sem comprovação. Ainda é preciso conferir áudio, temperatura, bateria e controles USB e Bluetooth em aparelho físico.

## Como conferir as evidências

Extraia `Station-3.0.1-Testes.zip` em uma pasta vazia e coloque o APK na mesma pasta. O verificador usa a biblioteca padrão do Python 3.10 ou superior.

```sh
python3 checks/provas3.py . Station-3.0.1.apk --ci
```

A opção `--ci` confere as evidências exportadas pelos emuladores do GitHub. O ensaio local com a 2.0 e o diagnóstico com Station Pad estão descritos acima. Seus arquivos brutos ficaram na máquina local que perdeu a conexão. O verificador completo sem `--ci` também exige esses dados. O ZIP não inclui instaladores nem imagens de jogos.

O diretório `android` contém o material da matriz, do tour e da estabilidade. Em `entrada`, `acessorios`, `fluidez` e `som` ficam as medições do APK entregue. Os registros iniciais do teste de entrada em `primeira-rodada` permitem conferir as repetições. O GitHub pode exibir uma falha no conjunto original devido à primeira tentativa do botão central. As rodadas específicas têm links próprios acima.

O vídeo **Som** tem a saída do emulador e a tela do mesmo piloto, com nível ajustado. **Toque** é a captura do piloto com os indicadores de toque. **Tour** mostra os perfis de laboratório e usa a trilha e os efeitos do APK sincronizados na edição. **Retorno** mostra o auxiliar Station Lab e os gestos. Os vídeos preservam o tempo das capturas. As 20 imagens de interface vêm da sessão de laboratório. A imagem **Inicio** mostra o piloto sem jogos instalados.
