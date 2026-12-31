# REST API Documentation — Ethnic Retail POS

Base URL: `/api/v1`  
Interactive Swagger / OpenAPI UI: `/swagger-ui.html` (OpenAPI spec at `/v3/api-docs`).

All protected endpoints require `Authorization: Bearer <accessToken>`.

## Endpoints Summary

### Authentication
- `POST /auth/login` — Authenticate username/password; returns JWT access token & refresh token
- `POST /auth/refresh` — Rotate refresh token and issue new access token
- `POST /auth/logout` — Revoke refresh session
- `GET /auth/me` — Current authenticated user profile

### Store, Tax & Employees (Owner)
- `GET /store/settings`, `PUT /store/settings` (OWNER)
- `GET /tax-configurations`, `POST /tax-configurations` (OWNER), `PUT /tax-configurations/{id}` (OWNER)
- `GET /users`, `POST /users`, `PUT /users/{id}`, `PATCH /users/{id}/status` (OWNER)
- `GET /audit-logs` (OWNER)

### Products & Categories
- `GET /categories`, `POST /categories` (OWNER/MANAGER), `PUT /categories/{id}` (OWNER/MANAGER)
- `POST /products` (OWNER/MANAGER), `GET /products`, `GET /products/{id}`, `PUT /products/{id}` (OWNER/MANAGER), `PATCH /products/{id}/status`
- `POST /products/{id}/variants`, `PUT /products/{id}/variants/{variantId}`, `PATCH /products/{id}/variants/{variantId}/status`
- `GET /products/variants/search?q=...` — Debounced POS manual lookup

### Barcodes
- `GET /barcodes/{code}` — Fast indexed barcode scan lookup
- `GET /barcodes/variant/{variantId}`
- `POST /barcodes` (OWNER/MANAGER), `DELETE /barcodes/{id}` (OWNER/MANAGER)

### Inventory
- `GET /inventory`, `GET /inventory/low-stock`, `GET /inventory/{variantId}`
- `POST /inventory/adjustments` (OWNER/MANAGER), `POST /inventory/bulk` (OWNER/MANAGER)
- `GET /inventory/movements` (OWNER/MANAGER)

### Customers & Loyalty
- `POST /customers`, `GET /customers`, `GET /customers/{id}`, `GET /customers/by-mobile/{mobile}`, `PUT /customers/{id}`
- `GET /customers/{id}/history`, `GET /customers/{id}/tickets`, `POST /customers/{id}/tickets`, `PUT /customers/tickets/{ticketId}`
- `GET /customers/{id}/discount`
- `GET /loyalty-rules`, `POST /loyalty-rules` (OWNER), `PUT /loyalty-rules/{id}` (OWNER), `DELETE /loyalty-rules/{id}` (OWNER)
- `GET /discount-history` (OWNER/MANAGER)

### Billing, Payments & Invoices
- `POST /sales` — Idempotent checkout (`Idempotency-Key` header or body `idempotencyKey`)
- `GET /sales`, `GET /sales/{id}`, `GET /sales/by-invoice/{invoiceNumber}`
- `POST /sales/{id}/cancel` (OWNER/MANAGER)
- `GET /sales/{id}/payments`, `POST /sales/{id}/payments`
- `POST /payments/upi/callback` — Verified via `X-Signature` HMAC-SHA256 header
- `GET /invoices/{id}`, `GET /invoices/by-sale/{saleId}`, `GET /invoices/{id}/pdf?format=A4|THERMAL_80MM`

### Returns & Reports
- `POST /returns` (OWNER/MANAGER), `GET /returns` (OWNER/MANAGER), `GET /returns/{id}` (OWNER/MANAGER)
- `GET /reports/daily`, `GET /reports/weekly`, `GET /reports/monthly`, `GET /reports/yearly` (OWNER), `GET /reports/breakdown`
- `GET /reports/export?type=DAILY|WEEKLY|MONTHLY|YEARLY&format=PDF|CSV`
- `GET /expenses`, `POST /expenses` (OWNER)
