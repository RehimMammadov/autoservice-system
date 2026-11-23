export type VisitStatus =
  | 'WAITING_BAY'
  | 'WAITING_INSPECTION'
  | 'INSPECTED'
  | 'WAITING_APPROVAL'
  | 'WAITING_PARTS'
  | 'IN_REPAIR'
  | 'READY'
  | 'RELEASED'
  | 'REJECTED_BY_CLIENT'
  | 'CANCELLED';

export type VisitType = 'REPAIR' | 'SERVICE';

export interface VisitWorkPart {
  category: PartCategory;
  partNumber: string;
  partName: string;
  quantity: number;
}

export interface VisitWork {
  code: string;
  title: string;
  category: Specialization;
  laborHours: number;
  parts: VisitWorkPart[];
}

export interface Visit {
  id: number;
  status: VisitStatus;
  visitType: VisitType;
  queuePosition: number | null;
  complaint: string | null;
  reason: string | null;
  works: VisitWork[];
  mileage: number | null;
  arrivedAt: string;
  estimatedReadyAt: string | null;
  paymentRequired: boolean;
  paid: boolean;
  invoiceNumber: string | null;
  invoiceStatus: string | null;
  amountDue: number | null;
  clientName: string;
  clientPhone: string;
  plateNumber: string;
  brand: string;
  model: string;
  bayName: string | null;
}

export interface CarsInService {
  count: number;
  visits: Visit[];
}

export type InspectionStatus =
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'APPROVED'
  | 'REJECTED'
  | 'IN_REPAIR'
  | 'REPAIRED'
  | 'CLOSED'
  | 'CANCELLED';

export interface InspectionSummary {
  id: number;
  visitId: number;
  plateNumber: string;
  visitType: VisitType;
  clientComplaint: boolean;
  status: InspectionStatus;
  inspectorName: string;
  startedAt: string;
}

export interface SparePart {
  id: number;
  partNumber: string;
  name: string;
  availableQuantity: number;
  minStockLevel: number;
  lowStock: boolean;
}

export type DocumentStatus = 'ISSUED' | 'PREPAID' | 'UNPAID' | 'PARTIALLY_PAID' | 'PAID';

export interface Invoice {
  id: number;
  number: string;
  visitId: number;
  status: DocumentStatus;
  client: { name: string };
  car: { plateNumber: string; model: string };
  total: number;
  amountDue: number;
  currency: string;
  issuedAt: string;
}

export type BayStatus = 'FREE' | 'OCCUPIED' | 'OUT_OF_SERVICE';

export interface Bay {
  id: number;
  name: string;
  status: BayStatus;
  visitId: number | null;
  plateNumber: string | null;
  occupiedSince: string | null;
}

export interface CarsCounter {
  inService: number;
  inBays: number;
  waiting: number;
  freeBays: number;
  outOfServiceBays: number;
  totalBays: number;
  updatedAt: string;
}

export interface QueueEntry {
  position: number;
  visitId: number;
  plateNumber: string;
  brand: string;
  model: string;
  clientName: string;
  complaint: string | null;
  arrivedAt: string;
  waitingMinutes: number;
}

export interface WaitingQueue {
  size: number;
  freeBays: number;
  entries: QueueEntry[];
}

export type FuelType = 'PETROL' | 'DIESEL' | 'HYBRID' | 'ELECTRIC';
export type Specialization = 'ENGINE' | 'ELECTRICAL' | 'SUSPENSION' | 'BODY';
export type FaultPriority = 'CRITICAL' | 'RECOMMENDED' | 'CAN_WAIT';
export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type PartsStatus = 'NOT_REQUIRED' | 'PENDING' | 'RESERVED' | 'MISSING';
export type RepairStage = 'IN_REPAIR' | 'REPAIRED';

export const FUEL_TYPES: FuelType[] = ['PETROL', 'DIESEL', 'HYBRID', 'ELECTRIC'];
export const SPECIALIZATIONS: Specialization[] = ['ENGINE', 'ELECTRICAL', 'SUSPENSION', 'BODY'];
export const FAULT_PRIORITIES: FaultPriority[] = ['CRITICAL', 'RECOMMENDED', 'CAN_WAIT'];

export interface VisitDetails extends Visit {
  releasedAt: string | null;
  cancelReason: string | null;
  clientId: number;
  carId: number;
  bayId: number | null;
}

