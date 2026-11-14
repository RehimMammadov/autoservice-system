import { applyCase, formatVolume, titleCase, volumeText, volumeValue } from './input-format';

describe('input formatting', () => {
  it('makes plates and VINs uppercase', () => {
    expect(applyCase('77-sv-021', 'upper')).toBe('77-SV-021');
    expect(applyCase('wauzzz8k9aa744744', 'upper')).toBe('WAUZZZ8K9AA744744');
  });

  it('capitalizes the first letter of every word', () => {
    expect(titleCase('musa mammadov')).toBe('Musa Mammadov');
    expect(titleCase('nigar əliyeva-huseynova')).toBe('Nigar Əliyeva-Huseynova');
    expect(titleCase('panamera gts')).toBe('Panamera Gts');
    expect(applyCase('BMW x5', 'title')).toBe('BMW X5');
  });

  it('adds the point after the first digit of the engine volume', () => {
    expect(volumeText('2', true)).toBe('2.');
    expect(volumeText('2.0', true)).toBe('2.0');
    expect(volumeText('25', true)).toBe('2.5');
    expect(volumeText('1,6', true)).toBe('1.6');
    expect(volumeText('2.05', true)).toBe('2.0');
    expect(volumeText('2.', false)).toBe('2.');
    expect(volumeText('2', false)).toBe('2');
    expect(volumeText('a', true)).toBe('');
  });

  it('shows the volume with one decimal', () => {
    expect(volumeValue('2.')).toBe(2);
    expect(volumeValue('')).toBeNull();
    expect(formatVolume(2)).toBe('2.0');
    expect(formatVolume(1.6)).toBe('1.6');
    expect(formatVolume(null)).toBe('');
  });
});
