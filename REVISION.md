# REVISION — melhorias e correções longas por rodada

Registro das entregas mais longas/estruturais de cada rodada. Concertos curtos e
pontuais ficam em `FIXES.md`.

---

## 2026-12-26 — F7 (cancelar venda) com confirmação e limite de repetição

- Causa: o PC da loja recebeu F7 em rajada (15 vendas canceladas em 1,5 s) e o F7 cancelava sem perguntar.
- `CancelSaleConfirmation` pergunta antes de cancelar (padrão: manter a venda); `CancelSaleGate` só aceita novo
  pedido depois de 2 s sem nenhum. Testes: `CancelSaleGateTests`, `CancelSaleConfirmationTests`.
- A origem física das teclas continua em investigação.

---

## 2026-11-25 — Gaveta/impressora sem fila, leitor por página, preço sem gerente, boot

### Entregue
- **F1 gaveta/impressora:** `BackgroundPrinting` (pista de impressão que recusa, pista da gaveta que substitui), `EscPosPrinter.openDrawer` sem trava, `WindowsPrintSpool` com `tryLock` temporizado e recuperação do estado offline, purga só de trabalhos velhos (>20 s), debounce de 2 s no F12, botões de via desabilitados só enquanto imprime. Testes: `DrawerShortcutTests`, `BackgroundPrintingTests`.
- **F2 leitor:** `ScannerGate`, `Page.acceptsScanner()`, `SingleInstanceGuard`, tecla `V` removida de `EscapeToBack`. Testes: `ScannerGateTests`, `SingleInstanceGuardTests`.
- **F3 preço:** `EDIT_PRICES` para Beatriz e Ana Clara (V41 + `PermissionDefaults`), `ViewOnlyMode` libera a coluna "Vr. Venda" para quem tem a permissão, furo da tela "Alterar produto" fechado, overloads sem `actor` removidos, `AuthorizationTrail` para registrar quem editou e quem autorizou. O DEV continua ligando/desligando a permissão na aba Permissões.
- **F4 boot:** `show-sql` desligado, Hikari 5/1, atualização checada a cada 60 min (1ª em 20 s; antes era a cada 20 s), `markStarted` em thread daemon.

### Correções ao plano (verificadas lendo o código)
- O "vazamento de filtros do `BackBarController`" **não existe**: `EscapeToBack` já remove o filtro quando a página sai da cena.
- Excluir a autoconfiguração de e-mail não traria ganho: o `JavaMailSender` só é criado com `spring.mail.host`.
- Cache no `AppSettingService` descartado: os testes revertem transações e o cache ficaria obsoleto.

### Pendências (retomar daqui)
- **Validação manual com a POS-80 e o leitor reais:** F12 com a impressora desligada e religada (deve abrir sem reiniciar); F12 durante a emissão de uma via (a gaveta abre e o cupom continua); bip em Caixa, Pagamento e Histórico (nada deve acontecer, aparece "Leitor desativado nesta tela"); bip na Venda com o foco em um botão.
- **Checklist de máquina** (o app não controla teclas enviadas à área de trabalho): tirar `ScopelStore-Instalador-*.exe` da área de trabalho e do Downloads, tirar ou renomear o atalho "Scopel Store" da área de trabalho, desativar os atalhos de rotação de tela do driver gráfico (`Ctrl+Alt+setas`) e conferir que o leitor envia só código + Enter.
- Registrar o motivo no log de preço (hoje só valor anterior/novo e quem editou/autorizou).
- A tela "✎ Alterar produto" só mostra a mensagem de permissão ao recusar preço; não oferece autorização de gerente.
- `ProductService.update` sem `actor` continua sem validar (usado pelo registro "Sistema" nos testes).
- Cache de FXML no `Navigator` (recarrega o FXML a cada navegação); precisa de teste dedicado antes.
- Medir o tempo de boot antes/depois na máquina da loja (não medido nesta rodada).

---

## 2026-10-22 — Time de Validação PDV: #G3 (consulta de preço) + barra do último item

Rodada do time de validação (`/validacao-pdv G3` + adição pedida pelo dev), esteira
completa com portões verdes. **Onde paramos / contexto para a próxima rodada:**

