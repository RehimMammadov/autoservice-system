import { CatalogPart } from '../../../core/api/models';
import { partsInScope, specializationOf } from './fault-form';

function part(partNumber: string, name: string, group: string, category: string): CatalogPart {
  return { id: partNumber.length, partNumber, name, group, category, brand: 'Bosch', availableQuantity: 2 } as CatalogPart;
}

describe('fault form', () => {
  const catalog = [
    part('BRK-PAD-1', 'Front brake pads', 'BRAKES', 'BRAKE_PADS'),
    part('BRK-DSC-1', 'Front brake disc', 'BRAKES', 'BRAKE_DISCS'),
    part('SUS-SHK-1', 'Rear shock absorber', 'SUSPENSION_STEERING', 'SHOCK_ABSORBERS'),
  ];

  it('assigns a mechanic specialization by the part group', () => {
    expect(specializationOf('BRAKES')).toBe('SUSPENSION');
    expect(specializationOf('LIGHTING')).toBe('ELECTRICAL');
    expect(specializationOf('COOLING')).toBe('ENGINE');
    expect(specializationOf('BODY')).toBe('BODY');
  });

  it('shows parts of the subcategory, the group or all', () => {
    const numbers = (parts: CatalogPart[]) => parts.map((item) => item.partNumber);
    expect(numbers(partsInScope(catalog, 'category', 'BRAKES', 'BRAKE_PADS', ''))).toEqual(['BRK-PAD-1']);
    expect(numbers(partsInScope(catalog, 'category', 'BRAKES', null, ''))).toEqual(['BRK-PAD-1', 'BRK-DSC-1']);
    expect(numbers(partsInScope(catalog, 'group', 'BRAKES', 'BRAKE_PADS', ''))).toEqual(['BRK-PAD-1', 'BRK-DSC-1']);
    expect(partsInScope(catalog, 'all', 'BRAKES', 'BRAKE_PADS', '')).toHaveLength(3);
  });

  it('searches by name, number and brand', () => {
    expect(partsInScope(catalog, 'all', 'BRAKES', null, 'shock')).toHaveLength(1);
    expect(partsInScope(catalog, 'all', 'BRAKES', null, 'brk-dsc')).toHaveLength(1);
    expect(partsInScope(catalog, 'all', 'BRAKES', null, 'bosch')).toHaveLength(3);
  });
});
