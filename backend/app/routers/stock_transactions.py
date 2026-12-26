from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import StockTransaction
from app.schemas.schemas import StockTransactionCreate, StockTransactionOut, StockTransactionUpdate

router = APIRouter(prefix="/stock-transactions", tags=["stock_transactions"])


@router.get("", response_model=list[StockTransactionOut])
def list_stock_transactions(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(200, ge=1, le=1000),
    product_id: str | None = None,
    order_id: str | None = None,
):
    q = db.query(StockTransaction)
    if product_id:
        q = q.filter(StockTransaction.product_id == product_id)
    if order_id:
        q = q.filter(StockTransaction.order_id == order_id)
    return q.order_by(StockTransaction.timestamp.desc()).offset(skip).limit(limit).all()


@router.get("/{tx_id}", response_model=StockTransactionOut)
def get_stock_transaction(tx_id: str, db: Session = Depends(get_db)):
    obj = db.get(StockTransaction, tx_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Stock transaction not found")
    return obj


@router.post("", response_model=StockTransactionOut, status_code=201)
def create_stock_transaction(payload: StockTransactionCreate, db: Session = Depends(get_db)):
    obj = StockTransaction(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Stock transaction conflicts with existing record or invalid reference") from exc
    db.refresh(obj)
    return obj


@router.patch("/{tx_id}", response_model=StockTransactionOut)
def update_stock_transaction(tx_id: str, payload: StockTransactionUpdate, db: Session = Depends(get_db)):
    obj = db.get(StockTransaction, tx_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Stock transaction not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Stock transaction update violates a database constraint") from exc
    db.refresh(obj)
    return obj
