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

export interface Visit {
  id: number;
  status: VisitStatus;
  queuePosition: number | null;
  complaint: string;
  mileage: number | null;
  arrivedAt: string;
  estimatedReadyAt: string | null;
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
  complaint: string;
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
  plateNumber: string;
  vin: string;
  brand: string;
  model: string;
  manufactureYear: number | null;
  mileage: number;
  fuelType: FuelType;
  engineVolume: number | null;
  enginePower: number;
  ownerId: number;
  ownerName: string;
}

export interface CarHistory {
  car: Car;
  totalVisits: number;
  visits: VisitDetails[];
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
  };
  complaint: string;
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
  priority: FaultPriority;
  laborHours: number;
  approval: ApprovalStatus;
  decidedAt: string | null;
  warrantyVisitId: number | null;
  mechanicId: number;
  mechanicName: string;
  parts: FaultPart[];
}

export interface Inspection {
  id: number;
  visitId: number;
  plateNumber: string;
  complaint: string;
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
  priority: FaultPriority;
  laborHours: number;
  parts: FaultPart[];
}

export interface CatalogPart {
  id: number;
  partNumber: string;
  name: string;
  price: number;
  availableQuantity: number;
}
