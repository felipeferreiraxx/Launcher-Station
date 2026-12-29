# Station 2.0 • Validação do toque em 29/12/2026

O [cliente f2d786a](https://github.com/felipeferreiraxx/Launcher-Station/commit/f2d786ae80cfa9ed04df279d50d76cd3e6841d3d) passou nos sete emuladores da [rodada 52526436228](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228). Os resultados abaixo incluem apenas essa rodada. Nas tentativas anteriores, uma atualização da biblioteca interrompia o gesto ou restaurava o jogo anterior. A API 33 também teve uma falha no processo do emulador e passou a usar ANGLE. O histórico está em [TESTES.md](TESTES.md).

| Android | Resolução | Gestos de toque | Pares de teclas | Evidência |
| --- | --- | ---: | ---: | --- |
| 10 | 1280 × 720 | 12 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508767468) |
| 11 | 1920 × 1080 | 12 | 14.284 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508767546) |
| 12 | 2400 × 1080 | 12 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508767284) |
| 13 | 2560 × 1440 | 12 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508767747) |
| 14 | 1920 × 1200 | 12 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508766985) |
| 15 | 3840 × 2160 | 12 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508767623) |
| 16 | 2400 × 1080 | 12 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436228/job/162508767646) |

Foram 84 gestos enviados ao Android, com duas repetições por cenário em cada emulador. A suíte verifica o arrasto de um e dois cartões, o movimento curto, o movimento vertical, a mudança de direção e o cancelamento. Durante o arrasto duplo, força uma releitura completa da biblioteca. Durante a inversão, solicita uma atualização de pacotes. Os registros mostram a posição final e o teste exige seleção estável e contorno alinhado.

No Android 12, o primeiro arrasto terminou em 294 pixels, mantendo Biblioteca. O segundo chegou a 588 pixels e manteve Adicionar jogo após a atualização. Os 75.094 pares de teclas incluem 4.149 ciclos extras de navegação durante duas horas no Android 11. Houve ainda 70 eventos de roda do mouse. Os testes de abertura e retorno usaram um aplicativo sintético.

## Verificações adicionais e limites

- A [compilação Android](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52526436239/job/162508591876) passou. O lint informou zero erros e 189 avisos. O teste de regras do toque executou 25.000 trajetórias geradas com 1.828.342 verificações.
- Os 15 testes locais do Robolectric passaram nas APIs 29, 32, 33, 34 e 35. A bateria com zero e 18 jogos simulou 1.860 gestos em 16.800 eventos. Os cinco testes adicionais de atualização da biblioteca verificaram preservação de atalhos e seleção explícita após importação.
- A instalação local de teste com o mesmo certificado aceitou a atualização do código 22 para 23. A interface do sistema travou no emulador local sem aceleração. Essa execução não comprova preservação dos dados. O APK paralelo usa outro identificador e certificado e fica separado da versão anterior. Após a recuperação da interface do sistema, as capturas locais do APK paralelo no Android 11 (960 × 540) confirmaram a passagem de Boas-vindas para Biblioteca e, no segundo arrasto, para Adicionar jogo. Esses dois gestos estão fora da contagem da tabela.
- O teste verifica o destino da seleção e o comportamento dos gestos. Não mede FPS nem latência no S20 FE ou no DeX. A fluidez em aparelho físico ainda precisa ser avaliada.

## Histórico de 28/12/2026

A revisão do cliente 92bbab4 e a repetição dos emuladores f56fbbb passaram nos casos abaixo. Os links apontam para jobs individuais. A execução original conserva o estado de falha nas APIs 34 a 36. Para essas versões foram usados os resultados das repetições com ANGLE. Os testes não usaram um aparelho físico.

| Android | Resolução verificada | Comandos | Evidência |
| --- | --- | ---: | --- |
| 10 | 1280 × 720 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52368171608/job/161977321783) |
| 11 | 1920 × 1080 | 14.248 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52368171608/job/161977320966) |
| 12 | 2400 × 1080 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52368171608/job/161977321746) |
| 13 | 2560 × 1440 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52368171608/job/161977321586) |
| 14 | 1920 × 1200 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52370085531/job/161983700103) |
| 15 | 3840 × 2160 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52370085531/job/161983699854) |
| 16 | 2400 × 1080 | 10.135 | [Registro](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52370085531/job/161983700445) |

A soma inclui 75.058 pares pressionar e soltar. Os 70 eventos de roda do mouse foram conferidos à parte. No Android 11, foram 4.113 ciclos de navegação adicionais entre 16h30 e 18h30 de Brasília, já incluídos na soma. Uma rodada de duas horas de uma revisão anterior também passou e foi excluída desta contagem.

Em cada versão foram verificados 304 casos no editor, a posição do seletor, os comandos de ombro, a abertura e o retorno de um aplicativo de teste, a fila de transferência, a retomada por intervalo, a recusa de arquivo adulterado e a exclusão da cópia sintética. As 64.120 operações de regras por versão não entram no total de eventos da interface.

### Execuções locais

- O projeto compilou com 187 avisos de lint e zero erros. A suíte estática verificou assinatura, permissões, alinhamento, motores, recursos e ausência de minijogos integrados.
- O diagnóstico de PSP abriu e voltou ao launcher. Foi observado um aviso de execução lenta no emulador local sem aceleração.
- O programa de diagnóstico [PS2 Video Mode Tester](https://github.com/CosmicScale/PS2-Modetest) abriu duas vezes, desenhou o padrão de teste e voltou ao launcher. Uma captura ficou preta durante a transição. Na repetição, o toque alterou o padrão para branco. O diagnóstico adicional foi local e não está embutido no cliente.
- Não há comprovação de compatibilidade com um jogo comercial específico. O PS2 continua experimental.
- A instalação em paralelo com o pacote padtest 0.19 foi confirmada no Android 10. O pacote da compilação 2.0 e seu certificado diferem dos de padtest. A atualização com o mesmo certificado foi exercitada apenas com duas compilações do laboratório.

### Estado da distribuição

O cliente permanece em desenvolvimento. Fechar os itens de PENDENCIAS.md antes de distribuir. Os motores em hardware ARM64, a preservação de dados entre variantes, o catálogo de produção e os testes físicos do S20 FE ainda exigem validação.
