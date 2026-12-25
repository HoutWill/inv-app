# Inventory & POS Backend (FastAPI + SQLite / PostgreSQL-ready)

FastAPI backend mirroring all **10 Room v15 tables** from the Android app (`inventory_database`).
Runs out of the box with **SQLite** (`inventory.db`, auto-created on startup — zero DB install needed) and can switch to **PostgreSQL** later just by changing `DATABASE_URL` in `.env`.

## Quick Start (Windows PowerShell)

**First time:**
```powershell
cd backend
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

**Every time after:**
```powershell
backend\.venv\Scripts\uvicorn.exe app.main:app --app-dir backend --reload --host 0.0.0.0 --port 8000
```

Then open:
- **Swagger Docs (test endpoints here):** http://localhost:8000/docs
- **Health Check:** http://localhost:8000/health

`inventory.db` is created automatically on first startup.

## Connecting from Android

| Target Device | Base URL |
| :--- | :--- |
| Android Emulator | `http://10.0.2.2:8000` |
| Physical Phone (same Wi-Fi) | `http://<YOUR_PC_IP>:8000` *(run `ipconfig` for IPv4; allow port `8000` in Windows Firewall)* |

## Endpoints

- **`GET /health`** — server & database status

### Auth (`/api/v1/auth`)
- `POST /api/v1/auth/register` — create `OWNER` or `SUPPLIER` account (PBKDF2-SHA256 + returns JWT)
- `POST /api/v1/auth/login` — verify email/password (returns JWT + user)

### Purchase Order Actions (`/api/v1/purchase-orders`)
- `POST /api/v1/purchase-orders/{id}/confirm` — `PENDING` → `CONFIRMED`
- `POST /api/v1/purchase-orders/{id}/reject` — `PENDING` → `REJECTED`
- `POST /api/v1/purchase-orders/{id}/dispatch` — `CONFIRMED` → `DELIVERED` (sets tracking/carrier/ETA/weight)
- `POST /api/v1/purchase-orders/{id}/receive` — `CONFIRMED`/`DELIVERED` → `RECEIVED` (atomic stock increment + `PO_RECEIVED` ledger + COD settlement)

### CRUD Resources (`/api/v1`)
- `/users` — Owner / Supplier accounts
- `/suppliers` — Supplier directory
- `/products` — Inventory catalog
- `/purchase-orders` — POs (includes v15 `middleman_id`, `supplier_user_id`, `carrier_name` + query filters)
- `/purchase-order-items` — PO line items
- `/stock-transactions` — Immutable stock ledger
- `/partner-connections` — Middleman ↔ Supplier links
- `/sales-orders` — POS sales, discounts, split payments, refunds
- `/parked-carts` — Held POS carts
- `/supplier-issues` — Reported delivery/quality issues

## Switching to PostgreSQL Later

1. Uncomment `psycopg[binary]` in `requirements.txt` and run `pip install -r requirements.txt`.
2. Change `DATABASE_URL` in `.env`:
   ```env
   DATABASE_URL=postgresql+psycopg://postgres:your_password@localhost:5432/inventory_pos
   ```
3. Restart `uvicorn` — all tables are created automatically.

> **Local Dev Note:** CRUD endpoints are intentionally open for local testing. Before deploying publicly, protect them with JWT dependencies and set a strong `JWT_SECRET` + explicit `CORS_ORIGINS` in `.env`.