### Entregue (pronto em código + QA verde; PENDENTE validação manual na tela)
- **#G3 — Consulta de preço rápida (tela dedicada, tecla F1):** nova `Page.CONSULTA_PRECO`
  + `price_check.fxml` + `PriceCheckController` (**SÓ LEITURA** — reusa
  `ProductService.findCode`/`searchByName`/`listAll`, nenhum método novo; QA e validador
  confirmaram que nenhum caminho de escrita é alcançável). PREÇO grande, descrição,
  unidade, aviso "SÓ CONSULTA — NÃO É VENDA", erro "Produto não encontrado" em PT, Esc/
  Voltar via `Navigator` (histórico de 1 nível, fallback `INICIO`). Cobre **RF07**
  (consulta rápida) + **RF05** (por nome) e reusa **RF04** (por código).
  - **RN21:** F1 em `MainController.onConsultaPreco` + guard `hasSaleInProgress()` —
    bloqueia (dica ~4s na barra de status) quando a venda tem itens OU está EM_PAGAMENTO;
    libera sem venda / venda aberta vazia. Para o guard enxergar o estado real, o
    `SaleController` passou a sincronizar `userSession.setVendaAtual(...)` em TODAS as
    transições (wrapper único `setVendaAtual`).
- **Barra "ÚLTIMO ITEM" (tela de venda):** visor `lastItemDisplay` (entre código e tabela,
  `focusTraversable=false`) mostra **nome + preço unitário** (congelado, RN19) do item
  recém-bipado; placeholder "—" vazio; reflete item restante ao cancelar item e limpa ao
  cancelar venda. CSS `last-item-*` **secundário** ao `total-value` (TOTAL segue dominante,
  RNF04). É melhoria de UX (não RF novo).
