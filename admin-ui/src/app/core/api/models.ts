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
