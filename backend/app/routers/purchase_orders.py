from datetime import datetime, timezone

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import Product, PurchaseOrder, StockTransaction
from app.schemas.schemas import PurchaseOrderCreate, PurchaseOrderOut, PurchaseOrderUpdate

router = APIRouter(prefix="/purchase-orders", tags=["purchase_orders"])


class DispatchRequest(BaseModel):
    tracking_number: str = ""
    carrier_name: str = ""
    est_arrival: str = ""
    total_weight: str = ""
    supplier_note: str = ""


class RejectRequest(BaseModel):
    reason: str = "Rejected by supplier"


@router.get("", response_model=list[PurchaseOrderOut])
def list_purchase_orders(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(100, ge=1, le=500),
    supplier_id: str | None = None,
    supplier_user_id: str | None = None,
    middleman_id: str | None = None,
    status: str | None = None,
):
    q = db.query(PurchaseOrder)
    if supplier_id:
        q = q.filter(PurchaseOrder.supplier_id == supplier_id)
    if supplier_user_id:
        q = q.filter(PurchaseOrder.supplier_user_id == supplier_user_id)
    if middleman_id:
        q = q.filter(PurchaseOrder.middleman_id == middleman_id)
    if status:
        q = q.filter(PurchaseOrder.status == status)
    return q.order_by(PurchaseOrder.created_at.desc()).offset(skip).limit(limit).all()


@router.get("/{order_id}", response_model=PurchaseOrderOut)
def get_purchase_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    return obj


@router.post("", response_model=PurchaseOrderOut, status_code=201)
def create_purchase_order(payload: PurchaseOrderCreate, db: Session = Depends(get_db)):
    obj = PurchaseOrder(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    db.commit()
    db.refresh(obj)
    return obj


@router.patch("/{order_id}", response_model=PurchaseOrderOut)
def update_purchase_order(order_id: str, payload: PurchaseOrderUpdate, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    db.commit()
    db.refresh(obj)
    return obj


@router.post("/{order_id}/confirm", response_model=PurchaseOrderOut)
def confirm_purchase_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    if obj.status != "PENDING":
        raise HTTPException(status_code=400, detail="Only PENDING orders can be confirmed")
    obj.status = "CONFIRMED"
    obj.confirmed_at = datetime.now(timezone.utc)
    db.commit()
    db.refresh(obj)
    return obj


@router.post("/{order_id}/reject", response_model=PurchaseOrderOut)
def reject_purchase_order(order_id: str, payload: RejectRequest, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    if obj.status != "PENDING":
        raise HTTPException(status_code=400, detail="Only PENDING orders can be rejected")
    obj.status = "REJECTED"
    obj.supplier_note = payload.reason
    db.commit()
    db.refresh(obj)
    return obj


@router.post("/{order_id}/dispatch", response_model=PurchaseOrderOut)
def dispatch_purchase_order(order_id: str, payload: DispatchRequest, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    if obj.status not in ("CONFIRMED", "PENDING"):
        raise HTTPException(status_code=400, detail=f"Cannot dispatch order in status {obj.status}")
    obj.status = "DELIVERED"
    if payload.tracking_number:
        obj.tracking_number = payload.tracking_number
    if payload.carrier_name:
        obj.carrier_name = payload.carrier_name
    if payload.est_arrival:
        obj.est_arrival = payload.est_arrival
    if payload.total_weight:
        obj.total_weight = payload.total_weight
    if payload.supplier_note:
        obj.supplier_note = payload.supplier_note
    obj.delivered_at = datetime.now(timezone.utc)
    db.commit()
    db.refresh(obj)
    return obj


@router.post("/{order_id}/receive", response_model=PurchaseOrderOut)
def receive_purchase_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    if obj.status not in ("CONFIRMED", "DELIVERED"):
        raise HTTPException(status_code=400, detail=f"Cannot receive order in status {obj.status}")

    now = datetime.now(timezone.utc)
    for item in obj.items:
        if item.product_id:
            prod = db.get(Product, item.product_id)
            if prod:
                prev_qty = prod.quantity
                prod.quantity = prev_qty + item.quantity
                db.add(
                    StockTransaction(
                        product_id=prod.id,
                        sku=item.sku or prod.sku,
                        product_name=item.product_name or prod.name,
                        transaction_type="PO_RECEIVED",
                        quantity_delta=item.quantity,
                        previous_quantity=prev_qty,
                        new_quantity=prod.quantity,
                        note=f"Received {obj.order_number}",
                        order_id=obj.id,
                        unit_cost=item.unit_cost,
                    )
                )

    obj.status = "RECEIVED"
    obj.received_at = now
    if obj.payment_method == "COD" and obj.payment_status == "UNPAID":
        obj.payment_status = "PAID"
        obj.paid_at = now
    db.commit()
    db.refresh(obj)
    return obj


@router.delete("/{order_id}", status_code=204)
def delete_purchase_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    db.delete(obj)
    db.commit()
    return None
