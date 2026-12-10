# Projeto Prático II: Pipeline de Processamento de Pedidos com AWS SQS

Três aplicações Java independentes (AWS SDK v2) que se comunicam por filas SQS:

```
 [App 1] Portal de Vendas ──► pedidos-novos ──► [App 2] Analisador de Crédito ──► pedidos-aprovados ──► [App 3] Sistema de Logística
   (Scanner, status CRIADO)                    (CRIADO → APROVADO)                                     (log de saída do produto)
```

Payload JSON trafegado:

```json
{"codigo":"1001","produto":"Notebook","quantidade":2,"valor":3500.50,"status":"CRIADO"}
```

## Estrutura

| Módulo | Conteúdo |
|---|---|
| `common` | `SqsClientFactory` (cliente SQS, credenciais do aws-cli, endpoint customizado), `ConsumidorFila` (laço com Long Polling e exclusão segura), `Pedido`, `JsonUtils`, `FilaUtils`, `SqsConfig` |
| `portal-vendas` | App 1: `PortalVendasApp` |
| `analisador-credito` | App 2: `AnalisadorCreditoApp` |
| `sistema-logistica` | App 3: `SistemaLogisticaApp` |
| `docker-compose.yml` + `localstack/init-filas.sh` | LocalStack com as filas já criadas |
| `scripts/criar-filas.sh` | cria as filas na AWS real (ou no LocalStack) via aws-cli |

## Como cada requisito do enunciado foi atendido

| Requisito | Onde |
|---|---|
| App 1 lê código, produto, quantidade e valor (Scanner), gera JSON com status `CRIADO` e envia para `pedidos-novos` | `PortalVendasApp` |
| App 2 consome `pedidos-novos`, muda para `APROVADO`, envia para `pedidos-aprovados` e apaga o original | `AnalisadorCreditoApp` |
| App 3 monitora `pedidos-aprovados`, registra a saída (log) e remove a mensagem | `SistemaLogisticaApp` |
| **1. Apagar só após processamento correto** | `ConsumidorFila.tratar()`: o `deleteMessage` só roda se `processar()` terminar sem exceção. No App 2, se o envio para `pedidos-aprovados` falhar, o original **não** é apagado. Mensagens com erro voltam para a fila após o Visibility Timeout e, depois de 5 tentativas, vão para uma DLQ (`*-dlq`). Duplicidade: filas Standard entregam "pelo menos uma vez", então o App 3 ignora pedidos já despachados (mesmo `codigo`) e só remove a cópia. |
| **2. Long Polling** | `ReceiveMessageRequest.waitTimeSeconds(20)` + `maxNumberOfMessages(10)` em `ConsumidorFila`, e atributo `ReceiveMessageWaitTimeSeconds=20` nas filas. |
| **3. Endpoint customizado (LocalStack) e credenciais do aws-cli** | `SqsClientFactory`: credenciais via `~/.aws/credentials` (perfil default ou `AWS_PROFILE`); endpoint via `SQS_ENDPOINT_URL` ou `-Dsqs.endpoint=...`. |
| **4. Biblioteca de logging com ERROR, WARN, INFO e DEBUG** | SLF4J + Logback (`logback.xml` em cada app). Exemplos: ERROR em falha de processamento, WARN em reprocessamento/entrada inválida/endpoint local, INFO no fluxo normal, DEBUG com payloads e detalhes. |

## Pré-requisitos

- Java 17 ou superior (`java -version`)
- Maven 3.8+ (`mvn -v`)
- AWS CLI ([instalação](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html))
- Para rodar localmente: Docker (LocalStack)

## Compilar

Na raiz do projeto:

```bash
mvn clean package
```

Isso gera um JAR executável por app:

- `portal-vendas/target/portal-vendas.jar`
- `analisador-credito/target/analisador-credito.jar`
- `sistema-logistica/target/sistema-logistica.jar`

## Configuração (variáveis de ambiente ou `-D`)

| Variável | `-D` equivalente | Padrão | Para que serve |
|---|---|---|---|
| `SQS_ENDPOINT_URL` | `sqs.endpoint` | (vazio = AWS real) | Endpoint customizado, ex.: `http://localhost:4566` |
| `AWS_PROFILE` | `aws.profile` | `default` | Perfil do `~/.aws/credentials` |
| `AWS_REGION` | `aws.region` | região do perfil, senão `us-east-1` | Região |
| `FILA_PEDIDOS_NOVOS` | `fila.pedidos.novos` | `pedidos-novos` | Nome da 1ª fila |
| `FILA_PEDIDOS_APROVADOS` | `fila.pedidos.aprovados` | `pedidos-aprovados` | Nome da 2ª fila |
| `SQS_WAIT_SECONDS` | `sqs.wait.seconds` | `20` | Tempo do Long Polling (máx. 20) |
| `SQS_CREATE_QUEUES` | `sqs.create.queues` | `true` | Cria a fila se ela não existir |
| `LOG_LEVEL` | `LOG_LEVEL` | `DEBUG` | Nível de log das classes do projeto (`INFO` para menos detalhes) |

---

## Opção A: rodar localmente com LocalStack

### 1. Configure um perfil de credenciais falsas no aws-cli

```bash
aws configure --profile localstack
# AWS Access Key ID:     test
# AWS Secret Access Key: test
# Default region name:   us-east-1
# Default output format: json
```

Isso cria as entradas `[localstack]` em `~/.aws/credentials` e `~/.aws/config`.

### 2. Suba o LocalStack

