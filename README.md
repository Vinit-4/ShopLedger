- Passwords are stored with BCrypt; password fields are excluded from JSON serialization.
- LLM output is untrusted. FastAPI has no database credentials or database access.
- Sale approval, payment creation, and stock reduction run in a Spring transaction. Stock is checked before reduction.
- Original messages, extraction data, edits, and draft actions are retained for review/audit.
- Keep `LLM_API_KEY` and non-local database credentials out of Git. Rotate any credential accidentally committed.

## Tests

`mvn test` runs the JUnit/Spring Security suite, including authentication protection and sale approval, retry, stock and dues behavior.
Money uses Java `BigDecimal` and MySQL `DECIMAL(12,2)`. The included tests cover login protection, sale approval, retry handling, stock, and dues.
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
