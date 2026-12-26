from datetime import datetime, timezone
from decimal import Decimal, ROUND_HALF_UP

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import PurchaseOrder, PurchaseOrderItem
from app.schemas.schemas import PurchaseOrderItemCreate, PurchaseOrderItemOut, PurchaseOrderItemUpdate

router = APIRouter(prefix="/purchase-order-items", tags=["purchase_order_items"])


def _recalculate_po_totals(db: Session, order_id: str) -> None:
    order = db.get(PurchaseOrder, order_id)
    if not order:
        return
    items = db.query(PurchaseOrderItem).filter(PurchaseOrderItem.order_id == order_id).all()
    order.total_quantity = sum(i.quantity for i in items)
    total_amount = sum((Decimal(i.quantity) * i.unit_cost for i in items), Decimal("0.00"))
    order.total_amount = total_amount.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    order.updated_at = datetime.now(timezone.utc)


@router.get("", response_model=list[PurchaseOrderItemOut])
def list_purchase_order_items(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(200, ge=1, le=1000),
    order_id: str | None = None,
):
    q = db.query(PurchaseOrderItem)
    if order_id:
        q = q.filter(PurchaseOrderItem.order_id == order_id)
    return q.offset(skip).limit(limit).all()


@router.get("/{item_id}", response_model=PurchaseOrderItemOut)
def get_purchase_order_item(item_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrderItem, item_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order item not found")
    return obj


@router.post("", response_model=PurchaseOrderItemOut, status_code=201)
def create_purchase_order_item(payload: PurchaseOrderItemCreate, db: Session = Depends(get_db)):
    obj = PurchaseOrderItem(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    try:
        db.flush()
        _recalculate_po_totals(db, obj.order_id)
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Purchase order item conflicts with existing record or invalid reference") from exc
    db.refresh(obj)
    return obj


@router.patch("/{item_id}", response_model=PurchaseOrderItemOut)
def update_purchase_order_item(item_id: str, payload: PurchaseOrderItemUpdate, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrderItem, item_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order item not found")
    old_order_id = obj.order_id
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.flush()
        _recalculate_po_totals(db, obj.order_id)
        if obj.order_id != old_order_id:
            _recalculate_po_totals(db, old_order_id)
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Purchase order item update violates a database constraint") from exc
    db.refresh(obj)
    return obj


@router.delete("/{item_id}", status_code=204)
def delete_purchase_order_item(item_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrderItem, item_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order item not found")
    order_id = obj.order_id
    db.delete(obj)
    try:
        db.flush()
        _recalculate_po_totals(db, order_id)
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Purchase order item cannot be deleted due to database constraint") from exc
    return None
