
## Ways to run and check the project

- **Run the web app:** `mvn spring-boot:run` from this folder after MySQL is available.
- **Run the extractor:** activate the Python virtual environment and run `uvicorn main:app --app-dir extractor --reload --port 8000`.
- **Run the JUnit suite:** `mvn test`.
- **Build a runnable Spring jar:** `mvn package`; run it with `java -jar target/shop-ledger-0.1.0.jar` after setting the same Spring environment variables.
- **Stop the Docker database:** `docker compose down`. Add `-v` only if you want to delete the persisted local database volume.

The first Maven run needs access to Maven Central to download dependencies, and the first Python install needs access to PyPI. `maven-settings.xml` configures Maven to keep its cache under this project folder if you run Maven with `mvn -s maven-settings.xml ...`.

## Main API

All `/api/**` routes require login and use the authenticated user's shop. Do not send a shop ID; the server derives it from the logged-in account.
All `/api/**` routes require authentication and use the shop assigned to the authenticated user. Never submit a shop ID; the server derives it from the login.

- `GET /api/dashboard`, `/api/products`, `/api/customers`, `/api/sales?from=YYYY-MM-DD&to=YYYY-MM-DD&customerId=1`
- `GET /api/dashboard`, `/api/products`, `/api/customers`
- `GET /api/sales?from=YYYY-MM-DD&to=YYYY-MM-DD&customerId=1`
- `POST /api/products`: `{ "name":"Rice", "aliases":"basmati, rice bag", "price":600, "stock":20 }`
- `PUT /api/products/{id}` updates a product in the active shop.
- `POST /api/customers`: `{ "name":"Rina", "phone":"..." }`
- `PUT /api/customers/{id}` updates a customer in the active shop.
- `POST /api/sales`: `{ "customerId":1, "items":[{"productId":1,"quantity":2}], "paid":500, "approvalKey":"unique-retry-key" }`
- `POST /api/drafts/extract`: `{ "message":"Sold 2 bags of rice to Rina for 1200, paid 500" }`
- `PUT /api/drafts/{id}` edits the pending draft JSON. `POST /api/drafts/{id}/approve` with `{ "approval_key":"unique-retry-key" }` posts it; `POST /api/drafts/{id}/reject` rejects it.
- `GET /api/payments/{customerId}` returns payment history.
- `PUT /api/drafts/{id}` saves edits to the pending draft. `POST /api/drafts/{id}/approve` with `{ "approval_key":"unique-retry-key" }` approves it; `POST /api/drafts/{id}/reject` rejects it.
- `GET /api/payments/{customerId}` returns payment history for a customer in the active shop.

The extractor draft includes `customer_name`, item `product_name`, quantity, optional unit price, total, and amount paid. The owner must map the returned names to the current shop's IDs in the editable draft (`customer_id`, and per item `product_id`, `quantity`, optional `unit_price`) before approval. Spring validates shop ownership, prices, quantities, and current stock again inside the sale transaction. Amount paid cannot exceed total. Approval keys are unique to prevent duplicate posting on retries. Draft source, extracted JSON, edits, actor and decisions are retained.
The extraction result has names, quantity, optional unit price, total, and amount paid. Before approval, map names to catalog IDs in the editable JSON by adding `customer_id` and each item's `product_id`. The owner must review and approve; no sale or stock change occurs before approval. Spring rechecks ownership, quantities, prices, and stock in the sale transaction. Totals are recalculated from catalog/edited prices. Payment cannot exceed the total. Approval keys are unique per shop to make retries safe. Drafts retain the original message, extracted JSON, edits, and actor/action audit records.

Money is stored as MySQL `DECIMAL(12,2)` and represented as `BigDecimal` in Java. `ddl-auto=update` is used for this starter; use versioned migrations before production deployment.

## Tests

`mvn test` runs the JUnit/Spring Security suite, including authentication protection and sale approval, retry, stock and dues behavior.
Money uses Java `BigDecimal` and MySQL `DECIMAL(12,2)`. The included tests cover login protection, sale approval, retry handling, stock, and dues.