export interface Car {
  id: number;
  plateNumber: string | null;
  vin: string;
  brand: string;
  model: string;
  manufactureYear: number | null;
  mileage: number;
  fuelType: FuelType;
  engineVolume: number | null;
  enginePower: number;
  oilIntervalKm: number;
  ownerId: number;
  ownerName: string;
}

export interface PlateRecord {
  plateNumber: string;
  assignedAt: string;
  removedAt: string | null;
}

export interface CarHistory {
  car: Car;
  totalVisits: number;
  visits: VisitDetails[];
  plates: PlateRecord[];
}

export interface Client {
  id: number;
  fullName: string;
  phone: string;
  email: string | null;
}

export interface CreateVisitRequest {
  client: { fullName: string; phone: string; email: string | null };
  car: {
    plateNumber: string;
    vin: string;
    brand: string;
    model: string;
    manufactureYear: number | null;
    mileage: number;
    fuelType: FuelType;
    engineVolume: number | null;
    enginePower: number;
    oilIntervalKm: number | null;
    lastDone: MaintenanceRecord[];
  };
  visitType: VisitType;
  complaint: string | null;
  works: OrderedWork[];
}

export const OIL_INTERVALS = [5000, 7500, 10000] as const;

export type MaintenanceItemCode =
  | 'ENGINE_OIL'
  | 'AIR_FILTER'
  | 'CABIN_FILTER'
  | 'FUEL_FILTER'
  | 'ANTIFREEZE'
  | 'BRAKE_FLUID'
  | 'GEARBOX_OIL';

export const MAINTENANCE_ITEMS: { code: MaintenanceItemCode; title: string; combustionOnly: boolean }[] = [
  { code: 'ENGINE_OIL', title: 'Engine oil and filter', combustionOnly: true },
  { code: 'AIR_FILTER', title: 'Air filter', combustionOnly: true },
  { code: 'CABIN_FILTER', title: 'Cabin filter', combustionOnly: false },
  { code: 'FUEL_FILTER', title: 'Fuel filter', combustionOnly: true },
  { code: 'ANTIFREEZE', title: 'Antifreeze', combustionOnly: false },
  { code: 'BRAKE_FLUID', title: 'Brake fluid', combustionOnly: false },
  { code: 'GEARBOX_OIL', title: 'Gearbox oil', combustionOnly: false },
];

export type MaintenanceStatus = 'DUE' | 'DUE_SOON' | 'NO_DATA' | 'OK';

export interface MaintenanceRecord {
  item: MaintenanceItemCode;
  mileage: number | null;
}

export interface MaintenanceItem {
  item: MaintenanceItemCode;
  title: string;
  workCode: string;
  status: MaintenanceStatus;
  source: 'SERVICE' | 'RECORDED' | null;
  lastMileage: number | null;
  lastDate: string | null;
  lastVisitId: number | null;
  intervalKm: number | null;
  nextMileage: number | null;
  nextDate: string | null;
  remainingKm: number | null;
  reason: string | null;
  note: string | null;
}

export interface MaintenanceReminder {
  visitId: number;
  item: MaintenanceItemCode;
  status: MaintenanceStatus;
  carMileage: number;
  sentAt: string;
}

export interface CarMaintenance {
  carId: number;
  plateNumber: string | null;
  mileage: number;
  oilIntervalKm: number;
  dueCount: number;
  items: MaintenanceItem[];
  reminders: MaintenanceReminder[];
}

export interface ReminderRun {
  carsChecked: number;
  emailsQueued: number;
  itemsReminded: number;
}

export interface OrderedWork {
  code: string;
  parts: { category: PartCategory; partNumber: string; partName: string; quantity: number }[];
}

export type PartCategory = string;
export type PartGroup = string;

export interface PartGroupInfo {
  group: PartGroup;
  label: string;
  categories: { code: PartCategory; label: string }[];
}

export interface Supplier {
  id: number;
  name: string;
  phone: string | null;
  email: string | null;
  deliveryDays: number;
  active: boolean;
}

export interface NewPartOrderRequest {
  partNumber: string;
  name: string;
  category: PartCategory;
  brand: string | null;
  price: number;
  supplierId: number;
  quantity: number;
  unitPrice: number | null;
}

export interface SparePartRequest {
  partNumber: string;
  name: string;
  category: PartCategory;
  brand: string | null;
  supplierId: number | null;
  purchasePrice: number | null;
  price: number;
  stockQuantity: number;
  minStockLevel: number;
  reorderQuantity: number;
}

