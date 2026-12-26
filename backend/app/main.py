from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.core.config import settings
from app.core.database import Base, engine
from app.core.security import require_auth_if_enabled
from app.models import models  # noqa: F401 - ensure all tables register before create_all
from app.routers import (
    auth,
    parked_carts,
    partner_connections,
    products,
    purchase_order_items,
    purchase_orders,
    sales_orders,
    stock_transactions,
    supplier_issues,
    suppliers,
    users,
)


@asynccontextmanager
async def lifespan(_app: FastAPI):
    # Automatically creates all SQLite (or Postgres) tables on startup.
    Base.metadata.create_all(bind=engine)
    yield


app = FastAPI(title=settings.app_name, debug=settings.debug, lifespan=lifespan)

origins = settings.cors_origin_list
app.add_middleware(
    CORSMiddleware,
    allow_origins=origins,
    allow_credentials=("*" not in origins),
    allow_methods=["*"],
    allow_headers=["*"],
)

api_prefix = "/api/v1"
# Optional Bearer JWT guard on CRUD routes (off by default for local dev; set REQUIRE_AUTH=true in prod).
crud_auth = [Depends(require_auth_if_enabled)]
app.include_router(auth.router, prefix=api_prefix)
app.include_router(users.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(suppliers.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(products.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(purchase_orders.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(purchase_order_items.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(stock_transactions.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(partner_connections.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(sales_orders.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(parked_carts.router, prefix=api_prefix, dependencies=crud_auth)
app.include_router(supplier_issues.router, prefix=api_prefix, dependencies=crud_auth)


@app.get("/health")
def health():
    db_type = "sqlite" if settings.database_url.startswith("sqlite") else "sql"
    return {"status": "ok", "app": settings.app_name, "database": db_type}
