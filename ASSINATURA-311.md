# Station 3.0.11 · Atualizações no Android

## Quem já usa a 3.0.9

Se a sua única cópia do jogo está na 3.0.9, preserve o aplicativo e os dados. Para evitar outra transferência, selecione **Menu rápido → Downloads → Abrir a Station 3.0.9** e escolha o jogo no perfil que fez o download. Com a versão anterior visível no mesmo perfil do Android, ao selecionar o Tenkaichi 3 na loja a Station também oferece abrir a 3.0.9, importar um arquivo local ou baixar nesta versão.

O atalho abre a atividade inicial da outra Station. A execução do jogo continua na 3.0.9 com as opções daquela versão. A existência do aplicativo anterior não confirma que o download terminou. A 3.0.9 salva jogos em `getNoBackupFilesDir()`, com backup desativado, sem provedor para compartilhamento nem comando para exportar a cópia. A assinatura usada na compilação antiga era temporária. A 3.0.10 e a 3.0.11 têm pacotes próprios e não conseguem ler o diretório da 3.0.9.

Na 3.0.10 ou na 3.0.11, para jogos de catálogo já instalados, mantenha o cartão pressionado em **Jogos**, escolha **Salvar cópia no celular** e indique uma pasta local com espaço. Para usar a cópia em outra versão, escolha **Adicionar jogo** e selecione o arquivo. A cópia da mídia não leva os cartões de memória nem as preferências. Consulte [Downloads, capas, notificações e recuperação do PS2](DOWNLOADS-310.md).

O Android padrão não permite a transferência privada. Consulte o [teste de acesso e cópia local](checks/migration/README.md) antes de tentar recuperar a mídia. O procedimento de cópia exige que o usuário já tenha acesso administrativo ao aparelho.

## Identidade permanente

- Branch de teste `codex/station-311-assinatura`. O APK usa `app.launcherstation.mobile.station.bt3` e código de versão 41. Mantenha esse identificador e a mesma chave em todas as atualizações desta linha. Aumente o código a cada nova versão.
- Certificado público SHA-256 `e64fee08b7f7acbad827e18c596efeb2aadb2bf1ea41893e53fca1ab1bf057a7`. A chave RSA de 3072 bits reside fora do repositório, protegida pelo Windows com DPAPI no escopo do usuário. A conta e o perfil do Windows precisam ser preservados. O certificado público e o APK não recuperam uma chave perdida. Antes de trocar de PC ou reinstalar o sistema, prepare uma cópia de recuperação protegida em local privado e valide a restauração.
- Na falta da chave, interrompa a distribuição. Nunca gere automaticamente outra identidade. Nenhuma chave privada, senha ou arquivo de jogo deve ir para o GitHub, logs, artefatos ou APK.

## Como validar outra entrega

1. Confira a revisão e o fluxo antes de autorizar qualquer assinatura. O Gradle prepara APKs sem assinatura com `-Ppilot3 -Pbt3Pilot`. O parâmetro `-PstationPreviousTest` serve apenas para a versão sintética de código 40. Para outro lançamento atualize os códigos e as validações do Gradle, do script local, do verificador, do laboratório e do fluxo. Compare com o último APK real se disponível.
2. O fluxo alinha os APKs e usa o apksig das ferramentas Android 35.0.0 para preparar os dados de assinatura v2. A branch de testes `codex/station-311-pedidos` recebe apenas metadados, certificado público, resumos e assinaturas públicas. Valide o commit de origem, os hashes, o identificador da execução e a alteração da branch. A assinatura local pressupõe confiança na compilação revisada e no executor do GitHub.
3. No PC de assinatura, execute uma cópia revisada de `checks/signing/Sign-Station.ps1` no PowerShell 7.3 ou mais recente, passando `-RequestFile`, `-ExpectedSource`, `-ExpectedRun` e a pasta privada com `-Vault`. Informe o SHA completo da revisão de origem e o número da execução, obtidos separadamente. Não execute scripts enviados em pedidos de terceiros. O script exige o certificado local, o formato de assinatura esperado e as versões autorizadas. A resposta JSON leva somente as assinaturas públicas e os identificadores usados para conferir a entrega.
4. Confira a resposta no apksig, no apksigner e em `checks/verify_apk.py`. Verifique as permissões, a integridade e a ausência de mídias e credenciais. Teste `adb install -r` no emulador descartável antes da liberação. O script `checks/signing/upgrade.sh` é exclusivo desse ambiente e usa um arquivo sintético. Nunca o rode em aparelho pessoal.
5. O fluxo desta revisão tem um bloqueio pelo commit pai e pela primeira tentativa. Ele cria uma pré-versão única, verifica o download público e agenda a remoção do arquivo e da tag após uma hora. Repetir a entrega exige nova autorização e revisão.

## Evidências e limites

- [Verificações da revisão 2ec1168](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53302574462). A compilação de desenvolvimento, as verificações do APK e o lint passaram. A simulação de regras registrou 72.000 cenários e 497.326 asserções. No Windows, 12 pedidos com campos inválidos foram recusados antes da assinatura.
- [Dois APKs assinados e atualização em Android 14](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53302574684). Um emulador x86_64 em modo avião recebeu primeiro o código 40 de laboratório e depois o 41 com `adb install -r`. Os dois usam o código da 3.0.11. A verificação confirmou o identificador de usuário (UID) do aplicativo, a permissão de notificações, o registro da biblioteca, a identidade do arquivo, os marcadores nas extremidades e o tamanho de 3.020.816.384 bytes após duas aberturas. O arquivo é esparso e sintético. Não ocorreu download, migração de jogo nem execução de uma luta nesse teste.
- O APK de 39.677.698 bytes foi baixado sem login e teve SHA-256 `742e351959bec143232c1311879c599b37768f971296c51393291af7e86e7a6b`, igual ao da compilação. A remoção do link foi programada para uma hora após a publicação.
- [Atalho para a instalação antiga](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53303309815). O teste em Android 14 instalou os dois APKs de distribuição após validar os respectivos hashes. No modo avião, entrou no perfil de teste, abriu o menu rápido com M, selecionou Downloads e acionou o botão da 3.0.9. A atividade antiga assumiu o primeiro plano e o caminho do pacote foi preservado. Não havia dados de jogador nem jogos reais nesse dispositivo.
- Ainda é necessário testar uma luta no Moto G34 e verificar a atualização seguinte a partir da 3.0.11 no aparelho. O teste de atualização cobre somente versões que compartilham a nova identidade.
