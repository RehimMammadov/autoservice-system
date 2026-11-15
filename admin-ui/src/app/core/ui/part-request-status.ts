import { PartRequest, PartRequestStatus } from '../api/models';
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

export function canReject(request: PartRequest): boolean {
  return request.status === 'NEW' || request.status === 'ORDERED' || request.status === 'RECEIVED';
}
