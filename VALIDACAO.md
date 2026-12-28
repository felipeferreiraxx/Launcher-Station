# Station 2.0 • Validação de 28/12/2026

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

## Execuções locais

- O projeto compilou com 187 avisos de lint e zero erros. A suíte estática verificou assinatura, permissões, alinhamento, motores, recursos e ausência de minijogos integrados.
- O diagnóstico de PSP abriu e voltou ao launcher. Foi observado um aviso de execução lenta no emulador local sem aceleração.
- O programa de diagnóstico [PS2 Video Mode Tester](https://github.com/CosmicScale/PS2-Modetest) abriu duas vezes, desenhou o padrão de teste e voltou ao launcher. Uma captura ficou preta durante a transição. Na repetição, o toque alterou o padrão para branco. O diagnóstico adicional foi local e não está embutido no cliente.
- Não há comprovação de compatibilidade com um jogo comercial específico. O PS2 continua experimental.
- A instalação em paralelo com o pacote padtest 0.19 foi confirmada no Android 10. O pacote da compilação 2.0 e seu certificado diferem dos de padtest. A atualização com o mesmo certificado foi exercitada apenas com duas compilações do laboratório.

## Estado da distribuição

O cliente permanece em desenvolvimento. Fechar os itens de PENDENCIAS.md antes de distribuir. Os motores em hardware ARM64, a preservação de dados entre variantes, o catálogo de produção e os testes físicos do S20 FE ainda exigem validação.
