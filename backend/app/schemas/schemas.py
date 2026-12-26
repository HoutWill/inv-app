from datetime import datetime
from decimal import Decimal
from typing import Any, Literal, Optional

from pydantic import BaseModel, ConfigDict, EmailStr, Field


# -----------------------------------------------------------------------------
# Shared
# -----------------------------------------------------------------------------
class ORMModel(BaseModel):
    model_config = ConfigDict(from_attributes=True)


UserRole = Literal["OWNER", "SUPPLIER"]
POStatus = Literal["PENDING", "CONFIRMED", "REJECTED", "DELIVERED", "RECEIVED", "CANCELLED"]
POPaymentMethod = Literal["COD", "ABA_KHQR", "CASH", "NET_TERMS"]
POPaymentStatus = Literal["UNPAID", "PAID"]
PCStatus = Literal["PENDING", "ACCEPTED", "REJECTED", "DISCONNECTED"]
SOPaymentStatus = Literal["PAID", "PARTIAL", "UNPAID", "CANCELLED", "PARTIALLY_REFUNDED", "REFUNDED"]
SOPaymentMethod = Literal["ABA_KHQR", "CASH", "CARD", "PAY_LATER", "COD", "ALIPAY", "WECHAT", "SPLIT"]
IssueSeverity = Literal["LOW", "MEDIUM", "HIGH", "CRITICAL"]
IssueStatus = Literal["OPEN", "ACKNOWLEDGED", "REPLACEMENT_SENT", "RESOLVED", "DISMISSED"]


# -----------------------------------------------------------------------------
# Users
# -----------------------------------------------------------------------------
class UserBase(BaseModel):
    full_name: str = ""
    email: EmailStr
    role: UserRole
    phone_number: str = ""
    unique_code: str = ""
    supplier_id: Optional[str] = None


class UserCreate(UserBase):
    id: Optional[str] = None
    password_hash: str = Field(min_length=1)


class UserUpdate(BaseModel):
    full_name: Optional[str] = None
    email: Optional[EmailStr] = None
    role: Optional[UserRole] = None
    phone_number: Optional[str] = None
    unique_code: Optional[str] = None
    supplier_id: Optional[str] = None


class UserOut(ORMModel, UserBase):
    id: str
    created_at: datetime
    updated_at: datetime


# -----------------------------------------------------------------------------
# Suppliers
# -----------------------------------------------------------------------------
class SupplierBase(BaseModel):
    name: str
    contact_name: str = ""
    phone: str = ""
    email: str = ""
    address: Optional[str] = None
    note: Optional[str] = None
    is_active: bool = True


class SupplierCreate(SupplierBase):
    id: Optional[str] = None


class SupplierUpdate(BaseModel):
    name: Optional[str] = None
    contact_name: Optional[str] = None
    phone: Optional[str] = None
    email: Optional[str] = None
    address: Optional[str] = None
    note: Optional[str] = None
    is_active: Optional[bool] = None


class SupplierOut(ORMModel, SupplierBase):
    id: str
    created_at: datetime
    updated_at: datetime


# -----------------------------------------------------------------------------
# Products
# -----------------------------------------------------------------------------
class ProductBase(BaseModel):
    sku: str = ""
    name: str
    category: str = ""
    subcategory: str = ""
    brand: str = ""
    cost_price: Decimal = Field(default=Decimal("0.00"), ge=0)
    selling_price: Decimal = Field(default=Decimal("0.00"), ge=0)
    quantity: int = Field(default=0, ge=0)
    unit: str = "Pcs"
    reorder_level: int = Field(default=5, ge=0)
    location: str = "Warehouse A"
    image_uri: Optional[str] = None
    expiration_date: Optional[datetime] = None
    supplier_id: Optional[str] = None
    reorder_qty: int = Field(default=0, ge=0)


class ProductCreate(ProductBase):
    id: Optional[str] = None


class ProductUpdate(BaseModel):
    sku: Optional[str] = None
    name: Optional[str] = None
    category: Optional[str] = None
    subcategory: Optional[str] = None
    brand: Optional[str] = None
    cost_price: Optional[Decimal] = Field(default=None, ge=0)
    selling_price: Optional[Decimal] = Field(default=None, ge=0)
    quantity: Optional[int] = Field(default=None, ge=0)
    unit: Optional[str] = None
    reorder_level: Optional[int] = Field(default=None, ge=0)
    location: Optional[str] = None
    image_uri: Optional[str] = None
    expiration_date: Optional[datetime] = None
    supplier_id: Optional[str] = None
    reorder_qty: Optional[int] = Field(default=None, ge=0)


class ProductOut(ORMModel, ProductBase):
    id: str
    updated_at: datetime


