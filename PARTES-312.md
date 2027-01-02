# Station 3.0.12 · Jogar por partes

## No celular

1. Atualize a 3.0.11 sem removê-la. Quem ainda usa a 3.0.9 deve manter essa instalação se ela contém a única cópia do jogo. A 3.0.12 pertence à linha de assinatura iniciada na 3.0.11.
2. Entre no perfil da 3.0.12 e abra **Menu rápido → Downloads**. Escolha a edição de PS2 do Tenkaichi 3 que está disponível no catálogo.
3. Selecione **Jogar por partes · usa internet** e confirme o aviso. A opção de baixar o jogo inteiro continua no mesmo menu. O botão da 3.0.9 apenas inicia a versão antiga.
4. Comece com o modo **Estável** e escolha **Jogar solo** ou, com os controles disponíveis, **Jogar em dupla**. Se houver uma queda temporária de conexão, use **Tentar de novo**. Não feche a Station durante uma gravação de progresso.

A opção por partes aparece para a mídia de PS2 nos tamanhos das edições suportadas, com o motor de duas portas disponível. O título precisa estar no catálogo e não estar instalado ou na fila deste perfil. Se já estiver instalado, o botão abre a cópia local. O perfil com controle parental restrito continua sem acesso ao catálogo.

## Dados e espaço

A tela do PS2 mostra os MiB de mídia recebidos da rede durante a sessão e os trechos que o leitor recuperou do armazenamento. O contador mede o conteúdo recebido pelo leitor. Cabeçalhos, catálogo, arte, tentativas da rede e tráfego de outras funções ficam fora dele. Uma rede móvel pode ter cobrança. A cada lote de até 256 MiB de conteúdo há uma nova confirmação. O total acumulado depende dos trechos acessados e pode ultrapassar o tamanho de um download completo ao longo de muitas partidas.

A Station conserva até 512 MiB em blocos de 512 KiB no cache privado. O cache é compartilhado em capacidade e separado por identificador de perfil, revisão e mídia. Uma nova sessão precisa de conexão inclusive para confirmar a revisão. O Android pode liberar o espaço de cache. Limpar os dados do aplicativo também apaga jogos e perfis locais.

O arquivo de 2,8 GiB da 3.0.9 permanece na instalação de origem, com seus cartões de memória. Este modo não transfere a ISO nem recupera o progresso anterior. A compatibilidade e o desempenho dependem do jogo, da versão, da rede e do aparelho. Pode haver pausas nos vídeos e entre cenas.

## Implementação

- `StationCatalog`, `PairMenu` e `GameLauncher` solicitam a escolha do usuário antes de iniciar a leitura e passam somente os identificadores do catálogo ao processo privado de PS2.
- `NetworkDisc` fixa a origem HTTPS da compilação. Uma consulta de cabeçalhos verifica o tamanho e o identificador de revisão do servidor. O leitor confere o registro de inicialização do disco antes de entregar a mídia ao motor.
- `DiscProvider` expõe uma URI de sessão no processo de PS2. O provedor é privado e aceita somente leitura. Usa um descritor de arquivo virtual do Android para que o processo possa buscar posições na mídia.
- `PieceReader` rejeita redirecionamentos, respostas integrais, trechos de tamanho incorreto, mudanças de ETag e respostas comprimidas. Uma leitura parcial sem rede pode ser repetida. O cache confere um resumo SHA-256 local para detectar danos acidentais. O leitor depende da origem HTTPS para a autenticidade dos blocos. O hash completo do arquivo só pode ser conferido no modo de instalação integral.
- A identidade é `app.launcherstation.mobile.station.bt3`, código 42. Preserve a chave do Windows e o certificado de [assinatura da linha 3.0.11](ASSINATURA-311.md). O assinador desta versão autoriza um único APK de código 42. Atualizações futuras devem manter o certificado, aumentar a versão e testar contra o último APK distribuído.

## Evidências

