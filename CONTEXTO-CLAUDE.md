# Station • continuação

A branch feature/station-launcher-3.0 deriva do backup da 2.0. O piloto 3.0.3 usa código 33, Android 8 ou superior, interface em português e perfis locais. O primeiro alvo físico é o Galaxy S20 FE em tela horizontal com controle Bluetooth, USB por hub e saída de vídeo. O Android e os jogos externos mantêm o controle das respectivas tarefas e dos próprios dados.

Comece por [STATION-3.md](STATION-3.md) e [ENTRADA-3.0.3.md](ENTRADA-3.0.3.md). O código de aplicativo desta rodada está na revisão `6ebdf4f397e56bb3695c34d4c64f91220856b5df` do repositório do cliente. O pacote do piloto é `app.launcherstation.mobile.pilot3.r3`. A assinatura é descartável. Esta edição instala ao lado da 3.0.2, com dados independentes. A animação de login começa depois do PIN e termina no botão real do perfil. Consulte ProfileArrival, ArrivalMotion e ArrivalArt. Preserve o APK da rodada para repetições exatas. Para validar o pacote de teste use `gradle -Ppilot3 :app:assembleRelease` e `python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot`. Use um ambiente de teste com chave descartável. O APK instrumentado é gerado em separado.

Veja o log da branch para obter o último commit. A revisão de um relatório pode ser anterior à revisão do próprio documento. Não confunda a compilação diagnóstica com a variante apta para distribuição.

- O código da interface fica em app/src/main/java/app/launcherstation/mobile. Consulte ARQUITETURA.md para o mapa das classes.
- Os recursos ficam em app/src/main/res. Os motores são preparados por checks/prepare_player.py.
- O laboratório Android em app/src/androidTest inclui um pacote separado para testar detecção e retorno. Use checks/avd.sh em ambiente descartável.
- Os testes locais e as etapas de geração estão em TESTES.md. Os limites de validação estão em PENDENCIAS.md.
- A publicação depende de validar a assinatura e a preservação das instalações de teste. Não substitua o material de assinatura existente sem planejamento.

Toda funcionalidade de biblioteca deve manter o uso local disponível quando o catálogo remoto estiver inacessível.
