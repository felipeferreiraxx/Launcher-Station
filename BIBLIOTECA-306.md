# Biblioteca online e retorno ao PSP • Station 3.0.6

Cliente na revisão `dfa84f3a169f7ea565a79fe6216309eda847d6e5`, branch `codex/station-306-biblioteca`. Piloto `app.launcherstation.mobile.pilot3.r6`, código 36, compatível com Android 8 ou posterior. Instalação paralela com assinatura de teste, sem migração. Preserve as versões anteriores, os jogos e os saves.

## Como usar

Em Biblioteca, a aba Todos antecipa as opções de download. A aba Online mostra os títulos publicados, inclusive os já instalados. Use Explorar para filtrar por plataforma. Na lupa, tente partes do título, iniciais e palavras sem acentos. A lista muda com a busca aberta. Os perfis restritos mantêm as limitações.

## Implementação

- StationCatalog usa uma fila de rede para o índice e outra para o arquivo, sem bloquear a interface. Consulta ao entrar ou retornar e a cada 950 ms após a resposta durante a consulta do catálogo. Em repouso são 30 s. Em segundo plano as consultas param. Falhas seguidas aumentam o intervalo até 60 s. A última lista válida é mantida em memória. O cliente aceita ETag e 304. Não é push.
- CopyStream calcula SHA-256 enquanto grava blocos de 256 KiB. Retomada relê o prefixo salvo e valida Content-Range. Há até duas novas tentativas em quedas de conexão. O teste de 32 MiB mede arquivo e hash locais, sem medir a internet do aparelho.
- StationTouchConfig substitui as opções nativas na seção Control, inclusive com BOM, espaços e comentários, na configuração global e nos arquivos de jogo. ReturnToStation.inc cria uma única StationPad após validar a gravação. Em falha de gravação usa somente o controle nativo. A saída completa encerra o processo isolado do PSP depois do desligamento nativo, sem encerrar o launcher ao pausar ou girar.

## Evidência e limites

No primeiro ensaio o Android 13 voltou à tela inicial na segunda entrada. A revisão acima inclui o ajuste de inicialização e de saída. [Testes Android](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53054422361) e [retorno ao jogo e busca](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53054128958).

O primeiro ajuste sozinho ainda falhou no Android 13. O registro mostrou o mesmo processo na segunda partida. A variante final registra o callback de Voltar no Android 13+ e limpa o motor também no encerramento solicitado pelo sistema. Em API 29 e API 33, 1280 × 720, três entradas e saídas em cada uma, seis imagens com uma camada de controles. O título entrou na busca em 680 e 752 ms, respectivamente, em rede simulada. A suíte OnlineTest contou 36.485 verificações. O lint inicial marcou indentação suspeita. O commit 533f00e0175be97d774ba4de8cde43c686f3f04f acrescentou chaves ao mesmo bloco, passou na análise e encerrou o envio de artefatos. A compilação que passou nos dois emuladores é a da execução 53054128958. Ignore a tentativa anterior, que falhou no retorno em API 33.

Os testes de catálogo usam uma resposta simulada e uma imagem sintética de disco. O teste de jogo usa uma cópia temporária do exemplo próprio Neon Sprint com nomes de arquivos ajustados para o leitor PSP. Na terceira entrada o teste grava um arquivo de opções por jogo com os botões nativos ativados. A instrumentação usa o cliente de laboratório da mesma revisão. O piloto passa por verificação separada de assinatura, manifesto, versão, URL, recursos e alinhamento. Sem jogo comercial, teste físico ou medição de velocidade no telefone.

SHA-256 do APK do piloto desta rodada

`0b0582f161553df5141cbd15fd5ee1579d5c2bc1c99bb01faf043e8d5e2d48a7`
