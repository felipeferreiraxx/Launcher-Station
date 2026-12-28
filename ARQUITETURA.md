# Arquitetura do Launcher Station

O projeto usa Java 17, Views do Android e Gradle. O ponto de entrada é MainActivity. O perfil local ativo define as preferências, a pasta de imagens de jogos e o diário. O modo Início do Android é opcional. Contas de jogador e serviços sociais ficam fora da experiência local.

## Abertura, biblioteca e navegação

StationIntro e UserScreen controlam a primeira entrada. MainActivity.scan consulta atividades iniciáveis em uma fila de trabalho, agrega documentos importados e só aplica o resultado da revisão mais recente. A tela inicial usa StationHome e Rail. A posição selecionada define o cartão, o anel e a área de destaque. A biblioteca combina categoria Android, catálogo conhecido e inclusões ou ocultações do usuário.

AccessoryInput encaminha teclas, eixos e mouse. AccessoryPanel e ControlPrefs gerenciam padrões e preferências por jogo. ProfileKeys edita campos usando controle. A Station respeita a configuração própria de aplicativos externos.

## Execução e retorno

GameLauncher possui um pedido ativo por vez. LaunchState aguarda preparação e animação antes de transferir o controle. O sistema inicia a atividade de destino. Na volta, a Station registra atividade estimada do perfil e reconsulta o catálogo. Os motores integrados rodam em processos separados. O leitor de arquivos compactados é um serviço isolado.

## Central e diagnóstico

Hub reúne o diário, temas, capturas, acessórios, TV, desempenho e downloads. LivingRoom observa a tela externa, o estado de energia e temperatura e o tempo sem entrada. O teste de fluidez mede intervalos de animação da própria interface.

## Transferências

StationCatalog recebe um catálogo público por HTTPS. O arquivo parcial é vinculado ao perfil, ao identificador e ao SHA-256 publicado. A fila guarda no máximo 32 referências. Recuperar a fila consulta o catálogo de novo. A transmissão requer iniciativa do usuário. Um item só se torna jogável depois de conferir o tamanho, hash, estrutura e perfil. A API de teste usa metadados artificiais e um diretório de disco sem executável funcional.