# -----------------------------------------------------------------------------
# Purchase Orders
# -----------------------------------------------------------------------------
class PurchaseOrderBase(BaseModel):
    order_number: str
    supplier_id: str
    supplier_name: str = ""
    status: POStatus = "PENDING"
    total_amount: Decimal = Field(default=Decimal("0.00"), ge=0)
    total_quantity: int = Field(default=0, ge=0)
    title: str = ""
    movement_type: str = "Goods Inbound"
    pic_sender: str = ""
    carrier_name: str = ""
    middleman_id: Optional[str] = None
    supplier_user_id: Optional[str] = None
    tracking_number: str = ""
    owner_note: Optional[str] = None
    supplier_note: Optional[str] = None
    est_arrival: str = ""
    total_weight: str = ""
    payment_method: POPaymentMethod = "COD"
    payment_status: POPaymentStatus = "UNPAID"
    paid_at: Optional[datetime] = None
    confirmed_at: Optional[datetime] = None
    delivered_at: Optional[datetime] = None
    received_at: Optional[datetime] = None
    cancelled_at: Optional[datetime] = None


class PurchaseOrderCreate(PurchaseOrderBase):
    id: Optional[str] = None


class PurchaseOrderUpdate(BaseModel):
    order_number: Optional[str] = None
    supplier_id: Optional[str] = None
    supplier_name: Optional[str] = None
    status: Optional[POStatus] = None
    total_amount: Optional[Decimal] = Field(default=None, ge=0)
    total_quantity: Optional[int] = Field(default=None, ge=0)
    title: Optional[str] = None
    movement_type: Optional[str] = None
    pic_sender: Optional[str] = None
    carrier_name: Optional[str] = None
    middleman_id: Optional[str] = None
    supplier_user_id: Optional[str] = None
    tracking_number: Optional[str] = None
    owner_note: Optional[str] = None
    supplier_note: Optional[str] = None
    est_arrival: Optional[str] = None
    total_weight: Optional[str] = None
    payment_method: Optional[POPaymentMethod] = None
    payment_status: Optional[POPaymentStatus] = None
    paid_at: Optional[datetime] = None
    confirmed_at: Optional[datetime] = None
    delivered_at: Optional[datetime] = None
    received_at: Optional[datetime] = None
    cancelled_at: Optional[datetime] = None


class PurchaseOrderOut(ORMModel, PurchaseOrderBase):
    id: str
    created_at: datetime
    updated_at: datetime


# -----------------------------------------------------------------------------
# Purchase Order Items
# -----------------------------------------------------------------------------
class PurchaseOrderItemBase(BaseModel):
    order_id: str
    product_id: Optional[str] = None
    sku: str = ""
    product_name: str = ""
    quantity: int = Field(default=0, ge=0)
    unit_cost: Decimal = Field(default=Decimal("0.00"), ge=0)


class PurchaseOrderItemCreate(PurchaseOrderItemBase):
    id: Optional[str] = None


class PurchaseOrderItemUpdate(BaseModel):
    order_id: Optional[str] = None
    product_id: Optional[str] = None
    sku: Optional[str] = None
    product_name: Optional[str] = None
    quantity: Optional[int] = Field(default=None, ge=0)
    unit_cost: Optional[Decimal] = Field(default=None, ge=0)


class PurchaseOrderItemOut(ORMModel, PurchaseOrderItemBase):
    id: str


# -----------------------------------------------------------------------------
# Stock Transactions
# -----------------------------------------------------------------------------
class StockTransactionBase(BaseModel):
    product_id: str
    sku: str = ""
    product_name: str = ""
    transaction_type: str
    quantity_delta: int
    previous_quantity: int = Field(ge=0)
    new_quantity: int = Field(ge=0)
    timestamp: Optional[datetime] = None
    note: Optional[str] = None
    order_id: Optional[str] = None
    unit_cost: Optional[Decimal] = Field(default=None, ge=0)


class StockTransactionCreate(StockTransactionBase):
    id: Optional[str] = None


class StockTransactionUpdate(BaseModel):
    # Transactions are typically immutable; allow note correction only.
    note: Optional[str] = None


class StockTransactionOut(ORMModel, StockTransactionBase):
    id: str
    timestamp: datetime


# -----------------------------------------------------------------------------
# Partner Connections
# -----------------------------------------------------------------------------
class PartnerConnectionBase(BaseModel):
    requester_id: str
    receiver_id: str
    requester_role: UserRole
    receiver_role: UserRole
    status: PCStatus = "PENDING"
    request_note: Optional[str] = None


class PartnerConnectionCreate(PartnerConnectionBase):
    id: Optional[str] = None


class PartnerConnectionUpdate(BaseModel):
    status: Optional[PCStatus] = None
    request_note: Optional[str] = None


class PartnerConnectionOut(ORMModel, PartnerConnectionBase):
    id: str
    created_at: datetime
    updated_at: datetime


