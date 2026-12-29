# Launcher Station

Central de jogos para Android 8 ou posterior. Uma interface independente para organizar jogos instalados, com navegação por controle, teclado, mouse e toque. Funciona offline com perfis locais, sem cadastro online.

**Versão 3.0.1-pilot para testes.** Este repositório contém o projeto Android nativo. Ainda não há lançamento oficial nem compatibilidade certificada com aparelhos ou controles. O app abre os jogos Android do usuário. Inclui motores de PSP e PS2 (experimental) para dispositivos ARM64 ou x86_64. Nenhum jogo de console acompanha o APK.

## Começar na 3.0

Instale **Station-3.0.1.apk** e procure **Station 3.0.1**. A edição de teste usa o identificador `app.launcherstation.mobile.pilot3.r1` e armazena seus próprios perfis. Mantenha a instalação 2.0 e seus arquivos. A assinatura de laboratório muda quando um novo ambiente gera o piloto.

- Selecione um avatar, adicione um usuário ou entre como convidado. Para encerrar o convidado, toque na foto do perfil e confirme a limpeza.
- Abra a foto do usuário para configurar o PIN. A opção de acesso por Favoritos vale para o perfil selecionado. O PIN protege a entrada na interface. Outros perfis e o próprio Android continuam independentes.
- Em **Explorar**, selecione um dos destaques e abra a página oficial no Google Play. Consulte o preço e os requisitos no aparelho. Ao voltar, a Station reavalia os apps instalados. Os dados e a conta da loja permanecem no Android.
- Em **Opções do jogo → Organizar em pasta**, escolha uma coleção. Use **Biblioteca → Pastas** para filtrar. No menu rápido, role para acessar os controles, amigos, notificações, downloads e Wi-Fi.
- Em **Configurações → Som**, altere o volume individual da música e dos efeitos. Em **Tela e biblioteca**, escolha a taxa desejada. A tela e o Android determinam a taxa disponível, inclusive em DeX.
- **Central → Amigos** inclui mensagens entre perfis locais. A integração online e o servidor de catálogo são opcionais. O piloto não inclui um host de produção.

Consulte [as instruções e o catálogo da 3.0](STATION-3.md) e [os resultados medidos no piloto](VALIDACAO-3.md). As avaliações da 2.0 ficam como histórico.

## Sistema e biblioteca

A interface abre na horizontal, com perfis locais e navegação por toque, controle, teclado e mouse. Em **Central → Sistema**, teste o ritmo das animações e ajuste a qualidade de efeitos. **TV e controles** inclui um modo de tela externa. O painel de downloads organiza uma fila por perfil quando houver catálogo configurado.

Para desenvolvimento, consulte [arquitetura](ARQUITETURA.md), [testes](TESTES.md), [desempenho](DESEMPENHO.md), [segurança](SEGURANCA.md) e [pendências](PENDENCIAS.md). O piloto não é uma atualização direta do pacote de controle 0.19. Preserve a instalação existente.

## Mudanças em 0.19

- A opção **ISO/RAR · PS2** também recebe um RAR com uma única imagem de PS2 de até 5 GiB. O conteúdo é lido em processo isolado e o registro de inicialização é conferido. O cartão específico de Infinite World continua exigindo a edição correspondente.
- A cópia de PSP iniciada em um perfil é descartada se esse perfil deixar de ser o ativo durante a importação.
- O SHA-256 da edição v0.02 de Racing é verificado na instalação e de novo antes de abrir seus scripts.
- Os downloads feitos no navegador são importados pelo seletor do Android. A integração nativa opcional foi adicionada no piloto 2.0.

## Comece no celular

Abra **Launcher Station** na horizontal. Em **Quem está jogando?**, escolha **Jogador 1** ou **Adicionar usuário**. Escolha um avatar, digite o nome e toque em **Criar usuário**. Use o avatar no canto superior direito para **Trocar usuário**, **Editar perfil** ou ativar a entrada automática no último perfil. Para fechar a tela inicial de seleção, use o botão de energia. Esse botão só fecha o launcher.

