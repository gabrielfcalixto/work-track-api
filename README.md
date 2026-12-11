# WorkTrack API

Comecei o WorkTrack no começo de 2025 como um CRUD de projetos, tarefas e horas pra treinar Spring. No fim do ano resolvi pegar ele de volta e transformar em algo mais perto do que eu vejo no trabalho: um sistema que fecha o mês de cada cliente, gera a fatura, emite a nota fiscal de serviço e manda tudo por e-mail, sem ninguém precisar ficar apertando botão.

Este README é mais um diário das decisões do que um manual. Tentei explicar por que fiz cada coisa, porque foi isso que eu mais aprendi fazendo.

O front fica em outro repositório: [work-track-angular](https://github.com/gabrielfcalixto/work-track-angular).

![Fechamento do mês com prévia](docs/fechamento.png)

## O que o sistema faz

- Cadastro de clientes (com validação de CPF e CNPJ), projetos com valor por hora, tarefas e lançamento de horas.
- Fechamento mensal: junta as horas de cada projeto do cliente no mês, calcula valor e ISS e gera a fatura.
- Emissão de NFS-e por um provedor plugável. Por padrão roda um sandbox que simula a prefeitura (inclusive falhando de propósito). Tem uma implementação para a Focus NFe.
- PDF da fatura e envio por e-mail com o PDF anexado.
- Job que fecha o mês passado sozinho todo dia 1º às 3h, e outro que avisa por e-mail quem tem tarefa vencendo.
- Painel admin com métricas, trilha de auditoria (quem fez o quê, com o id da requisição), eventos do outbox e botão pra rodar os jobs na mão.
- Login com access token curto e refresh token, limite de tentativas de login e permissões por papel (ADMIN, MANAGER, USER).

## Como rodar

Precisa de Docker. O compose sobe MySQL, Redis, Kafka, Mailpit (uma caixa de e-mail falsa pra ver o que o sistema mandou) e a API.

```bash
cp .env.example .env
# preencha JWT_SECRET (openssl rand -base64 64) e DEMO_PASSWORD (8+ caracteres)
docker compose up -d --build
```

- Swagger: http://localhost:8080/swagger-ui.html
- E-mails enviados: http://localhost:8025
- Usuários de demonstração: `admin`, `gestor`, `dev` e `diego`, todos com a senha que você colocou em `DEMO_PASSWORD`.

Se tiver o front clonado do lado deste repositório (`../work-track-angular`), `docker compose --profile web up -d --build` sobe ele também em http://localhost:4200.

Pra rodar os testes: `mvn verify` (os de integração usam Testcontainers, então o Docker precisa estar de pé).

## Como funciona o fechamento

```
POST /invoices/close  ──>  grava a fatura + um evento na tabela outbox  (mesma transação)
                                     │
                         OutboxRelay (a cada 2s, com lock no Redis)
                                     │
                                     ▼
                         Kafka: worktrack.invoices  (chave = id da fatura)
                                     │
             ┌───────────────────────┴───────────────────────┐
   INVOICE_CLOSED: emite a NFS-e                NFSE_ISSUED: gera o PDF e manda o e-mail
   (retry com backoff, depois DLT)                     (status vira ENVIADA)
```

A fatura passa por `FECHADA → NFSE_EMITIDA → ENVIADA`. Se a prefeitura recusar ou cair de vez, ela fica em `NFSE_ERRO` com o motivo, e o admin pode reprocessar.

## Por que fiz cada coisa

### Por que um outbox em vez de publicar no Kafka direto

A primeira versão que pensei era salvar a fatura e logo em seguida chamar `kafkaTemplate.send`. O problema é que são dois sistemas: se o commit do banco dá certo e o Kafka está fora, a fatura existe e ninguém nunca emite a nota. Se eu publico antes de commitar e o commit falha, emito nota de uma fatura que não existe.

Com o outbox, o evento é só mais uma linha gravada na mesma transação da fatura. Um job lê essas linhas e publica. Se o Kafka cair, o evento espera. O preço é que o mesmo evento pode ser publicado mais de uma vez (se o relay publicar e morrer antes de marcar como enviado), então o consumidor tem que aguentar duplicata. Isso me levou ao próximo ponto.

### Consumidor idempotente

Cada evento tem um id. Antes de processar, o consumidor grava `(event_id, consumidor)` numa tabela com chave primária. Se já existe, é duplicata e ele ignora. Como isso roda na mesma transação do processamento, ou as duas coisas acontecem ou nenhuma. O sandbox de NFS-e também é idempotente pela referência da fatura, que é o que um provedor real faz.

### Idempotency-Key no fechamento

Fechar o mês é uma operação que gera dinheiro e nota fiscal. Se o usuário clicar duas vezes ou a rede cair no meio, não pode gerar duas faturas. O front manda um header `Idempotency-Key` (um UUID gerado quando o diálogo abre). A mesma chave devolve a mesma fatura. Além disso, o banco tem `unique (client_id, reference_month)`, que é a última linha de defesa se duas requisições diferentes chegarem juntas.

### O deadlock que o teste achou

Lançar hora faz duas coisas: insere o lançamento e soma as horas no total da tarefa. Escrevi um teste de integração que dispara 8 lançamentos ao mesmo tempo na mesma tarefa, e ele quebrou com deadlock no MySQL.

O motivo: o INSERT do lançamento pega um lock compartilhado na linha da tarefa (por causa da chave estrangeira). Depois o UPDATE do total precisa de lock exclusivo na mesma linha. Duas transações com lock compartilhado, as duas esperando a outra soltar pra pegar o exclusivo. Inverti a ordem: primeiro o UPDATE (que já pega o exclusivo), depois o INSERT. O UPDATE é atômico (`total = total + :horas`), então não tem aquele problema clássico de ler, somar no Java e gravar por cima.

Pra impedir que a mesma pessoa lance dois horários sobrepostos em paralelo, travo a linha do usuário com `SELECT ... FOR UPDATE` antes de checar a sobreposição. Em projeto e tarefa uso `@Version` (lock otimista), porque ali conflito é raro e eu prefiro devolver 409 a deixar alguém esperando.

### NFS-e como Strategy, com retry e fila de erro

Cada prefeitura é um mundo, então a emissão fica atrás de uma interface `NfseGateway`. Hoje tem o `SandboxNfseGateway` (padrão) e o `FocusNfeGateway`. Trocar é uma variável de ambiente.

Sendo honesto: a integração com a Focus NFe foi escrita seguindo a documentação deles, mas eu não testei contra a homologação real. O sandbox é que é usado nos testes e na demo.

Falha de rede e falha de regra são tratadas diferente. Timeout ou 5xx: o consumidor tenta de novo com backoff exponencial (1s, 2s, 4s) e, se continuar falhando, o evento vai pra `worktrack.invoices-dlt`, onde a fatura é marcada como `NFSE_ERRO`. Recusa da prefeitura (CNPJ inválido, por exemplo) não adianta repetir, então vai direto pro erro. Pra ver isso acontecendo, o cliente de demonstração "Loja Instavel" falha duas vezes antes de emitir, e qualquer cliente com "REJEITAR" no nome é recusado.

A chamada ao provedor fica fora da transação do banco. Segurar uma conexão do pool esperando a prefeitura responder é pedir pra derrubar a aplicação num dia ruim.

### Refresh token no Redis

O access token (JWT) dura 15 minutos. O refresh token é um valor aleatório que fica no Redis só como hash SHA-256, então quem tiver acesso ao Redis não consegue usar os tokens. A cada uso ele é trocado por outro (rotação, com `GETDEL` pra ser atômico) e o logout apaga de verdade. Escolhi JWT curto + refresh opaco porque um JWT não dá pra revogar, e um token opaco puro me obrigaria a ir no Redis em toda requisição.

### Limite de tentativas de login com script Lua

Cinco tentativas erradas por minuto por login + IP, depois 429 com `Retry-After`. O contador é um `INCR` com `EXPIRE` dentro de um script Lua. Fiz assim porque com dois comandos separados existe a chance de o processo cair entre um e outro e a chave ficar sem expiração, bloqueando a pessoa pra sempre.

### Jobs com ShedLock

Os jobs usam `@Scheduled`, mas se eu subir duas instâncias da API cada uma ia fechar o mês. O ShedLock guarda um lock no Redis, e só uma instância roda. Aprendi no caminho que ele não aceita método que devolve valor (quebrou o teste), então o método agendado é um `void` que chama o que faz o trabalho.

### Kafka e Redis só onde fazem sentido

Kafka está no fluxo de faturamento porque ali tem trabalho lento e que pode falhar (prefeitura, e-mail) e que não precisa travar o usuário. CRUD de tarefa não passa pelo Kafka. Redis cuida de cache (dashboard e métricas do admin, com TTL de 5 minutos e invalidação quando alguém lança hora), refresh token, rate limit e lock dos jobs.

### Erros no mesmo formato

Toda resposta de erro segue o ProblemDetail (RFC 9457). Validação devolve também um campo `fields` com a mensagem de cada campo, que o front usa direto no toast. Regra de negócio é 422, conflito de versão é 409, não encontrado é 404.

### O que mudou na segurança

A versão antiga tinha senha de e-mail e segredo do JWT no `application.properties` (e no histórico do Git), `ddl-auto=update` e um admin com senha fixa. Hoje tudo vem de variável de ambiente, o histórico foi limpo, o esquema é versionado com Flyway (`ddl-auto=validate`) e não existe usuário padrão: o admin só nasce se `DEMO_DATA=true` e você definir a senha. Usuário novo é criado sem senha e recebe um código de primeiro acesso por e-mail. Ninguém consegue mudar o próprio papel, e "esqueci a senha" responde igual exista o e-mail ou não.

### Auditoria e rastreio

Métodos de serviço marcados com `@Audited` geram um registro de quem fez, o quê, em qual entidade e com qual `X-Request-Id`. O mesmo id aparece em todas as linhas de log daquela requisição, então dá pra sair do painel admin e achar o log exato. Métricas (faturas fechadas, notas emitidas, falhas, tempo de emissão) saem no `/actuator/prometheus`.

## Testes

São 83 testes, e o `mvn verify` falha se a cobertura de linhas cair abaixo de 70% (hoje está em 74%).

- **Unitários** (JUnit 5, Mockito, AssertJ): regras de fatura (dinheiro em `BigDecimal` com arredondamento bancário), transições de status, validação de CPF e CNPJ, JWT, sandbox da NFS-e, PDF.
- **Integração** (Testcontainers com MySQL, Kafka e Redis de verdade, GreenMail no lugar do SMTP): o fluxo inteiro do fechamento até o e-mail chegar com o PDF, idempotência, nota recusada indo pra erro, refresh token e logout, rate limit, permissões e o teste de concorrência que pegou o deadlock.
- **Arquitetura** (ArchUnit): controller não acessa repository, entidade não depende de service, nada de `@Autowired` em campo nem `System.out`, e o pacote da NFS-e não conhece o faturamento. São aquelas regras que a gente combina no começo e esquece no terceiro mês.

O E2E com Playwright fica no repositório do front e roda contra esta API subida pelo compose.

## Stack

Java 21 (virtual threads ligadas), Spring Boot 4.2, Spring Security, Spring Data JPA, Flyway, MySQL 8.4, Redis 7, Kafka 3.9 (modo KRaft), ShedLock, OpenPDF, springdoc, Micrometer/Prometheus, JUnit 5, Testcontainers, ArchUnit, JaCoCo, Docker e GitHub Actions.

## O que eu faria depois

- Testar a Focus NFe na homologação de verdade.
- Trocar o polling do front por Server-Sent Events pra mostrar o status da fatura mudando.
- Rodar duas instâncias da API no compose pra mostrar o ShedLock e as partições do Kafka funcionando juntos.
