import uuid
from datetime import datetime, timezone
from decimal import Decimal

from sqlalchemy import (
    JSON,
    BigInteger,
    Boolean,
    DateTime,
    Enum,
    ForeignKey,
    Index,
    Integer,
    Numeric,
    String,
    Text,
)
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.core.database import Base


def uuid_str() -> str:
    return str(uuid.uuid4())


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class Supplier(Base):
    __tablename__ = "suppliers"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    name: Mapped[str] = mapped_column(String(255), nullable=False, index=True)
    contact_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    phone: Mapped[str] = mapped_column(String(30), nullable=False, default="")
    email: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    address: Mapped[str | None] = mapped_column(Text, nullable=True)
    note: Mapped[str | None] = mapped_column(Text, nullable=True)
    is_active: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True, index=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow)

    products = relationship("Product", back_populates="supplier")
    purchase_orders = relationship("PurchaseOrder", back_populates="supplier")
    issues = relationship("SupplierIssue", back_populates="supplier")
    users = relationship("User", back_populates="supplier")


class User(Base):
    __tablename__ = "users"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    full_name: Mapped[str] = mapped_column(String(255), nullable=False)
    email: Mapped[str] = mapped_column(String(255), nullable=False, unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(255), nullable=False)
    role: Mapped[str] = mapped_column(Enum("OWNER", "SUPPLIER", name="user_role", native_enum=False), nullable=False)
    phone_number: Mapped[str] = mapped_column(String(30), nullable=False, default="", index=True)
    unique_code: Mapped[str] = mapped_column(String(50), nullable=False, default="", index=True)
    supplier_id: Mapped[str | None] = mapped_column(ForeignKey("suppliers.id", ondelete="SET NULL"), nullable=True, index=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow)

    supplier = relationship("Supplier", back_populates="users")


class Product(Base):
    __tablename__ = "products"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    sku: Mapped[str] = mapped_column(String(100), nullable=False, default="", index=True)
    name: Mapped[str] = mapped_column(String(255), nullable=False)
    category: Mapped[str] = mapped_column(String(100), nullable=False, default="", index=True)
    subcategory: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    brand: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    cost_price: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    selling_price: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    quantity: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    unit: Mapped[str] = mapped_column(String(30), nullable=False, default="Pcs")
    reorder_level: Mapped[int] = mapped_column(Integer, nullable=False, default=5)
    location: Mapped[str] = mapped_column(String(100), nullable=False, default="Warehouse A")
    image_uri: Mapped[str | None] = mapped_column(Text, nullable=True)
    expiration_date: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    supplier_id: Mapped[str | None] = mapped_column(ForeignKey("suppliers.id", ondelete="SET NULL"), nullable=True, index=True)
    reorder_qty: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow)

    supplier = relationship("Supplier", back_populates="products")
    stock_transactions = relationship("StockTransaction", back_populates="product")
    purchase_order_items = relationship("PurchaseOrderItem", back_populates="product")


class PurchaseOrder(Base):
    __tablename__ = "purchase_orders"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    order_number: Mapped[str] = mapped_column(String(50), nullable=False, unique=True, index=True)
    supplier_id: Mapped[str] = mapped_column(ForeignKey("suppliers.id", ondelete="RESTRICT"), nullable=False, index=True)
    supplier_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    status: Mapped[str] = mapped_column(
        Enum("PENDING", "CONFIRMED", "REJECTED", "DELIVERED", "RECEIVED", "CANCELLED", name="po_status", native_enum=False),
        nullable=False,
        default="PENDING",
        index=True,
    )
    total_amount: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    total_quantity: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    title: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    movement_type: Mapped[str] = mapped_column(String(50), nullable=False, default="Goods Inbound")
    pic_sender: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    carrier_name: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    middleman_id: Mapped[str | None] = mapped_column(String(36), nullable=True, index=True)
    supplier_user_id: Mapped[str | None] = mapped_column(String(36), nullable=True, index=True)
    tracking_number: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    owner_note: Mapped[str | None] = mapped_column(Text, nullable=True)
    supplier_note: Mapped[str | None] = mapped_column(Text, nullable=True)
    est_arrival: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    total_weight: Mapped[str] = mapped_column(String(50), nullable=False, default="")
    payment_method: Mapped[str] = mapped_column(
        Enum("COD", "ABA_KHQR", "CASH", "NET_TERMS", name="po_payment_method", native_enum=False),
        nullable=False,
        default="COD",
    )
    payment_status: Mapped[str] = mapped_column(
        Enum("UNPAID", "PAID", name="po_payment_status", native_enum=False),
        nullable=False,
        default="UNPAID",
    )
    paid_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, index=True)
    confirmed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    delivered_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    received_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    cancelled_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow)

    supplier = relationship("Supplier", back_populates="purchase_orders")
    items = relationship("PurchaseOrderItem", back_populates="order", cascade="all, delete-orphan")
    stock_transactions = relationship("StockTransaction", back_populates="order")
    issues = relationship("SupplierIssue", back_populates="order")


