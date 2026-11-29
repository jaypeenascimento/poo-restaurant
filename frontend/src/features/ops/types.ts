import type { UserRole } from "../../services/api";

export type OrderType = "DELIVERY" | "TABLE" | "PICKUP";

export type OrderChannel = "APP" | "TOTEM" | "POS" | "WAITER";

export type OrderStatus =
  | "CREATED"
  | "ACCEPTED"
  | "PREPARING"
  | "READY"
  | "OUT_FOR_DELIVERY"
  | "DELIVERY_FAILED"
  | "COMPLETED"
  | "CANCELLED";

export type DeliveryZone = "CENTRO" | "ZONA_SUL" | "ZONA_NORTE";

export type DiscountType = "NONE" | "COUPON" | "LOYALTY_POINTS";

export type PaymentMethod = "PIX" | "CREDIT_CARD" | "DEBIT_CARD" | "CASH";

export type PaymentStatus = "PENDING" | "CONFIRMED" | "REFUNDED";

export const MAX_CONCURRENT_DELIVERIES = 3;

export const DELIVERY_ZONE_LABELS: Record<DeliveryZone, string> = {
  CENTRO: "Centro",
  ZONA_SUL: "Zona Sul",
  ZONA_NORTE: "Zona Norte",
};

export const ORDER_TYPE_LABELS: Record<OrderType, string> = {
  DELIVERY: "Delivery",
  TABLE: "Mesa",
  PICKUP: "Retirada",
};

export const ORDER_STATUS_LABELS: Record<OrderStatus, string> = {
  CREATED: "Criado",
  ACCEPTED: "Aceito",
  PREPARING: "Em Preparo",
  READY: "Pronto",
  OUT_FOR_DELIVERY: "Saiu para Entrega",
  DELIVERY_FAILED: "Falha na Entrega",
  COMPLETED: "Concluído",
  CANCELLED: "Cancelado",
};

export interface OrderItemResponse {
  id: string;
  menuItemId: string;
  menuItemName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
  notes: string | null;
}

export interface PaymentResponse {
  id: string;
  method: PaymentMethod;
  status: PaymentStatus;
  amount: number;
  refundedAmount: number;
  paidAt: string | null;
}

export interface ReviewResponse {
  id: string;
  orderId: string;
  rating: number;
  comment: string | null;
  createdAt: string;
}

export interface OrderResponse {
  id: string;
  orderCode: string;
  orderType: OrderType;
  channel: OrderChannel;
  status: OrderStatus;
  customerId: string | null;
  customerName: string | null;
  subtotal: number;
  deliveryFee: number;
  discountType: DiscountType;
  discountAmount: number;
  finalTotal: number;
  cancellationFee: number;
  pointsCredited: boolean;
  pointsRedeemed: number;
  couponCode: string | null;
  deliveryZone: DeliveryZone | null;
  deliveryAddress: string | null;
  estimatedDeliveryTime: string | null;
  driverId: string | null;
  driverName: string | null;
  tableId: string | null;
  tableNumber: number | null;
  pickupCode: string | null;
  totemId: string | null;
  createdAt: string;
  items: OrderItemResponse[];
  payment: PaymentResponse | null;
  review: ReviewResponse | null;
}

export interface DisplayOrderResponse {
  id: string;
  orderCode: string;
  pickupCode: string | null;
  orderType: OrderType;
  customerName: string | null;
  status: OrderStatus;
}

export interface AuthLoginResponse {
  token: string;
  userId: string;
  name: string;
  email: string;
  role: UserRole;
  loyaltyPoints: number | null;
}

export interface FailDeliveryRequest {
  reason?: string;
}
