import secrets

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, EmailStr, Field
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.security import (
    create_access_token,
    get_current_user,
    hash_password,
    verify_password,
)
from app.models.models import Supplier, User
from app.schemas.schemas import UserOut, UserRole

router = APIRouter(prefix="/auth", tags=["auth"])


class RegisterRequest(BaseModel):
    full_name: str = Field(min_length=1)
    email: EmailStr
    password: str = Field(min_length=6)
    role: UserRole = "OWNER"
    phone_number: str = ""
    unique_code: str = ""


class LoginRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=1)


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserOut


def _generate_unique_code(db: Session, role: UserRole) -> str:
    prefix = "SUP" if role == "SUPPLIER" else "MID"
    for _ in range(10):
        candidate = f"{prefix}-{secrets.randbelow(9000) + 1000}"
        if not db.query(User.id).filter(User.unique_code == candidate).first():
            return candidate
    for _ in range(10):
        candidate = f"{prefix}-{secrets.randbelow(900000) + 100000}"
        if not db.query(User.id).filter(User.unique_code == candidate).first():
            return candidate
    raise HTTPException(status_code=500, detail="Could not generate unique partner code")


@router.post("/register", response_model=AuthResponse, status_code=201)
def register(payload: RegisterRequest, db: Session = Depends(get_db)):
    email = payload.email.strip().lower()
    if db.query(User).filter(User.email == email).first():
        raise HTTPException(status_code=409, detail="Email already registered")

    requested_code = payload.unique_code.strip()
    if requested_code:
        if db.query(User.id).filter(User.unique_code == requested_code).first():
            raise HTTPException(status_code=409, detail="Unique code already in use")
        code = requested_code
    else:
        code = _generate_unique_code(db, payload.role)

    supplier_id = None
    if payload.role == "SUPPLIER":
        supplier = Supplier(
            name=payload.full_name.strip(),
            contact_name=payload.full_name.strip(),
            phone=payload.phone_number.strip(),
            email=email,
            is_active=True,
        )
        db.add(supplier)
        try:
            db.flush()
        except IntegrityError as exc:
            db.rollback()
            raise HTTPException(status_code=409, detail="Could not create supplier profile") from exc
        supplier_id = supplier.id

    user = User(
        full_name=payload.full_name.strip(),
        email=email,
        password_hash=hash_password(payload.password),
        role=payload.role,
        phone_number=payload.phone_number.strip(),
        unique_code=code,
        supplier_id=supplier_id,
    )
    db.add(user)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise HTTPException(status_code=409, detail="User already exists or constraint violated") from exc
    db.refresh(user)

    token = create_access_token(user.id, user.email, user.role)
    return AuthResponse(access_token=token, user=UserOut.model_validate(user))


@router.post("/login", response_model=AuthResponse)
def login(payload: LoginRequest, db: Session = Depends(get_db)):
    email = payload.email.strip().lower()
    user = db.query(User).filter(User.email == email).first()
    if not user or not verify_password(payload.password, user.password_hash):
        raise HTTPException(status_code=401, detail="Invalid email or password")

    token = create_access_token(user.id, user.email, user.role)
    return AuthResponse(access_token=token, user=UserOut.model_validate(user))


@router.get("/me", response_model=UserOut)
def get_me(current_user: User = Depends(get_current_user)):
    return UserOut.model_validate(current_user)