# -----------------------------------------------------------------------------
# Sales Orders
# -----------------------------------------------------------------------------
class SalesOrderBase(BaseModel):
    invoice_number: str = ""
    customer_name: str = ""
    customer_phone: str = ""
    total_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    total_amount_khr: int = Field(default=0, ge=0)
    paid_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    remaining_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    payment_status: SOPaymentStatus = "UNPAID"
    payment_method: SOPaymentMethod = "CASH"
    due_date: Optional[datetime] = None
    note: Optional[str] = None
    items_summary: Optional[str] = None
    items_json: Optional[Any] = None
    item_count: int = Field(default=0, ge=0)
    subtotal_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    discount_type: str = "NONE"
    discount_value: Decimal = Field(default=Decimal("0.00"), ge=0)
    discount_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    tax_rate: Decimal = Field(default=Decimal("0.0000"), ge=0)
    tax_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    split_details: Optional[Any] = None
    cancel_reason: Optional[str] = None
    cancelled_at: Optional[datetime] = None
    refunded_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    refund_issue_type: str = ""
    refund_condition_answer: Optional[str] = None
    refund_reason: Optional[str] = None
    refund_restock_action: str = ""
    refund_method: str = ""
    refund_proof_image_uri: Optional[str] = None
    returned_items_json: Optional[Any] = None
    refunded_at: Optional[datetime] = None
    settled_at: Optional[datetime] = None


class SalesOrderCreate(SalesOrderBase):
    id: Optional[str] = None


class SalesOrderUpdate(BaseModel):
    invoice_number: Optional[str] = None
    customer_name: Optional[str] = None
    customer_phone: Optional[str] = None
    total_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    total_amount_khr: Optional[int] = Field(default=None, ge=0)
    paid_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    remaining_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    payment_status: Optional[SOPaymentStatus] = None
    payment_method: Optional[SOPaymentMethod] = None
    due_date: Optional[datetime] = None
    note: Optional[str] = None
    items_summary: Optional[str] = None
    items_json: Optional[Any] = None
    item_count: Optional[int] = Field(default=None, ge=0)
    subtotal_usd: Optional[Decimal] = Field(default=None, ge=0)
    discount_type: Optional[str] = None
    discount_value: Optional[Decimal] = Field(default=None, ge=0)
    discount_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    tax_rate: Optional[Decimal] = Field(default=None, ge=0)
    tax_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    split_details: Optional[Any] = None
    cancel_reason: Optional[str] = None
    cancelled_at: Optional[datetime] = None
    refunded_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    refund_issue_type: Optional[str] = None
    refund_condition_answer: Optional[str] = None
    refund_reason: Optional[str] = None
    refund_restock_action: Optional[str] = None
    refund_method: Optional[str] = None
    refund_proof_image_uri: Optional[str] = None
    returned_items_json: Optional[Any] = None
    refunded_at: Optional[datetime] = None
    settled_at: Optional[datetime] = None


class SalesOrderOut(ORMModel, SalesOrderBase):
    id: str
    created_at: datetime


# -----------------------------------------------------------------------------
# Parked Carts
# -----------------------------------------------------------------------------
class ParkedCartBase(BaseModel):
    label: str = ""
    note: Optional[str] = None
    items_json: Optional[Any] = None
    total_amount_usd: Decimal = Field(default=Decimal("0.00"), ge=0)
    item_count: int = Field(default=0, ge=0)


class ParkedCartCreate(ParkedCartBase):
    id: Optional[str] = None


class ParkedCartUpdate(BaseModel):
    label: Optional[str] = None
    note: Optional[str] = None
    items_json: Optional[Any] = None
    total_amount_usd: Optional[Decimal] = Field(default=None, ge=0)
    item_count: Optional[int] = Field(default=None, ge=0)


class ParkedCartOut(ORMModel, ParkedCartBase):
    id: str
    created_at: datetime


# -----------------------------------------------------------------------------
# Supplier Issues
# -----------------------------------------------------------------------------
class SupplierIssueBase(BaseModel):
    issue_code: str = ""
    order_id: Optional[str] = None
    order_number: str = ""
    supplier_id: str
    supplier_name: str = ""
    middleman_id: str = ""
    middleman_name: str = ""
    middleman_code: str = ""
    issue_type: str = ""
    severity: IssueSeverity = "MEDIUM"
    affected_item_name: str = ""
    affected_quantity: int = Field(default=0, ge=0)
    description: Optional[str] = None
    proof_image_uri: Optional[str] = None
    status: IssueStatus = "OPEN"
    supplier_response: Optional[str] = None
    resolved_at: Optional[datetime] = None


class SupplierIssueCreate(SupplierIssueBase):
    id: Optional[str] = None


class SupplierIssueUpdate(BaseModel):
    issue_code: Optional[str] = None
    order_id: Optional[str] = None
    order_number: Optional[str] = None
    supplier_id: Optional[str] = None
    supplier_name: Optional[str] = None
    middleman_id: Optional[str] = None
    middleman_name: Optional[str] = None
    middleman_code: Optional[str] = None
    issue_type: Optional[str] = None
    severity: Optional[IssueSeverity] = None
    affected_item_name: Optional[str] = None
    affected_quantity: Optional[int] = Field(default=None, ge=0)
    description: Optional[str] = None
    proof_image_uri: Optional[str] = None
    status: Optional[IssueStatus] = None
    supplier_response: Optional[str] = None
    resolved_at: Optional[datetime] = None


class SupplierIssueOut(ORMModel, SupplierIssueBase):
    id: str
    created_at: datetime
    updated_at: datetime
