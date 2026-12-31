export type UserRole = 'OWNER' | 'MANAGER' | 'CASHIER';

export interface UserInfo {
  id: string;
  storeId: string;
  username: string;
  fullName: string;
  email?: string;
  role: UserRole;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresInMs: number;
  user: UserInfo;
}

export interface EmployeeDto {
  id: string;
  username: string;
  fullName: string;
  email?: string;
  phone?: string;
  role: UserRole;
  active: boolean;
  lastLoginAt?: string;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface StoreSettingsDto {
  storeId: string;
  shopName: string;
  tagline?: string;
  address?: string;
  phone?: string;
  email?: string;
  gstEnabled: boolean;
  gstin?: string;
  stateCode?: string;
  defaultPricingMode: 'INCLUSIVE' | 'EXCLUSIVE';
  allowAnonymousBilling: boolean;
  creditPaymentEnabled: boolean;
  invoicePrefix: string;
  returnPolicy?: string;
  termsAndConditions?: string;
  receiptFooterMessage?: string;
  updatedAt: string;
}

export interface TaxConfigurationDto {
  id: string;
  name: string;
  hsnCode?: string;
  gstRate: number;
  taxExempt: boolean;
  effectiveFrom: string;
  active: boolean;
}

export interface CategoryDto {
  id: string;
  name: string;
  description?: string;
  displayOrder: number;
  active: boolean;
}

export type BarcodeType = 'EAN_13' | 'EAN_8' | 'UPC_A' | 'CODE_128';

export interface BarcodeDto {
  id: string;
  variantId: string;
  barcodeValue: string;
  barcodeType: BarcodeType;
  primary: boolean;
  active: boolean;
  createdAt: string;
}

export interface VariantDto {
  id: string;
  productId: string;
  sku: string;
  colour?: string;
  size?: string;
  designCode?: string;
  purchasePrice: number;
  sellingPrice: number;
  gstRate: number;
  taxExempt: boolean;
  active: boolean;
  quantityOnHand: number;
  lowStockThreshold: number;
  barcodes: BarcodeDto[];
}

export interface ProductDto {
  id: string;
  categoryId: string;
  categoryName: string;
  name: string;
  brand?: string;
  description?: string;
  fabric?: string;
  hsnCode?: string;
  imageUrl?: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  variants: VariantDto[];
}

export interface BarcodeScanResult {
  barcodeId: string;
  barcodeValue: string;
  barcodeType: BarcodeType;
  productId: string;
  productName: string;
  brand?: string;
  fabric?: string;
  hsnCode?: string;
  variantId: string;
  sku: string;
  colour?: string;
  size?: string;
  designCode?: string;
  sellingPrice: number;
  gstRate: number;
  taxExempt: boolean;
  quantityOnHand: number;
}

export interface PosVariantSearchDto {
  variantId: string;
  productId: string;
  productName: string;
  brand?: string;
  fabric?: string;
  hsnCode?: string;
  sku: string;
  colour?: string;
  size?: string;
  designCode?: string;
  sellingPrice: number;
  gstRate: number;
  taxExempt: boolean;
  quantityOnHand: number;
  primaryBarcode?: string;
}

export interface InventoryItemDto {
  id: string;
  variantId: string;
  productId: string;
  productName: string;
  sku: string;
  colour?: string;
  size?: string;
  sellingPrice: number;
  quantityOnHand: number;
  reservedQuantity: number;
  damagedQuantity: number;
  lowStockThreshold: number;
  lowStock: boolean;
  updatedAt: string;
}

export type MovementType = 'PURCHASE' | 'SALE' | 'RETURN' | 'DAMAGE' | 'ADJUSTMENT' | 'TRANSFER';

export interface InventoryMovementDto {
  id: string;
  variantId: string;
  productName: string;
  sku: string;
  movementType: MovementType;
  quantityDelta: number;
  balanceAfter: number;
  referenceType?: string;
  referenceId?: string;
  reason?: string;
  createdBy?: string;
  createdAt: string;
}

export interface CustomerDto {
  id: string;
  name: string;
  mobileNumber: string;
  email?: string;
  address?: string;
  registrationDate: string;
  completedVisits: number;
  totalAmountSpent: number;
  totalDiscountAvailed: number;
  lastVisitDate?: string;
  tierLabel?: string;
  active: boolean;
}

export interface ServiceTicketDto {
  id: string;
  customerId: string;
  saleId?: string;
  ticketNumber: string;
  subject: string;
  description: string;
  status: 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';
  priority: 'LOW' | 'MEDIUM' | 'HIGH';
  resolutionNotes?: string;
  createdAt: string;
  updatedAt: string;
}

export interface LoyaltyRuleDto {
  id: string;
  name: string;
  minCompletedVisits: number;
  maxCompletedVisits?: number;
  discountPercentage: number;
  active: boolean;
  validFrom?: string;
  validUntil?: string;
  priority: number;
}

export interface CustomerDiscountEligibilityDto {
  customerId: string;
  customerName: string;
  completedVisits: number;
  matchedRuleId?: string;
  matchedRuleName?: string;
  eligibleDiscountPct: number;
}

export interface DiscountHistoryDto {
  id: string;
  saleId: string;
  customerId?: string;
  loyaltyRuleId?: string;
  originalDiscountPct: number;
  finalDiscountPct: number;
  discountAmount: number;
  manualOverride: boolean;
  overrideReason?: string;
  employeeId?: string;
  createdAt: string;
}

export type PaymentMethod = 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'CREDIT';
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';
export type SaleStatus = 'PENDING_PAYMENT' | 'COMPLETED' | 'CANCELLED' | 'PARTIALLY_RETURNED' | 'RETURNED';

export interface SaleItemDto {
  id: string;
  variantId: string;
  productName: string;
  sku: string;
  colour?: string;
  size?: string;
  hsnCode?: string;
  barcode?: string;
  quantity: number;
  unitPrice: number;
  gstRate: number;
  itemDiscountAmount: number;
  taxableAmount: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  totalTaxAmount: number;
  lineTotal: number;
}

export interface PaymentDto {
  id: string;
  saleId: string;
  paymentMethod: PaymentMethod;
  amount: number;
  status: PaymentStatus;
  transactionReference?: string;
  providerName?: string;
  providerVerified: boolean;
  paidAt?: string;
  createdAt: string;
}

export interface SaleDto {
  id: string;
  invoiceNumber: string;
  idempotencyKey: string;
  customerId?: string;
  customerName?: string;
  customerMobile?: string;
  cashierId: string;
  status: SaleStatus;
  pricingMode: 'INCLUSIVE' | 'EXCLUSIVE';
  interState: boolean;
  grossAmount: number;
  itemDiscountAmount: number;
  loyaltyDiscountPct: number;
  loyaltyDiscountAmount: number;
  manualDiscountPct: number;
  manualDiscountAmount: number;
  totalDiscountAmount: number;
  taxableAmount: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  totalTaxAmount: number;
  netPayableAmount: number;
  paidAmount: number;
  invoiceId?: string;
  notes?: string;
  saleDate: string;
  items: SaleItemDto[];
  payments: PaymentDto[];
}

export interface InvoiceSnapshot {
  invoiceNumber: string;
  issuedAt: string;
  shopName: string;
  tagline?: string;
  shopAddress?: string;
  shopPhone?: string;
  shopEmail?: string;
  gstEnabled: boolean;
  gstin?: string;
  pricingMode: string;
  interState: boolean;
  cashierName: string;
  customerName?: string;
  customerMobile?: string;
  customerAddress?: string;
  items: Array<{
    productName: string;
    sku: string;
    colour?: string;
    size?: string;
    hsnCode?: string;
    quantity: number;
    unitPrice: number;
    itemDiscount: number;
    gstRate: number;
    taxableAmount: number;
    cgstAmount: number;
    sgstAmount: number;
    igstAmount: number;
    totalTaxAmount: number;
    lineTotal: number;
  }>;
  grossAmount: number;
  itemDiscountAmount: number;
  loyaltyDiscountPct: number;
  loyaltyDiscountAmount: number;
  manualDiscountPct: number;
  manualDiscountAmount: number;
  totalDiscountAmount: number;
  taxableAmount: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  totalTaxAmount: number;
  netPayableAmount: number;
  paidAmount: number;
  amountInWords: string;
  payments: Array<{
    method: string;
    amount: number;
    status: string;
    reference?: string;
  }>;
  returnPolicy?: string;
  termsAndConditions?: string;
  receiptFooterMessage?: string;
}

export interface InvoiceDto {
  id: string;
  saleId: string;
  invoiceNumber: string;
  reprintCount: number;
  issuedAt: string;
  snapshot: InvoiceSnapshot;
}

export interface SalesReturnDto {
  id: string;
  originalSaleId: string;
  originalInvoiceNumber: string;
  returnNumber: string;
  customerId?: string;
  processedBy: string;
  totalRefundAmount: number;
  refundMethod: PaymentMethod;
  refundStatus: string;
  reason: string;
  createdAt: string;
  items: Array<{
    id: string;
    saleItemId: string;
    variantId: string;
    productName: string;
    sku: string;
    quantity: number;
    unitRefundAmount: number;
    totalRefundAmount: number;
    stockCondition: 'RESALABLE' | 'DAMAGED';
    inspected: boolean;
    notes?: string;
  }>;
}

export interface DailyReportDto {
  date: string;
  totalInvoices: number;
  grossSales: number;
  discounts: number;
  taxCollected: number;
  netSales: number;
  cashCollections: number;
  upiCollections: number;
  cardCollections: number;
  bankTransferCollections: number;
  creditCollections: number;
  productsSold: number;
  returnsCount: number;
  refundsTotal: number;
  netAfterRefunds: number;
  returningCustomersToday: number;
  lowStockAlertsCount: number;
}

export interface TrendPointDto {
  label: string;
  revenue: number;
  transactions: number;
}

export interface BestSellerDto {
  variantId: string;
  productName: string;
  sku: string;
  quantitySold: number;
  totalRevenue: number;
}

export interface WeeklyReportDto {
  startDate: string;
  endDate: string;
  weeklyRevenue: number;
  totalTransactions: number;
  returningCustomers: number;
  newCustomers: number;
  discountExpenditure: number;
  refundsTotal: number;
  dailySeries: TrendPointDto[];
  bestSellingProducts: BestSellerDto[];
}

export interface MonthlyReportDto {
  year: number;
  month: number;
  monthlyRevenue: number;
  totalTransactions: number;
  totalTax: number;
  totalDiscounts: number;
  totalRefunds: number;
  newCustomers: number;
  dailyTrends: TrendPointDto[];
  paymentDistribution: Array<{ method: string; amount: number; count: number }>;
  topProducts: BestSellerDto[];
}

export interface YearlyReportDto {
  year: number;
  yearlyRevenue: number;
  totalTransactions: number;
  totalTax: number;
  totalDiscounts: number;
  totalRefunds: number;
  monthlyTrends: TrendPointDto[];
}

export interface BreakdownReportDto {
  productWiseSales: BestSellerDto[];
  categoryWiseSales: Array<{ categoryName: string; unitsSold: number; revenue: number }>;
  employeeWiseSales: Array<{ employeeId: string; employeeName: string; invoicesCount: number; totalSales: number }>;
  topCustomerSpending: Array<{ customerId: string; customerName: string; mobileNumber: string; completedVisits: number; totalSpent: number }>;
  inventoryValuation: {
    totalSkus: number;
    totalUnitsInStock: number;
    totalCostValuation: number;
    totalRetailValuation: number;
    lowStockCount: number;
  };
}

export interface AuditLogDto {
  id: string;
  storeId?: string;
  userId?: string;
  username?: string;
  action: string;
  entityType: string;
  entityId?: string;
  oldValues?: string;
  newValues?: string;
  ipAddress?: string;
  success: boolean;
  createdAt: string;
}

export interface ExpenseDto {
  id: string;
  category: string;
  description?: string;
  amount: number;
  expenseDate: string;
  createdAt: string;
}