export interface ServiceWorkSlot {
  category: PartCategory;
  label: string;
  quantity: number;
  optional: boolean;
}

export interface ServiceWork {
  code: string;
  title: string;
  description: string | null;
  category: Specialization;
  laborHours: number;
  parts: ServiceWorkSlot[];
}

export interface FaultPart {
  partNumber: string;
  partName: string;
  quantity: number;
}

export interface Fault {
  id: number;
  title: string;
  description: string | null;
  category: Specialization;
  partGroup?: PartGroup | null;
  partGroupLabel?: string | null;
  partCategory?: PartCategory | null;
  partCategoryLabel?: string | null;
  priority: FaultPriority;
  laborHours: number;
  approval: ApprovalStatus;
  decidedAt: string | null;
  warrantyVisitId: number | null;
  ordered: boolean;
  workCode: string | null;
  mechanicId: number;
  mechanicName: string;
  parts: FaultPart[];
}

export interface Inspection {
  id: number;
  visitId: number;
  plateNumber: string;
  complaint: string;
  clientComplaint: boolean;
  visitType: VisitType;
  status: InspectionStatus;
  inspectorId: number;
  inspectorName: string;
  startedAt: string;
  completedAt: string | null;
  faultCount: number;
  totalLaborHours: number;
  approvedLaborHours: number | null;
  approvedAt: string | null;
  partsStatus: PartsStatus | null;
  repairStartedAt: string | null;
  estimatedCompletionAt: string | null;
  repairCompletedAt: string | null;
  faults: Fault[];
}

export interface FaultRequest {
  title: string;
  description: string | null;
  category: Specialization;
  partGroup: PartGroup | null;
  partCategory: PartCategory | null;
  priority: FaultPriority;
  laborHours: number;
  parts: FaultPart[];
}

export interface CatalogPart {
  id: number;
  partNumber: string;
  name: string;
  group: PartGroup;
  groupLabel: string;
  category: PartCategory;
  categoryLabel: string;
  brand: string | null;
  supplierId: number | null;
  supplierName: string | null;
  price: number;
  availableQuantity: number;
}

export interface StockPart {
  id: number;
  partNumber: string;
  name: string;
  group: PartGroup;
  groupLabel: string;
  category: PartCategory;
  categoryLabel: string;
  brand: string | null;
  supplierId: number | null;
  supplierName: string | null;
  price: number;
  stockQuantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  minStockLevel: number;
  reorderQuantity: number;
  lowStock: boolean;
  orderedQuantity: number;
  updatedAt: string;
}

export interface SupplierOffer {
  supplierId: number;
  supplierName: string;
  supplierActive: boolean;
  price: number;
  deliveryDays: number;
}

export type SupplierOrderStatus = 'ORDERED' | 'DELIVERED' | 'CANCELLED';
export type OrderReason = 'LOW_STOCK' | 'CUSTOMER_WAITING' | 'MANUAL';

export interface SupplierOrder {
  id: number;
  partId: number;
  partNumber: string;
  partName: string;
  supplierId: number;
  supplierName: string;
  quantity: number;
  unitPrice: number;
  total: number;
  reason: OrderReason;
  status: SupplierOrderStatus;
  expectedAt: string | null;
  deliveredAt: string | null;
  createdAt: string;
}

export type PaymentMethod = 'CASH' | 'CARD' | 'TRANSFER';
export const PAYMENT_METHODS: PaymentMethod[] = ['CASH', 'CARD', 'TRANSFER'];

export interface BillingDocument {
  id: number;
  kind: 'ESTIMATE' | 'INVOICE';
  number: string;
  visitId: number;
  status: DocumentStatus;
  client: { id: number | null; name: string; phone: string; visits: number | null };
  car: { plateNumber: string; model: string };
  subtotal: number;
  discountPercent: number;
  discountAmount: number;
  bonusPointsSpent: number;
  bonusPointsEarned: number | null;
  warrantyAmount: number;
  total: number;
  prepaymentRequired: number;
  prepaidAmount: number;
  paidAmount: number;
  amountDue: number;
  refundDue: number;
  currency: string;
  issuedAt: string;
  paidAt: string | null;
}

export type BonusOperation = 'EARNED' | 'SPENT' | 'RETURNED';

export interface BonusTier {
  points: number;
  percent: number;
  available: boolean;
}

export interface BonusTransaction {
  id: number;
  operation: BonusOperation;
  points: number;
  balanceAfter: number;
  documentId: number | null;
  note: string | null;
  createdBy: string;
  createdAt: string;
}

