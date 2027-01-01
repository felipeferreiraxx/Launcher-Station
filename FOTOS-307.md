# Station 3.0.7 • controles físicos e fotos

Branch `codex/station-306-biblioteca`, revisão do cliente `607e76ff0927a5164e0833b331c669809d4d5a7c`. Piloto `app.launcherstation.mobile.pilot3.r7` com código 37. A assinatura de laboratório é descartável e os dados são independentes. Preserve a instalação anterior.

## Uso

- Jogos internos usam StationPad para toque. Ao conectar um controle reconhecido pelo Android como gamepad ou joystick, todos os botões e o menu de toque somem. Voltar encerra o jogo. Ao remover o último controle os botões voltam. Teclado, mouse, direcional simples e dispositivos virtuais do sistema não desligam os botões.
- Em Biblioteca, pressione **Foto** no cartão local ou online. Escolha capa, fundo, ambos ou restauração da arte automática. Uma imagem escolhida no aparelho pertence ao perfil e não vai para o catálogo. JPEG, PNG ou WebP de até 12 MB. O seletor é o do Android.
- Uma foto local tem prioridade. O catálogo pode informar um resumo SHA-256 da capa compartilhada. A Station só busca a imagem no servidor configurado e verifica o resumo. Se o jogo tiver arte embutida, PspDisc lê ICON0.PNG para a capa e PIC1.PNG para o fundo em ISO ou CSO. As miniaturas online usam no máximo 12 blocos de 64 KiB por tentativa, em uma fila separada, com validação da resposta HTTP 206. Sem arte utilizável o cartão exibe iniciais e título. O launcher não interfere nos botões de aplicativos Android externos.

## Como testar

Rode `bash checks/check.sh`. Em Linux com KVM e SDK Android, use `SESSION=online306 bash checks/avd.sh 29` e repita com 33. O nome da sessão foi preservado. A interface de teste usa um catálogo simulado, imagens geradas no próprio teste e o exemplo Neon Sprint para verificar o retorno. Não há mídia comercial nos testes. Consulte [laboratório Android](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53086851065) e [compilação e lint](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/53086851070).

A primeira imagem de teste não coube em um setor de 2048 bytes. A mídia simulada agora aceita uma imagem de vários setores. O Android 10 de teste não oferece uinput, então o roteiro também tenta hid. Exija PAD_DETECTED antes de considerar a conexão simulada verificada. Os marcadores PAD_TRANSITIONS_PASS contam casos de software, não dispositivos reais.

## Validação em 1º de janeiro de 2027

A revisão indicada no início deste documento passou nos emuladores Android 10 (API 29, HID simulado) e Android 13 (API 33, uinput). Cada um passou por 1.200 transições de estado em quatro tamanhos de tela e modos PSP, PS2 e corrida. Em três entradas no Neon Sprint por emulador, o teste incluiu a troca de controle na segunda entrada e a tentativa de reativar a sobreposição nativa na terceira. As capturas mostram os botões ocultos com o controle conectado e visíveis após a desconexão. O PPSSPP exibiu um aviso transitório de lentidão no emulador.

Os testes de imagens cobriram miniatura PSP via HTTP Range, ícone de ISO local, PNG no catálogo simulado e abertura de Foto na interface. O teste de salvar e restaurar usou uma imagem sintética diretamente em GameArt.save. Ainda falta escolher uma imagem pelo seletor real do aparelho. OnlineTest passou em 36.485 verificações. O lint registrou 189 avisos e nenhum erro.

A publicação de capas pelo painel compartilhado depende da implantação do servidor. Nenhum teste usou o S20 FE físico ou um controle Bluetooth real. A troca de sobreposição se aplica aos modos internos.
