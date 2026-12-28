# Segurança da Station

## Distribuição

Não versione senhas, certificados privados, tokens, backups, arquivos pessoais ou jogos. Mantenha chaves de assinatura em cofre externo com recuperação testada. O app só recebe os endereços públicos estritamente necessários. As chaves de administração nunca devem chegar ao cliente.

Para uma atualização, compare o nome do pacote, o certificado e o código da versão usando checks/verify_apk.py com a opção --previous. Verifique o resultado em instalação já preenchida com dados de teste. O APK de controle 0.19 usa outro identificador e certificado. A compilação de desenvolvimento não transfere dados entre os pacotes. Preserve a instalação anterior.

## Dados locais

Cada perfil organiza seus próprios dados. Os perfis compartilham o usuário do Android e não constituem uma barreira de segurança entre pessoas que têm acesso ao mesmo dispositivo desbloqueado. O aplicativo não solicita leitura ampla do armazenamento. Selecione documentos pelo Android. Antes de apagar o app, considere que o Android pode remover as cópias privadas dele.

## Conteúdo

Aceite títulos somente de fontes revisadas, com autorização para distribuição. Conferir SHA-256 ajuda a detectar bytes diferentes do catálogo. Um servidor comprometido poderia substituir o arquivo e o hash juntos. Revise os motores e acompanhe atualizações de segurança. Não execute conteúdo desconhecido para testar a validação. As amostras do laboratório não contêm jogos.

Relate problemas de segurança em canal privado ao mantenedor, sem publicar dados de usuários, credenciais ou registros sensíveis.
