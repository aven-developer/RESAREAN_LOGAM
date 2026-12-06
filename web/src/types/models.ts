export type TransactionType = 'PURCHASE' | 'SALE';
export type PaymentMethod = 'TUNAI' | 'TRANSFER';

export type ScrapCategory =
  | 'TEMBAGA'
  | 'KUNINGAN'
  | 'ALUMINIUM'
  | 'TIMAH'
  | 'STAINLESS_STEEL'
  | 'ZINC'
  | 'BESI_BETON'
  | 'BESI_PLAT'
  | 'BESI_TUA'
  | 'LAINNYA';

export interface BusinessProfile {
  uid: string;
  name: string;
  email: string;
  phone: string;
  role: string;
  businessName: string;
  ownerName: string;
  whatsappNumber: string;
}

export interface MaterialPrice {
  id: string;
  name: string;
  unit: string;
  currentPrice: number;
  updatedAt: number;
  isActive: boolean;
}

export interface Supplier {
  id: string;
  name: string;
  phone: string;
  address: string;
  totalTransactions: number;
  totalValue: number;
  createdAt: number;
}

export interface TransactionItem {
  id: string;
  transactionId: string;
  materialId: string;
  weight: number;
  pricePerKg: number;
  subtotal: number;
}

export interface TransactionRecord {
  id: string;
  supplierId: string;
  type: TransactionType;
  receiptNumber: string;
  date: number;
  totalWeight: number;
  totalPrice: number;
  notes?: string;
  paymentMethod: PaymentMethod | string;
  createdAt: number;
  photoPath?: string;
}

export interface TransactionWithItems {
  transaction: TransactionRecord;
  items: TransactionItem[];
}

export interface ScrapItem {
  id: string;
  name: string;
  category: ScrapCategory | string;
  weightKg: number;
  pricePerKg: number;
  stockKg: number;
  imageUrl?: string;
  description?: string;
  warehouseId: string;
  createdAt: number;
  updatedAt: number;
}

export interface Expense {
  id: string;
  category: string;
  amount: number;
  description?: string;
  date: number;
  createdAt: number;
}

export type AppPage =
  | 'dashboard'
  | 'new-transaction'
  | 'transactions'
  | 'inventory'
  | 'prices'
  | 'suppliers'
  | 'expenses'
  | 'reports'
  | 'profile';
