# Shop Ledger

A web app and REST API for recording a small shop's products, customers, sales, payments, and outstanding dues. It also accepts a plain language sale message and asks an LLM to prepare a draft. The shop owner reviews and approves that draft before any sale is saved or stock is reduced.

> **Project status:** runnable starter / development project. The main application, database model, API, login, extraction service, and tests are included. The JUnit suite has not been verified in this environment because Maven Central was unreachable. Review the limitations near the end before using this with real shop data.

## Contents

- [Features](#features)
- [Architecture and sale flow](#architecture-and-sale-flow)
- [Requirements](#requirements)
- [Run locally](#run-locally)
- [Configuration](#configuration)
- [Use the app](#use-the-app)
- [REST API](#rest-api)
- [Data model](#data-model)
- [Security and data handling](#security-and-data-handling)
- [Tests](#tests)
- [Troubleshooting](#troubleshooting)
- [Known limitations and next steps](#known-limitations-and-next-steps)

## Features

- Username/password login, logout, and BCrypt password hashing.
- One shop assigned to each user. Shop-owned products, customers, sales, items, payments, drafts, and audit events carry a shop reference.
- Dashboard totals for sales today, outstanding dues, and low-stock products.
- Product records with name, aliases, price, stock, and a low-stock threshold (default 5).
- Customer records and payment history.
- Manual sale posting through the REST API.
- Plain-language sale extraction through FastAPI and an LLM with structured JSON output.
- Draft editing, approval, and rejection. Sale posting and stock/payment changes happen only after approval.
- Date and customer filters for the sales API.
- Sale approval keys to make retries idempotent within a shop.

## Architecture and sale flow

```text
Browser / API client
        |
        v
Spring Boot app (port 8080)
  - Spring Security login
  - Shop-scoped REST API and Thymeleaf pages
  - Request validation and approval rules
  - Spring Data JPA writes to MySQL
        |                         ^
        | POST /extract           | structured draft JSON
        v                         |
FastAPI extractor (port 8000) ---> LLM API
        |
        v
  No database access

Spring Boot --------------------> MySQL (port 3306)
```

1. An owner submits a message to Spring Boot.
2. Spring Boot sends the message to FastAPI. The extractor returns names and proposed quantities/prices; it does not know the shop catalog and cannot write to the database.
3. Spring stores the original message and extraction output as a pending draft and records an audit event.
4. The owner reviews the JSON, supplies the matching customer and product IDs from the displayed catalog, and can adjust quantity, unit price, and amount paid.
5. On approval, Spring checks the customer/product belong to the active shop, validates quantities, prices, payment, and current stock, then saves the sale and payment and reduces stock inside one transaction. A failure rolls back the posting.
6. Rejecting a draft marks it rejected and leaves sales and stock unchanged.

The LLM output is untrusted input. The server recalculates the sale total from approved item prices and quantities; it does not accept the LLM's total as authoritative.

## Requirements

- Java 21
- Maven 3.9+
- Python 3.10+
- Docker with Compose for the included MySQL service, or a separate MySQL 8 server
- A provider API key for a model endpoint that supports JSON Schema structured output (needed for extraction only)
- Network access on first build/install for Maven Central and PyPI

## Run locally

Run the following commands from the repository root (the folder containing `pom.xml`). Spring Boot and FastAPI run as separate processes; keep each in its own terminal.

### 1. Start MySQL with Docker Compose

```sh
docker compose up -d mysql
```

The Compose service creates the local database `shop_ledger` and a `shop` database user. Its example password is for local development. Compose keeps database data in the `shop-ledger-data` volume.

### 2. Start Spring Boot

**PowerShell:**

```powershell
$env:BOOTSTRAP_USERNAME = "owner"
$env:BOOTSTRAP_PASSWORD = "choose-a-local-password"
$env:BOOTSTRAP_SHOP = "Corner Store"
$env:DB_URL = "jdbc:mysql://localhost:3306/shop_ledger?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USER = "shop"
$env:DB_PASSWORD = "shop_local_password"
$env:EXTRACTOR_URL = "http://localhost:8000"
mvn spring-boot:run
```

**macOS/Linux (bash):**

```bash
export BOOTSTRAP_USERNAME=owner
export BOOTSTRAP_PASSWORD='choose-a-local-password'
export BOOTSTRAP_SHOP='Corner Store'
export DB_URL='jdbc:mysql://localhost:3306/shop_ledger?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USER=shop
export DB_PASSWORD=shop_local_password
export EXTRACTOR_URL=http://localhost:8000
mvn spring-boot:run
```

On its first startup, Spring creates the bootstrap username, BCrypt-hashed password, and shop if that username does not exist. It does not change a password for an existing username. For a fresh local database, use a new bootstrap username or clear the local volume. Clearing the volume deletes local database data.

Open [http://localhost:8080](http://localhost:8080) and sign in with the bootstrap username and password. `GET /api/**` and other API routes are authenticated too.

### 3. Start FastAPI

Use another terminal in the repository root.

**PowerShell:**

```powershell
py -3 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r extractor/requirements.txt
$env:LLM_API_KEY = "your-provider-api-key"
$env:LLM_MODEL = "gpt-4o-mini"
# Optional, for a compatible provider with a different API endpoint:
# $env:LLM_BASE_URL = "https://provider.example/v1"
uvicorn main:app --app-dir extractor --reload --port 8000
```

**macOS/Linux (bash):**

```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r extractor/requirements.txt
export LLM_API_KEY='your-provider-api-key'
export LLM_MODEL='gpt-4o-mini'
# Optional, for a compatible provider with a different API endpoint:
# export LLM_BASE_URL='https://provider.example/v1'
uvicorn main:app --app-dir extractor --reload --port 8000
```

Check [http://localhost:8000/health](http://localhost:8000/health); it should return `{"status":"ok"}`. If Spring started before FastAPI, that is fine: extraction requests will work once FastAPI is available. Spring returns an error when the extractor is down. The extractor returns HTTP 503 when the key is missing or the LLM request fails.

### Run with a local MySQL installation

Create a MySQL 8 database named `shop_ledger` and a user with access. Skip Docker Compose and set `DB_URL`, `DB_USER`, and `DB_PASSWORD` to your server's values before starting Spring. Example URL:

```text
jdbc:mysql://localhost:3306/shop_ledger?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
```

### Other run commands

```sh
mvn test                         # run JUnit tests
mvn package                      # compile and package the Spring Boot jar
java -jar target/shop-ledger-0.1.0.jar
docker compose down              # stop MySQL, preserve its data volume
docker compose down -v           # stop MySQL and delete the local data volume
```

For a jar run, set the same Spring environment variables in the shell before invoking `java -jar`. `maven-settings.xml` points Maven's local dependency cache into this repository; use `mvn -s maven-settings.xml test` if the machine's default Maven cache is not writable. That cache folder is ignored by Git.

## Configuration

Spring reads environment variables. It does not automatically load `.env` or `.env.example`. `.env.example` documents the variables; copy values into your shell or use a local environment management tool. Do not commit a real `.env` file.

| Variable | Used by | Default / purpose |
|---|---|---|
| `DB_URL` | Spring | Local MySQL URL for `shop_ledger` |
| `DB_USER` | Spring | `shop` |
| `DB_PASSWORD` | Spring | Local Compose password; replace outside local development |
| `BOOTSTRAP_USERNAME` | Spring | `owner`; initial account created only if missing |
| `BOOTSTRAP_PASSWORD` | Spring | Local development default; set a strong unique password |
| `BOOTSTRAP_SHOP` | Spring | Initial shop name |
| `EXTRACTOR_URL` | Spring | FastAPI origin, default `http://localhost:8000` |
| `LLM_API_KEY` | FastAPI | Required provider credential; never commit it |
| `LLM_BASE_URL` | FastAPI | Optional OpenAI-compatible API base URL |
| `LLM_MODEL` | FastAPI | Model name, default `gpt-4o-mini` |

## Use the app

The home page contains login, dashboard counts, product/customer lists, and a simple natural-language draft panel. Product/customer creation and manual sales are available through the REST API. The product/customer IDs shown in the tables are the IDs to use when editing a draft.

Example workflow:

1. Create a customer and product via the API (examples below).
2. Submit a message such as `Sold 2 bags of rice to Rina for 1200, paid 500`.
3. Check the extractor's result and edit the draft JSON. Add the matching `customer_id` and `product_id` values. Confirm unit price and amount paid.
4. Save edits, then approve. Spring revalidates the draft and stock before posting.
5. Use sales and payment endpoints to inspect the posted records.

## REST API

All `/api/**` endpoints require login. Browser login uses the form at `/login`; for local API testing, HTTP Basic authentication is also enabled. With `curl`, use `-u owner:your-password` (avoid putting real credentials in shell history for shared systems). Requests that modify data can be sent as JSON and Spring's API CSRF exception is configured for `/api/**`.

### Dashboard, products, and customers

```http
GET /api/dashboard
GET /api/products
GET /api/customers
POST /api/products
Content-Type: application/json

{"name":"Rice","aliases":"basmati, rice bag","price":600.00,"stock":20}
```

```http
POST /api/customers
Content-Type: application/json

{"name":"Rina","phone":"555-0100"}
```

Update product/customer with `PUT /api/products/{id}` or `PUT /api/customers/{id}`, using the same JSON shape as the corresponding create request. The server only updates records belonging to the authenticated user's shop.

### Manual sale

```http
POST /api/sales
Content-Type: application/json

{"customerId":1,"items":[{"productId":1,"quantity":2}],"paid":500.00,"approvalKey":"sale-request-2026-001"}
```

`unitPrice` is optional and defaults to the current product selling price. `paid` is optional and defaults to zero. Use a unique `approvalKey` for a new sale and reuse the same key only when retrying that same request. A repeat within the same shop returns the existing sale instead of posting again. The backend rejects invalid IDs, non-positive quantities, negative prices/payment, payment above total, and insufficient stock.

### LLM draft

```http
POST /api/drafts/extract
Content-Type: application/json

{"message":"Sold 2 bags of rice to Rina for 1200, paid 500"}
```

FastAPI returns fields like `customer_name`, `items` (product name, quantity, and optional unit price), `total`, and `amount_paid`. The Spring API stores the original message and extracted result. Use `PUT /api/drafts/{id}` to save the edited JSON; add the required local IDs, for example:

```json
{
  "customer_name": "Rina",
  "customer_id": 1,
  "items": [
    {"product_name": "rice", "product_id": 1, "quantity": 2, "unit_price": 600}
  ],
  "total": 1200,
  "amount_paid": 500
}
```

Approve with `POST /api/drafts/{id}/approve` and body `{"approval_key":"draft-request-001"}`. Reject with `POST /api/drafts/{id}/reject`. Only pending drafts can be edited, approved, or rejected. The sale total is recalculated by Spring. Do not assume the model's names or amounts have been matched to catalog records until the owner reviews them.

### Sales and payments

```http
GET /api/sales?from=2026-01-01&to=2026-01-31&customerId=1
GET /api/payments/1
```

The dates are ISO `YYYY-MM-DD`. If omitted, sales defaults to the last 30 days through today. A customer filter is checked against the current shop. Payment history is scoped to the specified customer in the current shop.

### Error responses

Validation and business rule failures generally return HTTP 400 with `{"error":"..."}`. Extractor/LLM availability failures return HTTP 503. Unauthenticated requests are denied by Spring Security. Never treat a successful extraction response as an approved or saved sale.

## Data model

| Table/entity | Purpose |
|---|---|
| `app_users` | Login name, BCrypt password hash, assigned shop |
| `shops` | One shop per user assignment |
| `products` | Shop catalog, aliases, decimal selling price, stock, low-stock threshold |
| `customers` | Shop customer details |
| `sales` | Shop, customer, total, paid, due, timestamp, original message, approval idempotency key |
| `sale_item` | Shop, sale, product, quantity, unit price, line total |
| `payment` | Shop, customer, sale, amount, timestamp |
| `sale_draft` | Shop, owner, original message, extracted/editable JSON, pending/approved/rejected status |
| `draft_audit` | Shop, draft, actor, action, details, timestamp |

Java money values use `BigDecimal`; MySQL columns use `DECIMAL(12,2)`. Hibernate `ddl-auto=update` is enabled for this starter, so schema changes are applied at startup. Use explicit versioned migrations for a production system.

## Security and data handling

- Spring determines the active shop from the authenticated username for all shop operations. The API does not accept a browser-provided shop ID.
- Product/customer lookups and draft access are constrained by the active shop. Sales and payment queries are shop scoped.
- Passwords are stored with BCrypt; password fields are excluded from JSON serialization.
- LLM output is untrusted. FastAPI has no database credentials or database access.
- Sale approval, payment creation, and stock reduction run in a Spring transaction. Stock is checked before reduction.
- Original messages, extraction data, edits, and draft actions are retained for review/audit.
- Keep `LLM_API_KEY` and non-local database credentials out of Git. Rotate any credential accidentally committed.

## Tests

Run:

```sh
mvn test
```

The Spring Boot tests use an in-memory H2 database in MySQL compatibility mode, so MySQL/Docker is not needed for the test suite. They cover protected access, successful draft approval, sale retry behavior, stock reduction, dues/payment updates, and insufficient stock.

## Troubleshooting

- **Spring fails to connect to MySQL:** check `docker compose ps`, wait for the MySQL health check, and verify `DB_URL`, `DB_USER`, and `DB_PASSWORD` match the Compose service.
- **Port already in use:** stop the process using 8080 (Spring), 8000 (FastAPI), or 3306 (MySQL), or configure a different port.
- **Maven cannot resolve dependencies:** verify network access to Maven Central. If Maven's default cache is not writable, use `mvn -s maven-settings.xml test` or the same flag with another Maven command.
- **PowerShell cannot activate `.venv`:** Windows execution policy may block scripts. Follow your machine's Python/PowerShell policy or invoke `.venv\Scripts\python.exe -m pip ...` and `.venv\Scripts\uvicorn.exe ...` directly.
- **Extraction gives HTTP 503:** confirm FastAPI is running at `EXTRACTOR_URL`, set `LLM_API_KEY` in the FastAPI terminal, and verify the selected model/provider accepts strict JSON Schema output.
- **Login works but generated draft cannot approve:** match the customer and each product to the IDs shown in the catalog and add `customer_id` and `product_id` to the draft before approval.
- **Bootstrap password change had no effect:** bootstrap initialization only creates a missing username. It is not a password reset system.

## Known limitations and next steps

- The dashboard page is intentionally simple. Product/customer creation and manual sale entry are REST endpoints rather than complete forms in the UI; use an API client such as curl or Postman for these operations.
- Draft name matching is owner-assisted. The app does not automatically resolve aliases or distinguish ambiguous customer/product names; the owner supplies catalog IDs in the draft.
- There is no account registration, password reset, role management, deployment configuration, or production migration setup.
- The current database setup and sample credentials are for local development. Set secure credentials, configure HTTPS, apply migrations, add operational monitoring/backups, and review authorization and error handling before production use.
- The test suite has not been run successfully in the authoring environment because Maven Central DNS was unavailable; run it locally and review results before relying on the project.

## License

No license file is included yet. Add a `LICENSE` file before publishing if you want to grant reuse rights. Without one, GitHub users can view the repository but do not automatically receive a license to reuse the code.
