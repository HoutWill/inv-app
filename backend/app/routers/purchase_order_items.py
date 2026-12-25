from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import PurchaseOrderItem
from app.schemas.schemas import PurchaseOrderItemCreate, PurchaseOrderItemOut, PurchaseOrderItemUpdate

router = APIRouter(prefix="/purchase-order-items", tags=["purchase_order_items"])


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
    db.commit()
    db.refresh(obj)
    return obj


@router.patch("/{item_id}", response_model=PurchaseOrderItemOut)
def update_purchase_order_item(item_id: str, payload: PurchaseOrderItemUpdate, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrderItem, item_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order item not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    db.commit()
    db.refresh(obj)
    return obj


@router.delete("/{item_id}", status_code=204)
def delete_purchase_order_item(item_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrderItem, item_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order item not found")
    db.delete(obj)
    db.commit()
    return None