### Instalação pela Biblioteca • 0.19

Em **Biblioteca → Todos**, os cinco jogos abaixo têm o botão **Instalar**. A Station pede um link temporário à página do autor apenas ao tocar no cartão. A instalação fica no perfil atual. Se o site pedir confirmação adicional ou se o arquivo mudar, o download automático para e o usuário pode acessar a página do autor ou importar uma ISO local. Os arquivos são enviados pelo itch.io diretamente ao dispositivo. Nada é espelhado no repositório.

| Jogo | Motor | Arquivo do autor |
| --- | --- | --- |
| [Dragon Ball Racing](https://goldenpsp.itch.io/dragon-ball-racing-ps2) | PS2 experimental | Protótipo v0.02 |
| [Giraffes Volleyball](https://nazdev32.itch.io/gvc2016-psp) | PSP | GVC2016 |
| [Zoth](https://megadrivermaniax.itch.io/zoth-zombie-invasion) | PS2 experimental | Versão PS2 |
| [Mazinger Z](https://megadrivermaniax.itch.io/mazinger-z-for-ps2) | PS2 experimental | Versão PS2 |
| [Sailor Moon RevengeX](https://megadrivermaniax.itch.io/sailor-moon-revengex) | PS2 experimental | Versão 3 |

**Dragon Ball Z: Infinite World** aceita a sua imagem local. Abra **ISO ou RAR** e escolha o arquivo em Downloads ou no Drive pelo seletor de documentos do Android. No caso de um RAR, informe a senha se necessário. Mantenha o launcher aberto e reserve espaço para o arquivo mais a imagem descompactada. O extrator roda em processo isolado, aceita um disco de até 5 GiB, ignora caminhos internos e descarta arquivos temporários ao concluir ou cancelar. A Station verifica os códigos SLUS-21842, SLES-55347 e SLPS-25905. O código no disco identifica a edição, sem garantir integridade ou desempenho. O arquivo fica no aparelho para uso offline no perfil escolhido. O APK e o repositório não contêm o jogo.

**Dragon Ball Racing** usa um adaptador experimental para a versão v0.02. O leitor confere o SHA-256 completo antes de carregar os scripts e modelos do disco. Acelere com X na tela, A no controle ou W no teclado. Vire com esquerda e direita ou A e D. As limitações do protótipo original continuam valendo.

**Saída de PSP**. Salve no próprio jogo antes de sair. Toque em **‹ Station**, use Voltar ou Esc para encerrar a sessão e retornar ao launcher. O atalho de pausa do motor fica desativado. O seletor da tela inicial acompanha a posição, o tamanho e a rolagem da capa.

Os componentes de leitura de RAR e execução de scripts são baixados na compilação e verificados em [prepare_player.py](checks/prepare_player.py). As licenças, os créditos e as instruções para recompilar ficam em [checks/runtime](checks/runtime) e nos recursos do APK.

O instalador confere a origem HTTPS, o caminho do arquivo, o ETag, o tamanho e os metadados do disco. Essas verificações identificam a versão esperada e arquivos incompletos, mas não autenticam o conteúdo com uma assinatura do autor. Os testes com discos simulados verificam instalação e seleção do motor. A jogabilidade no aparelho continua em avaliação.

### Outros jogos disponíveis

Em **Biblioteca → Todos**, escolha **Instalar** no cartão desejado. Depois do download, abra **Jogar**. Os atalhos são locais por perfil. O instalador confere o tamanho e o SHA-256 de PSP 2048 e Mars Colony antes de disponibilizá-lo. Os arquivos vêm das publicações dos desenvolvedores, sem espelho no repositório da Station.

- [PSP 2048](https://github.com/ShadowinFlight/PSP2048) tem 144 KiB. Use uma seta para começar. Combine as peças de mesmo valor com as setas, pause com círculo e reinicie com triângulo.
- [Mars Colony: Project Red](https://github.com/thieffran88/Mars_Colony_Project_Red_PS2) é uma ISO experimental de PS2 de 3,30 MB, com português. O teste no Android emulado chegou à escolha do idioma e não confirmou uma partida. Se os comandos não responderem, volte ao launcher pelo botão Voltar do Android. O título está marcado como teste.

Em **Biblioteca → Todos**, selecione **WebFest → Instalar** para baixar o jogo completo de PSP do [site de James Higgs](https://jum.pdroms.de/PSP/pspprog.html). A versão 1.2 tem 20 fases. O APK não inclui o jogo. O pacote de 655.075 bytes é obtido por HTTPS com a sua ação, sem redirecionamento, e conferido por tamanho e SHA-256 antes da extração. Reserve pelo menos 4 MB no aparelho. Depois de instalado, abra **Jogar** mesmo sem rede.

Use as setas esquerda e direita para mover a nave e X para disparar. Triângulo ativa a bomba com a barra cheia. R permite avançar antes da fase 10. Remover a cópia local também apaga os recordes na pasta do jogo.

#### Demo separada

Abaixo de **Meus discos** está **God of War: Chains of Olympus – Battle of Attica**, demonstração de PSP em inglês. A [PlayStation anunciou essa demo](https://blog.playstation.com/2007/09/27/god-of-war-chains-of-olympus-special-edition-demo-disc/). O arquivo vem do [PlayDreamCreate](https://playdreamcreate.com/), catálogo independente citado na [documentação do PPSSPP](https://www.ppsspp.org/docs/getting-started/how-to-get-demos-and-homebrew/).

1. Selecione **Instalar demo**. O download de 169 MB começa diretamente no app e pode consumir dados móveis. Reserve 205 MB livres. Mantenha a Station aberta.
2. Aguarde a verificação e selecione **Jogar demo**. O motor de PSP está integrado. Funciona offline depois da instalação. Em caso de falha, confira a conexão e toque em **Instalar** para recomeçar.
3. Para remover a demo, abra as opções dela na página Jogos e selecione **Remover cópia baixada**.

A Station aceita somente a versão cadastrada do pacote de demonstração UCUS98713 por HTTPS, sem redirecionamentos. Confere a versão do servidor (ETag), os tamanhos, o SHA-256 dos metadados iniciais e do diretório do ZIP, e o CRC32 do arquivo interno durante a transferência. Essas verificações detectam alterações de formato e corrupção. Não representam uma assinatura digital do editor. A instalação usa um arquivo temporário em pasta privada e não instala outro APK. Nenhum jogo é incluído no APK ou neste repositório. A disponibilidade do serviço de terceiros pode mudar.

#### Meus discos

**ISO · PS2** solicita acesso de leitura a uma imagem local sua pelo seletor do Android. A Station verifica o diretório raiz ISO 9660, SYSTEM.CNF e BOOT2. O acesso é por vínculo, sem duplicar a ISO. Se o provedor não permitir leitura por posição ou se o arquivo for movido, selecione o arquivo local novamente. Apenas o motor Play! recebe essa imagem. Não há suporte a CHD, BIN, jogos de PS3 ou PS4 nesse botão. Cada título precisa de testes próprios.

**ISO ou CSO · PSP** lê o identificador de disco e a estrutura PSP da imagem. Aceita ISO e CSO v1 de até 2 GiB. Chains of Olympus e Ghost of Sparta têm cartões próprios para edições reconhecidas. A demo fica separada. Use uma cópia sua de uma fonte confiável. O identificador não garante autenticidade, integridade nem compatibilidade com o motor. Outras imagens com identificador de PSP podem ser adicionadas, inclusive o teste de controle Station Pad (STAT00001).

- **Usar arquivo local** vincula sua imagem ISO ou CSO de PSP em modo de leitura, sem duplicá-la quando o provedor oferece acesso direto. Para certos endereços antigos da pasta Downloads, a Station pede confirmação para guardar uma cópia privada. Se mover o original, vincule novamente.
- **Opções → Baixar minha cópia da nuvem** abre o seletor de documentos do Android. Escolha sua cópia em um provedor já conectado ao aparelho. Mantenha o app aberto enquanto ele copia para o armazenamento privado. O limite é 2 GiB e o app reserva 64 MiB de espaço livre. Cancelar conserva o vínculo anterior. Substituir uma cópia offline remove a anterior da Station. O original fica no provedor.
- **Jogar** abre o motor integrado. **Opções → Abrir ajustes do PSP** permite conferir a interface sem uma imagem. Os perfis organizam atalhos separados. Os dados do motor e os saves ficam na instalação e são compartilhados entre perfis. Antes de desinstalar ou limpar o app, preserve os arquivos originais. A desinstalação exclui saves e cópias privadas.
- O teste do cabeçalho distingue os formatos. Não autentica o jogo nem garante que a imagem esteja completa. Use apenas cópias próprias e de procedência conhecida.

#### Motores de terceiros

[Play! 0.72](https://github.com/jpd002/Play-/tree/0.72), de Jean-Philip Desjardins, disponibilizado no [site do desenvolvedor](https://purei.org/downloads/play/stable/0.72/). O script extrai as bibliotecas nativas e a configuração a partir do APK verificado por SHA-256. O código de ligação JNI e a licença estão em [checks/play](checks/play). O motor roda no processo privado :ps2. A Station não inclui BIOS de console. Os controles virtuais de PS2 são digitais, com suporte adicional a eixos via controle físico. A compatibilidade é experimental.

[PPSSPP 1.19.3](https://github.com/hrydgard/ppsspp/tree/v1.19.3) de Henrik Rydgård e colaboradores, [GPL 2.0 ou posterior](https://github.com/hrydgard/ppsspp/blob/v1.19.3/LICENSE.TXT). Esta é uma integração independente. O script [prepare_player.py](checks/prepare_player.py) registra os insumos, hashes SHA-256 e as mudanças no código Java, incluindo armazenamento privado. Os binários nativos e recursos vêm da versão Android do projeto. Os avisos de licença estão em `assets/licenses` no APK. Para obter os fontes nativos e dependências use `git clone --recursive --branch v1.19.3 https://github.com/hrydgard/ppsspp.git`. Veja as [instruções de compilação](https://github.com/hrydgard/ppsspp/wiki/Build-instructions). Antes de redistribuir a versão integrada, revise as licenças e disponibilize o código-fonte correspondente.

### Novidades da versão 0.10

- Para ver a animação novamente, escolha **Configurações → Tela e biblioteca → Ver abertura**. Para a reprodução automática, ative **Animação de abertura** e mantenha a redução de movimento desativada. Um toque ou botão pula a animação.
- Ao criar ou editar um perfil, desça até o nome e confirme com Cruz ou A. Options ou Start abre o teclado diretamente. Mova o cursor com o direcional, escolha as letras e use **Concluir**. Quadrado apaga, Triângulo insere um espaço, L1 alterna maiúsculas e R1 alterna acentos. Confirme **Criar usuário** para salvar.
- Para pesquisar ou escrever recados, selecione o campo e confirme com o controle. Options ou Start também abre o teclado na tela que tiver um campo de texto disponível. O botão **Concluir** preenche o campo. Para enviar um recado, ainda é preciso confirmar o envio. Voltar descarta a edição.
- Em **Configurações → Controle**, use **Testar controle** antes de mapear. O assistente principal indica os dois botões de confirmação e retorno e as quatro direções. O segundo assistente permite atribuir dez botões adicionais. Pule as etapas de gatilhos que só transmitem valores de eixo. Cada assistente substitui o respectivo grupo no último passo.
- **Explorar → Explorar arquivos** e **Biblioteca → Arquivos → Explorar arquivos** abrem o seletor de documentos. O mesmo botão fica nas configurações de tela e biblioteca. Se o seletor abrir vazio, acesse **Downloads** no menu lateral.
- Para testar um aplicativo instalado, há **Brawlhalla** no filtro **PS4**. A opção **Livres → Shattered Pixel Dungeon** também apresenta a página de versões no GitHub. Instale o aplicativo pelo Android antes de adicioná-lo. Os arquivos APK e ZIP não são atalhos de jogo.

### Central

Abra **Central** ao lado de **Explorar**, pelo cartão da tela inicial ou pelo **Menu rápido**. Use L1 e R1, as setas ou toque nos nomes das seções.

- **Continuar jogando** lista os 12 jogos visíveis abertos mais recentemente. O Android e o próprio jogo decidem se retomam a sessão.
- **Troféus** reúne quatro conquistas locais. Bronze ao abrir um jogo, prata com três sessões, ouro com dois títulos e 30 minutos, platina ao manter o ouro e atingir dez sessões em três dias distintos.
- **Estatísticas** mostra tempo estimado, sessões e os sete últimos dias. O intervalo começa quando uma abertura confirmada tira o launcher de primeiro plano e termina no retorno ao mesmo processo. Conta até oito horas, inclusive pausas. O encerramento do processo pode perder a duração da sessão. Pause o registro ou limpe a atividade nessa tela.
- **Loja de temas** oferece quatro cores, três fundos fixos ou a arte do jogo, cinco avatares na edição de perfil e três versões sonoras dos efeitos incluídos. São variações de reprodução dos mesmos sons. A luz e as partículas móveis pausam fora da tela de jogos, com economia de bateria ou redução de animações.
- **Capturas** vincula até 64 imagens e vídeos por perfil. Escolha o jogo e o arquivo no seletor do Android. A mídia fica onde está e abre em um visualizador externo. Se perder o acesso, desvincule e selecione de novo.
- **Desempenho** consulta a carga e a temperatura da bateria, a RAM disponível e o espaço interno do Android. Os valores dependem do aparelho.
- **TV e controles** amplia os alvos da fileira e ajusta as margens. A saída HDMI ou DeX depende do dispositivo. Para testar desvio, mova e solte os dois analógicos. Deixe o controle em repouso por 1,5 s. O botão **Aplicar zona sugerida** ajusta a zona morta de navegação. A sugestão é indicativa e não altera a calibração do Android ou do jogo.

### Perfis locais

- Há cinco vagas no total, incluindo o **Jogador 1**. Esse perfil preserva os dados da versão 0.6. A edição do nome e do avatar mantém a biblioteca.
- Cada usuário tem sua própria seleção, favoritos, atalhos importados, artes personalizadas e preferências do launcher. O aplicativo conserva o acesso a um documento enquanto outro perfil usar o mesmo atalho.
- Os perfis funcionam dentro do mesmo usuário do Android. Qualquer pessoa com acesso ao launcher pode trocar de perfil. O armazenamento, o login e o progresso de um jogo externo continuam sob controle desse jogo.

### Início e central de controle

A fileira reúne atalhos e capas. Os cartões inferiores dão acesso à **Central de controle** pelo **Menu rápido**, à personalização e à Central. A central também permite pesquisar, adicionar um jogo, silenciar o menu e atualizar a biblioteca.

Toque em uma capa para selecionar o jogo e em **Jogar** para abrir. Também é possível deslizar pela fileira, usar o direcional ou girar a roda do mouse. Toque na animação inicial para pular.

### Ao tocar em Jogar

A arte selecionada ocupa a tela durante a transição. Em seguida, o Android abre o aplicativo instalado ou entrega o documento ao leitor compatível. O launcher não mede o progresso de carregamento de outro aplicativo. A tela de abertura e o tempo de espera do próprio jogo dependem do jogo e do Android.

- Em **Configurações → Tela e biblioteca → Animação ao iniciar jogo**, escolha **Padrão** (1,45 s), **Estendida** (2,6 s) ou **Desativada**. Reduzir animações também pula o efeito. A escolha vale para o usuário local.
- Em **Configurações → Som**, ajuste **Som ao iniciar jogo**. O volume geral e o modo silencioso têm prioridade.
- Use **Cancelar**, Voltar, Esc ou o botão de retorno do controle durante a abertura. Um segundo toque em Jogar não envia outro pedido enquanto o primeiro está em andamento.
- Para alterar a ilustração, selecione o jogo e use **Capa e fundo**. Sem banner, a arte automática aproveita o ícone do app.
- Quando você retorna ao launcher, ele volta à seleção do jogo aberto se continuar disponível. O sistema pode encerrar o launcher em segundo plano. Nesse caso a seleção salva continua associada ao perfil.

### Adicionar jogos

- **Biblioteca → Instalados** mostra os jogos visíveis do perfil atual e sua contagem. A busca roda ao abrir, ao voltar à tela e quando o Android avisa sobre instalações, atualizações ou remoções. A classificação do Android, os 16 identificadores do catálogo e 13 identificadores adicionais ajudam a reconhecer jogos. Os atalhos de arquivos têm seu próprio filtro.
- Em **Adicionar jogo → Escolher app instalado**, procure o nome do app, mesmo que ele esteja fora do catálogo. Use essa opção também para restaurar um jogo oculto. Para refazer a busca, acesse **Configurações → Tela e biblioteca → Atualizar jogos**. Apps sem atividade inicial visível ou em outro perfil podem não aparecer.
- Em **Adicionar jogo → Importar arquivo de jogo**, escolha um arquivo seu. O launcher cria um atalho local. Para abrir, o Android precisa de outro aplicativo que aceite o tipo do documento. Um programa que só aceita arquivos pelo seu próprio menu pode não aparecer. Um arquivo ISO ou CHD pode exigir recursos adicionais. Arquivos compostos por várias partes não são reunidos pelo launcher.
- Para excluir o atalho de um arquivo, segure a capa e escolha **Remover atalho**. O original continua no aparelho. Se o documento for movido ou o acesso expirar, importe novamente.
- Em **Explorar**, use os filtros PS2, PS3, PS4 e Livres para consultar as versões Android. O Google Play informa preço e compatibilidade antes da compra ou instalação. As categorias são referências de época. Os títulos não estão incluídos no APK.
### Biblioteca sem jogos incorporados

O APK contém apenas o launcher. Em **Biblioteca → Arquivos** ficam os atalhos dos documentos importados. **Todos** reúne esses atalhos e os aplicativos adicionados, enquanto **Favoritos** mostra os itens marcados com o coração. Na primeira abertura sem jogos detectados, você pode adicionar um jogo, explorar o catálogo ou refazer a busca.

Atualize por cima da versão de teste anterior para manter suas preferências. Na primeira inicialização, o aplicativo remove a seleção, os recordes e os ajustes dos minijogos retirados. Os favoritos de aplicativos, arquivos importados e ajustes gerais continuam no celular. Para reduzir o consumo de memória, as capas são decodificadas conforme entram na área visível. O cache de capas tem limite de 4 MiB.

### Capa e fundo

Para jogos instalados, o app procura o logotipo e o banner fornecidos pelo pacote Android. Quando indisponíveis, cria uma apresentação com o ícone e as cores do app. Nenhuma consulta sobre a lista de apps é enviada a serviços de imagens.

Selecione um jogo instalado ou arquivo e toque em **Capa e fundo**. Uma imagem pode valer para os dois espaços. Para controlar o corte, escolha uma capa quadrada e um fundo horizontal separadamente. Use JPEG, PNG ou WebP com até 12 MB e 80 megapixels. O launcher salva uma cópia redimensionada no espaço privado do aplicativo. **Restaurar arte automática** remove a cópia. As imagens originais permanecem no telefone.

Toque na engrenagem para testar controle, teclado e mouse. Em **Som** é possível ouvir os oito efeitos. Em **Tela e biblioteca**, ajuste o brilho do cenário, a animação de abertura, o destaque e as dicas na tela. A orientação horizontal segue o sensor nos telefones compatíveis. Tablets e janelas redimensionáveis podem ter outra proporção. O app não substitui a tela inicial do sistema.

## Recursos

- Consulta atividades iniciáveis, filtra jogos classificados pelo sistema ou reconhecidos pelo catálogo e permite incluir manualmente apps visíveis.
- Busca jogos em segundo plano enquanto a interface está aberta. Favoritos, jogos ocultos, perfis e preferências são privados do aplicativo.
- A seção Explorar reúne 16 jogos Android com links para o Google Play, incluindo SuperTuxKart, Shattered Pixel Dungeon e Unciv. A instalação fica a cargo da loja.
- Navegação pelo direcional, analógico e teclas de seta. A e B confirmam e voltam. L1 e R1 alternam abas. Start abre o menu rápido. O padrão dos gatilhos L2 e R2 navega entre capas e atalhos. É possível inverter cada eixo e atribuir ações de menu a X, Y, Start, Select, L3 e R3. O mapeamento real dos botões depende do Android.
- Em Configurações, escolha Controle, Teclado, Mouse, Som ou Tela e biblioteca. O launcher permite escolher o analógico, regular a zona morta entre 10% e 80%, ajustar a velocidade de repetição e trocar confirmação e retorno.
- As teclas J, F, P e M abrem o jogo, alternam o favorito, adicionam um aplicativo e abrem o menu rápido. Use Enter, espaço ou Enter numérico para confirmar, Esc para voltar e Tab ou Shift + Tab para alternar abas. Escolha um atalho para atribuir outra letra ou dígito. As teclas W, A, S e D ficam reservadas para navegação opcional.
- No mouse, ajuste a velocidade e o sentido da roda, os botões direito (sobre uma capa), central e laterais e o tempo para seleção pelo ponteiro. Há uma área de teste em cada categoria de acessórios.
- O volume dos oito efeitos, o som de navegação e a redução de animações são ajustes gerais.
- Em um jogo, abra os três pontos e escolha **Configurar acessórios** para criar um perfil com uma cópia dos controles gerais. Os ajustes são independentes até escolher **Usar ajustes gerais**. É possível salvar também o acessório preferido. A configuração dos comandos durante a partida depende de cada jogo.

### Testar um acessório

1. Conecte o dispositivo por USB com suporte a dados ou emparelhe pelo Bluetooth do Android. No caso de cabo, o telefone deve oferecer suporte ao periférico e pode exigir um adaptador OTG.
2. Abra **Configurações → Controle**, **Teclado** ou **Mouse**. Confira o nome informado pelo Android e abra **Testar**. Mova o analógico, use as teclas ou gire a roda. Use Voltar para sair do teste.
3. Repita desconectando e reconectando o dispositivo. Se o analógico se mover sozinho, aumente aos poucos a zona morta. O launcher só recebe eventos direcionados à sua janela. Alguns fabricantes reservam botões e atalhos ao sistema.

### Diagnóstico de controle

Em **Central → TV e controles → Testar e calibrar**, pressione um botão e mova os dois analógicos. A linha superior indica o que o Android reconhece. A leitura USB conta acessórios visíveis, inclusive teclados e mouses. Uma correspondência de fabricante e produto é apenas um indício. O teste não abre a conexão USB nem solicita acesso exclusivo ao dispositivo.

- Use **Atualizar USB** após mudar de porta no hub. Teste uma conexão por vez. Para isolar o hub, compare com uma conexão direta usando um adaptador de dados compatível. No Bluetooth, confira o pareamento nas configurações do sistema.
- Se aparecer **Tecla recebida**, toque em **Mapear botões**. Indique A, B e as quatro direções, sempre no mesmo dispositivo. Pule as setas se o direcional já aparecer como eixo. Os seis passos substituem o mapa daquele perfil ou jogo. Voltar cancela. **Restaurar padrão** na seção Controle apaga o mapa e restaura os ajustes dessa seção.
- O mapa manual usa o identificador local do acessório. Ao mudar entre USB e Bluetooth o Android pode identificá-lo como outro dispositivo. Refaça o mapeamento se necessário. Campos de texto continuam recebendo as teclas normais.
- B e Y aparecem no diagnóstico sem fechar a tela nem mudar a calibração. Segure B por um segundo, toque em **Encerrar teste** ou use Voltar para sair.
- Se os comandos aparecem aqui e só falham na partida, verifique o suporte ao acessório e o mapeamento dentro do jogo. O launcher não envia ações a outros apps.

## Compilar

Use Python 3.9+, JDK 17, Android SDK 36, Build Tools 35.0.0 e Gradle 8.13. Defina ANDROID_HOME ou configure o Android SDK no Android Studio. Abra a raiz deste repositório como projeto Gradle. A versão inicial requer Gradle instalado localmente.

```sh
gradle :app:assembleDebug :app:lintDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para verificar as regras da biblioteca, os perfis, a migração, as entradas, os limites de imagens e o manifesto, execute `bash checks/check.sh` com JDK 17 ou 21 e Python 3. Use também `python3 checks/verify_apk.py caminho/do/app.apk` com ANDROID_HOME configurado. A opção `--previous` confere a compatibilidade de assinatura e a ordem das versões. A execução manual de Android no GitHub Actions gera um artefato de teste com validade de sete dias se a compilação, a verificação do pacote e o Android Lint passarem. O ambiente temporário de CI gera sua própria chave de depuração. Uma instalação só aceita atualização assinada com a mesma chave. Não desinstale a sua cópia se quiser manter as preferências locais.

## Validação

O comando de testes cobre 172 mil cenários gerados com sementes fixas e casos de regressão individuais. São 24 mil cenários de entrada, mapeamento e limites de eixos, 24 mil de atividade e calibração e 36 mil cenários para a fileira, os usuários locais e a abertura de jogos. Há mais 12 mil cenários para a verificação de arquivos no cartão de PSP. Mais 4 mil exercitam o instalador de demonstrações. Os outros 72 mil cobrem biblioteca, navegação, acessórios, imagens, importação e migração de perfis. A verificação do APK rejeita recursos dos jogos retirados. Testes locais das regras complementam os testes de uso no Android. A compatibilidade física de periféricos e a fluidez em cada aparelho precisam de validação própria.

## Privacidade e colaboração

O manifesto solicita apenas INTERNET. Os downloads de jogos e da demo, o catálogo configurado e funções de rede do motor integrado podem usar essa conexão. A integração não solicita localização, câmera, microfone ou acesso global ao armazenamento. O perfil online só é ativado por uma ação explícita. O serviço recebe o apelido, os convites e as mensagens. Mostrar o jogo aos contatos começa desligado. O seletor do Android concede acesso só aos documentos escolhidos. O atalho retém o acesso de leitura ao arquivo e compartilha a leitura com o aplicativo usado para abri-lo. A lista local não é transmitida. O acesso ao Google Play é uma ação explícita e abre outro aplicativo. Os serviços e jogos externos têm políticas próprias.

Ao relatar bugs, inclua o modelo do aparelho, a versão do Android, o acessório e os passos para reproduzir. Oculte nomes de apps e outras informações particulares nas capturas. Não envie credenciais, chaves, registros pessoais ou relatos de vulnerabilidades em issues públicas.

Projeto independente sem vínculo com fabricantes de consoles ou desenvolvedores dos jogos. A licença de distribuição do código ainda será definida pelo titular.
