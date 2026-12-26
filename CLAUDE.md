# CLAUDE.md — Sistema de Caixa (PDV)

Contexto do projeto para qualquer pessoa (ou IA) continuar o trabalho. Leia este
arquivo inteiro antes de mexer. Companheiros: `TASK.md`, `REVISION.md`, `FIXES.md`.

---

## 1. Visão geral

PDV (ponto de venda / caixa) desktop para o mercadinho da família. Objetivo de
longo prazo: alugar para outros mercados. Projeto de aprendizado do dev — ver
seção 8.

Fluxo atual funcionando: **login → abrir caixa → tela de venda → bipar produto →
somar total → finalizar (baixa estoque)**.

### Hardware do mercado
- Gaveta de dinheiro Elgin (abre via RJ na impressora)
- Leitor de código de barras USB (atua como teclado: digita o código + Enter)
- Impressora térmica VT (cupom)
- Maquininha Mercado Pago Point Smart (pagamento cartão — ver ADR 0007)

---

## 2. Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 (máquina dev roda JDK 26) |
| Framework | Spring Boot 4.1 (contexto, injeção, Data JPA) |
| UI | JavaFX 26.0.2 (FXML + Scene Builder) |
| Build | Maven |
| Banco | PostgreSQL 16 em Docker (container `db_scopel`) |
| Persistência | Spring Data JPA (Hibernate) |
| Migrations | Flyway (`V__descricao.sql`) |
| Senhas | BCrypt (spring-security-crypto, **não** o Spring Security web) |
| .env | `spring.config.import=optional:file:./.env[.properties]` (o spring-dotenv 5.1.0 não carrega com Boot 4); `application.properties` usa `${DB_PASSWORD}` etc. |
| Impressão | escpos-coffee (planejado, não implementado) |

### Como rodar
- App: `mvn javafx:run` — **NÃO** o botão verde do IntelliJ (quebra por causa dos
  módulos JavaFX).
- Banco: container Docker `db_scopel` precisa estar de pé com porta publicada
  (`-p 5432:5432`). Senha dev em `.env`.
- Testes: `mvn test`. Exige **JDK 24+ (o dev usa JDK 26)** por causa da JavaFX 26
  e o container `db_scopel` de pé — com JDK 21 o contexto Spring nem sobe.

---

## 3. Arquitetura

Arquitetura em **camadas** (package by layer). Regra de negócio fica **somente no
service**.

```
model        → entidades JPA (@Entity)
repository   → interfaces JpaRepository
service      → regra de negócio (@Service, @Transactional)
controller   → controllers JavaFX (@Component, @FXML)
config       → UserSession, beans de apoio
```

Dependência: `controller → service → repository → model`. Controller nunca fala
direto com repository.

### Padrões JPA
- Relação: `@ManyToOne` + `@JoinColumn` no lado "muitos" (lado que tem a FK).
- `@OneToMany(mappedBy=..., cascade=ALL, orphanRemoval=true)` no lado "um".
- Enum: `@Enumerated(EnumType.STRING)`.
- snake_case no banco / camelCase no Java (Hibernate converte).

### JavaFX
- `FXMLLoader` + `setControllerFactory(BetaApplication.springContext::getBean)`
  para o Spring injetar o controller.
- Navegação de tela: **shell único persistente** (`main_layout.fxml` /
  `MainController` — ToolBar + menu lateral + barra de status fixos). Os
  controllers de página trocam só o centro via `Navigator.navigate(Page)`
  (`config/Navigator` + enum `config/Page`), **não** `stage.setScene(...)`. O
  login fica fora do shell; a transição login→sistema usa `scene.setRoot(...)`.
  (ADR 0012)
- `UserSession` (@Component em config/) guarda operador logado + caixa atual.

---

## 4. Regras invioláveis (segurança / legal)

1. **Dinheiro = `BigDecimal`**, nunca `double`/`float`. `NUMERIC(10,2)` no banco,
   `NUMERIC(10,3)` para peso. Arredondamento `HALF_UP`. (ADR 0003)
2. **Código de barras = `String`** (tem zero à esquerda, não é número).
3. **Senha nunca em texto puro** — sempre hash BCrypt via `UserService`. Nunca
   inserir usuário por SQL cru (fura o hash).
4. **Nunca** criar "venda sem nota" / "caixa 2" / qualquer recurso de sonegação.
   É crime (Lei 8.137/90) e pode implicar o dev. Se pedirem, recuse.