class PurchaseOrderItem(Base):
    __tablename__ = "purchase_order_items"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    order_id: Mapped[str] = mapped_column(ForeignKey("purchase_orders.id", ondelete="CASCADE"), nullable=False, index=True)
    product_id: Mapped[str | None] = mapped_column(ForeignKey("products.id", ondelete="SET NULL"), nullable=True, index=True)
    sku: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    product_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    quantity: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    unit_cost: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))

    order = relationship("PurchaseOrder", back_populates="items")
    product = relationship("Product", back_populates="purchase_order_items")


class StockTransaction(Base):
    __tablename__ = "stock_transactions"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    product_id: Mapped[str] = mapped_column(ForeignKey("products.id", ondelete="RESTRICT"), nullable=False, index=True)
    sku: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    product_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    transaction_type: Mapped[str] = mapped_column(String(50), nullable=False)
    quantity_delta: Mapped[int] = mapped_column(Integer, nullable=False)
    previous_quantity: Mapped[int] = mapped_column(Integer, nullable=False)
    new_quantity: Mapped[int] = mapped_column(Integer, nullable=False)
    timestamp: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, index=True)
    note: Mapped[str | None] = mapped_column(Text, nullable=True)
    order_id: Mapped[str | None] = mapped_column(ForeignKey("purchase_orders.id", ondelete="SET NULL"), nullable=True, index=True)
    unit_cost: Mapped[Decimal | None] = mapped_column(Numeric(12, 2), nullable=True)

    product = relationship("Product", back_populates="stock_transactions")
    order = relationship("PurchaseOrder", back_populates="stock_transactions")


class PartnerConnection(Base):
    __tablename__ = "partner_connections"
    __table_args__ = (
        Index("idx_partner_connections_requester_receiver", "requester_id", "receiver_id"),
    )

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    requester_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    receiver_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    requester_role: Mapped[str] = mapped_column(Enum("OWNER", "SUPPLIER", name="pc_requester_role", native_enum=False), nullable=False)
    receiver_role: Mapped[str] = mapped_column(Enum("OWNER", "SUPPLIER", name="pc_receiver_role", native_enum=False), nullable=False)
    status: Mapped[str] = mapped_column(
        Enum("PENDING", "ACCEPTED", "REJECTED", "DISCONNECTED", name="pc_status", native_enum=False),
        nullable=False,
        default="PENDING",
        index=True,
    )
    request_note: Mapped[str | None] = mapped_column(Text, nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow)

    requester = relationship("User", foreign_keys=[requester_id])
    receiver = relationship("User", foreign_keys=[receiver_id])