Desde março de 2026 a imagem atual do LocalStack exige uma conta gratuita e um auth token
(crie em <https://app.localstack.cloud>, há plano gratuito e plano para estudantes).

```bash
export LOCALSTACK_AUTH_TOKEN=seu-token     # Windows PowerShell: $env:LOCALSTACK_AUTH_TOKEN="seu-token"
docker compose up -d
docker compose logs -f localstack          # espere aparecer "Filas do projeto criadas." e Ready.
```

Sem conta, dá para usar uma versão Community antiga:

```bash
LOCALSTACK_IMAGE=localstack/localstack:4.12 docker compose up -d
```

As filas `pedidos-novos`, `pedidos-aprovados` e as DLQs são criadas automaticamente por `localstack/init-filas.sh`.
(Mesmo que não sejam, as apps criam as filas que faltarem, pois `SQS_CREATE_QUEUES=true` por padrão.)

Confira:

```bash
aws --profile localstack --endpoint-url http://localhost:4566 sqs list-queues
```

### 3. Rode as três aplicações, cada uma em um terminal

Linux/macOS (em cada terminal):

```bash
export AWS_PROFILE=localstack
export SQS_ENDPOINT_URL=http://localhost:4566
```

Windows PowerShell:

```powershell
$env:AWS_PROFILE="localstack"
$env:SQS_ENDPOINT_URL="http://localhost:4566"
```

Depois:

```bash
# Terminal 1
java -jar sistema-logistica/target/sistema-logistica.jar

# Terminal 2
java -jar analisador-credito/target/analisador-credito.jar

# Terminal 3
java -jar portal-vendas/target/portal-vendas.jar
```

Também funciona sem variáveis de ambiente, passando por `-D`:

```bash
java -Daws.profile=localstack -Dsqs.endpoint=http://localhost:4566 -jar portal-vendas/target/portal-vendas.jar
```

Ou pelo Maven: `mvn -pl portal-vendas exec:java` (com as variáveis de ambiente acima).

### 4. Faça uma compra no Terminal 3

```
---- Nova compra ----
Código do pedido: 1001
Produto: Notebook
Quantidade: 2
Valor (ex.: 199.90): 3500.50
INFO  PortalVendasApp - Pedido 1001 enviado para 'pedidos-novos' com status CRIADO (MessageId: ...)
Registrar outra compra? (s/n):
```

No Terminal 2:

```
INFO  AnalisadorCreditoApp - Analisando crédito do pedido 1001 (2 x Notebook, valor 3500.50)
INFO  AnalisadorCreditoApp - Pedido 1001 APROVADO e enviado para 'pedidos-aprovados' (MessageId: ...)
```

No Terminal 1:

```
INFO  SistemaLogisticaApp - SAÍDA REGISTRADA: pedido 1001 | produto: Notebook | quantidade: 2 | valor: 3500.50 | status: APROVADO -> pronto para envio
```

Para encerrar os consumidores, use `Ctrl+C`. Para parar o LocalStack: `docker compose down`.

---

## Opção B: rodar na AWS real

1. **Credenciais**: configure um usuário IAM com permissão de SQS (ex.: política `AmazonSQSFullAccess`
   para a atividade) ou use as credenciais do AWS Academy / Learner Lab:

   ```bash
   aws configure            # ou edite ~/.aws/credentials (no Learner Lab inclua aws_session_token)
   ```

2. **Crie as filas** (com Long Polling e DLQ):

   ```bash
   ./scripts/criar-filas.sh
   ```

   No Windows, rode pelo Git Bash/WSL, ou crie pelo Console AWS (SQS → Create queue → Standard,
   nomes `pedidos-novos` e `pedidos-aprovados`, "Receive message wait time" = 20 s).
   Se preferir, pule este passo: as apps criam as filas automaticamente.

3. **Rode as apps** sem `SQS_ENDPOINT_URL` (deixe a variável vazia ou feche e abra o terminal):

   ```bash
   unset SQS_ENDPOINT_URL                  # PowerShell: Remove-Item Env:SQS_ENDPOINT_URL
   export AWS_REGION=us-east-1             # opcional, se o perfil não tiver região
   java -jar sistema-logistica/target/sistema-logistica.jar
   java -jar analisador-credito/target/analisador-credito.jar
   java -jar portal-vendas/target/portal-vendas.jar
   ```

4. Para acompanhar, abra a fila no Console AWS → "Send and receive messages" ou veja
   "Messages available / in flight" na aba Monitoring.

5. **Ao terminar**, apague as filas para não deixar recursos:

   ```bash
   for f in pedidos-novos pedidos-aprovados pedidos-novos-dlq pedidos-aprovados-dlq; do
     aws sqs delete-queue --queue-url "$(aws sqs get-queue-url --queue-name $f --query QueueUrl --output text)"
   done
   ```

---

## Testando a garantia de "não apagar em caso de erro"

Com o App 2 rodando, envie uma mensagem inválida:

```bash
aws --profile localstack --endpoint-url http://localhost:4566 sqs send-message \
  --queue-url http://localhost:4566/000000000000/pedidos-novos --message-body 'isso nao e json'
```

O App 2 mostra um `ERROR` dizendo que a mensagem **não** será apagada. A cada 30 s
(Visibility Timeout) ela volta, aparece um `WARN` de reprocessamento e, após 5 tentativas,
ela é movida para `pedidos-novos-dlq`.

## Decisões tomadas onde o enunciado deixa em aberto

- Entrada pelo console com `Scanner` (opção permitida pelo enunciado), em vez de site/API.
- Filas **Standard** (não FIFO), pois o enunciado usa nomes sem `.fifo`. Por isso o App 3
  tem proteção contra duplicidade por `codigo` do pedido (em memória, por execução).
- O App 2 aprova todo pedido com status `CRIADO`; não há regra de reprovação no enunciado.
- Biblioteca de logging: SLF4J + Logback (níveis ERROR, WARN, INFO, DEBUG).
- Inclusão de DLQs e criação automática de filas como extras.