- [Consulta à VPS](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53305985314). O servidor confirmou via HEAD três intervalos de 512 KiB, incluindo um após 2 GiB e o último trecho. O teste do catálogo não baixou o jogo.
- [Regras do leitor](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53305676078). As 2.830 asserções incluem fim do arquivo, leituras cruzando blocos, perfis distintos, recuperação de cache corrompido, limite de tráfego, queda de rede e recusa de HTTP 200. O teste inicial de compilação do servidor simulado tinha um conflito de nomes com a API HTTP, corrigido antes da execução.
- [Compilação e análise do Android](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53306379186). A revisão `fb5baf9` contém a configuração testada e o modo Estável inicial para jogos por partes. A análise concluiu sem erros, com avisos pendentes.
- [Disco sintético no Android 14 e 15](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53306379185). A primeira versão do teste lia o registro da interrupção cedo demais. A segunda abriu o emulador em Original a 960 × 720. O aplicativo passou a iniciar em Estável para esta opção. O teste final acionou o menu do aplicativo, provocou duas respostas 503 e escolheu Tentar de novo. Os dois emuladores iniciaram o motor a 640 × 480, encerraram a sessão, reiniciaram o aplicativo e usaram os blocos em cache. O Android 15 também buscou o executável de teste acima de 2 GiB. Não há imagens, áudio ou código de jogo comercial no disco sintético. As leituras do segundo início ainda incluem consultas de cabeçalhos e catálogo. O leitor transferiu 524.288 bytes no primeiro início do Android 14 e 1.048.576 bytes no Android 15, incluindo o deslocamento 2.148.532.224. Esses números vêm do disco sintético. A medição parcial com o jogo do catálogo está no teste de duelo abaixo.
- [Atualização do APK da 3.0.11](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53306454141). O teste de distribuição aprovado compara a assinatura fixa, instala a versão 41 original, cria um registro e um arquivo esparso de 3.020.816.384 bytes e instala a versão 42 por cima. Confere os marcadores, o tamanho, o inode, a permissão de notificações e o perfil após a reabertura. O link automático é temporário. O SHA-256 do APK verificado é `7da900e22924ab7ee5fef02f547cda2185cfcc66eab1a91b675f5e60e77a7230`.
- Permanecem pendentes o teste de uma luta real no Moto G34, a medição do tráfego na rede do usuário e a avaliação de desempenho com dois controles físicos. O relógio do PS2 emulado não é uma medição dos quadros de uma partida real.

## Duelo no emulador

Em 2 de janeiro de 2027 a [execução de teste](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53308127083) da revisão `4dd569e` instalou a edição de teste assinada acima em um Android 14 x86_64 novo. O ensaio usou KVM, dois núcleos virtuais, 3 GiB, 1600 × 720 e gráficos por software. O aplicativo iniciou o PS2 em Estável, EE em 100%, saída 640 × 480 e OpenGL. Nenhum dado da instalação anterior foi usado.

- A navegação passou por Downloads, Jogar por partes, Continuar e Jogar solo. A sessão entrou em Duel, 1P VS COM e Single Battle. Na tela do jogo, Goku (Early) acertou Vegeta (Scouter) e recebeu o contra-ataque. O mostrador registrou dois acertos de cada lado.
- O contador de leitura do disco subiu de 8,0 MiB no cartão de memória para 32,0 MiB na seleção de lutadores, 52,5 MiB na arena e 54,0 MiB durante os primeiros ataques. O valor contabiliza os blocos buscados nesta sessão. O total de uma luta inteira e o consumo do plano de dados podem variar.
- A tela continuou na luta e o registro de encerramento indicou `clock=1 crash=0`. A inspeção de foco retornou `unknown`. A confirmação veio dos quadros da luta, do dano e das respostas a comandos. O medidor de frequência do PS2 mostrou valores em torno de 2 Hz e amostras de 0 Hz no combate. O desempenho no emulador foi insuficiente para jogar normalmente.
- O teste terminou durante a troca de ataques. Ainda faltam a reprodução em ARM64 no Moto G34, a comparação com a instalação local e as versões anteriores e o diagnóstico da causa do encerramento no celular. A sessão não comprova a correção no dispositivo físico.
- A [verificação de captura](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53310185291) decodificou todo o vídeo de 372,33 segundos sem áudio e conferiu um painel com 12 quadros extraídos do MP4. Os trechos mantêm o tempo real, com cortes entre as etapas. A abertura usa capturas periódicas e os demais trechos usam o gravador do Android. Em 03:45 há a preparação, em 04:35 o aviso Fight!, em 05:27 o resultado dos ataques e em 05:55 o contra-ataque. A primeira prévia da descrição ultrapassou o limite do teste. A versão menor passou preservando as somas de verificação dos dois arquivos entregues.
- O vídeo e a imagem têm remoção programada na publicação temporária da execução de teste. Não devem ser guardados no Git. O APK, o servidor e a branch principal permaneceram inalterados neste ensaio.
