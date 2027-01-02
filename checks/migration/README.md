# Cópia local da ISO da 3.0.9 para a 3.0.11

**Preserve a Station 3.0.9 e os dados dela.** O atalho na 3.0.11 apenas inicia a 3.0.9. Para usar o motor da 3.0.11, a nova instalação precisa importar o arquivo ou recebê-lo do catálogo.

## Quando a cópia é possível

O Android convencional impede a leitura da biblioteca interna de outro aplicativo. O arquivo da 3.0.9 fica em uma pasta excluída dos backups. A instalação usa uma chave antiga que não está disponível para assinar uma atualização com exportação. Ativar a depuração USB não torna esse APK depurável.

Se o aparelho não possuía acesso administrativo, pare aqui. Não desbloqueie o bootloader para tentar recuperar a ISO. Esse processo pode restaurar os dados de fábrica. Mantenha a cópia original até ter outra fonte.

## Somente para um aparelho próprio com root já instalado e autorizado

O [script de cópia local](https://github.com/felipeferreiraxx/Launcher-Station/blob/b4793be53ef904c539532bee985a0ad588778307/checks/migration/copiar-309.sh) seleciona apenas a ISO original USA ou PAL do Tenkaichi 3 no perfil da Station indicado. A cópia fica em Downloads, fora do diretório privado. Não inclui cartões de memória, progresso das lutas, capas ou configurações. A ferramenta não configura root. Uma política local do Android ainda pode impedir a leitura mesmo em aparelhos com root.

1. Mantenha as duas versões instaladas. Feche a partida e aguarde qualquer gravação ou importação pendente. Reserve **7 GB livres**, além da cópia que já existe. A pasta Downloads e a 3.0.11 precisarão de espaço para uma cópia cada.
2. Confira o código e salve o [arquivo desta revisão](https://github.com/felipeferreiraxx/Launcher-Station/raw/b4793be53ef904c539532bee985a0ad588778307/checks/migration/copiar-309.sh) sem alterar o conteúdo com o nome `copiar-309.sh`. A versão testada usa finais de linha LF e SHA-256 `1bb4a509f7f9bff59fe009cc3deec455ebf4ff445dde0f81cb4d7fa74e96ab69`. Use somente um ambiente de administração local já autorizado, com uma cópia revisada em local confiável. O script não usa a internet nem envia a ISO ao computador.
3. Na pasta onde guardou o arquivo, execute `sh copiar-309.sh` no terminal administrativo do Android. Por padrão ele usa a biblioteca inicial da Station, identificada por 0. Caso tenha mais de um perfil, só indique o número real de armazenamento do seu perfil como argumento. O número pode ser diferente da posição na tela.
4. Após a mensagem de cópia verificada, abra **Station 3.0.11 → Adicionar jogo → Tenkaichi 3 • importar ISO de PS2**. Selecione o arquivo em **Downloads → Station-309-USA** ou na pasta correspondente à edição PAL. Mantenha a Station aberta durante a conferência.
5. Abra a biblioteca da 3.0.11, confira a edição e teste uma luta. Se ocorrer algum erro, mantenha o original. O utilitário não apaga a ISO de origem nem substitui arquivos existentes no destino.

## Validação

Na [execução em Android 14](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53304169947) da revisão `b4793be`, os dois APKs de distribuição foram instalados em um emulador em modo avião. Os certificados diferem. Ambos têm backup desativado e não são depuráveis. O acesso normal via ADB foi recusado e o utilitário parou sem alterar arquivos.

Um segundo teste usou os privilégios do emulador descartável. Para evitar qualquer mídia comercial, o teste substituiu os critérios de tamanho e identificação pelos de um arquivo sintético de 114.688 bytes. Conferiu todos os bytes do original e da cópia e repetiu a operação sem sobrescrever o destino. A verificação não incluiu a importação de uma ISO comercial, um aparelho físico nem uma partida.

Referências oficiais do Android sobre [arquivos internos](https://developer.android.com/training/data-storage/app-specific), [exclusões de backup](https://developer.android.com/identity/data/autobackup), [depuração](https://developer.android.com/studio/debug/device-file-explorer) e [desbloqueio do bootloader](https://source.android.com/docs/core/architecture/bootloader/locking_unlocking).