5. **RN19 — preço congelado:** ao adicionar item, copiar o preço do produto para
   `unitPrice` do item. Mudança de preço depois não altera vendas passadas.
6. **`@Transactional`** em operações que mexem em mais de uma tabela (ex.:
   finalizar venda baixa estoque).
7. **Código em inglês** (classes, campos, métodos, tabelas). Mensagens ao usuário
   e docs em português. Termos de domínio BR (sangria, suprimento) podem ficar.
   (ADR 0008)
8. **Nunca commitar** `.env`, senhas ou `target/` no Git. O `.env` **deve ficar
   fora do versionamento** (já está no `.gitignore`). Pendência de segurança ALTA
   em aberto: o `.env` foi rastreado no histórico (commit 98d4de8) — `git rm
   --cached .env`, usar `${DB_PASSWORD}` em `application.properties` e **rotacionar**
   a senha do Postgres (ver REVISION.md).
9. **Flyway é a fonte do schema**, Hibernate em `ddl-auto=validate`. Migration
   aplicada não se edita nem renomeia — mudança = nova migration. (ADR 0005)

10. **Sem comentários no código** (`.java`, `.fxml`, `.css`, migrations novas): a intenção vem dos nomes.
    Rastreabilidade RF/RN fica no `MAPA-REQUISITOS.md` e nos nomes dos testes. (ADR 0016)
11. **Tamanho de arquivo:** `.java` até 400 linhas e controller até 200; o excesso vai para
    `controller/support/`, `service/alert/`, `service/cash/`, `notification/`.
12. **Voltar:** toda página alcançada por redirecionamento inclui `back_bar.fxml` (Esc volta); o
    `Navigator` guarda um histórico de 10 páginas e nunca reentra em telas de pagamento.
13. **Vocabulário de custo:** tudo que na origem é custo se chama "Custo" na tela e `cost` no código
    (glossário em `ESPECIFICACAO-PROJETO.md`).
14. **Retificação nunca apaga:** corrigir erro cria movimento `RETIFICACAO` com motivo (ADR 0018). No **caixa** exige
    gerente; no **estoque** não (decisão do dev em 2026-11-26), mas grava quem fez e a auditoria.
15. **Senha do SMTP** vive só no `.env` (`SMTP_PASSWORD`), nunca no banco (ADR 0017).

---

## 5. Regras de negócio

- **RN07** — adicionar produto já presente na venda soma na quantidade, não cria
  item duplicado.
- **RN10** — finalizar venda baixa o estoque (`@Transactional`).
- **RN13/14/15/16** — regras de caixa (sangria, suprimento, saldo esperado,
  fechamento com diferença).
- **RN19** — preço congelado no item (ver regra 5 acima).
- **RN21** — PDV como máquina de estados: cada ação só vale em certos estados;
  validação na UI (desabilita botão) **e** no service (recusa com exceção). UI
  nunca substitui validação do service. (ADR 0010)

---

## 6. O que já está feito

- **Product**: entidade, migration V1, service + repository, testado.
- **User**: entidade (`@Table(name="users")`), migration V2, login com BCrypt,
  testado.
- **CashRegister**: abrir/sangria/suprimento/fechar/saldo, migrations V3/V4,
  testado.
- **Sale / SaleItem**: entidades, migrations V5/V6, service (openSale, addItem
  com RN07, finalizeSale com RN10), controller com TableView. **Testado**
  (`SaleServiceTests`, 8 casos).
- **Pagamento (fluxo guiado, 2026-10-20)**: seleção 1-Dinheiro / 2-Cartão / 3-PIX
  (`pagamento.fxml`). Dinheiro = valor recebido + troco; Cartão = débito/crédito →
  tela de espera que aciona a maquininha; PIX = copia-e-cola + confirmação manual.
  Service: `pay` (DINHEIRO), `payCard(Sale, CardType)`, `payPix(Sale)` — todos
  `@Transactional`, só de EM_PAGAMENTO, gravam `Payment` e baixam estoque. Enum
  `CardType {DEBITO, CREDITO}`, `Payment.cardType`, migration V28. Gateway de
  cartão: porta `CardPaymentGateway` + `MockCardPaymentGateway` (@Primary) que
  simula a Mercado Pago Point; integração real fica na F4 (ADR 0013).
- **Prévia do cupom** na tela de venda: painel só-leitura
  (`ReceiptService.buildSaleReceipt`) com aviso "NÃO É DOCUMENTO FISCAL" (RNF15).
