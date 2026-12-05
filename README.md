# Bot Financeiro

O Bot Financeiro registra e consulta despesas pessoais pelo WhatsApp. A pessoa informa o valor e a categoria em uma mensagem e recebe a confirmação do lançamento. Na mesma conversa, pode consultar totais, conferir um relatório e corrigir ou excluir um gasto.

**Tecnologias** · Java 21 · Spring Boot · Maven · Spring Data JPA · PostgreSQL · Flyway · Docker · WhatsApp Cloud API da Meta

## Como usar

Os valores e as datas abaixo são exemplos fictícios. Para selecionar um gasto para correção ou exclusão, use a data de um lançamento seu.

| O que você quer fazer | Exemplo de mensagem |
| --- | --- |
| Registrar um gasto de hoje | `Gastei 49,90 com papelaria` |
| Informar a forma de pagamento no início | `Pix \| Gastei 49,90 com papelaria` |
| Registrar um gasto de ontem | `Gastei 20,00 com feira em dinheiro ontem` |
| Ver o total do mês e os subtotais por categoria | `Quanto gastei este mês?` |
| Consultar uma categoria de um mês anterior | `Quanto gastei com transporte no mês passado?` |
| Consultar um mês e ano específicos | `Quanto gastei em novembro de 2026?` |
| Ver o relatório detalhado | `Relatório de gastos` |
| Filtrar o relatório por categoria e mês | `Mostre meus gastos com transporte no mês passado` |
| Corrigir o valor de um gasto | `Quero corrigir um gasto do dia 25/11/2026` |
| Excluir um gasto pela data | `Quero excluir um gasto do dia 25/11/2026` |
| Selecionar para exclusão o último gasto cadastrado | `Apague o último gasto` |

- A forma de pagamento é opcional. O bot reconhece Pix, dinheiro, cartão de crédito e cartão de débito.
- O relatório mostra data, categoria, valor e forma de pagamento de cada lançamento. Quando há mais de uma página, a resposta informa como pedir a próxima.
- Na correção ou exclusão por data, selecione um lançamento na lista enviada pelo bot. Para corrigir, informe o novo valor, confira a prévia e confirme. Para excluir, confira o lançamento e confirme a exclusão. Você também pode cancelar a operação.

## Como funciona

1. A Meta envia um evento ao endpoint `POST /webhooks/whatsapp`. O backend verifica a assinatura HMAC-SHA256 antes de processar a mensagem.
2. O parser identifica o comando. No cadastro, extrai valor, categoria, data e forma de pagamento. O valor é tratado como `BigDecimal`. Valores iguais a zero ou negativos, datas inexistentes e datas futuras são rejeitados.
3. O caso de uso grava o gasto no PostgreSQL por meio do Spring Data JPA. Cada despesa é associada ao remetente, e uma restrição de unicidade sobre o identificador da mensagem impede registros duplicados por reenvio.
4. O bot envia a resposta ao WhatsApp pela Graph API da Meta. Consultas usam os gastos ativos do remetente no período selecionado.

As ações de edição e exclusão usam opções assinadas e vinculadas ao remetente. A operação pendente é guardada no banco por até dez minutos. Ao confirmar, o backend confere se a revisão do gasto ainda corresponde à seleção. A exclusão é lógica: a linha é preservada, e o gasto deixa de aparecer nas consultas.

## Estrutura do repositório

| Caminho | Responsabilidade |
| --- | --- |
| [`services/whatsapp-service`](services/whatsapp-service/) | Webhook, interpretação de comandos, conversa interativa e cliente da Graph API |
| [`services/expense-service`](services/expense-service/) | Cadastro, consultas, alterações e persistência de despesas |
| [`services/pilot`](services/pilot/) | Aplicação Spring Boot que reúne os dois módulos em um processo para implantação |
| [Migrações do Flyway](services/expense-service/src/main/resources/db/migration/) | Criação da tabela de despesas e evolução do esquema para edição e exclusão lógica |
| [`Dockerfile`](Dockerfile) e [`render.yaml`](render.yaml) | Imagem da aplicação e configuração do serviço no Render |

## Executar localmente

### Pré-requisitos

- JDK 21 e um banco PostgreSQL disponível.
- Para receber e responder a mensagens reais, um aplicativo configurado na WhatsApp Cloud API e uma URL pública HTTPS para o webhook.
- O repositório inclui o Maven Wrapper.

### Configuração

Use o [.env.example](.env.example) como referência e defina as variáveis de ambiente no terminal ou na configuração da sua IDE. O aplicativo lê as variáveis do processo. Mantenha as credenciais fora do Git.

| Variável | Finalidade |
| --- | --- |
| `DB_URL` | URL JDBC do PostgreSQL, por exemplo `jdbc:postgresql://localhost:5432/bot_financeiro` |
| `DB_USER` | Usuário do PostgreSQL |
| `DB_PASSWORD` | Senha do PostgreSQL |
| `WHATSAPP_VERIFY_TOKEN` | Valor definido para a verificação do webhook, igual ao configurado na Meta |
| `WHATSAPP_APP_SECRET` | Chave secreta do aplicativo, usada para validar a assinatura dos eventos |
| `WHATSAPP_GRAPH_API_VERSION` | Versão da Graph API usada pelo aplicativo, incluindo o prefixo `v` |
| `WHATSAPP_PHONE_NUMBER_ID` | Identificador da linha comercial na Cloud API |
| `WHATSAPP_ACCESS_TOKEN` | Token de acesso da Cloud API, usado no envio das respostas |
| `PORT` | Porta HTTP opcional. O padrão é `8080` |

Na raiz do repositório, compile e inicie o piloto no PowerShell.

```powershell
.\mvnw.cmd clean package
java -jar services/pilot/target/bot-financeiro-pilot.jar
```

No Linux ou macOS, use `./mvnw clean package` no primeiro comando. O Flyway aplica as migrações na inicialização. Com a porta padrão e a aplicação em execução, o endpoint local é `http://localhost:8080/webhooks/whatsapp`. Para testar pelo WhatsApp, configure na Meta a URL pública HTTPS com o mesmo caminho e assine o campo `messages`.

### Testes

```powershell
.\mvnw.cmd test
```

No Linux ou macOS, use `./mvnw test`. A suíte cobre o parser, a validação do webhook e a lógica de despesas. Os testes automatizados podem ser executados sem as credenciais do ambiente publicado.

## Implantação

O piloto usa um contêiner Docker no **Render** e o PostgreSQL gerenciado do **Neon**. Cadastre as variáveis privadas no Render e configure na Meta o callback HTTPS do serviço, com o caminho `/webhooks/whatsapp`. A API HTTP interna de despesas fica fora do piloto.

[Guia de implantação no Render e no Neon](infrastructure/RENDER.md)