export interface BonusAccount {
  clientId: number;
  balance: number;
  earnedTotal: number;
  spentTotal: number;
  tiers: BonusTier[];
  transactions: BonusTransaction[];
}

export interface BillingReport {
  from: string;
  to: string;
  currency: string;
  summary: {
    revenue: number;
    invoiced: number;
    invoices: number;
    paidInvoices: number;
    averageInvoice: number;
    discounts: number;
    warrantyCovered: number;
    outstanding: number;
  };
  daily: { date: string; revenue: number; invoiced: number; invoices: number }[];
  monthly: { month: string; revenue: number; invoiced: number; invoices: number }[];
  paymentMethods: { method: PaymentMethod; amount: number; payments: number }[];
  topFaults: { title: string; category: string | null; count: number; laborHours: number }[];
  topParts: { partNumber: string; name: string; quantity: number; amount: number }[];
  repairTime: { visits: number; averageHours: number; minHours: number; maxHours: number };
  bays: { bay: string; visits: number; hours: number; utilizationPercent: number }[];
}

export type NotificationStatus = 'PENDING' | 'SENT' | 'FAILED' | 'SKIPPED';
export type NotificationChannel = 'EMAIL' | 'SMS' | 'NONE';

export interface ClientNotification {
  id: number;
  type: string;
  eventType: string;
  visitId: number;
  clientId: number | null;
  plateNumber: string | null;
  channel: NotificationChannel;
  recipient: string | null;
  subject: string;
  body: string;
  status: NotificationStatus;
  attempts: number;
  lastError: string | null;
  createdAt: string;
  sentAt: string | null;
}

export interface ClientCarBrief {
  id: number;
  plateNumber: string | null;
  brand: string;
  model: string;
}

export interface ClientSummary {
  id: number;
  fullName: string;
  phone: string;
  email: string | null;
  createdAt: string;
  cars: ClientCarBrief[];
  visits: number;
  lastVisitAt: string | null;
}

export interface ClientHistory {
  client: Client & { createdAt: string };
  cars: Car[];
  totalVisits: number;
  visits: VisitDetails[];
}

export interface VisitWorks {
  visitId: number;
  inspectionId: number;
  status: InspectionStatus;
  inspectorName: string;
  faults: Fault[];
}

export interface CarSummary {
  car: Car;
  ownerPhone: string;
  visits: number;
  lastVisitAt: string | null;
  lastVisitStatus: VisitStatus | null;
}

export type StaffNotificationType =
  | 'NEW_INSPECTION'
  | 'INSPECTION_COMPLETED'
  | 'WORKS_APPROVED'
  | 'REPAIR_DECLINED'
  | 'PARTS_MISSING'
  | 'PARTS_ARRIVED'
  | 'CAR_READY'
  | 'INVOICE_PAID'
  | 'SUPPLIER_ORDER_PLACED'
  | 'SUPPLIER_ORDER_DELIVERED';

export interface StaffNotification {
  id: number;
  type: StaffNotificationType;
  title: string;
  message: string | null;
  link: string | null;
  visitId: number | null;
  createdAt: string;
  unread: boolean;
}

export interface StaffInbox {
  unread: number;
  lastReadAt: string;
  items: StaffNotification[];
}

export type PartRequestStatus = 'NEW' | 'ORDERED' | 'RECEIVED' | 'ISSUED' | 'USED' | 'REJECTED';

export const PART_REQUEST_STATUSES: PartRequestStatus[] = ['NEW', 'ORDERED', 'RECEIVED', 'ISSUED', 'USED', 'REJECTED'];

export interface PartRequest {
  id: number;
  visitId: number;
  plateNumber: string | null;
  partId: number | null;
  partNumber: string | null;
  partName: string;
  inCatalog: boolean;
  availableQuantity: number | null;
  quantity: number;
  comment: string | null;
  requestedBy: string;
  status: PartRequestStatus;
  supplierOrderId: number | null;
  supplierOrderStatus: SupplierOrderStatus | null;
  expectedAt: string | null;
  rejectReason: string | null;
  handledBy: string | null;
  createdAt: string;
  orderedAt: string | null;
  receivedAt: string | null;
  closedAt: string | null;
}

export interface NewPartRequest {
  visitId: number;
  plateNumber: string | null;
  partId: number | null;
  partName: string | null;
  quantity: number;
  comment: string | null;
}

export type PartRequestCounts = Record<PartRequestStatus, number>;
