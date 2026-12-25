from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import PartnerConnection
from app.schemas.schemas import PartnerConnectionCreate, PartnerConnectionOut, PartnerConnectionUpdate

router = APIRouter(prefix="/partner-connections", tags=["partner_connections"])


@router.get("", response_model=list[PartnerConnectionOut])
def list_partner_connections(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(100, ge=1, le=500),
    requester_id: str | None = None,
    receiver_id: str | None = None,
    status: str | None = None,
):
    q = db.query(PartnerConnection)
    if requester_id:
        q = q.filter(PartnerConnection.requester_id == requester_id)
    if receiver_id:
        q = q.filter(PartnerConnection.receiver_id == receiver_id)
    if status:
        q = q.filter(PartnerConnection.status == status)
    return q.order_by(PartnerConnection.created_at.desc()).offset(skip).limit(limit).all()


@router.get("/{connection_id}", response_model=PartnerConnectionOut)
def get_partner_connection(connection_id: str, db: Session = Depends(get_db)):
    obj = db.get(PartnerConnection, connection_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Partner connection not found")
    return obj


@router.post("", response_model=PartnerConnectionOut, status_code=201)
def create_partner_connection(payload: PartnerConnectionCreate, db: Session = Depends(get_db)):
    obj = PartnerConnection(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Partner connection conflicts with existing record or invalid user reference") from exc
    db.refresh(obj)
    return obj


@router.patch("/{connection_id}", response_model=PartnerConnectionOut)
def update_partner_connection(connection_id: str, payload: PartnerConnectionUpdate, db: Session = Depends(get_db)):
    obj = db.get(PartnerConnection, connection_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Partner connection not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Partner connection update violates a database constraint") from exc
    db.refresh(obj)
    return obj


@router.delete("/{connection_id}", status_code=204)
def delete_partner_connection(connection_id: str, db: Session = Depends(get_db)):
    obj = db.get(PartnerConnection, connection_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Partner connection not found")
    db.delete(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Partner connection cannot be deleted due to database constraint") from exc
    return None