class SalesOrder(Base):
    __tablename__ = "sales_orders"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    invoice_number: Mapped[str] = mapped_column(String(50), nullable=False, default="", index=True)
    customer_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    customer_phone: Mapped[str] = mapped_column(String(30), nullable=False, default="")
    total_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    total_amount_khr: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)
    paid_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    remaining_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    payment_status: Mapped[str] = mapped_column(
        Enum("PAID", "PARTIAL", "UNPAID", "CANCELLED", "PARTIALLY_REFUNDED", "REFUNDED", name="so_payment_status", native_enum=False),
        nullable=False,
        default="UNPAID",
        index=True,
    )
    payment_method: Mapped[str] = mapped_column(
        Enum("ABA_KHQR", "CASH", "CARD", "PAY_LATER", "COD", "ALIPAY", "WECHAT", "SPLIT", name="so_payment_method", native_enum=False),
        nullable=False,
        default="CASH",
    )
    due_date: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    note: Mapped[str | None] = mapped_column(Text, nullable=True)
    items_summary: Mapped[str | None] = mapped_column(Text, nullable=True)
    items_json: Mapped[dict | list | None] = mapped_column(JSON, nullable=True)
    item_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    subtotal_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    discount_type: Mapped[str] = mapped_column(String(20), nullable=False, default="NONE")
    discount_value: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    discount_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    tax_rate: Mapped[Decimal] = mapped_column(Numeric(5, 4), nullable=False, default=Decimal("0.0000"))
    tax_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    split_details: Mapped[dict | list | None] = mapped_column(JSON, nullable=True)
    cancel_reason: Mapped[str | None] = mapped_column(Text, nullable=True)
    cancelled_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    refunded_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    refund_issue_type: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    refund_condition_answer: Mapped[str | None] = mapped_column(Text, nullable=True)
    refund_reason: Mapped[str | None] = mapped_column(Text, nullable=True)
    refund_restock_action: Mapped[str] = mapped_column(String(30), nullable=False, default="")
    refund_method: Mapped[str] = mapped_column(String(50), nullable=False, default="")
    refund_proof_image_uri: Mapped[str | None] = mapped_column(Text, nullable=True)
    returned_items_json: Mapped[dict | list | None] = mapped_column(JSON, nullable=True)
    refunded_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, index=True)
    settled_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)


class ParkedCart(Base):
    __tablename__ = "parked_carts"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    label: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    note: Mapped[str | None] = mapped_column(Text, nullable=True)
    items_json: Mapped[dict | list | None] = mapped_column(JSON, nullable=True)
    total_amount_usd: Mapped[Decimal] = mapped_column(Numeric(12, 2), nullable=False, default=Decimal("0.00"))
    item_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, index=True)


class SupplierIssue(Base):
    __tablename__ = "supplier_issues"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=uuid_str)
    issue_code: Mapped[str] = mapped_column(String(50), nullable=False, default="")
    order_id: Mapped[str | None] = mapped_column(ForeignKey("purchase_orders.id", ondelete="SET NULL"), nullable=True, index=True)
    order_number: Mapped[str] = mapped_column(String(50), nullable=False, default="")
    supplier_id: Mapped[str] = mapped_column(ForeignKey("suppliers.id", ondelete="RESTRICT"), nullable=False, index=True)
    supplier_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    middleman_id: Mapped[str] = mapped_column(String(64), nullable=False, default="", index=True)
    middleman_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    middleman_code: Mapped[str] = mapped_column(String(50), nullable=False, default="")
    issue_type: Mapped[str] = mapped_column(String(100), nullable=False, default="")
    severity: Mapped[str] = mapped_column(
        Enum("LOW", "MEDIUM", "HIGH", "CRITICAL", name="issue_severity", native_enum=False),
        nullable=False,
        default="MEDIUM",
    )
    affected_item_name: Mapped[str] = mapped_column(String(255), nullable=False, default="")
    affected_quantity: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
    proof_image_uri: Mapped[str | None] = mapped_column(Text, nullable=True)
    status: Mapped[str] = mapped_column(
        Enum("OPEN", "ACKNOWLEDGED", "REPLACEMENT_SENT", "RESOLVED", "DISMISSED", name="issue_status", native_enum=False),
        nullable=False,
        default="OPEN",
        index=True,
    )
    supplier_response: Mapped[str | None] = mapped_column(Text, nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    resolved_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow)

    supplier = relationship("Supplier", back_populates="issues")
    order = relationship("PurchaseOrder", back_populates="issues")
