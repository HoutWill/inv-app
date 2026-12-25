from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import SalesOrder
from app.schemas.schemas import SalesOrderCreate, SalesOrderOut, SalesOrderUpdate

router = APIRouter(prefix="/sales-orders", tags=["sales_orders"])


@router.get("", response_model=list[SalesOrderOut])
def list_sales_orders(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(100, ge=1, le=500),
    payment_status: str | None = None,
):
    q = db.query(SalesOrder)
    if payment_status:
        q = q.filter(SalesOrder.payment_status == payment_status)
    return q.order_by(SalesOrder.created_at.desc()).offset(skip).limit(limit).all()


@router.get("/{order_id}", response_model=SalesOrderOut)
def get_sales_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(SalesOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Sales order not found")
    return obj


@router.post("", response_model=SalesOrderOut, status_code=201)
def create_sales_order(payload: SalesOrderCreate, db: Session = Depends(get_db)):
    obj = SalesOrder(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Sales order conflicts with existing record") from exc
    db.refresh(obj)
    return obj


@router.patch("/{order_id}", response_model=SalesOrderOut)
def update_sales_order(order_id: str, payload: SalesOrderUpdate, db: Session = Depends(get_db)):
    obj = db.get(SalesOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Sales order not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Sales order update violates a database constraint") from exc
    db.refresh(obj)
    return obj


@router.delete("/{order_id}", status_code=204)
def delete_sales_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(SalesOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Sales order not found")
    db.delete(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Sales order cannot be deleted due to database constraint") from exc
    return None
