import { Fault, PartRequest, PartRequestStatus } from '../api/models';
import { CurrentUser } from '../auth/auth.models';
import { StatusView } from './labels';

export const PART_REQUEST_VIEW: Record<PartRequestStatus, StatusView> = {
  NEW: { label: 'New', tone: 'warning' },
  ORDERED: { label: 'Ordered', tone: 'primary' },
  RECEIVED: { label: 'Received', tone: 'success' },
  ISSUED: { label: 'Issued', tone: 'neutral' },
  USED: { label: 'Used in repair', tone: 'success' },
  REJECTED: { label: 'Rejected', tone: 'danger' },
};

export function canIssue(request: PartRequest): boolean {
  return (
    (request.status === 'NEW' || request.status === 'RECEIVED') &&
    request.inCatalog &&
    (request.availableQuantity ?? 0) >= request.quantity
  );
}

export function canOrder(request: PartRequest): boolean {
  return request.status === 'NEW' && !canIssue(request);
}

export function isOpen(request: PartRequest): boolean {
  return request.status === 'NEW' || request.status === 'ORDERED' || request.status === 'RECEIVED';
}

export function canAddToFault(request: PartRequest): boolean {
  return isOpen(request) && request.inCatalog && !!request.partNumber;
}

export function notInFaults(requests: PartRequest[], faults: Fault[]): PartRequest[] {
  const inFaults = new Set(faults.flatMap((fault) => fault.parts.map((part) => part.partNumber)));
  return requests.filter((request) => isOpen(request) && !(request.partNumber && inFaults.has(request.partNumber)));
}

export function canRemove(request: PartRequest, user: CurrentUser | null): boolean {
  if (request.status !== 'NEW' || user === null) {
    return false;
  }
  return request.requestedBy === user.username || user.roles.some((role) => role === 'ADMIN' || role === 'WAREHOUSE');
}

export function canReject(request: PartRequest): boolean {
  return request.status === 'NEW' || request.status === 'ORDERED' || request.status === 'RECEIVED';
}
