import random
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, EmailStr, Field
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.security import create_access_token, hash_password, verify_password
from app.models.models import Supplier, User
from app.schemas.schemas import UserOut, UserRole

router = APIRouter(prefix="/auth", tags=["auth"])


class RegisterRequest(BaseModel):
    full_name: str = Field(min_length=1)
    email: EmailStr
    password: str = Field(min_length=4)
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


@router.post("/register", response_model=AuthResponse, status_code=201)
def register(payload: RegisterRequest, db: Session = Depends(get_db)):
    email = payload.email.strip().lower()
    if db.query(User).filter(User.email == email).first():
        raise HTTPException(status_code=409, detail="Email already registered")

    prefix = "SUP" if payload.role == "SUPPLIER" else "MID"
    code = payload.unique_code.strip() or f"{prefix}-{random.randint(1000, 9999)}"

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
        db.flush()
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
    db.commit()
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
