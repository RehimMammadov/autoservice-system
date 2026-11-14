import { Directive, ElementRef, HostListener, forwardRef, inject, input } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR, NgControl } from '@angular/forms';

export type TextCase = 'upper' | 'title';

export function titleCase(value: string): string {
  return value.replace(/(^|[\s-])(\p{L})/gu, (_, separator: string, letter: string) => separator + letter.toUpperCase());
}

export function applyCase(value: string, mode: TextCase): string {
  return mode === 'upper' ? value.toUpperCase() : titleCase(value);
}

export function volumeText(raw: string, inserting: boolean): string {
  const cleaned = raw.replace(',', '.').replace(/[^0-9.]/g, '');
  const point = cleaned.indexOf('.');
  let whole = point >= 0 ? cleaned.slice(0, point) : cleaned;
  let fraction = point >= 0 ? cleaned.slice(point + 1).replace(/\./g, '') : '';
  if (point < 0 && whole.length > 1) {
    fraction = whole.slice(1);
    whole = whole.slice(0, 1);
  }
  whole = whole.slice(0, 1);
  fraction = fraction.slice(0, 1);
  if (!whole) {
    return '';
  }
  if (point >= 0 || fraction || inserting) {
    return `${whole}.${fraction}`;
  }
  return whole;
}

export function volumeValue(text: string): number | null {
  const value = Number.parseFloat(text);
  return Number.isFinite(value) ? value : null;
}

export function formatVolume(value: number | null): string {
  return value === null || value === undefined ? '' : value.toFixed(1);
}

@Directive({ selector: 'input[appTextCase]' })
export class TextCaseDirective {
  private readonly element = inject<ElementRef<HTMLInputElement>>(ElementRef);
  private readonly control = inject(NgControl, { optional: true, self: true });

  readonly appTextCase = input<TextCase>('upper');

  @HostListener('input')
  protected format(): void {
    const element = this.element.nativeElement;
    const value = applyCase(element.value, this.appTextCase());
    if (value === element.value) {
      return;
    }
    const start = element.selectionStart;
    const end = element.selectionEnd;
    element.value = value;
    element.setSelectionRange(start, end);
    this.control?.control?.setValue(value);
  }
}

@Directive({
  selector: 'input[appVolume]',
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => VolumeInputDirective), multi: true }],
})
export class VolumeInputDirective implements ControlValueAccessor {
  private readonly element = inject<ElementRef<HTMLInputElement>>(ElementRef);
  private onChange: (value: number | null) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  writeValue(value: number | null): void {
    this.element.nativeElement.value = formatVolume(value);
  }

  registerOnChange(fn: (value: number | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(disabled: boolean): void {
    this.element.nativeElement.disabled = disabled;
  }

  @HostListener('input', ['$event'])
  protected changed(event: InputEvent): void {
    const element = this.element.nativeElement;
    const inserting = event.inputType?.startsWith('insert') ?? true;
    const text = volumeText(element.value, inserting);
    element.value = text;
    this.onChange(volumeValue(text));
  }

  @HostListener('blur')
  protected blurred(): void {
    const value = volumeValue(this.element.nativeElement.value);
    this.element.nativeElement.value = formatVolume(value);
    this.onTouched();
  }
}
