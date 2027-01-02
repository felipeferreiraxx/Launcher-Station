# Station • continuação

A versão de teste atual é a [Station 3.0.13](ATUALIZACOES-313.md) na branch `codex/station-313-biblioteca`. Para lançar a próxima atualização, preserve o pacote da linha BT3, a chave fixa da 3.0.11, o código de versão crescente, as pastas privadas e os identificadores de perfil. A primeira execução em cada perfil cria registros locais dos downloads da 3.0.11 e da 3.0.12. O G34 abre em Estável com OpenGL compatível. Validar a velocidade e o Duelo nesse telefone continua pendente.

A [Station 3.0.12](PARTES-312.md) introduziu o modo opcional por partes. A biblioteca da 3.0.9 permanece isolada.

O teste de recuperação está em [Cópia local da 3.0.9](checks/migration/README.md). A pasta privada antiga exige acesso pré-existente do proprietário. Não orientar desbloqueio nem remoção da versão original.

A primeira versão desta linha é a [Station 3.0.11](ASSINATURA-311.md), na branch `codex/station-311-assinatura`. O APK da revisão `2ec1168` iniciou a linha de assinatura permanente. Mantenha `app.launcherstation.mobile.station.bt3`, o mesmo certificado e códigos de versão superiores a 41 nas próximas entregas. A 3.0.9 pode ser aberta sem outra transferência pelo atalho em Downloads. Os arquivos continuam nela.

A [Station 3.0.10](DOWNLOADS-310.md) fica em `codex/station-310-downloads`. Comece pelo documento para revisar a fila em segundo plano, as capas, a cópia local e a recuperação do motor de PS2. O piloto usa pacote separado da 3.0.9. Preserve as versões já instaladas.

O piloto anterior da branch `codex/station-309-desempenho` é a [3.0.9 para PS2](DESEMPENHO-309.md), instalação r9 independente e sem migração. Veja o documento antes de alterar a VM, a fila ou o laboratório.

A versão 3.0.7 está em [Fotos e controles](FOTOS-307.md). Piloto r7 independente, sem migração.

## Histórico 3.0.6

Na branch de teste `codex/station-306-biblioteca`, comece por [Biblioteca e controles 3.0.6](BIBLIOTECA-306.md). Piloto r6 paralelo, sem migração automática.

## Histórico 3.0.4

A branch feature/station-launcher-3.0 deriva do backup da 2.0. O piloto 3.0.4 usa código 34, Android 8 ou superior, interface em português e perfis locais. O primeiro alvo físico é o Galaxy S20 FE em tela horizontal com controle Bluetooth, USB por hub e saída de vídeo. O Android e os jogos externos mantêm o controle das respectivas tarefas e dos próprios dados.

Comece por [STATION-3.md](STATION-3.md) e [CONTROLES-3.0.4.md](CONTROLES-3.0.4.md). O código de aplicativo desta rodada está na revisão `6ef0f33b33bf46ce75f8e3dade20608827a0d088` do repositório do cliente. O pacote do piloto é `app.launcherstation.mobile.pilot3.r4`. A assinatura é descartável. Esta edição instala ao lado da 3.0.3, com dados independentes. Os botões de toque usam StationPad, Ps2Player e checks/runtime/ReturnToStation.inc. A animação de login começa depois do PIN e termina no botão real do perfil. Consulte ProfileArrival, ArrivalMotion e ArrivalArt. Preserve o APK da rodada para repetições exatas. Para validar o pacote de teste use `gradle -Ppilot3 :app:assembleRelease` e `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot`. Use um ambiente de teste com chave descartável. O APK instrumentado é gerado em separado.

Veja o log da branch para obter o último commit. A revisão de um relatório pode ser anterior à revisão do próprio documento. Não confunda a compilação diagnóstica com a variante apta para distribuição.

- O código da interface fica em app/src/main/java/app/launcherstation/mobile. Consulte ARQUITETURA.md para o mapa das classes.
- Os recursos ficam em app/src/main/res. Os motores são preparados por checks/prepare_player.py.
- O laboratório Android em app/src/androidTest inclui um pacote separado para testar detecção e retorno. Use checks/avd.sh em ambiente descartável.
- Os testes locais e as etapas de geração estão em TESTES.md. Os limites de validação estão em PENDENCIAS.md.
- A publicação depende de validar a assinatura e a preservação das instalações de teste. Não substitua o material de assinatura existente sem planejamento.

Toda funcionalidade de biblioteca deve manter o uso local disponível quando o catálogo remoto estiver inacessível.
