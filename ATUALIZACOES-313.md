# Station 3.0.13 · Atualizar mantendo os jogos

## No celular

Para quem tem a 3.0.11 ou a 3.0.12 da linha BT3 assinada, abra o APK e escolha **Atualizar**. Se o Android oferecer remover o aplicativo ou indicar um conflito, pare e mantenha a instalação existente. Nunca use a desinstalação ou a limpeza de dados para resolver uma atualização.

Entre no mesmo perfil local. A lista de jogos baixados funciona sem acessar o catálogo. Na primeira abertura de cada perfil, a Station cria um pequeno registro por download concluído. Não copia a ISO. Se faltar o vínculo de um jogo protegido, a Station verifica os bytes locais antes de refazer a entrada. Essa conferência pode levar alguns instantes em um jogo grande. A biblioteca também oferece **Downloads → Jogos salvos e atualizações → Conferir jogos**.

Para manter uma cópia da mídia fora da Station, mantenha o jogo pressionado e escolha **Salvar cópia no celular**. A cópia ocupa espaço e não inclui cartões de memória. A proteção desta versão é local. Não cobre um celular perdido, desinstalação, limpeza de dados, exclusão do perfil, jogos apagados, arquivos corrompidos ou perda da permissão de um arquivo externo. O convidado é temporário. O cache de **Jogar por partes** pode ser descartado pelo Android e não constitui uma instalação offline.

A 3.0.9 pertence a outra instalação. Mantenha-a se houver jogos nela. Para outras instalações que já ofereçam exportação, use a cópia antes de trocar de linha. A 3.0.13 não ganha acesso aos arquivos privados de uma instalação diferente.

## O que é preservado

O pacote de distribuição é `app.launcherstation.mobile.station.bt3`. O código sobe de 42 para 43. O certificado SHA-256 é `e64fee08b7f7acbad827e18c596efeb2aadb2bf1ea41893e53fca1ab1bf057a7`. A chave continua local. Os perfis mantêm os identificadores permanentes, os nomes das preferências, as pastas privadas de jogos, os arquivos de salvamento e as transferências em andamento. Se o Android interromper uma transferência, use **Retomar** com a mesma edição disponível no catálogo.

Os registros `.station-v1` ficam ao lado dos arquivos de mídia em `no_backup/psp-<perfil>`. Cada registro inclui a versão do formato, o perfil, o identificador do catálogo, o nome relativo da mídia, o título, o tamanho, a data, o resumo SHA-256 e indicadores da biblioteca. O CRC detecta danos no registro. Um arquivo temporário é sincronizado e renomeado antes de concluir o download. Uma interrupção depois da renomeação da mídia e antes de gravar as preferências pode assim ser reparada na próxima abertura.

A migração usa o resumo já registrado pelas versões anteriores. Ela não substitui dados existentes. Antes de recuperar uma entrada ausente, exige um arquivo completo com tamanho e resumo correspondentes. Rejeita arquivos de outro perfil, registros ambíguos e cópias parciais. A remoção de um jogo desvincula o registro. Uma mídia que já havia perdido todos os metadados antes da primeira execução desta versão não é identificada por tentativa.

## Gráficos de PS2 e diagnóstico

Na 3.0.12, a instalação completa ficava lenta nos menus do Moto G34. Ao entrar em Duelo com OpenGL, o jogo voltava à Station. A mesma transição deve ser testada separadamente do leitor por partes. O celular físico ainda precisa de medição durante a partida e de um registro do processo se ele voltar a encerrar.

Nesta revisão o motor Play! usa o código `fcca0c4ad8dc6cbc4f182194a067247a9c564f7c` com as adaptações de controles e relógio da Station. Em **Estável** com **Usar Vulkan** desmarcado, o motor evita as extensões opcionais de leitura do framebuffer, mantém a CPU emulada em 100% e apresenta o vídeo diretamente em uma SurfaceView. A saída no G34 tem limite de 480 × 360, com proporção 4∶3. Nos demais modelos esse limite é 640 × 480. A resolução de saída é diferente da resolução de cálculo do PS2.

O G34 começa com essa combinação na primeira execução da 3.0.13 para cada jogo com opções de desempenho. Isso evita reutilizar uma troca automática de driver feita por versões anteriores. Depois, o usuário pode escolher outro perfil. Ao voltar de um encerramento inesperado, a Station consulta a causa disponível no Android 11 ou superior e pode exibir o código e o status do processo. O contador em Hz mede a evolução do relógio emulado. Ele não mede os quadros que a tela física efetivamente exibe.

## Validação desta revisão

- [Motor para ARM64 e x86-64](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53312434863). O fluxo de entrega exige os dois resumos aprovados das bibliotecas nativas.
- [Compilação, regras e lint](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53313608565). Foram executadas 7.785 verificações do índice local. Elas incluem isolamento entre perfis, registros ambíguos, interrupção e recuperação. São verificações automáticas, sem simular partidas.
- [Android 14 e 15](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53312797806). Com mídia sintética, os dois emuladores executaram a saída direta em OpenGL, retomaram a leitura depois da interrupção, reutilizaram o cache e recuperaram a entrada do download sem segunda transferência. O Android 15 exercitou a seleção do modelo G34 e uma leitura além de 2 GiB. A GPU permaneceu virtual nos dois casos.
- [Atualização assinada e Duelo local](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53313608454). A prova usa o APK 3.0.12 distribuído, correspondente ao SHA-256 `7da900e22924ab7ee5fef02f547cda2185cfcc66eab1a91b675f5e60e77a7230`, e o APK 3.0.13 da revisão `04b72ad2e6ce1986bb01d2c67159f40f328136f3`. O Android 14 estava em modo avião. O ambiente descartável preparou uma instalação da edição americana do disco de 3.020.816.384 bytes na biblioteca antiga. O próprio Android fez a atualização com `adb install -r`. O teste não mede a velocidade do download no telefone.
- O identificador do aplicativo, o arquivo de mídia e seu SHA-256 permaneceram iguais. Dois perfis de teste, um marcador de salvamento, uma transferência parcial e a permissão de notificação foram preservados. O cenário de recuperação removeu apenas metadados sintéticos para conferir a reconstrução por SHA-256.
- Pelo botão **Jogar**, o jogo iniciou sem usar o modo por partes. A sessão do emulador mostrou o salvamento no cartão virtual, Duelo, 1P vs COM, Single Battle, Goku contra Vegeta, Wasteland – Noon e dois acertos totalizando 440 de dano. A tela permaneceu no PS2 após o ataque. A partida não foi concluída.
- A execução x86-64 de 3 GiB com SwANGLE por software, em 640 × 480, foi lenta. O contador ficou em torno de 2 Hz no combate e chegou a marcar zero momentaneamente. O teste demonstra a passagem até o combate nesse ambiente. Falta medir a fluidez e investigar o fechamento no Moto G34 físico com Android e driver gráfico reais. O ensaio usa somente o jogo já instalado na entrada do emulador. Nenhum jogo integra o APK ou o repositório.

O APK de teste de 39.714.562 bytes foi baixado sem login e conferido por SHA-256. O resumo foi `9e3adbd5aa1d37df5ab73c5c943dc988473d30e47ec789e208f53db52e02b9b3`. A entrega expira automaticamente. A mídia usada na validação ficou somente no ambiente temporário de teste.
