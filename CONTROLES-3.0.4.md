# Station 3.0.4 • Controles de toque

A versão de teste usa o pacote `app.launcherstation.mobile.pilot3.r4` e o código 34. Instala ao lado das anteriores com dados independentes e assinatura de laboratório.

[Revisão do cliente](https://github.com/felipeferreiraxx/Launcher-Station/commit/6ef0f33b33bf46ce75f8e3dade20608827a0d088) · [Pacote e quatro emuladores](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52964196674) · [Android e Lint](https://github.com/felipeferreiraxx/Launcher-Station/actions/runs/52964196709)

SHA-256 do APK usado nos quatro dispositivos virtuais, conforme a compilação e os logs de instalação

`96b8cb12f571b651b7c288ef799f08d247f1a8c309c435524ac62801d2986d13`

O arquivo Station-3.0.4.zip do Actions contém o piloto. A retenção do artefato é de sete dias. Outra compilação pode ter certificado diferente.

## Como usar

O ícone de olho recolhe os botões e permite exibi-los de novo. A seta Station retorna ao menu. A versão de PSP tem analógico com deslocamento limitado, direcional diagonal, L, R e avanço rápido. O PS2 mantém os dezesseis comandos digitais. O modo de compatibilidade de corrida mostra apenas esquerda, direita e aceleração. Os atalhos físicos continuam com os motores.

StationPad desenha botões vetoriais com realce azul ao pressionar, mantém o centro livre e solta os comandos na perda de foco. Ps2Player traduz as mudanças de estado. No PSP, ReturnToStation.inc desativa os botões originais antes da inicialização e usa os eventos de controle Android do motor. Se o arquivo de configuração não puder ser gravado, o aplicativo mantém o controle do motor e o botão de saída.

## Testes e limites

- O primeiro ensaio apontou indentação ambígua no código gerado e um resíduo de eixo vertical de aproximadamente -0,00000246 em Android 14 e 16. O jogador agora elimina desvios inferiores a meia unidade do desenho. A verificação continua exigindo zero. A configuração do controle permanece ativa se a Activity for recriada com o mesmo motor.
- Na revisão acima, o Android Lint completou com zero erros e 188 avisos. A compilação conferiu assinatura, integridade, permissões e os dois motores. Os quatro ambientes instalaram o piloto e executaram o teste da View no cliente instrumentado da mesma revisão. As APIs 29, 31, 34 e 36 registraram STATION_CONTROLS_PASS.
- O teste StationPadLab usa eventos MotionEvent sintéticos, quatro dimensões de tela e três modos. Cobre dois dedos, direções, diagonais, eixos, soltura, cancelamento, foco, ocultação, saída e centro livre. As imagens são da View desenhada sobre um fundo local na variante de laboratório.
- A bateria não cobre execução de discos, resposta do motor nativo em partida, S20 FE físico, DeX ou controle Bluetooth. Repetir esses casos antes de promover o piloto.