- **Tela "Venda finalizada"** (`venda_finalizada.fxml`): confirma total/forma/troco.
- **Impressão do fechamento de caixa**: `ReceiptService.buildCashCloseReceipt` /
  `printCashCloseReceipt`; `CaixaController.onClose` imprime ao fechar (falha de
  impressão não derruba o fechamento, RNF06); `onPrintFechamento` reimprime.
  Ainda sem quebra por forma de pagamento/sangrias (ver REVISION.md).
- **Histórico de vendas** (`historico_vendas.fxml`) via `SaleService.history()`
  (vendas FINALIZADA, desc).
- **Atualização remota completa (2026-10-25)**: `UpdateService` (verifica 15 s após o
  boot e a cada 60 min, SemVer) → botão "Atualizar e reiniciar" (`MainController`) →
  download validado (SHA-256 + tamanho) → `UpdaterMain` em processo separado troca o
  JAR, reabre, confirma pelo marcador `updates/started.ok` e faz rollback se falhar.
  Versão vem do `pom.xml` (`@project.version@`), nunca hardcoded. Release só no
  Windows/JDK 25 (`release.yml`). Detalhes e limites: `sistema_atualizacao_remota.md`.
  Testes: `SemVerAndManifestTests`, `UpdaterLifecycleTests`, `UpdateServiceLifecycleTests`
  (sem Spring/banco, processos reais).
- **Plano de 2026-10-31 (`TASKs/IMPLEMENTATION-PLAN.md`)**: Lista d/ Compras com aviso de estoque
  mínimo por e-mail (`service/alert/`, `notification/`); venda com campo de quantidade, busca por nome/código
  parcial e KG (`controller/support/Sale*`); Estoque com edição em lote por célula, Aceitar Sugestão e lucro só
  para gerente; motivo obrigatório e retificação de caixa e estoque (`service/cash/`); botão Voltar global;
  código de produto alfanumérico; modo de custo da entrada (último/médio). Migrations V29–V32. Validação
  manual do dev pendente (testes de tela com JavaFX real já cobrem os fluxos).
- **Rodada de 2026-11-10**: cobranças da aba Cobrar entram no caixa como "Extra" (com observação) e o
  fechamento confere Esperado/Contado dentro de "Totais das Entradas"; pagamento dividido (`service/SplitPaymentService`,
  parte persistida a parte, ADR 0019); Ana Clara edita só a quantidade do estoque; histórico de auditoria
  (`service/audit/`, `audit_log`, ADR 0020); conta administradora Yan por seed (hash BCrypt, nunca a senha); botão
  "Trocar de conta" (`SessionLauncher`). Migrations V35–V36. Pendências em `REVISION.md` (estorno de parte eletrônica e
  painel admin web).
- **Rodada de 2026-11-11**: ver os itens de uma venda no Histórico e na Movimentação do Caixa (`SaleDetailDialog`);
  caixa único Dayana/Ana Clara (`SharedCashRegisterMembers`, ADR 0021) com operador gravado em cada movimentação (V37) e
  no cupom da venda; Voltar funciona no fluxo de pagamento (`Navigator.setPageBackHandler`, ADR 0022).
- **Rodada de 2026-11-14 (conta DEV e administração)**: perfil `DEV` (Yan) com acesso ao PDV e à página *Administração*
  (`admin.fxml`, abas Histórico/Permissões/Contas/Caixa unificado/Acesso web; `service/admin/`); permissões por conta no
  banco (`Permission`, `user_permission`, `StaffPermissions` lê `User.hasPermission`, padrões em `PermissionDefaults`);
  caixa unificado configurável (`cash_group`, `users.cash_group_id`, substitui `SharedCashRegisterMembers`); Ana Clara
  cadastra produto vendo só 7 campos (`SEE_COST_FIELDS`); painel web embutido em `web/` (JDK `HttpServer`, desligado por
  padrão, só DEV, CSRF + bloqueio por tentativas, HTTPS por keystore ou túnel). Migrations V38–V39. Conta inativa não loga.
