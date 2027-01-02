# Critérios para liberação

Na [3.0.12](PARTES-312.md), validar uma luta real no Moto G34, quedas prolongadas na rede móvel, latência de vídeos e carregamentos e dois controles no mesmo aparelho. O teste de um duelo com cache vazio no emulador chegou a 54,0 MiB de rede durante os primeiros ataques. Medir o uso em uma partida completa, a retomada e o desempenho durante os ataques no aparelho físico. Confirmar com ele antes de qualquer mudança no servidor.

Para a [3.0.11](ASSINATURA-311.md), preserve a chave e o perfil do Windows. Antes de mudar de PC, validar recuperação privada. Homologar a próxima atualização com a 3.0.11 real, jogos, cartões de memória e perfis com permissão. A 3.0.9 precisa continuar instalada para usar os arquivos privados dela. Ainda falta testar a luta em aparelho físico.

Para a [3.0.10](DOWNLOADS-310.md), confirmar uma luta real no Moto G34 com a edição autorizada do usuário, medir taxa de transferência na rede do aparelho e verificar notificações durante bloqueio prolongado com economia de bateria e os dois controles. A partir da 3.0.11, o canal de teste tem assinatura persistente. A 3.0.9 não permite exportar o jogo privado.

Antes de liberar a [3.0.9](DESEMPENHO-309.md), medir abertura, menu, luta e aquecimento no Moto G34 físico com mídia própria. Conferir áudio, troca de modo, dois controles Bluetooth, retomada dos downloads em rede real e recuperação após suspensão.

A versão 3.0.4 está disponível para teste local em paralelo às anteriores. Consulte [os testes de toque](CONTROLES-3.0.4.md) e [a validação do login](ENTRADA-3.0.3.md). Antes de distribuir uma versão de produção, confira os itens abaixo.

1. Repetir a matriz e o ensaio prolongado se o binário mudar. Os resultados e os limites da 3.0.1 estão em [VALIDACAO-3.md](VALIDACAO-3.md).
2. Preservar o identificador e a chave fora do repositório. Repetir os testes de atualização com dados sintéticos a cada versão. O piloto tem armazenamento independente.
3. Homologar os motores por jogo e arquitetura. Registrar falhas em vez de marcar títulos como compatíveis sem evidência.
4. Testar aparelhos físicos, especialmente S20 FE com e sem DeX, acessórios conectados por USB, por hub e por Bluetooth. Medir temperatura, fluidez, áudio e consumo. As medições desta rodada usaram renderização por software.
5. Homologar a operação da biblioteca com HTTPS, objetos autorizados, espaço insuficiente, pausa, reconexão, integridade, restauração e retirada de conteúdo.
6. Revisar os avisos do lint e a compatibilidade com as políticas de publicação antes de promover a versão.

## Limites conhecidos

O usuário pode abrir novamente um jogo recente. A restauração da partida depende do próprio jogo ou de suporte do motor. O launcher não injeta entrada em jogos externos. Capas usam artes locais, banners fornecidos pelo jogo e alternativas geradas quando faltam imagens. Nenhum título comercial acompanha a distribuição. Alterações de efeitos atingem a interface da Station.
