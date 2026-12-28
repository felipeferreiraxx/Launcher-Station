# Registro de regressões

## Corrigido no código em desenvolvimento

- Seletor desalinhado ao navegar rapidamente. A posição do anel acompanha deslocamento e tamanho do cartão. O laboratório compara posição, largura e altura em pixels e repete após mudanças de sentido.
- Edição por controle. Abertura pelo Start, deslocamento com L2 e R2 e remoção de caracteres nos limites têm testes no editor. O cancelamento preserva o perfil.
- Volume do jogo. A abertura consultava apenas o volume geral, enquanto a prévia aplicava também o ganho individual. Os dois caminhos agora usam o mesmo cálculo.
- Transferência interrompida. A fila por perfil compara identificadores e resumos com o catálogo atual antes de oferecer retomada. A validação rejeita arquivo alterado antes de registrá-lo.

## Laboratório

- A primeira regra de zona morta gerou valores fora do passo de 5%. O gerador passou a respeitar o domínio da opção.
- O temporizador fixo de captura guardava a tela anterior numa máquina sem aceleração. A captura agora espera o desenho e confere a tela ativa.
- A resolução declarada por wm size divergiu dos pixels da captura. Os testes de resolução nativa configuram a tela antes do boot e conferem o cabeçalho PNG.
- O aviso inicial de modo imersivo do Android pode segurar o foco. A preparação do AVD de regressão confirma esse aviso antes do teste. O primeiro uso em aparelho físico ainda precisa ser verificado.
- Houve quedas de conexão e falhas de sistema e renderização nos AVDs. As execuções interrompidas não contam como aprovadas.

## Ainda aberto

- Compatibilidade por aparelho com Bluetooth, DeX e hubs. Validar em hardware.
- Diagnosticar qualquer retorno inesperado em cada jogo com mídia autorizada e versão conhecida.
- Validar entrega de arquivos grandes com rede interrompida em um ambiente equivalente ao de produção.
- Os dados do pacote de controle 0.19 ficam no pacote antigo. A migração para outro pacote ainda exige um caminho de exportação autorizado.

## Repetições verificadas

As quedas do processo do emulador nas APIs 34, 35 e 36 foram reproduzidas com o backend swiftshader. A nova execução com swangle completou os testes de interface e transferência nas três APIs. O erro de instalação do SDK de API 29 também foi retestado com êxito. Verifique o resultado de cada job individual em execuções mistas.
