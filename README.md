# Launcher Station

Central de jogos para Android 8 ou posterior. Uma interface independente para organizar jogos instalados, com navegação por controle, teclado, mouse e toque. Funciona sem conta no launcher e sem servidor próprio.

**Versão 0.3.0-alpha para testes.** Este repositório contém o projeto Android nativo. Ainda não há lançamento oficial nem compatibilidade certificada com aparelhos ou controles. O app abre os jogos Android do usuário. Não emula consoles, não fornece jogos de console e não injeta comandos em outros aplicativos.

## Primeiro teste no Android

Coloque o telefone na horizontal e abra **Launcher Station**. Toque numa capa ou deslize sobre a fileira. O fundo e o destaque acompanham a seleção. Toque em **Jogar** ou de novo na capa para abrir o jogo selecionado.

- Os oito cenários de **Orbital Eclipse** a **Volt Runner** são temas do minijogo de memória **Pares Estelares**. Cada um tem cartas e conquistas locais. Abra o perfil no canto superior para restaurar temas ocultos.
- Os jogos detectados usam os próprios nomes e ícones. Toque em **Adicionar jogo** para incluir manualmente um aplicativo ou restaurar um item oculto.
- Em **Biblioteca**, filtre por favoritos, instalados ou incluídos. A lupa pesquisa a coleção. A sacola abre o catálogo de links para o Google Play.
- Toque na engrenagem para abrir **Configurações**. Em **Som**, toque em **Ouvir efeitos**. Em **Tela**, reduza as animações se desejar. O menu rápido também abre os acessórios.

O aplicativo não substitui a tela inicial do telefone. A orientação horizontal segue o sensor nos telefones compatíveis. Em janelas redimensionáveis, telas externas e tablets, o sistema pode escolher outra proporção.

## Recursos

- Consulta atividades iniciáveis, filtra jogos classificados pelo sistema ou reconhecidos pelo catálogo e permite incluir manualmente apps visíveis.
- Atualiza a lista ao voltar para o app. Favoritos, jogos ocultos, perfis e preferências são privados do aplicativo.
- A seção Explorar leva às páginas oficiais de SuperTuxKart, Shattered Pixel Dungeon e Unciv no Google Play. Não inclui os jogos ou instaladores.
- Navegação pelo direcional, analógico e teclas de seta. A e B confirmam e voltam. L1 e R1 alternam abas. O botão de início abre o menu rápido.
- Em Configurações, escolha Controle, Teclado, Mouse, Som ou Tela. O launcher permite escolher o analógico, regular a zona morta entre 10% e 80%, ajustar a velocidade de repetição e trocar confirmação e retorno.
- As teclas J, F, P e M abrem o jogo, alternam o favorito, adicionam um aplicativo e abrem o menu rápido. Escolha um atalho para remapeá-lo. As teclas W, A, S e D ficam reservadas para navegação opcional.
- No mouse, ajuste a velocidade e o sentido da roda, o comportamento do botão direito e a seleção por permanência do ponteiro. Há uma área de teste em cada categoria de acessórios.
- O volume dos cinco efeitos, o som de navegação e a redução de animações são ajustes gerais.
- Em um jogo, abra os três pontos e escolha **Configurar acessórios** para criar um perfil com uma cópia dos controles gerais. Os ajustes são independentes até escolher **Usar ajustes gerais**. É possível salvar também o acessório preferido. A configuração dos comandos durante a partida depende de cada jogo.

## Compilar

Use JDK 17, Android SDK 36, Build Tools 35.0.0 e Gradle 8.13. Defina ANDROID_HOME ou configure o Android SDK no Android Studio. Abra a raiz deste repositório como projeto Gradle. A versão inicial requer Gradle instalado localmente.

```sh
gradle :app:assembleDebug :app:lintDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para verificar as regras da biblioteca e o manifesto, execute `bash checks/check.sh` com JDK 17 ou 21 e Python 3. Use também `python3 checks/verify_apk.py caminho/do/app.apk` com ANDROID_HOME configurado. A opção `--previous` confere a compatibilidade de assinatura e a ordem das versões. A execução manual de Android no GitHub Actions gera um artefato de teste com validade de sete dias se a compilação, a verificação do pacote e o Android Lint passarem. O ambiente temporário de CI gera sua própria chave de depuração. Uma instalação só aceita atualização assinada com a mesma chave. Não desinstale a sua cópia se quiser manter as preferências locais.

## Privacidade e colaboração

O manifesto não solicita permissões. A lista local não é transmitida. O acesso ao Google Play é uma ação explícita e abre outro aplicativo. Os serviços e jogos externos têm políticas próprias.

Ao relatar bugs, inclua o modelo do aparelho, a versão do Android, o acessório e os passos para reproduzir. Oculte nomes de apps e outras informações particulares nas capturas. Não envie credenciais, chaves, registros pessoais ou relatos de vulnerabilidades em issues públicas.

Projeto independente sem vínculo com fabricantes de consoles ou desenvolvedores dos jogos. A licença de distribuição do código ainda será definida pelo titular.
