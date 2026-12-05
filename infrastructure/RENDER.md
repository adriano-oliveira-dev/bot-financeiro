# Piloto no Render e no Neon

O serviço Docker gratuito no Render executa o JAR do módulo `pilot`. O
webhook usa `/webhooks/whatsapp`. As rotinas financeiras são chamadas dentro
do processo, e as rotas HTTP do serviço de despesas ficam fora do piloto.

## Configurar o ambiente

1. Crie um projeto Neon gratuito para o piloto. Escolha uma região próxima
   de Oregon, onde o Render está configurado. Use a conexão PostgreSQL
   direta para que o Flyway execute as migrações.
2. No Render, importe `render.yaml` como Blueprint de um repositório privado
   que contenha o Dockerfile e os módulos Maven. Confirme a opção **Free**.
3. Preencha no próprio Render as variáveis solicitadas pelo Blueprint.
   `DB_URL` usa o formato `jdbc:postgresql://HOST/BANCO?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory`.
   Informe o usuário e a senha do Neon em `DB_USER` e `DB_PASSWORD`.
   Configure o token de verificação, o App Secret, a versão da Graph API,
   o ID do número e o token de acesso pelas variáveis `WHATSAPP_*`.

## Validar

Antes de trocar o callback, confirme que o Render iniciou e que o Flyway
aplicou as migrações no Neon. Um GET sem token no webhook deve retornar
`403`, um POST sem assinatura deve retornar `401` e
`/expenses/total` deve retornar `404`. Registre o tempo da primeira resposta
após 15 minutos sem tráfego e consulte o gráfico de memória do Render.

Depois de validar o endereço HTTPS, configure o webhook na Meta e teste
com um gasto fictício, o reenvio do mesmo evento e uma consulta mensal.
Confirme que o total corresponde a um único lançamento no Neon.

[Docker no Render](https://render.com/docs/docker) ·
[Blueprints no Render](https://render.com/docs/blueprint-spec) ·
[Java no Neon](https://neon.com/docs/guides/java)