- **Rodada de 2026-11-16**: legibilidade (fonte base 14px, cinzas escurecidos em `styles.css`); botão *Novo* do Estoque visível para quem tem `REGISTER_PRODUCTS` sem `EDIT_PRODUCT_DATA`; **reembolso de venda** na aba Caixa (`service/refund/`: `SaleRefundService` + `SaleRefundBooking`, `SaleRefundAction/Dialog`). Só gerente, motivo obrigatório, caixa aberto; dinheiro mostra o valor a devolver e a venda sai da movimentação (vira `CANCELADA` com `refundedAt`, estoque volta, auditoria `SALE_REFUNDED`); cartão/PIX com id do pedido Mercado Pago (`payment.gateway_order_id`, gravado nos pagamentos únicos) usam `POST /v1/orders/{id}/refund`, o resto (vendas antigas, partes de pagamento dividido) exige confirmar a devolução manual no app. Migration V40. Venda a prazo não reembolsa por aqui.
- **Impressão sem fila (2026-11-16, v1.3.8)**: a impressora térmica não acumula mais trabalhos no spooler do Windows (antes, offline/travada, tudo saía de uma vez ao reiniciar e a gaveta abria sozinha). `EscPosPrinter` (`hardware/`) limpa os trabalhos pendentes da impressora antes de cada impressão ou pulso de gaveta, **não envia nada se ela estiver offline** e, depois de enviar, espera até 6 s o spooler consumir o trabalho; se não consumir, cancela e avisa. Quem faz isso é `WindowsPrintSpool` (um PowerShell persistente, aquecido na subida do app, ~80 ms por chamada; só em Windows). **Regra:** nunca imprimir na thread da tela — monte o texto na tela e envie por `BackgroundPrinting.run` (fechamento/movimentação do caixa via `CashClosingFlow` e etiquetas já seguem isso). Cupom que falhou é reimpresso pelos botões de 2ª via (Venda finalizada, Histórico, Movimentação do Caixa); Venda em dinheiro continua abrindo a gaveta automaticamente. Validação manual com a POS-80 real pendente.
- **Rodada de 2026-11-25 (gaveta, bipador, preço, boot)**: impressão e gaveta viraram **duas pistas independentes** (`BackgroundPrinting`, ADR 0023): `run` recusa (não enfileira) se já há impressão em voo e expõe `printingProperty()` — os botões de 2ª via ficam desabilitados só enquanto imprime; `runDrawer` substitui o pulso anterior e roda na hora, sem esperar impressão. F12 tem debounce de 2 s (`DrawerShortcut`) e nunca é bloqueado por fila. `EscPosPrinter.openDrawer` não usa trava nem dreno da impressão. `WindowsPrintSpool` usa `tryLock` temporizado (falha aberto) e `recoverAndRequireOnline`: se o Windows marcou a impressora como offline, tenta `Set-Printer -WorkOffline $false` antes de desistir (acaba a necessidade de reiniciar a impressora) e a purga só remove trabalhos com mais de 20 s (não apaga o cupom recém-enviado). **Leitor de código de barras** controlado por página (`ScannerGate`, ADR 0024, instalado na Scene em `BetaApplication.start`): rajada de teclas (<45 ms entre teclas) fora de campo de texto é descartada em páginas sem leitor (`Page.acceptsScanner()`) e redirecionada ao campo de código nas que têm; Ctrl/Alt/Meta em rajada é descartado em qualquer tela. A tecla `V` deixou de voltar (só Esc). `SingleInstanceGuard` impede segundo processo do app (lock em `java.io.tmpdir`). Permissão `EDIT_PRICES` concedida a Beatriz e Ana Clara (V41, `PermissionDefaults`); `ProductService.update` e o reajuste em massa agora exigem `EDIT_PRICES` (ou gerente); o log `PRICE_CHANGE` registra "editado por X, autorizado por Y". Boot: `show-sql` desligado, pool Hikari 5/1, verificação de atualização a cada 60 min (1ª em 20 s), `markStarted` fora da thread da tela. Validação manual com a POS-80 e o leitor reais pendente.
- **Rodada de 2026-11-26 (preço a cada 100 g e custo escondido)**: unidade nova `Product.Unidade.G100` ("100 g"): `price` e `costPrice` valem por 100 g, quantidade e estoque continuam em KG, na venda o peso é digitado em gramas (inclusive em `250*código`). Todo preço × quantidade passa por `Unidade.amountFor` (nunca `multiply` direto); `sale_item.unit` congela a base junto com o preço (RN19); migration V42. Custo, margem, lucro, estoque mínimo, Compras, custo na Entrada e "Aceitar Sugestão" exigem `SEE_COST_FIELDS` na tela (`CostVisibility`) **e** no service; ser gerente sozinho não basta. Quem tem só `EDIT_PRICES` edita a coluna Vr. Venda. A tabela do Estoque e a retificação de estoque não abrem mais a janela de gerente: sem permissão aparece só o aviso (Apagar e reajuste em massa continuam pedindo). Mudança de permissão vale no próximo login. Validação manual na loja pendente.
- **Rodada de 2026-12-25 (cédulas e moedas)**: abertura e fechamento pedem cédulas e moedas separadas (o total é a soma; o esperado continua sendo calculado sobre o total, nunca sobre cédula ou moeda). O fechamento pede o que **fica na gaveta** e grava quem fechou (`closed_by_id`). Na abertura, se o contado diferir do que ficou no último caixa fechado, o sistema **avisa e registra na auditoria, sem bloquear** (`service/cash/OpeningCheck`). Cupom de movimentação mostra a forma de pagamento de cada linha; textos dos cupons de caixa em `service/cash/CashReceipts`. Migration V43. Caixas antigos ficam sem a divisão. Validação manual na loja pendente.
- UI básica: login, caixa (abrir/fechar), venda (bipar/finalizar). Navegação
  caixa→venda após abrir.

