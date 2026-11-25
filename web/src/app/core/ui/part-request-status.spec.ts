import { Fault, PartRequest, PartRequestStatus } from '../api/models';
import { CurrentUser } from '../auth/auth.models';
import { canRemove, notInFaults } from './part-request-status';

function request(id: number, status: PartRequestStatus, partNumber: string | null): PartRequest {
  return {
    id,
    visitId: 9,
    plateNumber: '77KA744',
    partId: partNumber ? id : null,
    partNumber,
    partName: `Part ${id}`,
    inCatalog: partNumber !== null,
    availableQuantity: 0,
    quantity: 1,
    comment: null,
    requestedBy: 'mechanic',
    status,
    supplierOrderId: null,
    supplierOrderStatus: null,
    expectedAt: null,
    rejectReason: null,
    handledBy: null,
    createdAt: '2026-11-17T10:00:00Z',
    orderedAt: null,
    receivedAt: null,
    closedAt: null,
  };
}

function fault(partNumbers: string[]): Fault {
  return {
    parts: partNumbers.map((partNumber) => ({ partNumber, quantity: 1 })),
  } as unknown as Fault;
}

describe('part requests left out of the inspection', () => {
  it('finds open requests whose part is in no fault', () => {
    const requests = [
      request(1, 'ORDERED', 'CHAIN-1'),
      request(2, 'RECEIVED', 'FILTER-1'),
      request(3, 'NEW', null),
      request(4, 'ISSUED', 'PAD-1'),
      request(5, 'REJECTED', 'PAD-2'),
      request(6, 'NEW', 'OIL-1'),
    ];
    const left = notInFaults(requests, [fault(['FILTER-1']), fault(['OIL-1', 'PLUG-1'])]);
    expect(left.map((item) => item.id)).toEqual([1, 3]);
  });

  it('returns nothing when every open request is in a fault', () => {
    expect(notInFaults([request(1, 'ORDERED', 'CHAIN-1')], [fault(['CHAIN-1'])])).toEqual([]);
  });
});

describe('removing a part request', () => {
  const user = (username: string, role: CurrentUser['roles'][number]): CurrentUser => ({
    username,
    fullName: username,
    roles: [role],
    tokenExpiresAt: '2026-11-18T12:00:00Z',
  });

  it('lets the author or the warehouse remove only a new request', () => {
    expect(canRemove(request(1, 'NEW', null), user('mechanic', 'MECHANIC'))).toBe(true);
    expect(canRemove(request(1, 'NEW', null), user('other', 'MECHANIC'))).toBe(false);
    expect(canRemove(request(1, 'NEW', null), user('warehouse', 'WAREHOUSE'))).toBe(true);
    expect(canRemove(request(1, 'NEW', null), user('admin', 'ADMIN'))).toBe(true);
    expect(canRemove(request(1, 'ORDERED', 'CHAIN-1'), user('mechanic', 'MECHANIC'))).toBe(false);
    expect(canRemove(request(1, 'NEW', null), null)).toBe(false);
  });
});
