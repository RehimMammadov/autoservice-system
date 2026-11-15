import { CatalogPart, PartRequest } from '../../../core/api/models';
import { canAddToFault, canIssue, canOrder, canReject } from '../../../core/ui/part-request-status';
import { searchCatalog } from '../../diagnostics/inspection/request-part-dialog';
import { matchesRequest } from './requests';

function request(changes: Partial<PartRequest>): PartRequest {
  return {
    id: 5,
    visitId: 12,
    plateNumber: '90-PG-911',
    partId: 7,
    partNumber: 'ENG-MNT-001',
    partName: 'Engine mount, front',
    inCatalog: true,
    availableQuantity: 0,
    quantity: 1,
    comment: null,
    requestedBy: 'mechanic',
    status: 'NEW',
    ...changes,
  } as PartRequest;
}

describe('part requests', () => {
  it('issues only what is in stock, orders the rest', () => {
    expect(canIssue(request({ availableQuantity: 2 }))).toBe(true);
    expect(canOrder(request({ availableQuantity: 2 }))).toBe(false);
    expect(canIssue(request({ availableQuantity: 0 }))).toBe(false);
    expect(canOrder(request({ availableQuantity: 0 }))).toBe(true);
    expect(canIssue(request({ inCatalog: false, partId: null, availableQuantity: null }))).toBe(false);
    expect(canOrder(request({ inCatalog: false, partId: null, availableQuantity: null }))).toBe(true);
    expect(canIssue(request({ status: 'RECEIVED', availableQuantity: 1 }))).toBe(true);
    expect(canOrder(request({ status: 'ORDERED' }))).toBe(false);
  });

  it('lets the mechanic add a catalog part of an open request to a fault', () => {
    expect(canAddToFault(request({ status: 'ORDERED' }))).toBe(true);
    expect(canAddToFault(request({ status: 'NEW' }))).toBe(true);
    expect(canAddToFault(request({ status: 'NEW', inCatalog: false, partId: null, partNumber: null }))).toBe(false);
    expect(canAddToFault(request({ status: 'USED' }))).toBe(false);
    expect(canAddToFault(request({ status: 'ISSUED' }))).toBe(false);
  });

  it('rejects only open requests', () => {
    expect(canReject(request({ status: 'NEW' }))).toBe(true);
    expect(canReject(request({ status: 'ORDERED' }))).toBe(true);
    expect(canReject(request({ status: 'ISSUED' }))).toBe(false);
    expect(canReject(request({ status: 'USED' }))).toBe(false);
    expect(canReject(request({ status: 'REJECTED' }))).toBe(false);
  });

  it('finds requests by part, plate, mechanic and visit', () => {
    const item = request({});
    expect(matchesRequest(item, '')).toBe(true);
    expect(matchesRequest(item, 'engine mount')).toBe(true);
    expect(matchesRequest(item, 'eng-mnt')).toBe(true);
    expect(matchesRequest(item, '90pg')).toBe(true);
    expect(matchesRequest(item, 'mechanic')).toBe(true);
    expect(matchesRequest(item, '#12')).toBe(true);
    expect(matchesRequest(item, 'brake')).toBe(false);
  });

  it('searches the catalog for the mechanic', () => {
    const catalog = [
      { id: 1, partNumber: 'BRK-PAD-001', name: 'Brake pads, front set', brand: 'Bosch', categoryLabel: 'Brake Pads' },
      { id: 2, partNumber: 'ENG-MNT-001', name: 'Engine mount', brand: null, categoryLabel: 'Engine Mounts' },
    ] as CatalogPart[];
    expect(searchCatalog(catalog, 'mount').map((part) => part.id)).toEqual([2]);
    expect(searchCatalog(catalog, 'bosch').map((part) => part.id)).toEqual([1]);
    expect(searchCatalog(catalog, '')).toHaveLength(2);
  });
});
