from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import ParkedCart
from app.schemas.schemas import ParkedCartCreate, ParkedCartOut, ParkedCartUpdate

router = APIRouter(prefix="/parked-carts", tags=["parked_carts"])


@router.get("", response_model=list[ParkedCartOut])
def list_parked_carts(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(100, ge=1, le=500),
):
    return db.query(ParkedCart).order_by(ParkedCart.created_at.desc()).offset(skip).limit(limit).all()


@router.get("/{cart_id}", response_model=ParkedCartOut)
def get_parked_cart(cart_id: str, db: Session = Depends(get_db)):
    obj = db.get(ParkedCart, cart_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Parked cart not found")
    return obj


@router.post("", response_model=ParkedCartOut, status_code=201)
def create_parked_cart(payload: ParkedCartCreate, db: Session = Depends(get_db)):
    obj = ParkedCart(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Parked cart conflicts with existing record") from exc
    db.refresh(obj)
    return obj


@router.patch("/{cart_id}", response_model=ParkedCartOut)
def update_parked_cart(cart_id: str, payload: ParkedCartUpdate, db: Session = Depends(get_db)):
    obj = db.get(ParkedCart, cart_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Parked cart not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Parked cart update violates a database constraint") from exc
    db.refresh(obj)
    return obj


@router.delete("/{cart_id}", status_code=204)
def delete_parked_cart(cart_id: str, db: Session = Depends(get_db)):
    obj = db.get(ParkedCart, cart_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Parked cart not found")
    db.delete(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Parked cart cannot be deleted due to database constraint") from exc
    return None
