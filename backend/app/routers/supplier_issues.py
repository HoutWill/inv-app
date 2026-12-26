from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.models.models import SupplierIssue
from app.schemas.schemas import SupplierIssueCreate, SupplierIssueOut, SupplierIssueUpdate

router = APIRouter(prefix="/supplier-issues", tags=["supplier_issues"])


@router.get("", response_model=list[SupplierIssueOut])
def list_supplier_issues(
    db: Session = Depends(get_db),
    skip: int = 0,
    limit: int = Query(100, ge=1, le=500),
    supplier_id: str | None = None,
    status: str | None = None,
    order_id: str | None = None,
):
    q = db.query(SupplierIssue)
    if supplier_id:
        q = q.filter(SupplierIssue.supplier_id == supplier_id)
    if status:
        q = q.filter(SupplierIssue.status == status)
    if order_id:
        q = q.filter(SupplierIssue.order_id == order_id)
    return q.order_by(SupplierIssue.created_at.desc()).offset(skip).limit(limit).all()


@router.get("/{issue_id}", response_model=SupplierIssueOut)
def get_supplier_issue(issue_id: str, db: Session = Depends(get_db)):
    obj = db.get(SupplierIssue, issue_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Supplier issue not found")
    return obj


@router.post("", response_model=SupplierIssueOut, status_code=201)
def create_supplier_issue(payload: SupplierIssueCreate, db: Session = Depends(get_db)):
    obj = SupplierIssue(**payload.model_dump(exclude_unset=True))
    db.add(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Supplier issue conflicts with existing record or invalid reference") from exc
    db.refresh(obj)
    return obj


@router.patch("/{issue_id}", response_model=SupplierIssueOut)
def update_supplier_issue(issue_id: str, payload: SupplierIssueUpdate, db: Session = Depends(get_db)):
    obj = db.get(SupplierIssue, issue_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Supplier issue not found")
    for key, value in payload.model_dump(exclude_unset=True).items():
        setattr(obj, key, value)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Supplier issue update violates a database constraint") from exc
    db.refresh(obj)
    return obj


@router.delete("/{issue_id}", status_code=204)
def delete_supplier_issue(issue_id: str, db: Session = Depends(get_db)):
    obj = db.get(SupplierIssue, issue_id)
    if not obj:
        raise HTTPException(status_code=404, detail="Supplier issue not found")
    db.delete(obj)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="Supplier issue cannot be deleted due to database constraint") from exc
    return None