---

## 7. O que falta / roadmap

1. ~~Teste unitário do `SaleService`.~~ **Concluído** (`SaleServiceTests`, 2026-10-17).
2. ~~Recuperar caixa aberto ao reabrir app.~~ **Concluído** (2026-10-17, ver abaixo).
3. Design / CSS (telas não parecem PDV de mercado ainda).
4. Impressão de cupom de venda + abertura de gaveta (escpos-coffee). (Fechamento
   de caixa já imprime via `ReceiptService`; prévia do cupom de venda já existe.)
5. NFC-e (fase 3).
6. Pagamento integrado Mercado Pago Point via API + polling (ADR 0007/0013,
   fase 4). O fluxo guiado e o `MockCardPaymentGateway` já existem; falta plugar a
   implementação real (Orders API + polling, Access Token + device id).
7. Enriquecer o cupom de fechamento com quebra por forma de pagamento e sangrias
   (exige resumo exposto por service — ver REVISION.md).

### Bug resolvido (2026-10-17)
Recuperação do caixa aberto ao reabrir o app. No login,
`LoginController.onLogin()` chama `cashRegisterService.findOpenByOperator(user)`
(repo `findByOperatorAndStatus(operator, OPEN)`) e põe o resultado na sessão
(`setCaixaAtual(... .orElse(null))`), limpando `caixaAtual` quando não há caixa
aberto. Backend coberto por 4 testes em `CashRegisterServiceTests`. **Ressalva:**
a fiação no `LoginController` é UI (JavaFX), sem teste automatizado — validar
manualmente com `mvn javafx:run`.

---

## 8. Como o dev trabalha (importante para a IA)

O dev está **aprendendo** e quer fazer tudo por conta própria. Ao tirar dúvidas,
ele prefere **explicações e exemplos de implementação**, não código pronto do
módulo inteiro. Não cole módulos gerados por IA num sistema de dinheiro sem ele
entender cada linha. Respostas **concisas e objetivas**.

---

## 9. Arquivos companheiros

- **TASK.md** — o que o dev descreve para a IA fazer na rodada atual.
- **REVISION.md** — melhorias e correções da última task; normalmente concertos
  mais longos.
- **FIXES.md** — concertos mais curtos e pontuais.
- **GUIA-DE-USO.md** — como usar as novidades (avisos por e-mail, venda, lote, caixa).

Fluxo sugerido: dev escreve em TASK.md → IA executa → o que sobrar/quebrar vai
para REVISION.md (longo) ou FIXES.md (curto) na próxima rodada.

---

## 10. Time de agentes (como a IA desenvolve)

O desenvolvimento é feito por um **time de agentes**. A **sessão principal atua
como Coordenador**: lê a TASK, mantém o mapa de requisitos e despacha o trabalho
para subagentes especialistas. No Claude Code um subagente não chama outro — a
orquestração é sempre do Coordenador.

- **Playbook do Coordenador:** `.claude/COORDENADOR.md` (fluxo da rodada,
  guardrails e checklist de "pronto"). Leia antes de iniciar uma rodada.
- **Mapa de requisitos (fonte única):** `MAPA-REQUISITOS.md` (RF/RN/RNF
  reconciliados, status e fases). Escopo atual = **Fase 1 (F1)**.
- **Subagentes** (`.claude/agents/`): `arquiteto` (planeja), `backend`
  (model/service/migration), `frontend` (JavaFX/telas), `hardware`
  (gaveta/impressora/maquininha, com mocks), `qa` (testes de borda + RN),
  `seguranca` (BCrypt/autorização/legal), `documentador` (docs/ADRs).

**"Pronto" por tarefa:** compila + `mvn test` verde (bordas + RN) + docs
atualizados, sempre respeitando as regras invioláveis da seção 4.