- **QA:** `mvn test` **139 verdes, 0 falhas** (JDK 26 + Docker). +5 testes
  `ProductSearchServiceTests` (bordas de leitura do #G3). A refatoração `setVendaAtual`
  NÃO causou regressão.
- **Roteiro E2E do John:** `tests/e2e/roteiros/G3_consulta_preco_e_barra.md` (Parte A
  consulta+RN21, Parte B barra).

### Correção de teste (não é regressão)
`SaleCardPixHistoryTests` (teste **untracked** da rodada de pagamento 2026-10-20, nunca
executado) tinha typo de assert: exigia troco com escala 0, sendo que o correto é 2
(`R$ 0,00`, NUMERIC(10,2)). QA corrigiu o **assert do teste**; o código de produção
estava certo.

### Decisões do dev (registradas no AUDITORIA)
#G3: tecla **F1**, **tela dedicada** (não popup). Barra: **nome + preço** unitário.

### Pendências para a próxima rodada (retomar daqui)
- **Validação manual na tela** (`mvn javafx:run`, JDK 26) fecha os `✅*` de **G1/G2/G3/G5
  de uma vez**: F1 abre/bloqueia conforme estado (RN21), Esc volta, erro PT, foco no
  código; barra atualiza sem roubar foco e secundária ao TOTAL.
- **Automação pyautogui do G3** NÃO escrita ainda (e as do G1/G2 escritas, não rodadas):
  todas dependem de instalar **Tesseract OCR** + `pip install pyautogui pytesseract
  pillow` no ambiente do dev. Vale instalar 1× e rodar G1+G2+G3 juntos.
- **UX opcional (não bloqueia):** busca por nome com vários resultados mostra só o 1º +
  aviso para refinar (sem lista de escolha); o prompt do campo de venda ainda não sugere
  `qtd*código` (vindo do #G2).
- **Próximo alvo recomendado:** **#G4** (fechamento de caixa por forma de pagamento) ou
  **#G7** (CPF na nota).

### Documentos tocados
`AUDITORIA-PDV.md` (RF07/RF05 ✅*, RF04 reusado, barra como UX/RNF04, decisões do dev,
histórico), `MAPA-REQUISITOS.md` (RF05/RF07 ✅*, tabela de atalhos com F1, data), este
`REVISION.md`. Código: `PriceCheckController`+`price_check.fxml` (novos), `Page`,
`Navigator`, `MainController`+`main_layout.fxml`, `SaleController`+`sale.fxml`,
`styles.css`. Teste: `ProductSearchServiceTests` (novo), fix em `SaleCardPixHistoryTests`.
E2E: roteiro do John.

---

## 2026-10-22 — Time de Validação PDV: #G2 (quantidade / multiplicador e peso)

Rodada do time de validação (`/validacao-pdv G2`), esteira completa com os portões
verdes. **Onde paramos / contexto para a próxima rodada:**

### Entregue (pronto em código + testado; PENDENTE validação manual na tela)
- **Mecanismo `qtd*código` no próprio campo do leitor** (sem campo novo, sem F4):
  `6*7891234` → 6 un; `1,250*7899` → 1,250 kg; só o código (sem `*`) → 1 un (intacto).
  Vírgula E ponto já funcionam (`new BigDecimal(texto.replace(',', '.'))`).
- **Backend:** `exception/InvalidQuantityException` (mensagens PT); `SaleService.validateQuantity`
  (RN05 — UN inteiro/>0, KG >0 e ≤3 casas com `setScale(3, HALF_UP)`), chamado em
  `addItem` **antes** da soma (RN07 não deixa fração virar parcela); RN19 preservado.
  `SaleController.parseQuantityAndCode`/`parseQuantity` fazem o parse (separa só no 1º
  `*`, código cru com zero à esquerda, malformados com erro PT no statusLabel sem
  derrubar a venda).
- **QA:** `SaleServiceTests` (@SpringBootTest) **27 verdes** com JDK 26 + Docker, 10
  métodos novos de borda (RN05/RN07/RN19), sem regressão.
- **Roteiro E2E do John:** `tests/e2e/roteiros/G2_quantidade_peso.md` (7 cenários).
- **Automação (escrita, NÃO rodada):** `tests/e2e/g2_quantidade_peso.py` + `seed_g2.sql`
  (só os 2 produtos; idempotente) + README. Reset entre fluxos por F2 (venda nova).

### Decisões do dev (registradas no AUDITORIA)
Mecanismo `qtd*código` sem F4; **RF17 estreitado para só multiplicador** (não edita
linha já lançada — correção = F6 + rebipar); **KG por peso digitado** (a loja NÃO tem
balança etiquetadora → **RN06 N/A para esta loja**, lacuna #G6 só no cenário genérico/
aluguel); vírgula E ponto aceitos.

### Pendências para a próxima rodada (retomar daqui)
- **Validação manual** (`mvn javafx:run`, JDK 26): cenários 3 (bipe simples = 1 un),
  6 (todos os malformados com mensagem PT, venda não cai) e 7 (foco perpétuo no
  leitor / RNF03). Limpa o ✅* do #G2 e do RN05/RF17.
- **Rodar a automação pyautogui** (ação de ambiente do dev): instalar **Tesseract OCR**
  (engine de sistema, UB-Mannheim + idioma `por` no PATH) + `pip install pyautogui
  pytesseract pillow`; seeds (`seed_g2.sql` + caixa1 aberto); app aberto; `python
  tests/e2e/g2_quantidade_peso.py`. Mesma pendência do script do G1.
- **UX sugerida pelo John (não bloqueia):** prompt do campo poderia sugerir
  `qtd*código` (hoje diz só "Bipe ou digite o código"). F4 NÃO deve ser ligado (G2
  substitui) — já reconciliado no MAPA.
- **Próximo alvo recomendado:** #G3 (consulta de preço rápida, venda inativa) ou
  #G7 (CPF na nota).

### Documentos tocados
`AUDITORIA-PDV.md` (veredito #G2, RF17 narrowing, RN06 N/A, F4, decisões do dev,
histórico), `MAPA-REQUISITOS.md` (RF17 🟡, RN05 ✅*, RN06 N/A, tabela de atalhos),
este `REVISION.md`. Código: `SaleService`, `SaleController`, `InvalidQuantityException`,
`SaleServiceTests`. E2E: roteiro + script + seed + README.

---

## 2026-10-21 — Time de Validação PDV: inventário + G1 (senha de supervisor) + G5 (atalhos)

Primeira rodada do **novo time de validação** (comando `/validacao-pdv`, playbook
`.claude/COORDENADOR-VALIDACAO.md`, agentes `gerenciador-regras`, `senior-backend`,
`qa-validacao`, `operador-john`, `validador-pdv`). Esteira com portões rodada ponta
a ponta. **Onde paramos / contexto para a próxima rodada:**

### Entregue (pronto em código, PENDENTE validação manual na tela)
- **Inventário completo** de 56 funcionalidades vs PDVs de mercado em
  `AUDITORIA-PDV.md` (fonte do que fazer depois; lacunas priorizadas #G1–#G8, #H1–#H4).
- **G1 — Autorização por senha de supervisor** (RF41, RF18, RF21, RF19/RF20+RN08,
  RNF09): `UserService.authenticateManager(managerLogin, rawPassword)` (reusa
  `login`/BCrypt, exige GERENTE, não toca `UserSession`); diálogo só-teclado
  `manager_auth.fxml` + `ManagerAuthorizationController`; `SaleController`
  `applyWithManagerFallback` liga cancelar item/venda e desconto acima do teto.
  **10 testes JUnit verdes** (`ManagerAuthorizationTests`), 27 no conjunto, sem regressão.
- **G5 — Atalhos da venda** (RNF03, RN21): event filter sensível ao contexto no
  `SaleController` (`bindSaleShortcutsToScene`/`installSaleShortcuts`/`handleSaleKey`)
  liga F5 desconto, F6 cancelar item, F7 cancelar venda, F9 cliente, F10 finalizar,
  só enquanto a venda está ativa; não mexe no menu/`MainController`; preserva o foco
  perpétuo no leitor. Compila no JDK 26.
- **Automação E2E (escrita, NÃO rodada):** `tests/e2e/roteiros/G1_senha_supervisor.md`
  + `tests/e2e/g1_senha_supervisor.py` + `tests/e2e/README.md` (pyautogui, 3 fluxos).

### Pendências para a próxima rodada (retomar daqui)
- **Validação manual (limpa o veredito ✅* dos dois):** `mvn javafx:run` com **JDK 26** —
  diálogo do G1 (foco no login, Enter/Esc, erro inline, foco volta ao leitor) e os
  atalhos do G5 (inclusive que bipar código+Enter continua funcionando).
- **Rodar o script pyautogui** (ação de ambiente do dev): calibrar `REGIAO_*` (OCR) e
  `TABS_*` na tela real; caixa do `caixa1` aberto; seeds operador/gerente/produto.
- **Adiados para F5 pelo dev:** **G1-A** teto de desconto por operador (hoje AppSetting
  global 10%) e **G1-B** trilha de auditoria dedicada (hoje `Sale.authorizedBy` é campo
  único sobrescrito; base do RF48).
- **Próxima funcionalidade recomendada:** **#G2** — quantidade/multiplicador e peso no
  bipe (RF17/RN05). `SaleService.addItem` já aceita `BigDecimal quantity`; falta só UI +
  validação. Depois #G7 (CPF na nota) e #G3 (consulta de preço rápida).

### Documentos tocados
`AUDITORIA-PDV.md` (inventário + G1/G5 + histórico + decisões F5),
`MAPA-REQUISITOS.md` (RF18/RF19/RF20/RF21/RF41 → 🟡, RN08/RNF03/RNF09 anotados),
este `REVISION.md`. Agentes/comando novos em `.claude/`.

---

## 2026-10-20 — REVISÕES2: fluxo de pagamento guiado, prévia, fechamento impresso e histórico

Rodada com 5 entregas (ver ESPECIFICACAO seção 10 e ADR 0013). Resumo do que foi
feito: fluxo de pagamento guiado (Dinheiro/Cartão/PIX) com porta
`CardPaymentGateway` + `MockCardPaymentGateway`; prévia do cupom na tela de venda
(RNF15); tela "Venda finalizada"; impressão do fechamento de caixa (RNF06);
histórico de vendas; correção do bug dos itens da venda anterior persistirem na
nova venda.

### Pendências para a próxima rodada
- **Rodar `mvn test` completo** com Docker (`db_scopel`) + JDK 26: os 8 testes novos
  `SaleCardPixHistoryTests` (@SpringBootTest) compilam mas ainda não foram
  executados. Unitários puros (`MockCardPaymentGatewayTests`, cupom de fechamento)
  já verdes. **Nenhum RF foi marcado ✅ dependendo desses testes** sem o QA
  confirmar verde — RF27/RF28/RF31 ficaram 🟡.
- **Enriquecer o cupom de fechamento** com quebra por **forma de pagamento** e
  **sangrias**: hoje o cupom traz só saldo inicial/esperado/contado/diferença. Esses
  valores são calculados na tela e **não** existem como getters em `CashRegister`;
  exige o Backend expor um **resumo via service** (base para RF45 também).
- **Validação visual manual** das telas novas (`mvn javafx:run`): foco e teclas
  1/2/3/ESC no fluxo de pagamento; no PIX o **ENTER não dispara** o botão Confirmar
  — avaliar `defaultButton`.
- **Integração real Mercado Pago** (Orders API `POST /v1/orders` + polling, Access
  Token + device id em modo PDV): plugar um adaptador real de `CardPaymentGateway`
  no lugar do mock `@Primary`, sem tocar nos services (F4, ADR 0013).

### Segurança (ALTO, pré-existente) — senha do banco exposta
- `spring.datasource.password` está em **texto puro** no `application.properties` e
  o `.env` foi **rastreado no Git** (commit **98d4de8**), com a senha do Postgres no
  histórico.
- Pendências do dev: `git rm --cached .env`; trocar `spring.datasource.password`
  para `${DB_PASSWORD}`; **rotacionar** a senha do Postgres (já vazou no histórico).
- O `.gitignore` **já foi atualizado** para ignorar `.env` (não resolve o que já
  está no histórico — por isso a rotação é obrigatória).

### Documentos tocados
`MAPA-REQUISITOS.md` (RF25/27/28/31/36/42/43, RNF06/RNF15, Fases),
`CLAUDE.md` (seções 6 e 7, reforço da regra 8), `ESPECIFICACAO-PROJETO.md`
(seções 5.7, 10, 12, 13 e ADR 0013 na 14), este `REVISION.md`.

---

## 2026-10-17 — Refatoração de navegação: shell único + Navigator (Fase 1)

Refatoração **estrutural só de UI** (nada de service/model/migration). Trocou a
navegação por `stage.setScene(...)` — que recriava a janela e causava salto — por
um **shell único persistente** com roteamento central. Suíte **36 testes, 0
falhas**: nenhuma regressão, como esperado por ser só UI (ADR 0012).

### O que mudou
- **Shell único persistente:** `main_layout.fxml` + `MainController` — `BorderPane`
  com ToolBar de ícones, menu lateral e barra de status **fixos**; só o centro
  troca de página. A janela nasce uma vez (**1365×720**) e não redimensiona mais.
- **Roteador central:** `config/Navigator` (`@Component`, `bind(BorderPane)` +
  `navigate(Page)` com `setCenter`, carregando o FXML pela controller factory do
  Spring) e enum `config/Page` (INICIO, VENDA, CAIXA, PRODUTOS, PAGAMENTO). Os
  controllers de página passaram a chamar `navigator.navigate(...)` em vez de
  montar `Scene`/`Stage`.
- **Login fora do shell:** transição login→sistema via `scene.setRoot(...)`, não
  `stage.setScene`.
- **Rotas corrigidas:** abrir caixa → **Venda** (antes ia para Produtos); removido
  o botão "Ir para Venda" da tela de Produtos.
- **Páginas padronizadas:** inicio/sale/caixa/pagamento/create_product sem
  `prefWidth/prefHeight`; cabeçalho padronizado `.page-header`; `inicio.fxml` virou
  só a página inicial (as barras migraram para o shell). Foco do campo de pagamento
  via `Platform.runLater`.

### Ressalvas / pendências
- **Validação visual pendente:** todo o shell e as páginas são JavaFX e **não têm
  teste automatizado** — validar com `mvn javafx:run` (navegar entre as 5 páginas,
  conferir janela fixa e rotas, em especial abrir caixa → Venda).
- **Pendência menor:** o `CaixaController` ainda usa campo local `caixaAtual` em vez
  de ler da `UserSession` — a unificar numa rodada futura.
- **Não** marca nenhum RF como ✅: foi entrega de UI; o `MAPA-REQUISITOS.md` não
  muda status por isso.

### Documentos tocados
`CLAUDE.md` (seção 3, JavaFX), `ESPECIFICACAO-PROJETO.md` (seções 4.3, 10, 13 e
ADR 0012 na 14), este `REVISION.md`.

---

## 2026-10-17 — Pagamento em dinheiro (Fase 1, RF25/RF26, Opção A)

Feature fechada ponta a ponta no backend: a venda deixou de finalizar "solta" e
passou a exigir um pagamento gravado (RN09). Em F1 só se processa **DINHEIRO**;
CARTAO/PIX e pagamento múltiplo (RN18) ficam na F4.

### Modelo e schema
- Enum `PaymentMethod {DINHEIRO, CARTAO, PIX}`.
- Entidade `Payment` (`sale_id`, `method`, `amountReceived`, `change`,
  `createdAt`) + `PaymentRepository`. Opção A: **um pagamento por venda** em F1,
  evolui para 1:N no RN18/F4 (ver ADR 0011).
- Migration **V7**: `ALTER sale.status TYPE VARCHAR(20)` (para caber o novo estado)
  + `CREATE TABLE payment`.
- Novo estado `EM_PAGAMENTO` em `Sale.Status`, entre ABERTA e FINALIZADA (RN21).

### Service (`SaleService`)
- `goToPayment` — ABERTA + com itens → `EM_PAGAMENTO`.
- `calculateChange` — troco com `HALF_UP`.
- `pay` — `@Transactional`: valida `EM_PAGAMENTO`, aceita **só DINHEIRO**, exige
  recebido ≥ total; grava `Payment`, baixa estoque e marca `FINALIZADA` (RN09).
- Guarda de estado no `addItem` — só permite adicionar item em venda `ABERTA`
  (reforço da RN21).

### UI (JavaFX — sem teste automatizado)
- `pagamento.fxml` + `PaymentController` (visual azul-marinho, total e troco em
  fonte grande; recalcula troco a cada digitação).
- `SaleController.onFinalize` agora chama `goToPayment` e navega para a tela de
  pagamento.
- `UserSession` passou a guardar também a `vendaAtual`.

### Testes e verificação
- 9 testes novos em `SaleServiceTests`: `goToPayment`; `pay` feliz, exato e
  insuficiente; forma de pagamento inválida; estado inválido; `calculateChange`;
  `addItem` fora de ABERTA.
- Suíte total **36 testes verde** (`mvn test`, JDK 26).
- **Segurança aprovou** a feature.

### Ressalvas
- `PaymentController` / `pagamento.fxml` são UI e **não têm teste automatizado** —
  validar manualmente com `mvn javafx:run` (finalizar venda, digitar recebido,
  conferir troco e status FINALIZADA).
- **Dívida técnica (Segurança):** `SaleService.finalizeSale` ainda finaliza a venda
  e baixa estoque **sem gravar `Payment` e sem guarda de estado**. Hoje não está
  ligado a nenhuma tela (o fluxo de UI passa por `goToPayment` → `pay`), só é
  exercido por testes. Deve ser deprecado/protegido no futuro para não restar um
  caminho de finalização sem pagamento registrado.

### Documentos tocados
`MAPA-REQUISITOS.md` (RF25/RF26/RN09/RN21), `ESPECIFICACAO-PROJETO.md`
(seções 5, 8, 9.4, 10, 12, 13, 14 — ADR 0011 + nota na 0010), este `REVISION.md`.

---

## 2026-11-01 — Gateway real da maquininha (Mercado Pago Point, Orders API)

- `hardware/mercadopago/`: `MercadoPagoCardPaymentGateway` (cria/consulta/cancela `POST|GET /v1/orders`, `type=point`, idempotência por UUID), `HttpMercadoPagoApi` (JDK HttpClient), `MercadoPagoOrders` (corpo, mapa de status e erros em português).
- Ativa só com `MP_ACCESS_TOKEN` e `MP_TERMINAL_ID` no `.env`; sem eles `isIntegrated()` é falso e a tela de cartão segue com confirmação manual.
- `PagamentoEsperaController` + `controller/support/CardChargePoller`: cobrança e polling (2 s) em thread própria; ENTER manual desligado quando integrado; ESC cancela na API e só sai se o cancelamento der certo.
- Terminal em modo PDV (via `PATCH /terminals/v1/setup`).
- Testes: `MercadoPagoCardPaymentGatewayTests` (sem rede). Cobrança real de R$ 1,00 (débito) confirmada em 2026-11-01: created → at_terminal → processed/accredited. **Pendente:** teste de recusa/cancelamento, PIX na maquininha (`default_type=qr`) e QR na tela (FIXES.md).

---

## 2026-11-01 — PIX com QR Code na maquininha (Point, `default_type=qr`)

- `CardPaymentGateway.createPixCharge(amount)` + `MercadoPagoCardPaymentGateway`: mesma Orders API, `config.payment_method.default_type = "qr"`, sem parcelas. Teste real: a Point recebeu a cobrança (`at_terminal`) e exibiu "PIX QR Code" (cancelada à mão pelo dev; nada cobrado).
- `PagamentoPixController`: com `MP_ACCESS_TOKEN` + `MP_TERMINAL_ID` envia a cobrança PIX à maquininha, acompanha por polling (`CardChargePoller`, agora recebe um `Supplier`) e finaliza sozinho ao aprovar; ESC cancela na API. Sem maquininha, mantém o copia e cola estático com confirmação manual.
- Configurações: a seção de chave PIX virou "PIX sem maquininha (alternativo)"; com a maquininha o QR vem da conta Mercado Pago (a conta precisa ter chave PIX cadastrada).
- Testes: `MercadoPagoCardPaymentGatewayTests` (+2, corpo do PIX e recusa sem credenciais).
- **Pendente:** pagamento PIX real aprovado de ponta a ponta (status final), QR na tela do PC só para o modo alternativo.

- **Correção (1.2.0):** `cancel` do gateway passou a enviar `X-Idempotency-Key`; sem ela o Mercado Pago recusava o cancelamento (400). Cancelamento real validado (202 → `canceled`). Teste PIX real aprovado de ponta a ponta (`processed/accredited`, método `pix`) e estornado.

- **Modo da maquininha nas Configurações (1.2.0):** seção "Maquininha (Mercado Pago Point)" mostra o modo atual (PDV ou manual) e alterna por botão via `PATCH /terminals/v1/setup` (`MercadoPagoTerminalModeControl`, `ConfigTerminalController`). Depois de alterar, reiniciar a maquininha. Com a Point em modo manual o PDV não consegue cobrar.

---

## 2026-11-10 — Extra no caixa, pagamento dividido, auditoria, Yan e troca de conta

- Entregue (RF78–RF84, ADR 0019 e 0020): cobranças da aba Cobrar como "Extra" no fechamento, Esperado/Contado dentro de "Totais das Entradas", pagamento dividido (tecla 4), Ana Clara só com quantidade, `audit_log`, conta Yan por seed, botão "Trocar de conta". Migrations V35 e V36.
- **Pendente (ALTA) — estorno de pagamento dividido:** venda com parte em cartão/PIX já recebida não pode ser reaberta nem cancelada, e o caixa não fecha com ela pendente. Falta um fluxo de estorno autorizado por gerente (estorno na maquininha + registro auditado). Decidir antes de publicar.
- **Pendente — painel admin web (RF85):** só os dados estão prontos (`AuditLogService`, `SaleHistoryService`, `StaffPermissions.isAdministrator`). Falta a página web, o canal seguro entre ela e o app e a edição de permissões (hoje fixas em `StaffPermissions`).
- **Pendente — edição de produto:** qualquer usuário que não seja a Ana Clara ainda edita preço e custo na tela de edição. Agora fica auditado, mas não bloqueado; revisar quem deve poder.
- **Pendente — Trocar de conta:** o Esc da página volta à tela anterior (padrão do `back_bar`); para escolher outra conta use o botão "Outra conta".
- **Segurança:** a senha da conta Yan foi enviada em conversa; trocar em "Minha conta" no primeiro acesso. Nunca aparece em texto puro no repositório (só o hash BCrypt no seed).
- **Validação manual do dev:** `mvn javafx:run` — fechamento com Extra, pagamento dividido (dinheiro + débito) com a maquininha real, Ana Clara no Estoque, troca de conta.
- **Revisão de 2026-11-10 (correções):** `SplitPaymentService.registerPart` passou a carregar os itens da venda devolvida (sem isso a tela de venda quebrava ao voltar depois de uma parte parcial); atalhos F11/F12 do shell instalados uma única vez por janela (após "Trocar de conta" a gaveta abria duas vezes e o F11 se anulava); relógio do rodapé único (`ShellClock`); aviso na aba Cobrar quando a cobrança é aprovada sem caixa aberto (não entra no Extra); campo de observação trunca em 155 caracteres ao colar. Testes novos: `SplitPaymentDetachedFlowTests`.
- **Mudança de comportamento:** o reajuste de preços em massa (`AJUSTE_PRECOS`) agora respeita `StaffPermissions.canEditPrices` (gerente ou Dayana); antes qualquer operador conseguia.

---

## 2026-11-11 — Itens da venda, caixa único Dayana/Ana Clara e Voltar no pagamento (v1.3.1)

- Entregue (RF86–RF89, ADR 0021 e 0022): detalhe da venda no Histórico e no Caixa; caixa único do grupo Dayana/Ana Clara;
  operador em cada movimentação (V37) e no cupom da venda; Voltar (botão e atalho) no fluxo de pagamento.
- **Decisão de projeto:** a busca do caixa aberto do grupo devolve o mais **antigo** (e não o mais novo). Se na hora da
  atualização as duas tiverem caixa aberto, os dois são fechados em sequência e nenhum fica órfão.
- **Atenção na primeira abertura em produção:** movimentações antigas (sangria/suprimento) não têm operador gravado; a coluna
  Operador aparece vazia para elas. Caixas já fechados continuam separados por operadora no histórico anterior.
- **Mudança no cupom:** a venda agora imprime `Operador: <nome>`; os cupons de caixa trocaram `Operador:` por `Abertura por:`.
- **Pendente:** estorno de venda com parte em cartão/PIX já recebida (continua sem fluxo); painel admin web (RF85); validação
  manual com `mvn javafx:run` — principalmente as duas contas no mesmo caixa e o Voltar a partir de cada forma de pagamento.

## 2026-11-16 — Impressora sem fila no spooler e impressão fora da thread da tela (v1.3.7 e v1.3.8)

- **Problema:** com a impressora travada ou offline, os cupons e os pulsos da gaveta ficavam na fila do Windows e saíam todos de uma
  vez quando ela reiniciava (gaveta abrindo sozinha). A regra antiga só barrava a gaveta quando havia mais de 1 trabalho na fila.
- **Entregue:** `EscPosPrinter` + novo `WindowsPrintSpool`. Antes de cada impressão/pulso: remove os trabalhos pendentes da impressora
  e recusa se ela estiver offline (`WorkOffline`/`PrinterStatus`). Depois: espera até 6 s o trabalho sair da fila; se não sair,
  cancela e lança `PrinterException` ("use o botão de imprimir novamente"). Em não-Windows o guarda não faz nada.
- **Lição (v1.3.7 → v1.3.8):** a primeira versão rodava um PowerShell por chamada (~1,4 s cada, ~3 s no F12) e o fechamento do caixa
  imprimia na thread da tela, o que congelava o app e derrubou `CaixaScreenTests` (timeout). Correções: sessão PowerShell persistente
  (aquecida no construtor, encerrada por shutdown hook); `CashClosingFlow` monta o texto na tela e envia por `BackgroundPrinting`
  (aviso de falha na barra de status; a mensagem agora diz "Fechamento enviado para impressão"); `LabelFormController` imprime em
  segundo plano; `ReceiptService.printText`.
- **Como funciona hoje:** F12 em thread própria, ignora pressões enquanto uma abertura está em andamento; venda em dinheiro continua
  abrindo a gaveta (falha vira aviso, nada fica pendente); reimpressão por 2ª via na Venda finalizada, Histórico e Movimentação do
  Caixa. Resta a fila interna do app (`BackgroundPrinting`, 1 thread): cliques repetidos com a impressora offline falham um a um,
  sem imprimir depois.
- **Testes:** suíte completa 752/752 verde. Sem teste automatizado do guarda do spooler (depende da impressora do Windows).
- **Pendente:** validar na loja com a POS-80 (desligar, vender em dinheiro, F12, religar: nada deve sair nem abrir sozinho);
  impressora ligada sem papel/tampa aberta pode não aparecer como offline (cai no cancelamento em ~6 s); a limpeza apaga todos os
  trabalhos da impressora configurada, inclusive de outros programas; opcional: eliminar a fila interna (botão ignora clique
  enquanto imprime, exigindo juntar gaveta e cupom do pagamento em dinheiro num único trabalho).
