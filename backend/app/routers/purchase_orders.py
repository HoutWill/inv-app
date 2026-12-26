from datetime import datetime, timezone
from decimal import Decimal, ROUND_HALF_UP

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel
from sqlalchemy import update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import Product, PurchaseOrder, PurchaseOrderItem, StockTransaction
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
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Purchase order conflicts with existing record or invalid reference") from exc
    db.refresh(obj)
    return obj


@router.patch("/{order_id}", response_model=PurchaseOrderOut)
def update_purchase_order(order_id: str, payload: PurchaseOrderUpdate, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Purchase order update violates a database constraint") from exc
    db.refresh(obj)
    return obj


@router.post("/{order_id}/confirm", response_model=PurchaseOrderOut)
def confirm_purchase_order(order_id: str, db: Session = Depends(get_db)):
    now = datetime.now(timezone.utc)
    result = db.execute(
        update(PurchaseOrder)
        .where(PurchaseOrder.id == order_id, PurchaseOrder.status == "PENDING")
        .values(status="CONFIRMED", confirmed_at=now, updated_at=now)
    )
    if result.rowcount == 0:
        db.rollback()
        existing = db.get(PurchaseOrder, order_id)
        if not existing:
            raise HTTPException(status_code=404, detail="Purchase order not found")
        raise HTTPException(
            status_code=409,
            detail=f"Only PENDING orders can be confirmed (current: {existing.status})",
        )
    db.commit()
    db.expire_all()
    return db.get(PurchaseOrder, order_id)


@router.post("/{order_id}/reject", response_model=PurchaseOrderOut)
def reject_purchase_order(order_id: str, payload: RejectRequest, db: Session = Depends(get_db)):
    now = datetime.now(timezone.utc)
    result = db.execute(
        update(PurchaseOrder)
        .where(PurchaseOrder.id == order_id, PurchaseOrder.status == "PENDING")
        .values(status="REJECTED", supplier_note=payload.reason, updated_at=now)
    )
    if result.rowcount == 0:
        db.rollback()
        existing = db.get(PurchaseOrder, order_id)
        if not existing:
            raise HTTPException(status_code=404, detail="Purchase order not found")
        raise HTTPException(
            status_code=409,
            detail=f"Only PENDING orders can be rejected (current: {existing.status})",
        )
    db.commit()
    db.expire_all()
    return db.get(PurchaseOrder, order_id)


@router.post("/{order_id}/cancel", response_model=PurchaseOrderOut)
def cancel_purchase_order(order_id: str, db: Session = Depends(get_db)):
    now = datetime.now(timezone.utc)
    result = db.execute(
        update(PurchaseOrder)
        .where(PurchaseOrder.id == order_id, PurchaseOrder.status == "PENDING")
        .values(status="CANCELLED", cancelled_at=now, updated_at=now)
    )
    if result.rowcount == 0:
        db.rollback()
        existing = db.get(PurchaseOrder, order_id)
        if not existing:
            raise HTTPException(status_code=404, detail="Purchase order not found")
        raise HTTPException(
            status_code=409,
            detail=f"Only PENDING orders can be cancelled (current: {existing.status})",
        )
    db.commit()
    db.expire_all()
    return db.get(PurchaseOrder, order_id)


@router.post("/{order_id}/dispatch", response_model=PurchaseOrderOut)
def dispatch_purchase_order(order_id: str, payload: DispatchRequest, db: Session = Depends(get_db)):
    now = datetime.now(timezone.utc)
    values: dict = {
        "status": "DELIVERED",
        "delivered_at": now,
        "updated_at": now,
    }
    if payload.tracking_number:
        values["tracking_number"] = payload.tracking_number
    if payload.carrier_name:
        values["carrier_name"] = payload.carrier_name
    if payload.est_arrival:
        values["est_arrival"] = payload.est_arrival
    if payload.total_weight:
        values["total_weight"] = payload.total_weight
    if payload.supplier_note:
        values["supplier_note"] = payload.supplier_note

    result = db.execute(
        update(PurchaseOrder)
        .where(PurchaseOrder.id == order_id, PurchaseOrder.status == "CONFIRMED")
        .values(**values)
    )
    if result.rowcount == 0:
        db.rollback()
        existing = db.get(PurchaseOrder, order_id)
        if not existing:
            raise HTTPException(status_code=404, detail="Purchase order not found")
        raise HTTPException(
            status_code=409,
            detail=f"Only CONFIRMED orders can be dispatched (current: {existing.status})",
        )
    db.commit()
    db.expire_all()
    return db.get(PurchaseOrder, order_id)


@router.post("/{order_id}/receive", response_model=PurchaseOrderOut)
def receive_purchase_order(order_id: str, db: Session = Depends(get_db)):
    now = datetime.now(timezone.utc)
    # Atomic conditional state transition first to prevent double-receive TOCTOU races.
    result = db.execute(
        update(PurchaseOrder)
        .where(PurchaseOrder.id == order_id, PurchaseOrder.status.in_(("CONFIRMED", "DELIVERED")))
        .values(status="RECEIVED", received_at=now, updated_at=now)
    )
    if result.rowcount == 0:
        db.rollback()
        existing = db.get(PurchaseOrder, order_id)
        if not existing:
            raise HTTPException(status_code=404, detail="Purchase order not found")
        raise HTTPException(
            status_code=409,
            detail=f"Cannot receive order in status {existing.status}",
        )

    db.expire_all()
    obj = db.get(PurchaseOrder, order_id)
    items = db.query(PurchaseOrderItem).filter(PurchaseOrderItem.order_id == order_id).all()

    for item in items:
        if item.quantity <= 0:
            db.rollback()
            raise HTTPException(
                status_code=400,
                detail=f"Invalid item quantity ({item.quantity}) for '{item.product_name or item.sku}'; must be > 0",
            )
        if item.unit_cost < Decimal("0.00"):
            db.rollback()
            raise HTTPException(
                status_code=400,
                detail=f"Invalid unit cost ({item.unit_cost}) for '{item.product_name or item.sku}'; must be >= 0",
            )

        prod = db.get(Product, item.product_id) if item.product_id else None
        if prod is None and item.sku:
            prod = db.query(Product).filter(Product.sku == item.sku).first()

        if prod is not None:
            prev_qty = prod.quantity
            new_qty = prev_qty + item.quantity
            prev_total_cost = Decimal(prev_qty) * prod.cost_price
            added_total_cost = Decimal(item.quantity) * item.unit_cost
            new_avg_cost = (
                ((prev_total_cost + added_total_cost) / Decimal(new_qty)).quantize(
                    Decimal("0.01"), rounding=ROUND_HALF_UP
                )
                if new_qty > 0
                else item.unit_cost
            )
            prod.quantity = new_qty
            prod.cost_price = new_avg_cost
            if not prod.supplier_id:
                prod.supplier_id = obj.supplier_id
            prod.updated_at = now

            db.add(
                StockTransaction(
                    product_id=prod.id,
                    sku=prod.sku or item.sku,
                    product_name=prod.name or item.product_name,
                    transaction_type="PO_RECEIVED",
                    quantity_delta=item.quantity,
                    previous_quantity=prev_qty,
                    new_quantity=new_qty,
                    note=f"Received Inbound from {obj.supplier_name} ({obj.order_number})",
                    order_id=obj.id,
                    unit_cost=item.unit_cost,
                )
            )
        else:
            selling_price = (item.unit_cost * Decimal("1.35")).quantize(
                Decimal("0.01"), rounding=ROUND_HALF_UP
            )
            new_prod = Product(
                sku=item.sku,
                name=item.product_name or item.sku or "Unnamed Product",
                category="Grocery",
                cost_price=item.unit_cost,
                selling_price=selling_price,
                quantity=item.quantity,
                unit="Pcs",
                supplier_id=obj.supplier_id,
                updated_at=now,
            )
            db.add(new_prod)
            db.flush()

            db.add(
                StockTransaction(
                    product_id=new_prod.id,
                    sku=new_prod.sku,
                    product_name=new_prod.name,
                    transaction_type="PO_RECEIVED",
                    quantity_delta=item.quantity,
                    previous_quantity=0,
                    new_quantity=item.quantity,
                    note=f"Initial Inbound from {obj.supplier_name} ({obj.order_number})",
                    order_id=obj.id,
                    unit_cost=item.unit_cost,
                )
            )

    if obj.payment_method == "COD" and obj.payment_status == "UNPAID":
        obj.payment_status = "PAID"
        obj.paid_at = now

    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Failed to receive purchase order due to constraint error") from exc
    db.refresh(obj)
    return obj


@router.delete("/{order_id}", status_code=204)
def delete_purchase_order(order_id: str, db: Session = Depends(get_db)):
    obj = db.get(PurchaseOrder, order_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Purchase order not found")
    db.delete(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Purchase order cannot be deleted because it is referenced") from exc
    return None
