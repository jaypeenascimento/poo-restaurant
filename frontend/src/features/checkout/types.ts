import type { UserRole } from "../../services/api";

export type MenuCategory =
  | "STARTER"
  | "MAIN_COURSE"
  | "BURGER"
  | "SIDE"
  | "DRINK"
  | "DESSERT"
  | "COMBO";

export type CheckoutPaymentMethod = "PIX" | "CREDIT_CARD" | "DEBIT_CARD" | "CASH";

export const MENU_CATEGORY_LABELS: Record<MenuCategory, string> = {
  STARTER: "Entrada",
  MAIN_COURSE: "Prato Principal",
  BURGER: "Hambúrguer",
  SIDE: "Acompanhamento",
  DRINK: "Bebida",
  DESSERT: "Sobremesa",
  COMBO: "Combo",
};

export const PAYMENT_METHOD_LABELS: Record<CheckoutPaymentMethod, string> = {
  PIX: "Pix",
  CREDIT_CARD: "Cartão de Crédito",
  DEBIT_CARD: "Cartão de Débito",
  CASH: "Dinheiro (somente PDV/Balcão)",
};

export const DIGITAL_PAYMENT_METHODS: CheckoutPaymentMethod[] = [
  "PIX",
  "CREDIT_CARD",
  "DEBIT_CARD",
];

export interface MenuItemResponse {
  id: string;
  name: string;
  description: string | null;
  price: number;
  category: MenuCategory;
  available: boolean;
}

export interface CouponResponse {
  id: string;
  code: string;
  discountPercentage: number;
  minOrderValue: number;
  validUntil: string;
  maxUses: number;
  currentUses: number;
  active: boolean;
}

export interface TableResponse {
  id: string;
  number: number;
  capacity: number;
  status: "FREE" | "OCCUPIED";
}

export interface ReportSummaryResponse {
  totalRevenue: number;
  totalOrders: number;
  revenueByChannel: Record<string, number>;
  revenueByOrderType: Record<string, number>;
  completedDeliveries: number;
  failedDeliveries: number;
}

export interface AuthLoginResponse {
  token: string;
  userId: string;
  name: string;
  email: string;
  role: UserRole;
  loyaltyPoints: number | null;
}

export interface UserMeResponse {
  id: string;
  name: string;
  email: string;
  role: UserRole;
  phone: string | null;
  loyaltyPoints: number | null;
  employeeCode: string | null;
  activeDeliveries: number | null;
}

export interface CreateOrderItemInput {
  menuItemId: string;
  quantity: number;
  notes?: string;
}

export interface CreateOrderPayload {
  orderType: "DELIVERY" | "TABLE" | "PICKUP";
  channel: "APP" | "TOTEM" | "POS" | "WAITER";
  paymentMethod: CheckoutPaymentMethod;
  items: CreateOrderItemInput[];
  deliveryZone?: "CENTRO" | "ZONA_SUL" | "ZONA_NORTE" | null;
  deliveryAddress?: string | null;
  tableId?: string | null;
  tableNumber?: number | null;
  totemId?: string | null;
  couponCode?: string | null;
  pointsToRedeem?: number | null;
}

export interface CartLine {
  menuItem: MenuItemResponse;
  quantity: number;
  notes: string;
}

export function formatCurrency(value: number | null | undefined): string {
  return (value ?? 0).toLocaleString("pt-BR", {
    style: "currency",
    currency: "BRL",
  });
}

export function cartSubtotal(lines: CartLine[]): number {
  return lines.reduce((total, line) => total + line.menuItem.price * line.quantity, 0);
}

export function roundMoney(value: number): number {
  return Math.round(value * 100) / 100;
}
